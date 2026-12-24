# Plan: Agents run the container-based tests before pushing

- **Issue**: #214 (Agents run the container-based tests before pushing: fewer red CI runs)
- **Plan**: 1 of 1 for this issue; depends on: none
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

The developer agents and the agent scripts run the Testcontainers and end-to-end tests on the
developer's machine before they push an implementation, a fix round or a CI fix. CI confirms a
result instead of being the first place those tests run.

## Affected parts and their conventions

- Agent scripts and prompts (`scripts/agent/`): [agentic-development.md](../docs/agentic-development.md)
- Container and mise scripts (`scripts/`, `mise.toml`): [development.md](../docs/development.md)
- Backend test fixtures (`artifact/backend/library/persistence`):
  [backend-java-persistence.md](../docs/coding-convention/backend-java-persistence.md)
- End-to-end tests (`e2e/`): `e2e/playwright.config.ts`

## Design

**What exists already.** Since the issue was written, `mise run` finds Podman's socket
(`scripts/container-env.sh`) and the build sets the Ryuk variables. Checked for this plan: with
`DOCKER_HOST` unset, `mise run gradle :backend:library:persistence:test` starts its container. Still
missing: a stopped machine is not started, a direct `./gradlew` gets no `DOCKER_HOST`, the prompts name
only `:backend:test` (not the adapter modules), and no script runs the tests before a push.

**The local run is not reliable yet.** On unmodified `main`, on the developer's Mac:

- `mise run gradle build` failed twice (6, then 4 tests). In the second run, Podman's API dropped the
  request that creates a PostgreSQL container (`NoHttpResponseException`) and the context did not load.
  The containers get several startup attempts.
- `mise run e2e` failed two tests shortly after midnight and passed all 45 with `TZ=UTC`: the form
  proposes the browser's date, which the backend (UTC clock) refuses as a future date. The e2e browser
  runs in UTC, as on CI.
- A repeat of the e2e run failed three more tests, in twice the time. An agent's run gets the one retry
  that CI has.
- `scripts/postgres.sh throwaway` removes every container with the e2e label, also the database of an
  e2e run that is active in another worktree. The label gets the checkout's path, and only leftovers of
  the same checkout are removed.

WP1 fixes these first; otherwise the new step would send agents after failures that are not theirs.

**Containers for the agents.** `require_containers` in `lib.sh`, called by `implement.sh`, `fix.sh`
and `fix-ci.sh` before their first agent:

- It runs `scripts/container-engine.sh start`, a new mode: exit 0 when an engine works, start an
  existing stopped Podman machine, install and create nothing. Otherwise the step ends with `die` and
  the engine's message; the `agent` label stays, so a rerun resumes.
- It sources `scripts/container-env.sh`, so everything the agent starts inherits `DOCKER_HOST`.
- It exports a free `E2E_PORT` unless one is set: runs in several worktrees would share port 8090.

The agents' tool allow-list does not change: no `docker`, no `podman`.

**The local test run.** `local_tests` in `lib.sh` asks `scripts/ci-changes.sh` (against the merge base
with the base branch) whether the application changed, as CI does. If so it runs `mise run gradle build`,
`mise run runner-test` and `mise run e2e`, all three even when one fails, each under
`AGENT_STEP_TIMEOUT`, with `AGENT_QUIET=1`; it prints the failed ones' excerpts.

- `gradle build` instead of a list of changed modules: Gradle skips what is up to date, includes the
  modules that depend on the changed ones, and it is what CI's build job runs. It also covers
  Checkstyle on test fixtures, which `mise run check` leaves out and which turned CI red in #228 and #237.
- The whole e2e suite instead of one page's spec: in #193 and #194 a change to the shell broke the
  tests of other pages.
- Measured: about 2 minutes for the build with a backend change, 1.5 to 3 for e2e, 12 seconds for
  ta-runner.

**Where it runs, and what a failure does.**

- `implement.sh`: in the final checks, once the cheap checks pass. A failure is one more problem for
  the existing attempts.
- `fix.sh` (after the last finding) and `fix-ci.sh` (after the agent): only when there are commits to
  push. On a failure one developer agent gets the excerpts with `fix-ci.md`, commits, and the tests
  run once more. The branch is then pushed whatever the result: `AGENT_MAX_CI_FIXES` limits what
  follows, and a failure that only this machine has does not stop the loop. The step comment on the
  pull request states the result of the local tests.

`AGENT_LOCAL_TESTS=0` switches off `require_containers` and `local_tests`, for a machine without a
container engine. Default 1.

**What the agents run themselves.** One "Running tests" section in `prompts/tools.md`; the three
developer prompts point to it instead of listing commands. The tests of each changed module,
`:backend:test` when an endpoint, security or the wiring changes, and the e2e spec of a changed page as
`mise run e2e tests/<name>.e2e.ts`. The `tests/` matters: Playwright matches the filter against the
absolute path, and `analysis` matches every spec in a `trading-analysis-platform` folder. The agent
reports what it ran and what it could not run. The whole suite is left to the script.

`mise run e2e` goes through `scripts/quiet.sh` like the other test tasks.

## Work packages

### WP1: Tests that pass on the developer's machine

- **Status**: done
- **Depends on**: none
- **Files**: `artifact/backend/library/persistence/src/testFixtures/java/tr/girgin/backend/trading/analysis/platform/library/persistence/TestDatabaseConfiguration.java`, `artifact/backend/library/persistence/src/testFixtures/java/tr/girgin/backend/trading/analysis/platform/library/persistence/PostgresTestContainer.java`, `e2e/playwright.config.ts`, `mise.toml`, `scripts/postgres.sh`
- **Steps**:
  - [x] Startup attempts on both PostgreSQL containers, set in one place
  - [x] Browser time zone UTC; one retry with `AGENT_QUIET=1` as with `CI`
  - [x] `postgres.sh throwaway` leaves other checkouts' containers alone
  - [x] The steps of the `e2e` task through `scripts/quiet.sh`; an argument still filters the specs
- **Tests**: `mise run gradle :backend:test --rerun` three times in a row and `mise run e2e` pass locally;
  a failure with another cause is fixed at its cause or recorded in the plan as not done, never skipped

### WP2: Containers for the agent scripts

- **Status**: done
- **Depends on**: none
- **Files**: `scripts/container-engine.sh`, `scripts/agent/lib.sh`, `scripts/agent/test_container_engine.py`, `scripts/agent/test_lib.py`
- **Steps**:
  - [x] Mode `start` of `container-engine.sh`
  - [x] `require_containers` and `AGENT_LOCAL_TESTS`
- **Tests**: with fake `podman`, `docker` and `uname` on `PATH`: a working engine is left alone, a
  stopped machine is started, no machine or no engine exits 1 without installing or creating one;
  `require_containers` ends the step with the engine's message, keeps a set `DOCKER_HOST` and
  `E2E_PORT`, and does nothing with `AGENT_LOCAL_TESTS=0`

### WP3: The local test run in the steps

- **Status**: done
- **Depends on**: WP1, WP2
- **Files**: `scripts/agent/lib.sh`, `scripts/agent/implement.sh`, `scripts/agent/fix.sh`, `scripts/agent/fix-ci.sh`, `scripts/agent/prompts/fix-ci.md`, `scripts/agent/test_lib.py`
- **Steps**:
  - [x] `local_tests`, with milestone lines for its start and result
  - [x] The one repair run shared by `fix.sh` and `fix-ci.sh`, its usage counted in the step's comment
  - [x] `fix-ci.md` covers a failed local run as well as a failed CI run
  - [x] The three steps call `require_containers` and `local_tests`
- **Tests**: with a fake `mise` and `ci-changes.sh`: a docs-only change runs nothing; an application
  change runs the three tasks, also after a failure; the output holds only the failed tasks' excerpts;
  a passing run starts no repair agent, a failing one starts exactly one

### WP4: Prompts

- **Status**: open
- **Depends on**: WP1
- **Files**: `scripts/agent/prompts/tools.md`, `scripts/agent/prompts/implement.md`, `scripts/agent/prompts/fix.md`, `scripts/agent/prompts/fix-ci.md`
- **Steps**:
  - [ ] "Running tests" in `tools.md`, the test commands in the other three replaced by a pointer
- **Tests**: `mise run agent:test`

### WP5: Acceptance on the developer's Mac

- **Status**: not done: manual
- **Depends on**: WP3, WP4
- **Files**: none
- **Steps**:
  - [ ] With `DOCKER_HOST` unset, a headless agent's stream shows a passing Testcontainers test and a passing e2e spec
  - [ ] With the Podman machine stopped, a detached step starts it, and `kill -- -<pid>` of the run leaves it running
  - [ ] `mise run e2e` in two worktrees at the same time, with different `E2E_PORT`s: both keep their database
  - [ ] The local tests of a real run pass, and their duration is noted on the pull request
- **Tests**: the steps themselves; the headless agents cannot stop the machine or start another agent

## Tests

Each work package's tests and WP5. "No CI fix for a test that could have run locally" is measured
after the merge, on the next few runs, in the progress comment ("Steps beyond the plan's path").

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/agentic-development.md`, "The flow" (steps 5 and 7) and "Decision" | The local test run before each push, what it runs, what a failure does |
| Text | `docs/agentic-development.md`, "0. Once per machine" and "5. When a run stops early" | A running Podman machine or Docker, and Google Chrome; the stop when no engine works |
| Text | `docs/agentic-development.md`, "Settings" | `AGENT_LOCAL_TESTS`; `e2e` among the quiet tasks |
| Text | `docs/development.md`, the task list and the paragraphs after it | `mise run e2e tests/<name>.e2e.ts`; `e2e` is quiet with `AGENT_QUIET=1` |
| Text | `README.md`, the requirements and the agents paragraph | The agents need a working container engine |
| Text | `CLAUDE.md`, "Commands" | `e2e` is wrapped; `mise run` sets `DOCKER_HOST` itself, only a direct `./gradlew` needs the export |

No screenshots: no page changes.

## Out of scope

- The date bug in the application (a new analysis is refused between local midnight and midnight UTC
  east of UTC): an issue of its own. WP1 only keeps it out of the e2e tests.
- Local tests in `update-main.sh`: its push is followed by CI, and the issue does not name it.
- One fix agent per review round: #212. The local tests run after the findings, so they fit both.
- CI jobs that are not run locally: the images, the Compose smoke test and the server deployment.
