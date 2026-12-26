#!/usr/bin/env bash
# Step 7 of the agentic development flow (docs/agentic-development.md):
# the developer agent addresses the findings of the latest review round.
#
#   scripts/agent/fix.sh <pr>
#
# One agent run per finding, most severe first. A fixed finding becomes one commit,
# "Address R<round>-<n>: <summary>", through the pre-commit hook; a declined one changes nothing.
# Either way the review thread gets a reply (commit SHA and what changed, or the reason). Threads a
# developer resolved are skipped. Pushes once at the end, after the local tests (local_tests_repaired
# in lib.sh), and leaves a step comment with the outcomes and the result of the tests.
# Milestone lines (agent: >> …, see lib.sh): the round started, one line per finding with its
# outcome (fixed, declined, open, skipped) and the round done.
# Its files are in .git/agent/<issue>-<slug>/ (fix-R<round>-<n>.json is the result for a finding).
# shellcheck source=scripts/agent/lib.sh
source "$(dirname "$0")/lib.sh"

pr=${1:?usage: $0 <pr>}
branch=$(gh pr view "$pr" --json headRefName --jq .headRefName)
use_state "$branch"
use_pr_base "$pr"
plan=$(plan_file_of_branch "$branch")
round=$(($(count_steps "$pr" fix) + 1))
[ "$(count_steps "$pr" review)" -ge "$round" ] || die "review round $round has not run yet"
step_begin "fix R$round"

checkout_branch "$branch"
require_containers
review_py() { py "$AGENT_DIR/review.py" "$@"; }

pr_step_comments "$pr" | review_py findings "$round" >"$AGENT_TMP/findings.json"
"$AGENT_DIR/pr-comments.sh" --findings "$pr" >"$AGENT_TMP/threads.json"

# The developer tools without committing: the script commits.
tools=()
for tool in "${AGENT_DEV_TOOLS[@]}"; do
  case $tool in "Bash(git commit:"* | "Bash(git add:"*) ;; *) tools+=("$tool") ;; esac
done
schema='{"type":"object","required":["action","summary","reply"],"properties":{"action":{"enum":["fixed","declined"]},"summary":{"type":"string"},"reply":{"type":"string"}}}'

finding_field() { review_py field "$AGENT_TMP/findings.json" "$1" "$2"; }
result_field() { py "$AGENT_DIR/agent_json.py" get "$1" structured_output | py -c 'import json,sys; print(json.load(sys.stdin)[sys.argv[1]])' "$2"; }

# reply <finding id> <text>: on the finding's review thread, or as a PR comment if it has none.
reply() {
  local comment
  comment=$(review_py thread "$AGENT_TMP/threads.json" "$1")
  if [ -n "$comment" ]; then
    printf '%s\n' "$2" >"$AGENT_TMP/reply-$1.md"
    "$AGENT_DIR/pr-comments.sh" --reply "$comment" "$AGENT_TMP/reply-$1.md" >/dev/null
  else
    printf '**%s**: %s\n' "$1" "$2" >"$AGENT_TMP/reply-$1.md"
    "$AGENT_DIR/pr-comments.sh" --comment "$pr" "$AGENT_TMP/reply-$1.md" "$1" >/dev/null
  fi
}

# committed_fix <finding id>: the short SHA of its "Address <id>:" commit on the branch, if any.
committed_fix() { git log -n 1 --format=%h --grep="^Address $1:" "origin/$AGENT_BASE_BRANCH..HEAD"; }

count=$(py -c 'import json, sys; print(len(json.load(sys.stdin)))' <"$AGENT_TMP/findings.json")
results=()
milestone "fix round $round started ($count findings)"
echo "{}" >"$AGENT_TMP/outcomes.json"
for ((i = 0; i < count; i++)); do
  id=$(finding_field "$i" id)
  if review_py resolved "$AGENT_TMP/threads.json" "$id"; then
    log "$id: thread resolved, skipped"
    outcome=skipped reason="The thread was resolved by a developer."
  elif [ -n "$(committed_fix "$id")" ]; then
    # A restart after the commit: the interrupted run replied right after committing.
    outcome=fixed reason="Fixed in $(committed_fix "$id")."
    log "$id: already committed, no agent run"
  else
    {
      prompt fix.md
      echo
      echo "## The finding ($id; the plan is $plan)"
      echo
      echo "Where: $(finding_field "$i" path), line $(finding_field "$i" line); also at: $(finding_field "$i" also_at)"
      echo
      echo "**$(finding_field "$i" priority)**: $(finding_field "$i" title)"
      echo
      finding_field "$i" problem
      echo
      echo "Possible solutions: $(finding_field "$i" solutions)"
      replies=$(review_py replies "$AGENT_TMP/threads.json" "$id")
      if [ -n "$replies" ]; then
        echo
        echo "## The developer's replies on this finding's thread"
        echo
        echo "$replies"
      fi
    }>"$AGENT_TMP/fix-$id.md"
    out=$AGENT_TMP/fix-$id.json
    results+=("$out")
    export AGENT_STEP_LABEL=$id
    run_agent "$AGENT_MODEL" "$AGENT_TMP/fix-$id.md" "$out" "${tools[@]}" -- --json-schema "$schema"
    action=$(result_field "$out" action)
    reason=$(result_field "$out" reply)
    outcome=declined
    if [ "$action" = fixed ] && [ -n "$(git status --porcelain)" ]; then
      git add -A
      if git commit --quiet -m "Address $id: $(result_field "$out" summary)" 2>"$AGENT_TMP/hook.log"; then
        outcome=fixed
        reason="Fixed in $(git rev-parse --short HEAD): $reason"
      else
        log "$id: the pre-commit hook rejected the change; dropped"
        git reset --quiet --hard HEAD
        git clean -fdq
        outcome=open reason="The fix did not pass the pre-commit hook and was dropped: $(tail -n 5 "$AGENT_TMP/hook.log")"
      fi
    elif [ "$action" = fixed ]; then
      outcome=open reason="The developer agent reported a fix but changed nothing."
    else
      git reset --quiet --hard HEAD
      git clean -fdq
      reason="Declined: $reason"
    fi
    reply "$id" "$reason"
  fi
  review_py record "$AGENT_TMP/outcomes.json" "$id" "$outcome" "$reason"
  case $outcome in
    fixed) milestone "$id: fixed ($(committed_fix "$id"))" ;;
    open) milestone "$id: open: $(head -n 1 <<<"$reason")" ;;
    skipped) milestone "$id: skipped (thread resolved)" ;;
    *) milestone "$id: $outcome" ;;
  esac
done

commits=$(git rev-list --count --grep="^Address R$round-" "origin/$AGENT_BASE_BRANCH..HEAD")
AGENT_LOCAL_RESULT="not run (nothing to push)"
AGENT_LOCAL_FIX_RESULT=""
if [ "$(git rev-list --count "origin/$branch..HEAD")" -gt 0 ]; then
  local_tests_repaired "$plan" "fix-R$round"
  push_branch
fi
[ -z "$AGENT_LOCAL_FIX_RESULT" ] || results+=("$AGENT_LOCAL_FIX_RESULT")
{
  echo "### Fix round $round"
  echo
  echo "$commits commit(s) for $count finding(s). Local tests: $AGENT_LOCAL_RESULT."
  echo
  review_py outcomes-section "$AGENT_TMP/outcomes.json"
} >"$AGENT_TMP/step.md"
post_step "$pr" fix "$round" "$AGENT_TMP/step.md" ${results[@]+"${results[@]}"}
milestone "fix round $round done ($commits commits)"
