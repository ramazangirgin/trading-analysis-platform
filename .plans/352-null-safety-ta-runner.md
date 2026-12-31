# Plan: Type-check ta-runner, None safety included

- **Issue**: #352 (Null safety checked at build time: Java (NullAway), TypeScript and Python)
- **Plan**: 1 of 5 for this issue; depends on: none
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

A possible `None` dereference, or any other type error, in `artifact/ta-runner` fails
`mise run runner-test`, `mise run check` and CI's *ta-runner* job. This is also what #17 asks for.

## Affected parts and their conventions

- ta-runner: [package structure](../docs/coding-convention/ta-runner-python-package-structure.md),
  [dependency hygiene](../docs/coding-convention/repository-dependency-hygiene.md)
- Whole repository: [changing a convention](../docs/coding-convention/README.md#changing-a-convention),
  [code comments](../docs/coding-convention/repository-code-comments.md)

## Design

- **basedpyright, `typeCheckingMode = "standard"`**, over `ta_runner` and `tests`, as a dev
  dependency configured in `[tool.basedpyright]`. Tried on the current code:

  | Tool | Result |
  |---|---|
  | basedpyright 1.40.2, `standard` | 15 errors, all real; about 2 s; needs no Node.js setup |
  | basedpyright, `strict` or its own default | 479 errors, or 22 errors and 671 warnings: almost all "unknown type" from untyped upstream and unannotated tests |
  | ty 1.4.0 | 10 errors; misses the possible `None` key in `callbacks.py` and the untyped upstream value in `compat.py` |
  | mypy 2.5.0, `--strict` | treats TradingAgents as `Any`, so it checks nothing at that boundary |

  basedpyright infers TradingAgents' return types from its source, so `engine/compat.py` is checked
  against upstream without stubs.
- **`Upstream.resumed` becomes a read-only property** of the protocol in `engine/runner.py`: two of
  its three implementations are properties, which a mutable attribute rejects.
- **Findings are fixed by narrowing, not by casts or ignores.** The existing `type: ignore` in
  `callbacks.py` goes too.
- **`spec.json` keeps its explicit checks** in `protocol/spec.py`; no pydantic. They already reject
  a missing or mistyped field with a `SpecError`.
- **A new document, `docs/coding-convention/repository-null-safety.md`**, holds the convention for
  all three parts. This plan adds its introduction and the ta-runner section; the later plans add theirs.

## Work packages

### WP1: Add basedpyright

- **Status**: done
- **Depends on**: none
- **Files**: `artifact/ta-runner/pyproject.toml`, `artifact/ta-runner/uv.lock`
- **Steps**:
  - [x] Add it to the `dev` group and configure it as decided above
- **Tests**: `uv run basedpyright` runs and reports the 15 known errors; deptry still passes

### WP2: Fix the findings

- **Status**: done
- **Depends on**: WP1
- **Files**: in ta_runner: `__main__.py`, `engine/runner.py`,
  `engine/callbacks.py`, `engine/compat.py`, `protocol/events.py`; in tests:
  `engine/test_runner.py`, `protocol/test_events.py`, `test_stop_signal.py`
- **Steps**:
  - [x] Bring `uv run basedpyright` to zero errors without changing an event or an exit code
- **Tests**: the existing tests pass, with the three test files only corrected in their types

### WP3: Make it a check

- **Status**: done
- **Depends on**: WP2
- **Files**: `mise.toml`
- **Steps**:
  - [x] Run basedpyright in `runner-test` (through `scripts/quiet.sh`, like its neighbours) and in the ta-runner step of `check`
- **Tests**: a deliberate `None` dereference in `ta_runner/` fails both tasks; it is not committed

## Tests

Each work package's tests. CI needs no new job: the *ta-runner* job runs `mise run runner-test`.

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/coding-convention/repository-null-safety.md` (new) | What null safety means here, and ta-runner's tool, mode, scope and the reasons above |
| Text | `docs/coding-convention/README.md` | The new document in the index; basedpyright in "How the conventions are enforced" |
| Text | `docs/coding-convention/ta-runner-python-package-structure.md` "Running the checks" | basedpyright in the list, and that it is not in the pre-commit hook |
| Text | `docs/ci-and-releases.md` job table, *ta-runner* | basedpyright in the job's tools |
| Text | `docs/development.md` "Tasks" | `runner-test` and `check` type-check ta-runner |
| Text | `CLAUDE.md` "Commands" | basedpyright in the `runner-test` line |

No screenshots: nothing in the UI changes.

## Out of scope

- The Git hook: it runs no type-check for the frontend either.
- The Python scripts under `scripts/agent/` and `.claude/skills/`: the issue covers ta-runner. One exception: `scripts/agent/test_lib.py` pins `AGENT_LOCAL_TESTS=1`, so the `lib.sh` tests no longer depend on the caller's environment.
- `strict` mode: worth another look once TradingAgents ships type information.
