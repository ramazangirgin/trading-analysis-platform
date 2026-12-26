#!/usr/bin/env bash
# Part of step 5 of the agentic development flow
# (docs/agentic-development.md): the developer agent fixes a red CI.
#
#   scripts/agent/fix-ci.sh <pr>
#
# Gives the agent the failed jobs' log of the latest CI run on the pull request's head, lets it
# commit a fix, runs the tests locally (local_tests_repaired in lib.sh) and pushes it, whatever their
# result. next.sh limits the attempts (AGENT_MAX_CI_FIXES). Milestone lines
# (agent: >> …, see lib.sh): the attempt started, and the commits pushed or nothing. Its files are in
# .git/agent/<issue>-<slug>/ (fix-ci-<attempt>.json is the agent's result).
# shellcheck source=scripts/agent/lib.sh
source "$(dirname "$0")/lib.sh"

pr=${1:?usage: $0 <pr>}
branch=$(gh pr view "$pr" --json headRefName --jq .headRefName)
use_state "$branch"
use_pr_base "$pr"
plan=$(plan_file_of_branch "$branch")
attempt=$(($(count_steps "$pr" ci-fix) + 1))
step_begin "CI fix $attempt"

checkout_branch "$branch"
head=$(git rev-parse HEAD)
run=$(gh run list --workflow ci.yml --commit "$head" --status failure --limit 1 --json databaseId --jq '.[0].databaseId // empty')
[ -n "$run" ] || die "no failed CI run on $head"
require_containers

{
  prompt fix-ci.md
  echo
  echo "## The plan: $plan"
  echo
  echo "## Failed jobs of CI run $run (last 400 lines)"
  echo
  echo '```'
  gh run view "$run" --log-failed | tail -n 400
  echo '```'
} >"$AGENT_TMP/fix-ci.md"

schema='{"type":"object","required":["summary"],"properties":{"summary":{"type":"string"}}}'
result=$AGENT_TMP/fix-ci-$attempt.json
milestone "CI fix $attempt started (run $run)"
export AGENT_STEP_LABEL="CI fix $attempt"
run_agent "$AGENT_MODEL" "$AGENT_TMP/fix-ci.md" "$result" "${AGENT_DEV_TOOLS[@]}" -- --json-schema "$schema"
summary=$(py "$AGENT_DIR/agent_json.py" get "$result" structured_output | py -c 'import json, sys; print(json.load(sys.stdin)["summary"])')
git reset --quiet --hard HEAD
git clean -fdq

commits=$(git rev-list --count "$head..HEAD")
AGENT_LOCAL_RESULT="not run (nothing to push)"
AGENT_LOCAL_FIX_RESULT=""
if [ "$commits" -gt 0 ]; then
  local_tests_repaired "$plan" "ci-fix-$attempt"
  commits=$(git rev-list --count "$head..HEAD")
  push_branch
  milestone "CI fix $attempt: $commits commit(s) pushed"
else
  milestone "CI fix $attempt: nothing pushed"
fi
printf '### CI fix %s\n\nCI run %s failed. %s\n\n%s commit(s) pushed.\n\nLocal tests: %s.\n' "$attempt" "$run" "$summary" "$commits" "$AGENT_LOCAL_RESULT" >"$AGENT_TMP/step.md"
post_step "$pr" ci-fix "$attempt" "$AGENT_TMP/step.md" "$result" ${AGENT_LOCAL_FIX_RESULT:+"$AGENT_LOCAL_FIX_RESULT"}
