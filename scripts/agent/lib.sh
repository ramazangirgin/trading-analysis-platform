# shellcheck shell=bash disable=SC2034
# Shared by the agent scripts (docs/agentic-development.md). Sourced,
# not run. The agents are Claude Code, run headless on the developer's machine: with the developer's
# own Claude Code login, or the DeepSeek API when it is configured. GitHub is reached through the
# developer's gh login and Git credentials.
# Configured by environment variables:
#
#   AGENT_MODEL          developer agent (implement, fix-ci, fix); default Sonnet, or
#                        deepseek-v4-pro on the DeepSeek endpoint
#   AGENT_REVIEW_MODEL   review agent; default Opus, or deepseek-v4-pro on the DeepSeek endpoint
#   AGENT_MAX_ROUNDS     review → fix rounds; default 2
#   AGENT_MAX_CI_FIXES   attempts to fix a red CI over the whole pull request; default 3
#   AGENT_MAX_TOKENS     tokens (input, cached and output) over the whole pull request; default 50000000
#   AGENT_WP_MAX_TURNS   turns of one work package agent run before a fresh agent continues; default 40
#   AGENT_WP_MAX_CONTINUATIONS  fresh agents that may continue a package after the first; default 3
#   AGENT_MAX_WP_FILES   files (tests included) a work package may name before plan-branch.sh warns; default 8
#   AGENT_MAX_BUDGET_USD per agent call, passed to claude --max-budget-usd when set
#   AGENT_GITHUB_LOGIN   the account the agents comment as; default the gh login
#   AGENT_CI_CHECK       the required check; default "CI passed"
#   AGENT_CI_TIMEOUT     minutes to wait for CI on a push; default 60
#   AGENT_STEP_TIMEOUT   minutes of one agent run (a work package run, a finding, a review) before the
#                        run stops with "stopping: … ran longer than …"; default 60
#   AGENT_RETRIES        retries of a gh call or a git call to the remote after a transient error
#                        (a dropped connection, a 5xx, a rate limit); default 3
#   AGENT_RETRY_DELAY    seconds before the first retry, doubled for each next one; default 10
#   AGENT_CALL_TIMEOUT   seconds of one attempt of such a call before it is stopped and retried;
#                        default 120
#   AGENT_BASE_BRANCH    the branch plans start from and pull requests go into; default main.
#                        Steps on an existing pull request use its base instead.
#   AGENT_ISSUE_PROGRESS 1 (default): keep the progress comment on the issue up to date
#                        (progress.sh); 0: record the progress in progress.tsv only
#   AGENT_DASHBOARD      1 (default): keep the Agent Dashboard issue (the step graph of every active
#                        process, dashboard.sh) up to date at the same milestones; 0: leave it alone
#   AGENT_LSP            1: the agents get Claude Code's LSP tool (the plugin scripts/agent/lsp/) and
#                        the "find symbols first" rule (prompts/tools-lsp.md); default 0 (issue #251)
#
#   AGENT_NTFY_TOPIC     an ntfy topic: each milestone is also sent to it (AGENT_NTFY_SERVER, default
#                        https://ntfy.sh). This sends progress lines to an external service: off
#                        unless set
#
#   AGENT_STEP_LABEL     set by a step before run_agent: the label of the milestone lines for the
#                        agent's phases (tests, mise run check, commit); none without it
#   AGENT_QUIET          set to 1 by run_agent for every agent: the mise tasks print one line per
#                        command, the output goes to build/quiet/ (scripts/quiet.sh)
#   AGENT_LOCAL_TESTS    1 (default): a step needs a working container engine (require_containers) and
#                        runs the container-based tests before it pushes; 0: neither, for a machine
#                        without an engine
#
# Everything a run leaves behind (prompts, agent results and streams, run.log, progress.tsv, the lock
# run.pid, the package the implementation is on) goes to .git/agent/<issue>-<slug>/ of the plan branch
# (use_state), where a later run finds it.

set -Eeuo pipefail

# Bash 3.2 (macOS) compatible: no negative array indices, guarded empty-array expansions.

# The scripts switch branches, which would change their own files while Bash still reads them, and
# an agent must not change the prompts it runs with. So every script restarts from a copy of
# scripts/agent taken before anything else happens: the version the run was started with.
if [ -z "${AGENT_SCRIPTS:-}" ]; then
  AGENT_REPO_ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)
  AGENT_SCRIPTS=$(mktemp -d "${TMPDIR:-/tmp}/agent-scripts.XXXXXX")
  cp -R "$AGENT_REPO_ROOT/scripts/agent/." "$AGENT_SCRIPTS"
  export AGENT_SCRIPTS AGENT_REPO_ROOT
  exec bash "$AGENT_SCRIPTS/$(basename "$0")" "$@"
fi
AGENT_DIR=$AGENT_SCRIPTS
REPO_ROOT=$AGENT_REPO_ROOT
cd "$REPO_ROOT"
AGENT_CMDLINE="$(basename "$0") $*"

# The agents call mise by name; mise's installer puts it into ~/.local/bin, which is not always on
# PATH (a shell without mise activated).
if ! command -v mise >/dev/null && [ -x "$HOME/.local/bin/mise" ]; then
  export PATH="$HOME/.local/bin:$PATH"
fi

DEEPSEEK_ENV_FILE="$HOME/.claude/deepseek.env"

# Load the DeepSeek config when it is present but not in this environment: a detached agent runs in
# a fresh bash that does not source the shell rc, and the agents must use DeepSeek (never the Claude
# Code subscription) when it is configured.
if [ -f "$DEEPSEEK_ENV_FILE" ] && [ -z "${ANTHROPIC_AUTH_TOKEN:-}" ]; then
  # shellcheck disable=SC1090
  . "$DEEPSEEK_ENV_FILE"
fi

# DeepSeek is configured when ANTHROPIC_BASE_URL points at it or its env file is present.
deepseek_enabled() {
  case "${ANTHROPIC_BASE_URL:-}" in
    *deepseek*) return 0 ;;
  esac
  [ -f "$DEEPSEEK_ENV_FILE" ]
}

if deepseek_enabled; then
  # On the DeepSeek endpoint both agents use the pro model.
  AGENT_MODEL=${AGENT_MODEL:-deepseek-v4-pro}
  AGENT_REVIEW_MODEL=${AGENT_REVIEW_MODEL:-deepseek-v4-pro}
else
  AGENT_MODEL=${AGENT_MODEL:-claude-sonnet-5-5}
  AGENT_REVIEW_MODEL=${AGENT_REVIEW_MODEL:-claude-opus-5-5}
fi
AGENT_MAX_ROUNDS=${AGENT_MAX_ROUNDS:-2}
AGENT_MAX_CI_FIXES=${AGENT_MAX_CI_FIXES:-3}
AGENT_MAX_TOKENS=${AGENT_MAX_TOKENS:-50000000}
AGENT_WP_MAX_TURNS=${AGENT_WP_MAX_TURNS:-40}
AGENT_WP_MAX_CONTINUATIONS=${AGENT_WP_MAX_CONTINUATIONS:-3}
AGENT_MAX_WP_FILES=${AGENT_MAX_WP_FILES:-8}
AGENT_CI_CHECK=${AGENT_CI_CHECK:-CI passed}
AGENT_CI_TIMEOUT=${AGENT_CI_TIMEOUT:-60}
AGENT_STEP_TIMEOUT=${AGENT_STEP_TIMEOUT:-60}
AGENT_RETRIES=${AGENT_RETRIES:-3}
AGENT_RETRY_DELAY=${AGENT_RETRY_DELAY:-10}
AGENT_CALL_TIMEOUT=${AGENT_CALL_TIMEOUT:-120}
# A process that wrote its failed: line exits with 86, one that stopped the run (stop_run) with 87:
# the script that started it fails on that status and writes no second line.
AGENT_EXIT_FAILED=86
AGENT_EXIT_STOPPED=87
# What a failed gh or git call prints when trying again can help.
AGENT_TRANSIENT_ERRORS='connection reset|connection refused|timed out|could not resolve host|temporary failure in name resolution|network is unreachable|RPC failed|early EOF|remote end hung up|unexpected disconnect|HTTP 5[0-9][0-9]|(^|[^0-9])50[234]([^0-9]|$)|rate limit|TLS handshake'
AGENT_BASE_BRANCH=${AGENT_BASE_BRANCH:-main}
AGENT_ISSUE_PROGRESS=${AGENT_ISSUE_PROGRESS:-1}
AGENT_DASHBOARD=${AGENT_DASHBOARD:-1}
AGENT_LSP=${AGENT_LSP:-0}
AGENT_LOCAL_TESTS=${AGENT_LOCAL_TESTS:-1}
# The name of the tool in Claude Code's tool list and allow-list; agent:lsp-check confirms it.
AGENT_LSP_TOOL=LSP
AGENT_NTFY_SERVER=${AGENT_NTFY_SERVER:-https://ntfy.sh}
# Label on an agent's pull request; removing it stops the loop.
AGENT_LABEL=agent
# Label on a plan's draft pull request while the plan is under review; the implementation changes it
# to AGENT_LABEL.
AGENT_PLAN_LABEL=plan

# Scratch files (prompts, agent output), kept for a look after a failure. A script that knows its
# plan branch moves them to the branch's state directory (use_state).
AGENT_TMP=${AGENT_TMP:-${TMPDIR:-/tmp}/agent-$$}
mkdir -p "$AGENT_TMP"

log() { echo "agent: $*" >&2; }
# A milestone: a line of its own in run.log (agent: >> <text>) that says how far a run is. Every
# line is written as it happens, nothing between the script's stderr and the terminal buffers it.
# It goes into progress.tsv too, under the step it happened in, and on to the issue.
milestone() {
  echo "agent: >> $*" >&2
  progress_event milestone "${AGENT_STEP:-}" "${AGENT_SUBSTEP:-}" "$*"
  progress_publish
  notify_milestone "$*"
}

# notify_milestone <text>: the opt-in push (AGENT_NTFY_TOPIC), in the
# background; a failure never fails a step. The milestones that only say where the loop goes next
# are left out.
notify_milestone() {
  case $1 in *": next step:"* | *": waiting for "*) return 0 ;; esac
  local name=${AGENT_BRANCH:-} title="Agent"
  name=${name#plan/}
  [ -z "${AGENT_BRANCH:-}" ] || title="Agent #${name%%-*}"
  if [ -n "${AGENT_NTFY_TOPIC:-}" ]; then
    curl -fsS --max-time 10 -H "Title: $title" -d "$1" "$AGENT_NTFY_SERVER/$AGENT_NTFY_TOPIC" >/dev/null 2>&1 &
  fi
  return 0
}

# announce_failure <text>: the milestone "failed: <step>: <text>", also kept in failed.txt for the
# outermost script's comment on the pull request. Helpers (AGENT_NO_ANNOUNCE) only log: their
# failure is not the end of the run.
announce_failure() {
  if [ -n "${AGENT_NO_ANNOUNCE:-}" ]; then
    log "$1"
    return 0
  fi
  local line="failed: ${AGENT_STEP:-$(basename "$0")}: $1"
  if [ -n "${AGENT_STATE:-}" ]; then printf '%s\n' "$line" >"$AGENT_STATE/failed.txt"; fi
  milestone "$line"
}

# The first line of the message is a milestone (failed: …), the rest plain lines.
die() {
  local message=$* first rest
  first=${message%%$'\n'*}
  rest=${message#"$first"}
  announce_failure "$first"
  if [ -n "$rest" ]; then
    printf '%s\n' "${rest#$'\n'}" | sed 's/^/agent: /' >&2
  fi
  if [ -n "${AGENT_NO_ANNOUNCE:-}" ]; then exit 1; fi
  exit "$AGENT_EXIT_FAILED"
}

# What agent_exit says about an exit nobody announced: the command that failed first (the ERR trap).
AGENT_ERR=""
agent_err() { [ -n "$AGENT_ERR" ] || AGENT_ERR="$2 exited $1 ($3:$4)"; }
trap 'agent_err $? "$BASH_COMMAND" "$(basename "${BASH_SOURCE[0]}")" $LINENO' ERR

# --- Network calls ---------------------------------------------------------------------------------

# retry <what> <command…>: runs the command under AGENT_CALL_TIMEOUT and again, after a delay that
# doubles, when it failed for a transient reason (it timed out, or AGENT_TRANSIENT_ERRORS matches its
# stderr); any other failure returns at once with its status. A retry is a log line, not a
# milestone: it must not publish anything while GitHub is out. The command's stdin is not replayed;
# its stdout is held back and printed once, for the attempt that is kept, so a retry after a
# partial `gh api --paginate` does not repeat the pages already written.
retry() {
  local what=$1 attempt=0 delay=$AGENT_RETRY_DELAY status err out first
  shift
  err=$(mktemp "$AGENT_TMP/retry.XXXXXX")
  out=$(mktemp "$AGENT_TMP/retry.XXXXXX")
  while :; do
    status=0
    py "$AGENT_DIR/timeout.py" "$AGENT_CALL_TIMEOUT" "$@" >"$out" 2>"$err" || status=$?
    cat "$err" >&2
    if [ "$status" = 0 ]; then break; fi
    if [ "$status" = 124 ]; then
      first="timed out after ${AGENT_CALL_TIMEOUT}s"
    elif grep -Eiq "$AGENT_TRANSIENT_ERRORS" "$err"; then
      first=$(grep -Eim1 "$AGENT_TRANSIENT_ERRORS" "$err")
    else
      break
    fi
    [ "$attempt" -lt "$AGENT_RETRIES" ] || break
    attempt=$((attempt + 1))
    echo "agent: >> retrying $what ($attempt of $AGENT_RETRIES): $first" >&2
    sleep "$delay"
    delay=$((delay * 2))
  done
  cat "$out"
  rm -f "$err" "$out"
  return "$status"
}

gh() { retry "gh ${1:-}" "$(type -P gh)" "$@"; }

# Only the subcommands that reach the remote are retried; the options before the subcommand
# (-C <dir>, -c <k=v>) are skipped to find it.
git() {
  local sub="" arg skip=false
  for arg in "$@"; do
    if $skip; then
      skip=false
      continue
    fi
    case $arg in
      -C | -c) skip=true ;;
      -*) ;;
      *)
        sub=$arg
        break
        ;;
    esac
  done
  case $sub in
    fetch | push | ls-remote | pull) retry "git $sub" "$(type -P git)" "$@" ;;
    *) command git "$@" ;;
  esac
}

# stop_run <reason>: hands the pull request back to the developer: the stopping: milestone, a comment
# on the branch's open pull request and, in the agent stage, the label removed (add it again to
# resume). The caller ends the process.
stop_run() {
  milestone "stopping: $1"
  [ -z "${AGENT_NO_PROGRESS:-}" ] && [ -n "${AGENT_BRANCH:-}" ] || return 0
  local pr
  pr=$(pr_of_branch "$AGENT_BRANCH") || pr=""
  [ -n "$pr" ] || return 0
  local agent_stage=false
  if [ "$(pr_stage "$pr" || true)" = agent ]; then agent_stage=true; fi
  printf '### Agent loop stopped\n\n%s\n\nThe pull request stays a draft. Continue by hand, or add the `%s` label and run the agent loop again.\n' \
    "$1" "$AGENT_LABEL" >"$AGENT_TMP/stop.md"
  post_step "$pr" stop 0 "$AGENT_TMP/stop.md" || log "the stop was not commented on the pull request"
  if $agent_stage; then
    gh pr edit "$pr" --remove-label "$AGENT_LABEL" >/dev/null || log "the $AGENT_LABEL label was not removed"
  fi
}

# post_failure: the failed: line of failed.txt as a comment on the branch's open pull request; the
# label stays, a transient cause needs only a rerun.
post_failure() {
  local pr
  pr=$(pr_of_branch "$AGENT_BRANCH")
  [ -n "$pr" ] || return 0
  printf '### Agent loop failed\n\n%s\n\nThe `%s` label stays: run `mise run agent:run %s` again to resume.\n' \
    "$(cat "$AGENT_STATE/failed.txt")" "$AGENT_LABEL" "$AGENT_BRANCH" >"$AGENT_TMP/failed.md"
  post_step "$pr" stop 0 "$AGENT_TMP/failed.md"
}

# --- State per plan branch -----------------------------------------------------------------------

# use_state [--no-log] <plan branch>: AGENT_STATE is .git/agent/<issue>-<slug>/ (the main
# repository's .git in a linked worktree, so every worktree finds the same state), never committed
# and never touched by git clean. AGENT_TMP points at it: prompts, results (*.json) and streams
# (*.jsonl) go there. The outermost script copies its stderr (the "agent:" lines and the agents'
# progress) into run.log; nested scripts see AGENT_LOGGING and do not copy it again. The first lines
# of a step name the log and the streams. The lines that say how far a run is start with
# "agent: >> " (milestone): status.sh lists them. With --no-log (a read-only script, status.sh)
# nothing is copied into run.log, no header and no path lines are written.
use_state() {
  local common name copy=true
  if [ "${1:-}" = --no-log ]; then
    copy=false
    shift
  fi
  common=$(cd "$(git rev-parse --git-common-dir)" && pwd)
  name=$(plan_name_of_branch "$1")
  AGENT_STATE=$common/agent/${name//\//-}
  mkdir -p "$AGENT_STATE"
  rmdir "$AGENT_TMP" 2>/dev/null || true # the scratch directory made above, if still empty
  AGENT_TMP=$AGENT_STATE
  $copy || return 0
  AGENT_BRANCH=$1
  [ -n "${AGENT_NO_PROGRESS:-}" ] || AGENT_PROGRESS=$AGENT_STATE/progress.tsv
  if [ -z "${AGENT_LOGGING:-}" ]; then
    export AGENT_LOGGING=1
    AGENT_OUTERMOST=1
    [ -n "$(active_run)" ] || rm -f "$AGENT_STATE/failed.txt"
    log_header
    exec 2> >(tee -a "$AGENT_STATE/run.log" >&2)
  fi
  export -n AGENT_OUTERMOST # detach.sh passes it in the environment; the scripts below must not inherit it
  log "log: $AGENT_STATE/run.log   (follow it: tail -f $AGENT_STATE/run.log)"
  log "streams: $AGENT_STATE/*.jsonl"
  log "state: $AGENT_STATE"
}

# A header line in run.log for each start: the date, the script and its arguments.
log_header() { echo "=== $(date '+%Y-%m-%d %H:%M:%S') $AGENT_CMDLINE ===" >>"$AGENT_STATE/run.log"; }

# The process of a run that holds the lock of this state directory, or nothing.
active_run() {
  local pid
  pid=$(cat "$AGENT_STATE/run.pid" 2>/dev/null || true)
  if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then echo "$pid"; fi
}

# A refused second run is not a failure of the active one: no failed: line, no milestone, no comment
# on the pull request, and failed.txt of the active run stays.
refuse_run() {
  unset AGENT_OUTERMOST
  echo "agent: a run is already active: $1" >&2
  exit "$AGENT_EXIT_FAILED"
}

# Takes the lock (run.pid) of this state directory, unless an outer script holds it already
# (AGENT_LOCKED). A run.pid naming a live process stops the script; a stale one is replaced. The
# lock is released when the script ends, also on Ctrl+C or kill.
lock_run() {
  [ -z "${AGENT_LOCKED:-}" ] || return 0
  local pid
  pid=$(active_run)
  [ -z "$pid" ] || refuse_run "pid $pid, log $AGENT_STATE/run.log"
  if [ -e "$AGENT_STATE/run.pid" ]; then
    log "replacing the stale lock of pid $(cat "$AGENT_STATE/run.pid")"
    rm -f "$AGENT_STATE/run.pid"
  fi
  (
    set -o noclobber
    echo $$ >"$AGENT_STATE/run.pid"
  ) 2>/dev/null || refuse_run "log $AGENT_STATE/run.log"
  export AGENT_LOCKED=1
  AGENT_LOCK_HELD=1 # released by agent_exit
}

# --- Progress ------------------------------------------------------------------------------------
#
# What a run did and when, for the developer to look into later (the slow, repeated or failed
# steps, the time and the tokens): progress.tsv in the state directory, one event per line,
# rendered by progress.py into one comment on the issue per plan branch, edited in place
# (progress.sh). Only steps, milestones and agent usage go in, never the agents' tool calls.
# A step is one script run (implement, a review round, ...: step_begin); a sub-step is a part of
# it (a work package: substep_begin). Both end by themselves when the script exits.

# progress_event <kind> <parent> <name> [text]: one line of progress.tsv (progress.py's format).
progress_event() {
  [ -n "${AGENT_PROGRESS:-}" ] || return 0
  local field fields=()
  for field in "$@"; do fields+=("$(printf '%s' "$field" | tr '\t\n' '  ')"); done
  printf '%s\t%s\t%s\t%s\t%s\n' "$(date +%s)" "${fields[0]}" "${fields[1]}" "${fields[2]}" "${fields[3]:-}" >>"$AGENT_PROGRESS"
}

# progress_publish [--wait]: brings the issue comment and the dashboard up to date (progress.sh post),
# in the background (a milestone never waits for GitHub), or with --wait before going on (the end of
# a step). Never fails a step.
progress_publish() {
  [ -n "${AGENT_PROGRESS:-}" ] && { [ "$AGENT_ISSUE_PROGRESS" = 1 ] || [ "$AGENT_DASHBOARD" = 1 ]; } || return 0
  if [ "${1:-}" = --wait ]; then
    AGENT_NO_ANNOUNCE=1 "$AGENT_DIR/progress.sh" post "$AGENT_BRANCH" >/dev/null || log "the progress comment on the issue was not updated"
  else
    (AGENT_NO_ANNOUNCE=1 "$AGENT_DIR/progress.sh" post --async "$AGENT_BRANCH" >/dev/null 2>&1 || true) &
  fi
}

# step_begin <name>: this script is step <name> (implement, review R1, CI fix 2, ...) until it ends.
step_begin() {
  AGENT_STEP=$1
  AGENT_STEP_OWNED=1
  progress_event begin "" "$1"
  progress_publish
}

# step_end [result]: the step ends before the script does (next.sh's CI waits).
step_end() {
  [ -n "${AGENT_STEP_OWNED:-}" ] || return 0
  [ -z "${AGENT_SUBSTEP:-}" ] || substep_end "${1:-}"
  progress_event end "" "$AGENT_STEP" "${1:-}"
  unset AGENT_STEP AGENT_STEP_OWNED
  progress_publish --wait
}

# substep_begin <name> / substep_end [result]: a part of the current step (a work package).
substep_begin() {
  AGENT_SUBSTEP=$1
  progress_event begin "${AGENT_STEP:-}" "$1"
}
substep_end() {
  [ -n "${AGENT_SUBSTEP:-}" ] || return 0
  progress_event end "${AGENT_STEP:-}" "$AGENT_SUBSTEP" "${1:-}"
  unset AGENT_SUBSTEP
  progress_publish
}

# On every exit: an exit nobody announced (a command failed under set -e) is announced as a failed:
# line, the open step ends (well, failed, stopped or interrupted), the lock is released and the
# outermost script comments a failure on the pull request.
agent_exit() {
  local status=$? result=""
  trap - ERR
  set +e
  case $status in
    0) ;;
    1) # a query command's "no" (AGENT_ANSWER=1 before exit 1) is an answer, not a failure
      if [ -z "${AGENT_ANSWER:-}" ]; then
        result=failed
        announce_failure "${AGENT_ERR:-exited $status}"
        if [ -z "${AGENT_NO_ANNOUNCE:-}" ]; then status=$AGENT_EXIT_FAILED; fi
      fi
      ;;
    130 | 143) result=interrupted ;;
    "$AGENT_EXIT_STOPPED") result=stopped ;;
    "$AGENT_EXIT_FAILED") result=failed ;;
    *)
      result=failed
      announce_failure "${AGENT_ERR:-exited $status}"
      if [ -z "${AGENT_NO_ANNOUNCE:-}" ]; then status=$AGENT_EXIT_FAILED; fi
      ;;
  esac
  step_end "$result"
  if [ -n "${AGENT_LOCK_HELD:-}" ]; then rm -f "$AGENT_STATE/run.pid"; fi
  if [ "$status" = "$AGENT_EXIT_FAILED" ] && [ -n "${AGENT_OUTERMOST:-}" ] && [ -n "${AGENT_BRANCH:-}" ] &&
    [ -z "${AGENT_NO_PROGRESS:-}" ] && [ -s "$AGENT_STATE/failed.txt" ]; then
    post_failure || log "the failure was not commented on the pull request"
  fi
  # After the lock: a run that ended, failed or was interrupted must not stay "running" on it.
  if [ -n "${AGENT_LOCK_HELD:-}" ] && [ -n "${AGENT_BRANCH:-}" ] && [ -n "${AGENT_PROGRESS:-}" ] && [ "$AGENT_DASHBOARD" = 1 ]; then
    AGENT_NO_ANNOUNCE=1 "$AGENT_DIR/dashboard.sh" update --wait "$AGENT_BRANCH" >/dev/null || true
  fi
  exit "$status"
}
trap agent_exit EXIT
trap 'exit 130' INT
trap 'exit 143' TERM HUP

# Python for the JSON / diff helpers (standard library only): uv's, as elsewhere in the repository
# (mise run api-types), or the system's when the script runs outside mise.
py() {
  if command -v uv >/dev/null; then
    uv run --quiet --no-project python "$@"
  else
    python3 "$@"
  fi
}

# All pages of a GitHub list endpoint, as one JSON array.
gh_list() {
  gh api --paginate --slurp "$@" | py -c 'import json, sys; print(json.dumps([x for page in json.load(sys.stdin) for x in page]))'
}

repo_slug() { gh repo view --json nameWithOwner --jq .nameWithOwner; }

agent_login() {
  if [ -z "${AGENT_GITHUB_LOGIN:-}" ]; then
    AGENT_GITHUB_LOGIN=$(gh api user --jq .login)
  fi
  echo "$AGENT_GITHUB_LOGIN"
}

# .plans/<issue>-<slug>.md ↔ plan/<issue>-<slug>
plan_name_of_branch() { echo "${1#plan/}"; }
plan_file_of_branch() { echo ".plans/$(plan_name_of_branch "$1").md"; }
issue_of_branch() {
  local name
  name=$(plan_name_of_branch "$1")
  [[ $name =~ ^([0-9]+)- ]] || die "not a plan branch (plan/<issue>-<slug>): $1"
  echo "${BASH_REMATCH[1]}"
}

# How the pull request of plan branch $1 references its issue: "Closes #<issue>" only when every
# other plan branch of the issue (plan/<issue>-*) has a merged pull request, so a split issue stays
# open until its last plan is merged; "Part of #<issue>" otherwise.
issue_reference() {
  local issue other
  issue=$(issue_of_branch "$1")
  for other in $(git ls-remote --heads origin "plan/$issue-*" | sed 's|.*refs/heads/||'); do
    [ "$other" != "$1" ] || continue
    if [ -z "$(gh pr list --head "$other" --state merged --json number --jq '.[0].number // empty')" ]; then
      echo "Part of #$issue"
      return
    fi
  done
  echo "Closes #$issue"
}

# Steps on an existing pull request work against its base branch.
use_pr_base() { AGENT_BASE_BRANCH=$(gh pr view "$1" --json baseRefName --jq .baseRefName); }

lsp_enabled() { [ "$AGENT_LSP" = 1 ]; }

# The container tests need a working engine: starts a stopped Podman machine, ends the step with the
# engine's message when there is none, and gives everything the step starts DOCKER_HOST and a free
# E2E_PORT (runs in several worktrees would share port 8090).
require_containers() {
  [ "$AGENT_LOCAL_TESTS" = 1 ] || return 0
  local out
  # Sourced before the check too: with the Docker CLI installed next to Podman, the engine is
  # found only through DOCKER_HOST; sourced again after it, for a machine the check just started.
  # shellcheck source=../container-env.sh
  . "$REPO_ROOT/scripts/container-env.sh"
  if ! out=$("$REPO_ROOT/scripts/container-engine.sh" start 2>&1); then
    die "no working container engine (AGENT_LOCAL_TESTS=0 skips the local tests)
$out"
  fi
  . "$REPO_ROOT/scripts/container-env.sh"
  if [ -z "${E2E_PORT:-}" ]; then
    E2E_PORT=$(py -c 'import socket; s = socket.socket(); s.bind(("127.0.0.1", 0)); print(s.getsockname()[1])')
    export E2E_PORT
  fi
}

# The tests CI runs on the application, run here before a push: mise run gradle build, runner-test
# and e2e, all three even when one fails, when scripts/ci-changes.sh says the application changed
# since the merge base with the base branch. Returns 1 when one failed. AGENT_LOCAL_RESULT is the
# result in one line (for the step's comment), $AGENT_TMP/local-tests.txt holds the failed tasks'
# excerpts and nothing else.
local_tests() {
  AGENT_LOCAL_RESULT="not run (AGENT_LOCAL_TESTS=0)"
  : >"$AGENT_TMP/local-tests.txt"
  [ "$AGENT_LOCAL_TESTS" = 1 ] || return 0
  local base app task status out
  local -a words=() failed=()
  base=$(git merge-base HEAD "origin/$AGENT_BASE_BRANCH")
  app=$(cd "$REPO_ROOT" && bash ./scripts/ci-changes.sh "$base" 2>/dev/null | sed -n 's/^app=//p')
  if [ "$app" != true ]; then
    AGENT_LOCAL_RESULT="not run (no application change)"
    return 0
  fi
  milestone "local tests started (gradle build, runner-test, e2e)"
  for task in "gradle build" "runner-test" "e2e"; do
    read -r -a words <<<"$task"
    status=0
    out=$(cd "$REPO_ROOT" && AGENT_QUIET=1 py "$AGENT_DIR/timeout.py" $((AGENT_STEP_TIMEOUT * 60)) mise run "${words[@]}" 2>&1) || status=$?
    [ "$status" -ne 0 ] || continue
    failed+=("$task")
    {
      printf '### mise run %s (exit %s%s)\n\n```\n' "$task" "$status" "$([ "$status" -ne 124 ] || echo ", timed out after $AGENT_STEP_TIMEOUT min")"
      tail -n 80 <<<"$out"
      printf '```\n\n'
    } >>"$AGENT_TMP/local-tests.txt"
  done
  if [ "${#failed[@]}" -eq 0 ]; then
    AGENT_LOCAL_RESULT="passed (gradle build, runner-test, e2e)"
    milestone "local tests passed"
    return 0
  fi
  AGENT_LOCAL_RESULT="failed: $(printf '%s, ' "${failed[@]}" | sed 's/, $//')"
  milestone "local tests $AGENT_LOCAL_RESULT"
  return 1
}

# local_tests, and when they fail one developer agent (fix-ci.md) gets the excerpts and commits a
# fix, then they run once more. It never fails: the caller pushes whatever the result, and CI and
# AGENT_MAX_CI_FIXES decide what follows. <name> is unique per step (file names), <plan> the plan's
# path. AGENT_LOCAL_RESULT says what happened; AGENT_LOCAL_FIX_RESULT is the repair agent's result
# file for the step's usage, empty when no agent ran.
local_tests_repaired() {
  local plan=$1 name=$2 first schema='{"type":"object","required":["summary"],"properties":{"summary":{"type":"string"}}}'
  AGENT_LOCAL_FIX_RESULT=""
  if local_tests; then return 0; fi
  first=$AGENT_LOCAL_RESULT
  {
    prompt fix-ci.md
    echo
    echo "## The plan: $plan"
    echo
    echo "## The local test run before the push failed (no CI run yet)"
    echo
    cat "$AGENT_TMP/local-tests.txt"
  } >"$AGENT_TMP/local-fix-$name.md"
  milestone "local tests failed: one repair agent"
  AGENT_LOCAL_FIX_RESULT=$AGENT_TMP/local-fix-$name.json
  AGENT_STEP_LABEL="local test fix" run_agent "$AGENT_MODEL" "$AGENT_TMP/local-fix-$name.md" "$AGENT_LOCAL_FIX_RESULT" "${AGENT_DEV_TOOLS[@]}" -- --json-schema "$schema"
  git reset --quiet --hard HEAD
  git clean -fdq
  if local_tests; then
    AGENT_LOCAL_RESULT="$first, passed after one repair run"
  else
    AGENT_LOCAL_RESULT="$first, still failing after one repair run: ${AGENT_LOCAL_RESULT#failed: }"
  fi
}

# A prompt file with {{BASE}} replaced by the base branch, followed by how to work within the
# agents' tool allow-list (prompts/tools.md, and with the LSP tool prompts/tools-lsp.md).
prompt() {
  local -a files=("$AGENT_DIR/prompts/$1" "$AGENT_DIR/prompts/tools.md")
  if lsp_enabled; then files+=("$AGENT_DIR/prompts/tools-lsp.md"); fi
  cat "${files[@]}" | sed "s|{{BASE}}|origin/$AGENT_BASE_BRANCH|g"
  echo
}

# The open pull request whose head is $1, or nothing.
pr_of_branch() {
  gh pr list --head "$1" --state open --json number --jq '.[0].number // empty'
}

# The stage of pull request $1: plan (an open pull request labelled AGENT_PLAN_LABEL, the plan is
# under review; marking it ready for review on GitHub does not start anything, and implement.sh
# turns it back into a draft), agent (an open draft labelled AGENT_LABEL, the agent loop) or other.
pr_stage() {
  gh pr view "$1" --json state,isDraft,labels --jq "
    if .state != \"OPEN\" then \"other\"
    elif ([.labels[].name] | index(\"$AGENT_PLAN_LABEL\")) != null then \"plan\"
    elif (.isDraft | not) then \"other\"
    elif ([.labels[].name] | index(\"$AGENT_LABEL\")) != null then \"agent\"
    else \"other\" end"
}

# --- Claude Code ---------------------------------------------------------------------------------

# Claude Code with the developer's own login: an API key or another endpoint in the environment
# would take precedence over it, so they are removed for the agents. The DeepSeek endpoint is the
# exception: when it is configured (deepseek_enabled), the agents use it, and never the login.
use_claude_login() {
  if deepseek_enabled; then
    # Never fall back to the Claude Code subscription on the DeepSeek endpoint: fail if the
    # endpoint or token is missing instead of silently using the login.
    [ -n "${ANTHROPIC_BASE_URL:-}" ] || die "DeepSeek is configured but ANTHROPIC_BASE_URL is not set"
    [ -n "${ANTHROPIC_AUTH_TOKEN:-}" ] || die "DeepSeek is configured but ANTHROPIC_AUTH_TOKEN is not set"
    unset ANTHROPIC_API_KEY
  else
    unset ANTHROPIC_API_KEY ANTHROPIC_AUTH_TOKEN ANTHROPIC_BASE_URL ANTHROPIC_MODEL
  fi
  export CLAUDE_CODE_DISABLE_NONESSENTIAL_TRAFFIC=1
}

DEFAULT_MODEL_NAME="Claude Code's default model"
model_name() { echo "${1:-$DEFAULT_MODEL_NAME}"; }

# Tools no agent may use, whatever else it is allowed: agents never merge, never push (the scripts
# push, to the agent's own branch only), never skip the Git hooks and never open a screenshot (the
# report of `mise run screenshots` tells what they need).
AGENT_DENIED_TOOLS=(
  "Bash(git push:*)" "Bash(gh pr merge:*)" "Bash(gh api:*)" "Bash(gh repo:*)"
  "Bash(git commit --no-verify:*)" "Bash(git commit -n:*)" "Bash(LEFTHOOK=0:*)"
  "Bash(git checkout main:*)" "Bash(git switch main:*)" "Bash(git reset --hard:*)"
  "Bash(git rebase:*)" "WebSearch" "Read(**/*.png)"
)

# Tools the developer agents (implement, fix) may use.
AGENT_DEV_TOOLS=(
  Read Edit Write Glob Grep TodoWrite Task "Bash(cd:*)" "Bash(pwd)"
  "Bash(mise run:*)" "Bash(mise exec:*)" "Bash(./gradlew:*)" "Bash(uv run:*)" "Bash(uv sync:*)"
  "Bash(artifact/frontend/with-node.sh:*)" "Bash(e2e/with-node.sh:*)" "Bash(scripts/version.sh:*)"
  "Bash(git status:*)" "Bash(git diff:*)" "Bash(git log:*)" "Bash(git show:*)" "Bash(git add:*)"
  "Bash(git commit:*)" "Bash(git rm:*)" "Bash(git mv:*)" "Bash(git restore:*)"
  "Bash(ls:*)" "Bash(cat:*)" "Bash(head:*)" "Bash(tail:*)" "Bash(wc:*)" "Bash(find:*)"
  "Bash(grep:*)" "Bash(rg:*)" "Bash(sed -n:*)" "Bash(mkdir:*)" "Bash(jq:*)"
)

# Tools the review agent may use: read only.
AGENT_REVIEW_TOOLS=(
  Read Glob Grep TodoWrite Task "Bash(cd:*)" "Bash(pwd)"
  "Bash(git diff:*)" "Bash(git log:*)" "Bash(git show:*)" "Bash(git status:*)"
  "Bash(ls:*)" "Bash(cat:*)" "Bash(head:*)" "Bash(wc:*)" "Bash(find:*)" "Bash(grep:*)" "Bash(rg:*)"
)

# run_agent <model> <prompt file> <output json> [tool...] [-- extra claude args...]
# Runs Claude Code headless and writes its JSON result (result, structured_output, usage,
# session_id) to <output json>. Fails if the agent reports an error, except a turn limit
# (subtype error_max_turns) when the caller sets AGENT_ALLOW_MAX_TURNS=1: it returns normally and the
# caller reads the subtype. While it runs, each step of
# the agent (tool calls, messages, to-dos) is logged; the full stream goes to <output json>l. The
# files of an earlier run of the same name (an interrupted one has a stream and no result) are kept
# under a name with the time, so that its usage still counts.
run_agent() {
  local model=$1 prompt=$2 out=$3
  shift 3
  local -a tools=() extra=()
  while [ $# -gt 0 ] && [ "$1" != -- ]; do
    tools+=("$1")
    shift
  done
  [ "${1:-}" = -- ] && shift
  extra=("$@")
  [ -n "${AGENT_MAX_BUDGET_USD:-}" ] && extra+=(--max-budget-usd "$AGENT_MAX_BUDGET_USD")
  [ -z "$model" ] || extra+=(--model "$model")
  local -a lsp_env=()
  local lsp_note=""
  if lsp_enabled; then
    tools+=("$AGENT_LSP_TOOL")
    extra+=(--plugin-dir "$AGENT_DIR/lsp")
    lsp_env=(ENABLE_LSP_TOOL=1)
    lsp_note=", LSP tools on"
  fi

  use_claude_login
  log "running $(model_name "$model") ($(basename "$prompt")$lsp_note); stream: ${out}l"
  if [ -e "$out" ] || [ -e "${out}l" ]; then
    local old
    old="${out%.json}.$(date +%Y%m%d%H%M%S)-$$"
    if [ -e "${out}l" ]; then mv "${out}l" "$old.jsonl"; fi
    if [ -e "$out" ]; then mv "$out" "$old.json"; fi
  fi
  # dontAsk: a tool outside the allowed list is refused instead of waiting for an answer.
  # The agent gets no GitHub token: it talks to GitHub only through the scripts.
  local claude_status=0
  if ! py "$AGENT_DIR/timeout.py" $((AGENT_STEP_TIMEOUT * 60)) \
    env -u GH_TOKEN -u GITHUB_TOKEN AGENT_QUIET=1 ${lsp_env[@]+"${lsp_env[@]}"} claude -p --output-format stream-json --verbose --permission-mode dontAsk \
    --allowedTools "${tools[@]}" --disallowedTools "${AGENT_DENIED_TOOLS[@]}" \
    ${extra[@]+"${extra[@]}"} <"$prompt" | py "$AGENT_DIR/agent_json.py" stream "$out" "${out}l" "${AGENT_STEP_LABEL:-}"; then
    claude_status=${PIPESTATUS[0]}
  fi
  if [ "$claude_status" = 124 ]; then
    stop_run "${AGENT_STEP_LABEL:-${AGENT_STEP:-the agent}} ran longer than $AGENT_STEP_TIMEOUT min"
    exit "$AGENT_EXIT_STOPPED"
  fi
  [ -s "$out" ] || die "the agent wrote no result ($out)"
  progress_event usage "${AGENT_STEP:-}" "${AGENT_SUBSTEP:-}" "$(py "$AGENT_DIR/agent_json.py" progress-usage "$out")"
  if [ "${AGENT_ALLOW_MAX_TURNS:-}" = 1 ] && [ "$(py "$AGENT_DIR/agent_json.py" get "$out" subtype)" = error_max_turns ]; then
    log "the agent stopped at its turn limit: $(py "$AGENT_DIR/agent_json.py" usage-line "$out")"
    return 0
  fi
  if [ "$(py "$AGENT_DIR/agent_json.py" get "$out" is_error)" = True ]; then
    die "the agent failed: $(py "$AGENT_DIR/agent_json.py" get "$out" result)"
  fi
  log "done: $(py "$AGENT_DIR/agent_json.py" usage-line "$out")"
}

# The usage marker of one or more agent results, for the step's PR comment.
usage_marker() { py "$AGENT_DIR/agent_json.py" usage-marker "$@"; }

# --- Pull request state --------------------------------------------------------------------------
#
# Every step leaves one comment on the pull request, written by the agent account, that starts with
# a marker: <!-- agent-step step=<implement|ci-fix|review|fix|finalise> round=<n> ... -->. The loop's
# state is read back from these markers only (comments of other accounts are ignored).

# The bodies of the agent account's comments on pull request $1.
pr_step_comments() {
  gh api --paginate "repos/{owner}/{repo}/issues/$1/comments" \
    --jq ".[] | select(.user.login == \"$(agent_login)\") | .body"
}

# Step markers of pull request $1, one per line: "<step> <round> <tokens>".
pr_steps() { pr_step_comments "$1" | py "$AGENT_DIR/agent_json.py" steps; }

# The commit the latest review approved (no findings), or nothing.
approved_head() { pr_step_comments "$1" | py "$AGENT_DIR/agent_json.py" approved-head; }

count_steps() { pr_steps "$1" | awk -v s="$2" '$1 == s' | wc -l | tr -d ' '; }
tokens_used() { pr_steps "$1" | awk '{ t += $3 } END { print t + 0 }'; }

# post_step <pr> <step> <round> <body file> [agent result json...]
# AGENT_STEP_MARKER adds "key=value" pairs to the marker (review: approved=0|1 head=<sha>).
post_step() {
  local pr=$1 step=$2 round=$3 body=$4 result stream
  shift 4
  # Each result with the streams of its interrupted runs (run_agent keeps them next to it).
  local -a runs=()
  for result in "$@"; do
    runs+=("$result")
    for stream in "${result%.json}".*.jsonl; do
      if [ -e "$stream" ]; then runs+=("$stream"); fi
    done
  done
  {
    echo "<!-- agent-step step=$step round=$round ${AGENT_STEP_MARKER:+$AGENT_STEP_MARKER }$(usage_marker ${runs[@]+"${runs[@]}"}) -->"
    cat "$body"
  } >"$AGENT_TMP/comment.md"
  gh pr comment "$pr" --body-file "$AGENT_TMP/comment.md" >/dev/null
}

# Conclusion of the required check on commit $1: success, failure or pending. CI runs twice on an
# agent's push (push and pull_request events); both must pass.
ci_status() {
  gh api -X GET "repos/{owner}/{repo}/commits/$1/check-runs" -f check_name="$AGENT_CI_CHECK" -f per_page=100 \
    --jq '[.check_runs[] | {status, conclusion}]' |
    py -c '
import json, sys
# A cancelled run was replaced by a newer one (CI cancels superseded runs).
runs = [r for r in json.load(sys.stdin) if r["conclusion"] != "cancelled"]
if not runs or any(r["status"] != "completed" for r in runs):
    print("pending")
elif all(r["conclusion"] == "success" for r in runs):
    print("success")
else:
    print("failure")
'
}

# The names of the jobs that failed on commit $1 (other than the required check itself), comma
# separated, or nothing.
ci_failed_jobs() {
  gh api -X GET "repos/{owner}/{repo}/commits/$1/check-runs" -f per_page=100 \
    --jq "[.check_runs[] | select(.conclusion == \"failure\" and .name != \"$AGENT_CI_CHECK\") | .name] | unique | join(\", \")"
}

# --- Git -----------------------------------------------------------------------------------------

# Checks out branch $1 at its remote head, with a clean working tree. With --keep-changes, a dirty
# working tree is accepted when $1 is the current branch already (the uncommitted work of an
# interrupted run): the fast-forward then fails, leaving everything as it is, if it would
# overwrite those changes.
checkout_branch() {
  local keep=false
  if [ "${1:-}" = --keep-changes ]; then
    keep=true
    shift
  fi
  if [ -n "$(git status --porcelain)" ]; then
    if $keep && [ "$(git branch --show-current)" = "$1" ]; then
      log "keeping the uncommitted changes on $1"
    else
      die "the working tree is not clean"
    fi
  fi
  log "checking out $1"
  git fetch --quiet origin "$AGENT_BASE_BRANCH" "$1"
  git switch --quiet "$1" 2>/dev/null || git switch --quiet -c "$1" --track "origin/$1"
  git merge --quiet --ff-only "origin/$1"
}

push_branch() {
  local branch
  branch=$(git branch --show-current)
  case $branch in main | "$AGENT_BASE_BRANCH") die "refusing to push $branch" ;; esac
  log "pushing $branch"
  git push --quiet origin "HEAD:refs/heads/$branch"
  milestone "pushed $branch ($(git rev-parse --short HEAD))"
}

# "2/5" for the plan "2 of 5" of a split issue; nothing for a single plan.
plan_number() {
  local numbers
  numbers=$(sed -n 's/^- \*\*Plan\*\*: \([0-9][0-9]*\) of \([0-9][0-9]*\).*/\1\/\2/p' "$1" | head -n 1)
  [[ -n $numbers && ${numbers#*/} -gt 1 ]] && echo "$numbers"
  return 0
}
