# CLAUDE.md

A web platform that runs [TradingAgents](https://github.com/TauricResearch/TradingAgents) analyses:
a Spring Boot backend and a Vue UI shipped as one jar, and `ta-runner`, the Python process that is
the only code importing TradingAgents. [README.md](README.md) is the entry point; its
"Documentation" table lists the topic files under `docs/` (user guide, Docker Compose,
configuration, login and backend, development, CI and releases). This file is the map an agent
needs before reading code.

## Where things are

| Part | Path | Stack | Structure rules |
|---|---|---|---|
| Backend | `artifact/backend` | Java 25, Spring Boot 4.1, JPA, Flyway, PostgreSQL 18 | [backend-java-package-structure.md](docs/coding-convention/backend-java-package-structure.md) |
| Frontend | `artifact/frontend/src` | Vue 3.5, Vite, Naive UI, Pinia | [frontend-folder-structure.md](docs/coding-convention/frontend-folder-structure.md) |
| Runner | `artifact/ta-runner` | Python 3.12, uv (separate build, not in Gradle) | [ta-runner-python-package-structure.md](docs/coding-convention/ta-runner-python-package-structure.md) |
| End-to-end tests | `e2e/` | Playwright against the built jar, runner replaying a recording | |
| Deployment | `deploy/`, `deploy/server/` | Docker Compose, Ansible | `deploy/server/README.md` |
| Build logic, custom Checkstyle checks | `build-logic/` | Gradle convention plugins | `build-logic/checkstyle-rules/README.md` |
| Agent scripts and prompts | `scripts/agent/`, `.claude/skills/` | Bash, Python | [agentic-development.md](docs/agentic-development.md) |
| Docs | `README.md`, `docs/` | Markdown | `docs/user-guide.md` (using the platform), `docker-compose.md` (running it), `configuration.md` (data, LLM prices), `login-and-backend.md` (login, users, permissions), `development.md` (dev servers, mise tasks), `ci-and-releases.md` (CI, versioning), `agentic-development.md` (agents), `event-protocol.md`, `coding-convention/README.md` (index of the structure rules) |
| Implementation plans | `.plans/<issue>-<slug>.md` | | |

### Backend modules

A modular monolith. Gradle project `:backend:x:y` lives in `artifact/backend/x/y`; packages start
with `tr.girgin.backend.trading.analysis.platform`.

- `bff:api`: controllers, delegate interfaces, web DTOs. No logic.
- `bff:impl`: delegate implementations, DTO ↔ domain mappers (MapStruct), security.
- `orchestration`: use cases that span several domains, one package per feature.
- `domain:<d>:core` / `domain:<d>:adapter`: hexagonal domains `analysis`, `report`, `catalog`,
  `settings`, `identity`. Core holds model, `inbound` ports, `outbound` ports, package-private
  services; adapter holds one package per port (persistence, runner, eventstore, ...).
- `library:mapper`, `library:persistence`: technical code only, no domain types.

Module dependencies are enforced by the classpath and by ArchUnit (`ArchitectureTest`,
`PersistenceArchitectureTest`). Each domain with persistence has its own schema, Flyway migrations
and a `*PersistenceConventionsTest`.

## Contracts between the parts

These cross language boundaries, so a code search on one side does not find the other side.

- **Backend ↔ ta-runner**: [docs/event-protocol.md](docs/event-protocol.md). The backend writes
  `spec.json`, launches `python -m ta_runner run`, reads JSONL events from stdout. Backend side:
  `domain/analysis/adapter` (`runner`, `eventline`, `eventstore`); runner side: `ta_runner/protocol/`.
  A change to it is a major version bump.
- **Backend ↔ frontend**: OpenAPI. `artifact/frontend/openapi.json` and the generated
  `artifact/frontend/src/shared/api/schema.d.ts` (never edit by hand) come from the running backend
  via `mise run api-types`; commit both. Values shared by domain, BFF and UI (permissions, ...)
  follow [repository-shared-types.md](docs/coding-convention/repository-shared-types.md).
- **Runner ↔ TradingAgents**: only `ta_runner/engine/compat.py` imports upstream.

## Commands

Everything runs through mise (`mise tasks` lists them), which pins Java and uv.

```sh
mise run check          # quick check before pushing: structure, lint, formatting, type-check, dependency declarations
mise run format         # fix Java (Spotless) and frontend/e2e (Prettier) formatting
mise run build          # every Gradle test and the jar; needs a container engine (Testcontainers)
mise run runner-test    # ta-runner: ruff, import-linter, deptry, basedpyright, pytest
mise run test           # build + runner-test
mise run e2e            # Playwright against the jar
mise run dev            # backend :8080 + Vite :5173
mise run gradle :backend:domain:analysis:adapter:test --tests '*SomeTest'   # one module's tests
```

With `AGENT_QUIET=1` (set for the agents) `check`, `format`, `format-check`, `runner-test`, `e2e` and
`gradle` print `ok:` lines; a failure prints an excerpt and the path of the full log in
`build/quiet/`. `build`, `test` and `dev` are not wrapped and print everything.

On macOS the engine is Podman. `mise run` sets `DOCKER_HOST` itself; only a direct `./gradlew` needs it: set
`DOCKER_HOST=unix://$(podman machine inspect --format '{{.ConnectionInfo.PodmanSocket.Path}}')`
before Gradle tests, or Testcontainers finds no Docker.

## Rules that the build checks

- Placement and imports: ArchUnit (backend), eslint-plugin-boundaries (frontend), import-linter
  (runner). Read the structure document of the part before adding a class, component or module.
- Checkstyle with project rules `TAP-*` ([backend-java-checkstyle.md](docs/coding-convention/backend-java-checkstyle.md);
  an injected collaborator is named after its type: `userRepositoryPort`, `TAP-D9`),
  Palantir Java Format, Prettier.
- Comments: no Javadoc in backend Java (`TAP-J1`), no `//` comment that repeats the next statement
  (`TAP-C1`), every `TODO`/`FIXME` names an issue (`TAP-C2`), no commented-out code in ta-runner
  (ruff `ERA`); scope in [repository-code-comments.md](docs/coding-convention/repository-code-comments.md).
- Persistence: Spring Data JPA only, no plain SQL ([backend-java-persistence.md](docs/coding-convention/backend-java-persistence.md));
  database naming ([backend-database-naming.md](docs/coding-convention/backend-database-naming.md)).
  Never edit a merged migration (Flyway checksums); add a new one.
- REST: [backend-java-rest-api.md](docs/coding-convention/backend-java-rest-api.md).
- Every module declares exactly the dependencies it uses (Gradle analysis, Knip, deptry).
- Null safety: NullAway in the backend (`@Nullable` from JSpecify, everything else non-null),
  basedpyright in ta-runner, strict TypeScript and two eslint rules in the frontend
  ([repository-null-safety.md](docs/coding-convention/repository-null-safety.md)).

## Rules that the build does not check

- No comment that restates the code. The test: would a reader lose something if it were deleted?
  ([repository-code-comments.md](docs/coding-convention/repository-code-comments.md)).
- Every pull request into `main` raises the version: `mise run version:bump minor|major|patch`
  ([repository-versioning-and-releases.md](docs/coding-convention/repository-versioning-and-releases.md)).
- Never push to `main` or merge a pull request unless asked. Merge `main` into a branch, never
  rebase or force-push (`/merge-main-into-branch`).
- Don't run the backend against the shared dev database (`trading-analysis-platform-db`) from a
  branch with new migrations; use a throwaway PostgreSQL container.
