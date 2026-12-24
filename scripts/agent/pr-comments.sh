#!/usr/bin/env bash
# The developer's comments on a pull request (a plan or an implementation), and the answers to them
# (docs/agentic-development.md):
#
#   scripts/agent/pr-comments.sh <pr | branch>                     (mise run agent:pr-comments …)
#   scripts/agent/pr-comments.sh --reply <comment id> <file>       reply on a review thread
#   scripts/agent/pr-comments.sh --comment <pr | branch> <file> <id>...
#                                      comment on the pull request, answering the comments or reviews <id>...
#   scripts/agent/pr-comments.sh --findings <pr | branch>
#                                      JSON per review finding ID: its thread's root comment, whether the
#                                      thread is resolved, the developer's replies that have no answer yet
#
#   scripts/agent/pr-comments.sh --approve <pr | branch>
#                                      comment that the plan is approved at the branch's pushed head
#   scripts/agent/pr-comments.sh --approved <pr | branch>
#                                      print the head and exit 0 when the newest approval of the agent
#                                      account names the current head, exit 1 otherwise
#
# Without an option it prints what has no answer yet (pr_comments.py): the review threads that are
# not resolved and do not end in a reply of the session (printed whole, with the root comment to reply
# to), and the pull request comments and review bodies (with their IDs) that no --comment names. The
# replies carry a hidden marker, which is how the next call knows they are answers; so the session
# answers through --reply / --comment only. It never resolves a thread: the developer does. Only
# comments of the agent account count; those of other accounts are listed by author and link.
# shellcheck source=scripts/agent/lib.sh
source "$(dirname "$0")/lib.sh"

REPLY_MARKER='<!-- pr-reply -->'
# Ids of the pull request comments and reviews a --comment answers, comma separated; empty for none.
answered_ids=

# The pull request number of a number or a branch.
pr_number() {
  local pr=$1
  if [[ $pr =~ ^[0-9]+$ ]]; then
    echo "$pr"
    return
  fi
  pr=$(pr_of_branch "$1")
  [ -n "$pr" ] || die "$1 has no open pull request"
  echo "$pr"
}

# The text of file $1 followed by the marker.
reply_body() {
  [ -f "$1" ] || die "no such file: $1"
  local marker=$REPLY_MARKER
  [ -z "$answered_ids" ] || marker="<!-- pr-reply to=$answered_ids -->"
  printf '%s\n\n%s\n' "$(cat "$1")" "$marker"
}

# The review threads of pull request $1, every page, in $AGENT_TMP/threads-raw.json.
fetch_threads() {
  # shellcheck disable=SC2016 # GraphQL variables, not shell
  gh api graphql --paginate --slurp -F owner='{owner}' -F name='{repo}' -F number="$1" -f query='
    query($owner: String!, $name: String!, $number: Int!, $endCursor: String) {
      repository(owner: $owner, name: $name) {
        pullRequest(number: $number) {
          reviewThreads(first: 100, after: $endCursor) {
            pageInfo { hasNextPage endCursor }
            nodes {
              isResolved
              comments(first: 100) {
                nodes { databaseId url path line originalLine author { login } body createdAt }
              }
            }
          }
        }
      }
    }' >"$AGENT_TMP/threads-raw.json"
}

case ${1:-} in
  --approve)
    pr=$(pr_number "${2:?usage: $0 --approve <pr | branch>}")
    read -r branch head < <(gh pr view "$pr" --json headRefName,headRefOid --jq '"\(.headRefName) \(.headRefOid)"')
    local_head=$(git rev-parse --verify --quiet "refs/heads/$branch" || true)
    if [ -n "$local_head" ] && [ "$local_head" != "$head" ]; then
      die "$branch is not at the pull request's head $head (unpushed or newer commits); bring them in line, show the plan again, then approve"
    fi
    py "$AGENT_DIR/pr_comments.py" approval "$head" >"$AGENT_TMP/approval.md"
    gh pr comment "$pr" --body-file "$AGENT_TMP/approval.md"
    ;;
  --approved)
    pr=$(pr_number "${2:?usage: $0 --approved <pr | branch>}")
    head=$(gh pr view "$pr" --json headRefOid --jq .headRefOid)
    gh pr view "$pr" --json comments >"$AGENT_TMP/pr.json"
    if ! py "$AGENT_DIR/pr_comments.py" approved "$AGENT_TMP/pr.json" "$(agent_login)" "$head"; then
      AGENT_ANSWER=1
      exit 1
    fi
    ;;
  --findings)
    pr=$(pr_number "${2:?usage: $0 --findings <pr | branch>}")
    fetch_threads "$pr"
    py "$AGENT_DIR/pr_comments.py" findings "$AGENT_TMP/threads-raw.json" "$(agent_login)"
    ;;
  --reply)
    id=${2:?usage: $0 --reply <comment id> <file>}
    file=${3:?usage: $0 --reply <comment id> <file>}
    [[ $id =~ ^[0-9]+$ ]] || die "not a comment ID: $id"
    pr_url=$(gh api "repos/{owner}/{repo}/pulls/comments/$id" --jq .pull_request_url)
    reply_body "$file" >"$AGENT_TMP/reply.md"
    gh api -X POST "$pr_url/comments/$id/replies" -F body=@"$AGENT_TMP/reply.md" --jq .html_url
    ;;
  --comment)
    pr=$(pr_number "${2:?usage: $0 --comment <pr | branch> <file> <id>...}")
    file=${3:?usage: $0 --comment <pr | branch> <file> <id>...}
    (($# > 3)) || die "name the comments or reviews it answers: --comment <pr | branch> <file> <id>..."
    shift 3
    answered_ids=$(
      IFS=,
      echo "$*"
    )
    reply_body "$file" >"$AGENT_TMP/reply.md"
    gh pr comment "$pr" --body-file "$AGENT_TMP/reply.md"
    ;;
  *)
    pr=$(pr_number "${1:?usage: $0 <pr | branch>}")
    fetch_threads "$pr"
    gh pr view "$pr" --json comments,reviews >"$AGENT_TMP/pr.json"
    out=$(py "$AGENT_DIR/pr_comments.py" "$AGENT_TMP/threads-raw.json" "$AGENT_TMP/pr.json" "$(agent_login)")
    if [ -n "$out" ]; then
      echo "$out"
    else
      echo "No unanswered comments on #$pr."
    fi
    ;;
esac
