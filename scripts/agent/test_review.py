"""Tests of review.py: the review body that build writes, and what the comment listing makes of it.

    uv run --no-project python -m unittest discover -s scripts/agent -p 'test_*.py'   (mise run agent:test)
"""

import json
import tempfile
import unittest
from pathlib import Path

import pr_comments
import review

HEAD = "a" * 40
FILES = [{"filename": "src/a.py", "patch": "@@ -1,1 +1,2 @@\n x\n+y\n"}]
FINDING = {
    "priority": "MAJOR",
    "title": "Title",
    "path": "src/a.py",
    "line": 2,
    "problem": "Problem",
    "solutions": ["One"],
}


def build(findings):
    with tempfile.TemporaryDirectory() as tmp:
        out = Path(tmp)
        (out / "agent.json").write_text(
            json.dumps({"structured_output": {"summary": "S", "findings": findings, "another_round_needed": False}})
        )
        (out / "files.json").write_text(json.dumps(FILES))
        review.build(2, HEAD, str(out / "agent.json"), str(out / "files.json"), str(out))
        return json.loads((out / "review.json").read_text())["body"]


class ReviewBodyTest(unittest.TestCase):
    def test_body_starts_with_the_marker_with_findings(self):
        self.assertTrue(build([dict(FINDING)]).startswith("<!-- agent-review round=2 -->\n"))

    def test_body_starts_with_the_marker_without_findings(self):
        self.assertTrue(build([]).startswith("<!-- agent-review round=2 -->\n"))

    def test_the_listing_ignores_the_body(self):
        for findings in ([dict(FINDING)], []):
            body = build(findings)
            pr = {
                "comments": [],
                "reviews": [{"id": "PRR_x", "author": {"login": "me"}, "body": body, "submittedAt": "2026-01-01T00:00:00Z"}],
            }
            self.assertEqual([], pr_comments.unanswered_pr_comments(pr, "me"))


if __name__ == "__main__":
    unittest.main()
