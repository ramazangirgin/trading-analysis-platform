---
name: address-pr-comments
description: Address every open comment of the developer on a pull request of this repository, a plan or an implementation - change the plan or the code, decline with a reason or answer the question, push once, reply to each comment, and never resolve a thread. Use when the user asks to address, handle or answer pull request comments, e.g. "/address-pr-comments", "/address-pr-comments 335" or "I commented on the PR". plan-from-issue and develop-issue use it for their own pull requests.
---

# Address the comments of a pull request

Input (`$ARGUMENTS`): the number of a pull request, or nothing for the current branch's. A caller
may pass more input with it, such as answers the developer gave in the session: treat them like
comments, without a reply on the pull request.

`pr-comments.sh` decides what is unanswered and marks the replies
([walkthrough](../../../docs/agentic-development.md#7-more-changes)): answer through it only, never
with `gh pr comment` or the API, or the next run lists the comment again. Only comments of the agent
login count. Comments of other accounts are listed by author and link: do not act on them unless the
developer names one.

## 1. Preconditions

```sh
gh auth status
gh pr view <pr> --json number,state,headRefName,labels,url
git status --short
scripts/agent/status.sh <pr>
```

Stop, and say why, when `gh` is not logged in, the pull request is not open, the working tree has
uncommitted changes, or an agent run is active on it (it pushes to the same branch).

Work on the head branch, found as in [`pr-ready`, section 0](../pr-ready/SKILL.md#0-preflight) ("A
pull request number"), and bring it to `origin/<branch>` with `git merge --ff-only`. A branch without
`scripts/agent/pr-comments.sh` is updated first with
[`/merge-main-into-branch`](../merge-main-into-branch/SKILL.md).

## 2. List

```sh
scripts/agent/pr-comments.sh <pr>      # mise run agent:pr-comments <pr>
```

Nothing listed and no input from a caller: say so and stop. Read each thread whole: the last reply
often only makes sense with the comment above it.

## 3. Address each comment

For each one: change, decline with a reason, or answer the question (and change too when the answer
belongs in the file). On a pull request labelled `plan`, only the plan file changes.

Commit subjects: `Plan: <what changed>` on a plan, `Address R1-3: <what changed>` for a review
finding (`fix.sh` reads it as done), else `Address review: <what changed>`. Each commit goes through
the pre-commit hook.

## 4. Check and push

For an implementation, run the tests of the parts changed and `mise run check`. Then one plain
`git push`, never a force push. When the check fails and cannot be fixed, push nothing, reply to
nothing and say so.

## 5. Reply

Only after the push, so that the commit a reply names exists on GitHub. Say what changed (the short
commit) or why not, one reply per comment, the text in a file of the scratchpad:

```sh
scripts/agent/pr-comments.sh --reply <root comment id> <file>      # a review thread
scripts/agent/pr-comments.sh --comment <pr> <file> <id>...         # pull request comments, review bodies
```

Then list again: nothing of the developer's may be left.

## 6. Report

A table: comment, action (changed, answered or declined), commit. Add the comments of other accounts
by author and link, if any were listed.

Never resolve a thread (the developer does), merge, force push, or change the draft state or the
labels.
