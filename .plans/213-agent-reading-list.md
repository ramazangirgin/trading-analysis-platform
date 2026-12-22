# Plan: agents read the plan's documents, not the indexes

- **Issue**: #213 (Agent prompts: read CLAUDE.md and the touched parts' documents, not the whole README)
- **Plan**: 1 of 1 for this issue; depends on: none
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

Every headless agent starts from `CLAUDE.md` (loaded already), the plan and the documents the plan
names, by section. No prompt asks for the root README or the convention index as a matter of course,
the rule is written in one place, and `mise run agent:stats` shows what the agents read.

## Affected parts and their conventions

- Agent scripts and prompts (`scripts/agent/`): [agentic-development.md](../docs/agentic-development.md)
  ("Measuring the usage", "Documentation and screenshots"),
  [repository-code-comments.md](../docs/coding-convention/repository-code-comments.md).
- `CLAUDE.md` and `docs/`: no convention document; the style of the existing text.

## Design

**What is left of the issue.** #244 cut the root README from 60 KB to 7 KB and pointed the prompts at
the topic files. Still open: `implement.md` and `review.md` ask every agent for
`docs/coding-convention/README.md` (10 KB) and whole documents, `fix.md` and `fix-ci.md` name only
the folder `docs/coding-convention/`, and the planning skill does not say that its two sections are
the agents' reading list.

**Baseline**, from the streams in `.git/agent/*/` before and after #244's README split (medians per
run; whole index = a run that read more than 5,000 characters of either README):

| Run | Runs before / after | Context, first turn | Context at the first edit | Runs that read a whole index |
|---|---|---|---|---|
| Work package | 91 / 215 | 32.7k / 34.3k | 48.2k / 42.4k | 10 / 5 |
| Review | 47 / 51 | 33.7k / 32.7k | n/a | 1 / 0 |
| Fix | 116 / 83 | 25.3k / 27.5k | 29.2k / 31.2k | 0 / 0 |

Most agents already skip the indexes, so the saving left is small. **Targets** for the next issue
with at least four work packages: no run reads a whole index, and a work package's median context is
at most 34k at the first turn and below 42k at the first edit.

**One reading rule, in `prompts/tools.md`.** `prompt()` in `lib.sh` appends that file to every
prompt, so a "What to read" section there replaces the lists in the single prompts:

- `CLAUDE.md` is the map and is in the context already.
- From the plan: the documents under "Affected parts and their conventions" that concern the files
  at hand, and the sections "Docs to update" names. A link with an anchor means that section; in a
  long document find the section by heading (`grep -n '^#' <file>`).
- `docs/coding-convention/README.md` only when the plan names no convention document for a part the
  agent changes or reviews.
- The root README only for a section that the change makes wrong or the plan names.

A prompt keeps only what is particular to its agent. The fix and CI-fix agents get the plan's path,
not its text, so they read its "Affected parts and their conventions" and the work package that
names the file, not the whole plan.

**The review agent still finds outdated docs.** It cannot rely on the plan's list alone, so its
"Docs and screenshots" check searches `README.md`, `CLAUDE.md` and `docs/` for the names, commands,
settings and paths the change renames, removes or changes, and reads the sections that match.

**`CLAUDE.md` replaces the README as index.** The README's Documentation table is the only thing in
it an agent needs regularly: the "Docs" row of "Where things are" lists the topic files by path, with
two or three words each. It is loaded on every turn, so nothing else is added.

**`agent:stats` measures it.** `transcript_stats.py` gains the context at the first `Edit` or `Write`
per transcript (empty for a run without one), its median and that of the first turn per step, and a
table of the Markdown documents read with `Read` (path relative to the worktree, runs, characters).

## Work packages

### WP1: One reading rule in the prompts

- **Status**: open
- **Depends on**: none
- **Files**: `scripts/agent/prompts/tools.md`, `scripts/agent/prompts/implement.md`,
  `scripts/agent/prompts/review.md`, `scripts/agent/prompts/fix.md`,
  `scripts/agent/prompts/fix-ci.md`, `CLAUDE.md`, `scripts/agent/test_lib.py`
- **Steps**:
  - [ ] Add "What to read" to `tools.md` and remove the reading lists it replaces from the four prompts; keep their other rules.
  - [ ] Review prompt: the search for outdated documentation.
  - [ ] `CLAUDE.md`: the topic files in the "Docs" row.
- **Tests**: `test_lib.py`: `prompt` puts the "What to read" section into the output for each of the
  four prompts, exactly once, with `{{BASE}}` replaced.

### WP2: Documents and first-edit context in agent:stats

- **Status**: open
- **Depends on**: none
- **Files**: `scripts/agent/transcript_stats.py`, `scripts/agent/test_transcript_stats.py`
- **Steps**:
  - [ ] Collect both figures and show them in the Markdown and the `--json` output.
- **Tests**: the context at the first edit, a transcript without an edit, the medians per step, and
  the documents table (two reads of one document in one run count as one run; a file that is not
  Markdown is left out).

### WP3: Documentation

- **Status**: open
- **Depends on**: WP1, WP2
- **Files**: `docs/agentic-development.md`
- **Steps**:
  - [ ] The text changes under "Docs to update", except the manual ones.
- **Tests**: none, text only.

### WP4: Planning skill and review trial (manual)

- **Status**: not done: manual, the headless agents cannot edit `.claude/` or run other agents
- **Depends on**: WP1
- **Files**: `.claude/skills/plan-from-issue/SKILL.md`, `.claude/skills/plan-from-issue/plan-template.md`
- **Steps**:
  - [ ] The session makes the two skill changes under "Docs to update" on this branch.
  - [ ] The session runs the review trial described in "Tests" and posts its result on the pull request.
- **Tests**: `mise run skill:test`.

## Tests

- **Review trial**, before the pull request is handed over: on a local throwaway branch, rename a
  `mise` task that `README.md` describes, with a small plan whose "Docs to update" does not mention
  it. Run the review prompt on it with `claude -p` and the review agent's model and read-only tools;
  nothing is pushed. It must report the README section as a finding.
- **Targets**: after the merge, `mise run agent:stats` of the next issue with at least four work
  packages, posted on #213 with its token total and compared with "Baseline".

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/agentic-development.md`, "4. Start the agents" | what each agent reads, and that the plan's two sections are its reading list |
| Text | `docs/agentic-development.md`, "Measuring the usage" | the first-edit context, the medians and the documents table |
| Text, **manual** | `.claude/skills/plan-from-issue/SKILL.md`, section 3, "Conventions" and "Docs to update" | the two sections are all the agents read: a convention document for every part a package touches, with the section's anchor when only that applies; each doc named by file and heading |
| Text, **manual** | `.claude/skills/plan-from-issue/plan-template.md`, the same two sections | the placeholders ask for the anchor and the heading |
| Screenshot | none | no page changes |

## Out of scope

- One fix agent per round, and later review rounds on the new changes only: #212.
- `prompts/update-main.md`: it gets the shared rule through `tools.md`; its own text stays.
- Shortening the convention documents themselves.

## Open questions

- The README split of #244 already brought most of the saving this issue asks for. Is the smaller
  rest worth its own pull request, with WP2 (the measurement in `agent:stats`), or should WP2 be
  dropped? The plan assumes it stays, because the acceptance criteria ask for measured numbers.
- The token comparison needs another issue's run, so it can only be posted after the merge has
  closed #213. Is that acceptable? The plan assumes yes.
