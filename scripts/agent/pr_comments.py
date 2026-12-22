"""What the developer said on a pull request that has no answer yet (pr-comments.sh).

    pr_comments.py <threads.json> <pr.json> <login>
    pr_comments.py findings <threads.json> <login>
    pr_comments.py approved <pr.json> <login> <head sha>   (exit 1 unless login approved that sha)
    pr_comments.py approval <sha>                          (the approval comment)

<threads.json> is the GraphQL answer for the pull request's review threads (one page, or the list of
pages `gh api graphql --paginate --slurp` prints), <pr.json> the output of
`gh pr view --json comments,reviews`, <login> the account the agents and the developer comment with.

Only comments of <login> count, as input and as answers: the repository is public. Comments of other
accounts are listed by author and link, without their text. An answer is a comment of <login> with a
reply marker (`<!-- pr-reply -->`, in a thread; `<!-- pr-reply to=<id>,<id> -->` on the pull request).

`findings` prints, per review finding ID, its thread's root comment, whether the thread is resolved
and the developer's replies in it that no reply of the session follows.
"""

import json
import re
import sys

REPLY_MARKERS = ("<!-- pr-reply", "<!-- plan-reply")
REPLY_TARGETS = re.compile(r"<!-- (?:pr|plan)-reply to=(\S+) -->")
FINDING_MARKER = re.compile(r"<!-- agent-finding id=(R\d+-\d+) -->")
APPROVAL_PREFIX = "<!-- plan-approved sha="
APPROVAL_MARKER = re.compile(r"^<!-- plan-approved sha=([0-9a-f]{40}) -->", re.MULTILINE)
IGNORED_MARKERS = (
    "<!-- agent-step",
    "<!-- agent-progress",
    "<!-- agent-review",
    "<!-- agent-summary",
    APPROVAL_PREFIX,
)


def is_reply(body):
    return any(marker in body for marker in REPLY_MARKERS)


def is_agent_comment(body):
    return any(marker in body for marker in IGNORED_MARKERS)


def login(author):
    return (author or {}).get("login") or "ghost"


def indent(text):
    return "\n".join("  " + line for line in text.strip().splitlines())


def thread_nodes(threads):
    pages = threads if isinstance(threads, list) else [threads]
    return [node for page in pages for node in page["data"]["repository"]["pullRequest"]["reviewThreads"]["nodes"]]


def finding_id(comments):
    for comment in comments:
        match = FINDING_MARKER.search(comment["body"])
        if match:
            return match.group(1)
    return None


def is_mine(comment, agent_login):
    return login(comment.get("author")) == agent_login


def is_answer(comment, agent_login):
    return is_mine(comment, agent_login) and is_reply(comment["body"])


def is_input(comment, agent_login):
    body = comment["body"]
    return is_mine(comment, agent_login) and not is_reply(body) and not is_agent_comment(body) and bool(body.strip())


def is_finding(comment):
    return FINDING_MARKER.search(comment["body"]) is not None


def pending_replies(comments, agent_login):
    last_answer = max((i for i, c in enumerate(comments) if is_answer(c, agent_login)), default=-1)
    return [c for c in comments[last_answer + 1 :] if is_input(c, agent_login) and not is_finding(c)]


def has_answer(comments, agent_login):
    return any(is_answer(c, agent_login) for c in comments)


def place(comment):
    line = comment.get("line") or comment.get("originalLine")
    return f"{comment['path']}:{line}" if line else comment["path"]


def show_comment(comment, agent_login):
    who = login(comment.get("author"))
    if who != agent_login:
        return f"  @{who} (other account, text not shown)"
    return f"  @{who}:\n" + indent(indent(comment["body"]))


def show_thread(comments, agent_login):
    root = comments[0]
    finding = finding_id(comments)
    label = f" for finding {finding}" if finding else ""
    head = f"Review thread{label}, reply to comment {root['databaseId']} ({place(root)}), whole thread:"
    return head + "\n" + "\n".join(show_comment(c, agent_login) for c in comments)


def unanswered_threads(threads, agent_login):
    found = []
    for thread in thread_nodes(threads):
        comments = thread["comments"]["nodes"]
        if thread["isResolved"] or not comments:
            continue
        unreplied_finding = (
            finding_id(comments) is not None
            and is_mine(comments[0], agent_login)
            and not has_answer(comments, agent_login)
        )
        if pending_replies(comments, agent_login) or unreplied_finding:
            found.append(show_thread(comments, agent_login))
    return found


def other_threads(threads, agent_login):
    found = []
    for thread in thread_nodes(threads):
        if thread["isResolved"]:
            continue
        found += [
            f"Review thread comment by @{login(c.get('author'))}: {c.get('url') or c['databaseId']}"
            for c in thread["comments"]["nodes"]
            if not is_mine(c, agent_login)
        ]
    return found


def answered_ids(pr, agent_login):
    ids = set()
    for comment in pr.get("comments", []):
        if not is_mine(comment, agent_login):
            continue
        match = REPLY_TARGETS.search(comment["body"])
        if match:
            ids.update(match.group(1).split(","))
    return ids


def pr_entries(pr):
    entries = [("Comment", c["createdAt"], c) for c in pr.get("comments", [])]
    entries += [("Review", r.get("submittedAt") or "", r) for r in pr.get("reviews", [])]
    return [(kind, item) for kind, _, item in sorted(entries, key=lambda e: e[1])]


def unanswered_pr_comments(pr, agent_login):
    answered = answered_ids(pr, agent_login)
    return [
        f"{kind} {item['id']} on the pull request, @{login(item.get('author'))}:\n" + indent(item["body"])
        for kind, item in pr_entries(pr)
        if is_input(item, agent_login) and item["id"] not in answered
    ]


def other_pr_comments(pr, agent_login):
    return [
        f"{kind} by @{login(item.get('author'))}: {item.get('url') or item['id']}"
        for kind, item in pr_entries(pr)
        if not is_mine(item, agent_login) and item["body"].strip()
    ]


def unanswered(threads, pr, agent_login):
    found = unanswered_threads(threads, agent_login) + unanswered_pr_comments(pr, agent_login)
    others = other_threads(threads, agent_login) + other_pr_comments(pr, agent_login)
    if others:
        found.append("Comments of other accounts, text not shown (ask for one by name):\n" + "\n".join(others))
    return found


def findings(threads, agent_login):
    result = {}
    for thread in thread_nodes(threads):
        comments = thread["comments"]["nodes"]
        if not comments or not is_mine(comments[0], agent_login):
            continue
        finding = finding_id(comments)
        if finding is None:
            continue
        result[finding] = {
            "comment": comments[0]["databaseId"],
            "resolved": thread["isResolved"],
            "replies": [{"id": c["databaseId"], "body": c["body"]} for c in pending_replies(comments, agent_login)],
        }
    return result


def approved_sha(pr, agent_login):
    found = None
    for comment in sorted(pr.get("comments", []), key=lambda c: c["createdAt"]):
        if login(comment.get("author")) != agent_login:
            continue
        match = APPROVAL_MARKER.search(comment["body"])
        if match:
            found = match.group(1)
    return found


def approval_comment(sha):
    return f"{APPROVAL_PREFIX}{sha} -->\nPlan approved at `{sha[:7]}`.\n"


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def main(argv):
    if argv[1] == "approved":
        sha = approved_sha(load(argv[2]), argv[3])
        if sha is None or sha != argv[4]:
            sys.exit(1)
        print(sha)
        return
    if argv[1] == "approval":
        print(approval_comment(argv[2]), end="")
        return
    if argv[1] == "findings":
        print(json.dumps(findings(load(argv[2]), argv[3])))
        return
    print("\n\n".join(unanswered(load(argv[1]), load(argv[2]), argv[3])))


if __name__ == "__main__":
    main(sys.argv)
