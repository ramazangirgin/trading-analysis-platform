"""Tests of pr_comments.py and pr-comments.sh: which comments on a pull request still wait for an answer.

    uv run --no-project python -m unittest discover -s scripts/agent -p 'test_*.py'   (mise run agent:test)
"""

import contextlib
import io
import json
import os
import subprocess
import tempfile
import unittest
from pathlib import Path

import pr_comments

AGENT_DIR = Path(__file__).resolve().parent

ME = "me"
OTHER = "stranger"
REPLY = "Changed. <!-- pr-reply -->"
OLD_REPLY = "Changed. <!-- plan-reply -->"
FINDING = "<!-- agent-finding id=R1-1 -->\n**R1-1 · high** · Title\n\nProblem"


def comment(id, body, at, author=ME, url=None):
    return {
        "databaseId": id,
        "url": url or f"https://github.com/o/r/pull/3#discussion_r{id}",
        "path": ".plans/1-x.md",
        "line": 12,
        "author": {"login": author},
        "body": body,
        "createdAt": at,
    }


def threads(*items):
    """items: (resolved, [comments])"""
    nodes = [{"isResolved": resolved, "comments": {"nodes": comments}} for resolved, comments in items]
    return {"data": {"repository": {"pullRequest": {"reviewThreads": {"nodes": nodes}}}}}


def pr(comments=(), reviews=()):
    return {"comments": list(comments), "reviews": list(reviews)}


def pr_comment(body, at, author=ME, id="IC_x"):
    return {"id": id, "url": f"https://github.com/o/r/pull/3#issuecomment-{id}", "author": {"login": author}, "body": body, "createdAt": at}


def review(body, at, author=ME, id="PRR_x"):
    return {"id": id, "author": {"login": author}, "body": body, "submittedAt": at}


def reply_to(ids, marker="pr-reply"):
    return f"Changed. <!-- {marker} to={ids} -->"


def unanswered(t, p=None):
    return pr_comments.unanswered(t, p or pr(), ME)


class UnansweredThreads(unittest.TestCase):
    def test_open_thread_is_listed_with_root_id_place_author_and_text(self):
        out = unanswered(threads((False, [comment(7, "Why this?", "2026-01-01T10:00:00Z")])))
        self.assertEqual(len(out), 1)
        self.assertIn("reply to comment 7", out[0])
        self.assertIn(".plans/1-x.md:12", out[0])
        self.assertIn("@me", out[0])
        self.assertIn("Why this?", out[0])

    def test_resolved_thread_is_not_listed(self):
        self.assertEqual(unanswered(threads((True, [comment(7, "Why this?", "2026-01-01T10:00:00Z")]))), [])

    def test_thread_whose_last_comment_is_a_reply_is_not_listed(self):
        t = threads((False, [comment(7, "Why this?", "2026-01-01T10:00:00Z"), comment(8, REPLY, "2026-01-01T11:00:00Z")]))
        self.assertEqual(unanswered(t), [])

    def test_developer_comment_after_a_reply_lists_the_whole_thread_with_the_root_id(self):
        t = threads(
            (
                False,
                [
                    comment(7, "Why this?", "2026-01-01T10:00:00Z"),
                    comment(8, REPLY, "2026-01-01T11:00:00Z"),
                    comment(9, "Still unclear", "2026-01-01T12:00:00Z"),
                ],
            )
        )
        out = unanswered(t)
        self.assertEqual(len(out), 1)
        self.assertIn("reply to comment 7", out[0])
        self.assertNotIn("reply to comment 9", out[0])
        for text in ("Why this?", "Changed.", "Still unclear"):
            self.assertIn(text, out[0])

    def test_both_reply_markers_count(self):
        for reply in (REPLY, OLD_REPLY):
            t = threads((False, [comment(7, "q", "2026-01-01T10:00:00Z"), comment(8, reply, "2026-01-01T11:00:00Z")]))
            self.assertEqual(unanswered(t), [], reply)

    def test_a_reply_marker_of_another_account_does_not_answer(self):
        t = threads((False, [comment(7, "q", "2026-01-01T10:00:00Z"), comment(8, REPLY, "2026-01-01T11:00:00Z", OTHER)]))
        out = unanswered(t)
        self.assertEqual(len(out), 2)
        self.assertIn("reply to comment 7", out[0])
        self.assertNotIn("Changed.", out[0])

    def test_agent_step_comment_is_not_listed(self):
        t = threads((False, [comment(7, "<!-- agent-step step=review round=1 -->\nx", "2026-01-01T10:00:00Z")]))
        self.assertEqual(unanswered(t), [])

    def test_unreplied_finding_is_listed_with_its_id(self):
        out = unanswered(threads((False, [comment(7, FINDING, "2026-01-01T10:00:00Z")])))
        self.assertEqual(len(out), 1)
        self.assertIn("finding R1-1", out[0])
        self.assertIn("reply to comment 7", out[0])

    def test_answered_finding_is_not_listed(self):
        t = threads((False, [comment(7, FINDING, "2026-01-01T10:00:00Z"), comment(8, "Fixed in abc. " + REPLY, "2026-01-01T11:00:00Z")]))
        self.assertEqual(unanswered(t), [])

    def test_resolved_finding_is_not_listed(self):
        self.assertEqual(unanswered(threads((True, [comment(7, FINDING, "2026-01-01T10:00:00Z")]))), [])

    def test_text_of_another_account_in_a_listed_thread_is_not_shown(self):
        t = threads((False, [comment(7, "q", "2026-01-01T10:00:00Z"), comment(8, "SECRET TEXT", "2026-01-01T11:00:00Z", OTHER)]))
        out = unanswered(t)
        self.assertNotIn("SECRET TEXT", "\n".join(out))


class UnansweredPullRequestComments(unittest.TestCase):
    def test_only_comments_and_reviews_named_by_a_reply_are_answered(self):
        p = pr(
            comments=[
                pr_comment("First", "2026-01-01T10:00:00Z", id="IC_1"),
                pr_comment(reply_to("IC_1,PRR_1"), "2026-01-01T11:00:00Z", id="IC_2"),
                pr_comment("Second", "2026-01-01T12:00:00Z", id="IC_3"),
            ],
            reviews=[review("Old review", "2026-01-01T09:00:00Z", id="PRR_1"), review("New review", "2026-01-01T13:00:00Z", id="PRR_2")],
        )
        out = unanswered(threads(), p)
        self.assertEqual(len(out), 2)
        self.assertIn("Second", out[0])
        self.assertIn("IC_3", out[0])
        self.assertIn("New review", out[1])
        self.assertIn("PRR_2", out[1])

    def test_both_reply_markers_name_comments(self):
        p = pr(
            comments=[
                pr_comment("First", "2026-01-01T10:00:00Z", id="IC_1"),
                pr_comment(reply_to("IC_1", "plan-reply"), "2026-01-01T11:00:00Z", id="IC_2"),
            ]
        )
        self.assertEqual(unanswered(threads(), p), [])

    def test_a_reply_of_another_account_does_not_answer(self):
        p = pr(
            comments=[
                pr_comment("First", "2026-01-01T10:00:00Z", id="IC_1"),
                pr_comment(reply_to("IC_1"), "2026-01-01T11:00:00Z", OTHER, id="IC_2"),
            ]
        )
        out = unanswered(threads(), p)
        self.assertIn("First", out[0])

    def test_a_comment_older_than_a_reply_that_does_not_name_it_is_still_listed(self):
        p = pr(
            comments=[
                pr_comment("Posted meanwhile", "2026-01-01T10:02:00Z", id="IC_1"),
                pr_comment(reply_to("IC_0"), "2026-01-01T10:03:00Z", id="IC_2"),
            ]
        )
        out = unanswered(threads(), p)
        self.assertEqual(len(out), 1)
        self.assertIn("Posted meanwhile", out[0])

    def test_a_reply_in_a_thread_does_not_answer_a_review_body(self):
        t = threads((False, [comment(7, "q", "2026-01-01T10:00:00Z"), comment(8, REPLY, "2026-01-01T12:00:00Z")]))
        p = pr(reviews=[review("Review body", "2026-01-01T09:00:00Z", id="PRR_1")])
        out = unanswered(t, p)
        self.assertEqual(len(out), 1)
        self.assertIn("Review body", out[0])

    def test_empty_review_bodies_are_not_listed(self):
        p = pr(reviews=[review("", "2026-01-01T10:00:00Z"), review("  \n", "2026-01-01T10:01:00Z")])
        self.assertEqual(unanswered(threads(), p), [])

    def test_comment_of_another_account_is_listed_by_author_and_link_only(self):
        p = pr(comments=[pr_comment("SECRET TEXT", "2026-01-01T10:00:00Z", OTHER, id="IC_9")])
        out = unanswered(threads((False, [comment(7, "ALSO SECRET", "2026-01-01T10:00:00Z", OTHER)])), p)
        self.assertEqual(len(out), 1)
        self.assertIn("@stranger", out[0])
        self.assertIn("#issuecomment-IC_9", out[0])
        self.assertIn("#discussion_r7", out[0])
        self.assertNotIn("SECRET", out[0])


class ImplementationPullRequest(unittest.TestCase):
    def test_only_the_open_finding_and_the_developer_comment_are_listed(self):
        resolved = comment(1, FINDING.replace("R1-1", "R1-2"), "2026-01-01T10:00:00Z")
        answered = comment(3, FINDING.replace("R1-1", "R1-3"), "2026-01-01T10:00:00Z")
        open_finding = comment(5, FINDING.replace("R1-1", "R1-4"), "2026-01-01T10:00:00Z")
        t = threads(
            (True, [resolved]),
            (False, [answered, comment(4, "Fixed in abc. " + REPLY, "2026-01-01T11:00:00Z")]),
            (False, [open_finding]),
        )
        p = pr(
            comments=[
                pr_comment("<!-- agent-step step=implement round=0 -->\nPushed", "2026-01-01T09:00:00Z"),
                pr_comment("<!-- agent-step step=review round=1 -->\nReviewed", "2026-01-01T09:30:00Z"),
                pr_comment("<!-- agent-summary -->\nRun summary", "2026-01-01T09:40:00Z"),
                pr_comment("<!-- agent-progress plan=1-x -->\ntable", "2026-01-01T09:45:00Z"),
                pr_comment("Please rename this", "2026-01-01T12:00:00Z", id="IC_7"),
            ],
            reviews=[review("<!-- agent-review round=1 -->\nReview round 1: 1 high.", "2026-01-01T09:20:00Z")],
        )
        out = unanswered(t, p)
        self.assertEqual(len(out), 2)
        self.assertIn("finding R1-4", out[0])
        self.assertIn("IC_7", out[1])
        self.assertIn("Please rename this", out[1])


def findings_of(t):
    return pr_comments.findings(t, ME)


class Findings(unittest.TestCase):
    def test_root_resolved_state_and_unanswered_replies_per_finding(self):
        t = threads(
            (True, [comment(1, FINDING.replace("R1-1", "R1-1"), "2026-01-01T10:00:00Z")]),
            (
                False,
                [
                    comment(5, FINDING.replace("R1-1", "R1-2"), "2026-01-01T10:00:00Z"),
                    comment(6, "Do option 1", "2026-01-01T10:30:00Z"),
                    comment(7, REPLY, "2026-01-01T11:00:00Z"),
                    comment(8, "No, option 2", "2026-01-01T12:00:00Z"),
                ],
            ),
            (False, [comment(9, "A plain comment", "2026-01-01T12:00:00Z")]),
        )
        self.assertEqual(
            findings_of(t),
            {
                "R1-1": {"comment": 1, "resolved": True, "replies": []},
                "R1-2": {"comment": 5, "resolved": False, "replies": [{"id": 8, "body": "No, option 2"}]},
            },
        )

    def test_a_reply_of_another_account_is_not_the_developers(self):
        t = threads((False, [comment(5, FINDING, "2026-01-01T10:00:00Z"), comment(6, "Do it", "2026-01-01T11:00:00Z", OTHER)]))
        self.assertEqual(findings_of(t)["R1-1"]["replies"], [])

    def test_a_thread_of_another_account_with_a_finding_marker_is_ignored(self):
        t = threads(
            (False, [comment(5, FINDING, "2026-01-01T10:00:00Z")]),
            (True, [comment(6, FINDING, "2026-01-01T11:00:00Z", OTHER)]),
        )
        self.assertEqual(findings_of(t), {"R1-1": {"comment": 5, "resolved": False, "replies": []}})

    def test_a_marker_in_a_reply_of_another_account_does_not_make_a_finding_thread(self):
        t = threads((False, [comment(5, "Please look", "2026-01-01T10:00:00Z"), comment(6, FINDING, "2026-01-01T11:00:00Z", OTHER)]))
        self.assertEqual(findings_of(t), {})

    def test_pages_of_a_paginated_answer_are_merged(self):
        pages = [
            threads((False, [comment(1, FINDING, "2026-01-01T10:00:00Z")])),
            threads((False, [comment(2, FINDING.replace("R1-1", "R1-2"), "2026-01-01T10:00:00Z")])),
        ]
        self.assertEqual(sorted(pr_comments.findings(pages, ME)), ["R1-1", "R1-2"])
        self.assertEqual(len(pr_comments.unanswered(pages, pr(), ME)), 2)


HEAD = "a" * 40
OLDER = "b" * 40


def approval(sha):
    return pr_comments.approval_comment(sha)


class ApprovedSha(unittest.TestCase):
    def test_no_marker_means_no_approval(self):
        p = pr(comments=[pr_comment("Looks good", "2026-01-01T10:00:00Z", "bot")])
        self.assertIsNone(pr_comments.approved_sha(p, "bot"))

    def test_marker_names_the_sha(self):
        p = pr(comments=[pr_comment(approval(HEAD), "2026-01-01T10:00:00Z", "bot")])
        self.assertEqual(pr_comments.approved_sha(p, "bot"), HEAD)

    def test_marker_for_an_older_sha_is_returned_as_it_is(self):
        p = pr(comments=[pr_comment(approval(OLDER), "2026-01-01T10:00:00Z", "bot")])
        self.assertEqual(pr_comments.approved_sha(p, "bot"), OLDER)

    def test_marker_of_another_login_is_ignored(self):
        p = pr(comments=[pr_comment(approval(HEAD), "2026-01-01T10:00:00Z", "someone")])
        self.assertIsNone(pr_comments.approved_sha(p, "bot"))

    def test_newest_marker_wins(self):
        p = pr(
            comments=[
                pr_comment(approval(HEAD), "2026-01-01T12:00:00Z", "bot"),
                pr_comment(approval(OLDER), "2026-01-01T10:00:00Z", "bot"),
            ]
        )
        self.assertEqual(pr_comments.approved_sha(p, "bot"), HEAD)

    def test_malformed_marker_is_ignored(self):
        p = pr(
            comments=[
                pr_comment(approval(OLDER), "2026-01-01T10:00:00Z", "bot"),
                pr_comment("<!-- plan-approved sha=xyz -->", "2026-01-01T11:00:00Z", "bot"),
                pr_comment("<!-- plan-approved -->", "2026-01-01T12:00:00Z", "bot"),
            ]
        )
        self.assertEqual(pr_comments.approved_sha(p, "bot"), OLDER)

    def test_marker_quoted_in_the_middle_of_a_comment_is_ignored(self):
        p = pr(comments=[pr_comment(f"I wrote <!-- plan-approved sha={HEAD} -->", "2026-01-01T10:00:00Z", "bot")])
        self.assertIsNone(pr_comments.approved_sha(p, "bot"))

    def test_approval_comment_has_the_marker_and_a_visible_line(self):
        body = approval(HEAD)
        self.assertTrue(body.startswith(f"<!-- plan-approved sha={HEAD} -->"))
        self.assertIn("Plan approved at `aaaaaaa`", body)

    def test_approval_comment_is_not_listed_as_unanswered(self):
        p = pr(comments=[pr_comment(approval(HEAD), "2026-01-01T10:00:00Z")])
        self.assertEqual(unanswered(threads(), p), [])


class ApprovedCommand(unittest.TestCase):
    def run_approved(self, sha, head):
        p = pr(comments=[pr_comment(approval(sha), "2026-01-01T10:00:00Z", "bot")]) if sha else pr()
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "pr.json")
            with open(path, "w", encoding="utf-8") as f:
                json.dump(p, f)
            with contextlib.redirect_stdout(io.StringIO()) as out:
                pr_comments.main(["", "approved", path, "bot", head])
        return out.getvalue().strip()

    def test_approval_of_the_head_succeeds_and_prints_the_sha(self):
        self.assertEqual(self.run_approved(HEAD, HEAD), HEAD)

    def test_approval_of_an_older_sha_is_stale_and_exits_1(self):
        with self.assertRaises(SystemExit) as raised:
            self.run_approved(OLDER, HEAD)
        self.assertEqual(raised.exception.code, 1)

    def test_no_approval_exits_1(self):
        with self.assertRaises(SystemExit) as raised:
            self.run_approved(None, HEAD)
        self.assertEqual(raised.exception.code, 1)


FAKE_GH = """#!/bin/sh
echo "$*" >>"$FAKE_DIR/gh.log"
case "$*" in
  *"-X POST"*)
    for a in "$@"; do
      case "$a" in body=@*) cp "${a#body=@}" "$FAKE_DIR/posted.md" ;; esac
    done
    echo https://github.com/o/r/pull/3#discussion_r9
    ;;
  "api repos/{owner}/{repo}/pulls/comments/7"*) echo https://api.github.com/repos/o/r/pulls/3 ;;
  "pr comment"*)
    prev=
    for a in "$@"; do
      [ "$prev" = --body-file ] && cp "$a" "$FAKE_DIR/posted.md"
      prev=$a
    done
    ;;
esac
"""


class PostedReplies(unittest.TestCase):
    def setUp(self):
        self.dir = Path(tempfile.mkdtemp(prefix="test-pr-comments-"))
        self.addCleanup(subprocess.run, ["rm", "-rf", str(self.dir)])
        (self.dir / "bin").mkdir()
        (self.dir / "bin" / "gh").write_text(FAKE_GH)
        (self.dir / "bin" / "gh").chmod(0o755)
        (self.dir / "answer.md").write_text("Changed the name.")

    def run_script(self, *args):
        environment = {
            **os.environ,
            "PATH": f"{self.dir / 'bin'}:{os.environ['PATH']}",
            "AGENT_SCRIPTS": str(AGENT_DIR),
            "AGENT_REPO_ROOT": str(self.dir),
            "AGENT_TMP": str(self.dir / "tmp"),
            "AGENT_RETRY_DELAY": "0",
            "FAKE_DIR": str(self.dir),
        }
        return subprocess.run(
            ["bash", str(AGENT_DIR / "pr-comments.sh"), *args], env=environment, capture_output=True, text=True, timeout=60
        )

    def test_reply_posts_the_reply_marker(self):
        run = self.run_script("--reply", "7", str(self.dir / "answer.md"))
        self.assertEqual(run.returncode, 0, run.stderr)
        posted = (self.dir / "posted.md").read_text()
        self.assertIn("Changed the name.", posted)
        self.assertTrue(posted.rstrip().endswith("<!-- pr-reply -->"))
        self.assertIn("api -X POST https://api.github.com/repos/o/r/pulls/3/comments/7/replies", (self.dir / "gh.log").read_text())

    def test_comment_posts_the_reply_marker_naming_the_answered_ids(self):
        run = self.run_script("--comment", "3", str(self.dir / "answer.md"), "IC_1", "PRR_2")
        self.assertEqual(run.returncode, 0, run.stderr)
        posted = (self.dir / "posted.md").read_text()
        self.assertTrue(posted.rstrip().endswith("<!-- pr-reply to=IC_1,PRR_2 -->"))


if __name__ == "__main__":
    unittest.main()
