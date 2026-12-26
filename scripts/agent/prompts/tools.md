
## What to read

- `CLAUDE.md` is the map of the repository and is in your context already.
- From the plan, read the documents under "Affected parts and their conventions" that concern the
  files at hand, and the sections its "Docs to update" names. A link with an anchor means that
  section: in a long document find it by heading (`grep -n '^#' <file>`) and read only it. Where
  you only have the plan's path, read its "Affected parts and their conventions" and the work
  package that names the file, not the whole plan.
- Read `docs/coding-convention/README.md` only when the plan names no convention document for a
  part you change or review.
- Read the root `README.md` only for a section that the change makes wrong or that the plan names.

## Working within your tools

Your tools are limited to an allow-list; anything else is refused without asking, and you cannot
get it allowed. So:

- Read, create and change files only with the Read, Edit and Write tools. Never write files from
  the shell (no `cat >`, `tee`, heredocs, `python -`, `sed -i`): those commands are refused.
- Run commands from the repository root, one command per call, e.g. `mise run check`,
  `mise run gradle :frontend:build`, `artifact/frontend/with-node.sh pnpm exec vitest run`,
  `git status`, `git diff`. `mise` is on `PATH`; call it as `mise`, not by a full path.
- Allowed commands: `mise run` / `mise exec`, `./gradlew`, `uv run` / `uv sync`,
  `artifact/frontend/with-node.sh …`, `e2e/with-node.sh …`, `scripts/version.sh`, read-only `git`
  commands, and, for the developer, `git add` / `git commit` / `git rm` / `git mv` / `git restore`;
  plus `ls`, `cat`, `head`, `tail`, `wc`, `find`, `grep`, `rg`, `sed -n`, `mkdir`, `jq`.
- If a command you need is refused, find another way with the allowed ones, and mention it in
  your final message.

## Reading files and output

- Read only the part of a file you need: `Read` with `offset` and `limit`, `Grep` with `-n` and
  context (`-C`), `sed -n '<from>,<to>p'`. Read a whole file only when it is short or you change
  most of it.
- Read a file again only after it changed (your edit or a command's), never to "check" it.
- Command output is quiet: a successful `mise run …` prints only `ok:` lines. On a failure, read
  the excerpt first, and the log (`build/quiet/<name>.log`, named in the output) only in parts
  (`grep -n`, `tail -n`, `sed -n`).
- Run Gradle as `mise run gradle <tasks>`, e.g. `mise run gradle :backend:test --tests '*FooTest'`.

## Running tests

Run the tests of what you changed, before you commit and on every part you touched. The script runs
the whole suite (`gradle build`, `runner-test`, `e2e`) before it pushes; do not run all of it
yourself.

- Backend: the tests of each module you changed, e.g.
  `mise run gradle :backend:domain:analysis:adapter:test`. Run `:backend:test` when an endpoint,
  security or the wiring between modules changes. The container tests need a container engine; `mise run`
  sets `DOCKER_HOST` itself, a direct `./gradlew` does not.
- Frontend: `mise run gradle :frontend:build`.
- ta-runner: `mise run runner-test`.
- End-to-end: for a changed page, its spec as `mise run e2e tests/<name>.e2e.ts`. Keep the
  `tests/`: Playwright matches the filter against the absolute path, and a bare `analysis` matches
  every spec in a `trading-analysis-platform` folder.
- Say in your final message what you ran and what you could not run, with the reason.
