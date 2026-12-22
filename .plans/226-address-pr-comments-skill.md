# Plan: skill address-pr-comments, one way to address open pull request comments

- **Issue**: #226 (Skill address-pr-comments: one way to address open pull request comments, also callable by hand)
- **Plan**: 1 of 1 for this issue; depends on: none
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

The developer runs `/address-pr-comments [<pr>]` on any pull request of the repository, a plan or an
implementation, and every open comment is addressed, answered and left for them to resolve.
`plan-from-issue` and `develop-issue` use the same skill, and `fix.sh` finds threads, skips resolved
ones and replies through the same script, so these rules exist once.

## Affected parts and their conventions

- Agent scripts (`scripts/agent/`), skills (`.claude/skills/`), docs:
  [code comments](../docs/coding-convention/repository-code-comments.md),
  [versioning](../docs/coding-convention/repository-versioning-and-releases.md),
  [agentic development](../docs/agentic-development.md).

## Design

### One script: `pr-comments.sh`

- `plan-comments.sh`, `plan_comments.py` and `test_plan_comments.py` are renamed to `pr-comments.sh`,
  `pr_comments.py` and `test_pr_comments.py` (`git mv`, which keeps the file mode), and the task
  `agent:plan-comments` to `agent:pr-comments`. No alias: only the two skills and the docs use the old
  name, and this pull request changes them. All options stay, `--approve` / `--approved` too.
- It stays in `scripts/agent/`, not in the skill's folder: `fix.sh` needs it from the copy of
  `scripts/agent/` it runs from, and headless agents cannot change files under `.claude/`.
- New option `--findings <pr>`, for `fix.sh`: JSON with, per finding ID, its root comment's ID,
  whether the thread is resolved, and the developer's replies in the thread that have no answer yet.
- The review thread query is paginated; today it silently stops at 100 threads.

### What counts as unanswered

The agents comment with the developer's own login, so the author cannot tell them apart: the hidden
markers do. An implementation pull request holds comments of the flow that have no marker today, and
each would be listed as unanswered:

| Comment | Change |
|---|---|
| Replies of `fix.sh` ("Fixed in …", "Declined: …") | Posted with `pr-comments.sh --reply` / `--comment`, so they carry the reply marker |
| The review agent's review body | `review.py build` starts it with `<!-- agent-review round=<n> -->`, which the listing ignores |
| The run summary of `develop-issue` | The skill starts it with `<!-- agent-summary -->`, which the listing ignores |

- The reply marker becomes `pr-reply`; the listing still accepts `plan-reply`, for pull requests that
  are open when this merges.
- An unresolved thread of a review finding (`agent-finding`) without a reply is listed, with its
  finding ID: it is a comment to address like any other. A finding outside the diff has no thread; it
  stays with `fix.sh` and the final comment's table.
- A listed thread is printed whole and names its **root** comment as the one to reply to. GitHub's
  API documents replies to a top-level review comment only, and "do option 2" cannot be read without
  the finding above it.
- **Only the comments of the agent login count**, as input and as answers. The repository is public,
  and the flow already ignores other accounts (docs, "Safety"). Unresolved threads and comments
  by others are listed at the end by author and link, without their text; the developer can
  ask for one by name. This narrows the plan review, which lists every account today.

### `fix.sh` keeps its own loop

It shares the script instead of running the skill: the headless agent has no GitHub access by design,
and the round's state (one run per finding, outcomes, step comment, resuming) belongs to the loop.
#212 changes that loop to one agent per round; it does not touch what is shared here, so the two can
merge in either order.

- `--findings` replaces the script's GraphQL query and `review.py`'s `comment-ids` and `contains`.
- The developer's unanswered replies on a finding's thread go into that finding's prompt, and
  `prompts/fix.md` says that they decide over the suggested solutions. Without this, the script's
  reply would mark a comment as answered that nobody read.
- A finding without a thread is answered with `--comment <pr> <file> <finding id>`, still starting
  with `**R1-3**:`.

### The skill

`.claude/skills/address-pr-comments/SKILL.md`, user-invocable, without a `model:`, so a caller's
choice stands. Input: a pull request number, or nothing for the current branch's pull request.

1. Preconditions: `gh` logged in, pull request open, clean working tree on its head branch (found as
   in `pr-ready`, section 0). It stops when `status.sh <pr>` shows an active agent run, which would
   push to the same branch. A branch without `pr-comments.sh` is first updated with
   `/merge-main-into-branch`.
2. List with `pr-comments.sh <pr>`.
3. Per comment: change, decline with a reason, or answer the question (and change when the answer
   belongs in the file). On a pull request labelled `plan` only the plan file changes. Commit
   subjects: `Plan: …`, `Address R1-3: …` for a finding (which `fix.sh` recognises as done), else
   `Address review: …`. Each commit goes through the pre-commit hook.
4. For an implementation: the tests of the parts changed and `mise run check`. Then one plain push.
5. **After the push**, so that the commit a reply names exists on GitHub: answer each comment with
   `--reply` or `--comment`, then list again; nothing of the developer's may be left.
6. A table: comment, action (changed / answered / declined), commit.

It never resolves a thread, merges, force-pushes, or changes the draft state or the labels.

How the callers use it:

- `plan-from-issue`, section 5: the Opus subagent that changes the plan follows the skill, and gets
  the answers the developer gave in the session as additional input. The section keeps only that,
  showing the change and asking again. The rule on who runs the planning is unchanged.
- `develop-issue`, "The approval" refers to that section. Section 7 offers the skill for the
  developer's comments on the finished pull request, run in a subagent so the session's context stays
  small, then waits for CI as in section 6. "Another agent round" no longer asks to change the plan
  first: open comments are addressed with the skill, and the round reviews the result.

## Work packages

### WP1: The shared comment script

- **Status**: open
- **Depends on**: none
- **Files**: `scripts/agent/pr-comments.sh`, `scripts/agent/pr_comments.py`,
  `scripts/agent/test_pr_comments.py`, `scripts/agent/plan-branch.sh`, `mise.toml`
- **Steps**:
  - [ ] Rename the three files, the task and the mentions in `plan-branch.sh` and `mise.toml`
  - [ ] Markers, accounts and the printed thread as in "What counts as unanswered"
  - [ ] `--findings`, and the paginated query
- **Tests**: `test_pr_comments.py`:
  - an implementation pull request with step comments, review body, run summary, answered finding,
    resolved finding, open finding and a developer comment lists only the last two;
  - a developer's reply after an agent's reply lists the thread again, with the root comment's ID;
  - both reply markers count, and a marker posted by another account does not;
  - another account's comment appears by author and link only;
  - `--findings`: root ID, resolved state, unanswered replies;
  - with a fake `gh` (as in `test_lib.py`), `--reply` and `--comment` post the marker.

### WP2: `fix.sh` uses it

- **Status**: open
- **Depends on**: WP1
- **Files**: `scripts/agent/fix.sh`, `scripts/agent/review.py`, `scripts/agent/test_review.py`,
  `scripts/agent/prompts/fix.md`
- **Steps**:
  - [ ] Threads, resolved state and replies through `pr-comments.sh`; remove what `review.py` no longer needs
  - [ ] The developer's replies in the finding's prompt
  - [ ] The marker of the review body
- **Tests**: `test_review.py` (new): the review body starts with the marker with and without findings,
  and `pr_comments.py` does not list it.

### WP3: Docs and version

- **Status**: open
- **Depends on**: WP1, WP2
- **Files**: `docs/agentic-development.md`, `README.md`, and the version files through `mise run version:bump minor`
- **Steps**:
  - [ ] "Docs to update"; name the skill's path as code, not as a link, because the link check fails until WP4 adds the file
- **Tests**: `mise run check` (link check included).

### WP4: The skills

- **Status**: not done: manual, headless agents cannot write under `.claude/`; done in the interactive session on this branch after the run, before the pull request is handed over
- **Depends on**: WP1, WP3
- **Files**: `.claude/skills/address-pr-comments/SKILL.md`, `.claude/skills/plan-from-issue/SKILL.md`,
  `.claude/skills/develop-issue/SKILL.md`, `docs/agentic-development.md`
- **Steps**:
  - [ ] Write the skill
  - [ ] `plan-from-issue` and `develop-issue` as in "How the callers use it"; the run summary's marker
  - [ ] Turn the skill's path in the docs into a link
- **Tests**: the manual checks under "Tests".

## Tests

By hand after WP4, on this issue's own pull request, which has findings, replies and step comments:

- comment inline and on the pull request, run `/address-pr-comments <pr>`: both are addressed and
  answered, their threads stay unresolved, and a second run lists nothing;
- the same on an open plan pull request (a throwaway one when there is none);
- `git grep -E 'plan[-_]comments' -- . ':!.plans'` finds nothing.

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/agentic-development.md`, flow table row 3 and "3. Review the plan" | Point at the skill instead of describing list, answer and never resolve; the approval commands under the new script name |
| Text | `docs/agentic-development.md`, flow table row 7 and "Review findings" | The developer's replies on a finding's thread are read by the fix round |
| Text | `docs/agentic-development.md`, "From Claude Code, with one approval" | The new script name |
| Text | `docs/agentic-development.md`, "7. More changes" | Your own comments: `/address-pr-comments <pr>`, the one description of the skill, on any pull request; another round no longer needs the plan changed first |
| Text | `docs/agentic-development.md`, "Safety" | The developer's comments are read, other accounts' are not |
| Text | `README.md`, "Agentic development" | One phrase: comments on a pull request are addressed with `/address-pr-comments` |

No screenshot: nothing in the UI changes.

## Out of scope

- One fix agent per round: #212.
- Resolving threads of fixed findings: #142. Its thread lookup can build on `--findings`.
- #135 asks for the same skill under the name `address-pr-comment`; this plan covers it, including
  pull requests without a plan or already ready for review. Closing it is the developer's step.
- `develop-issue` recording the approval with `--approve`: the docs describe it, the skill does not
  do it yet. Only the script's name changes here.
