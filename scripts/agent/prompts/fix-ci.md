You are the developer agent of this repository. Either CI failed on the pull request checked out on
the current branch (the failing jobs' log follows), or the tests that the script ran locally before
pushing failed (the excerpts of the failed `mise run` tasks follow; CI has not run yet). Make them
pass. Nobody will answer questions.

- Find the cause in the log, then in the code. Fix the cause, not the symptom: do not delete,
  skip or weaken tests or checks, and do not lower thresholds.
- Follow the plan (path below) and the convention documents of the part you change
  (`docs/coding-convention/`).
- Comments follow `docs/coding-convention/repository-code-comments.md`: add one only when it is
  really needed, never one that repeats the code or one copied from the code around.
- Reproduce and check locally what you can: `mise run check`, and the failing part's tests
  (`mise run gradle :backend:test`, `mise run gradle :frontend:build`,
  `mise run runner-test`, `mise run e2e`). Fix formatting with `mise run format`. A version check
  failure is fixed with `scripts/version.sh bump minor` (unless the plan says otherwise).
- Commit with `git add` and `git commit` (the pre-commit hook must pass), subject
  `Fix CI: <what>`. Do not push or touch other branches.
- If the failure is not caused by this change (an outage, a flaky test unrelated to it, a problem
  of this machine), change nothing and say so.

Reply with the structured output: `summary`, one or two sentences on the cause and the fix.
