#!/usr/bin/env bash
# End-to-end test of the server deployment, as CI runs it (mise run server:test): the machine it
# runs on is the server, reached over SSH at 127.0.0.1. It follows deploy/server/README.md with
# its scripts, then checks what the deploy left:
#
#   1   setup-key.sh               a new key, no passphrase
#   2   setup-server.sh            the deploy user, passwordless sudo, the key (run with sudo here,
#                                  as from the server's console)
#   3   setup-inventory.sh         the login test, an inventory for 127.0.0.1
#   4   mise run server:deploy     of this checkout's commit, then:
#       - a second deploy changes nothing (changed=0)
#       - the UI answers through the SSH tunnel of tunnel.sh (mise run server:tunnel)
#       - port 8080 listens on 127.0.0.1 only, ufw lets only SSH in
#       - the backup script writes a dump
#       - a deploy of another commit, given as the tag of this version, rebuilds, comes up again
#         and reports that version (the version check of the playbook)
#   key-only SSH (setup-server.sh --key-only-ssh): passwords off, the deploy user still logs in
#
# It changes the machine for good (users, sudoers, firewall, Docker, swap): run it only on a
# throwaway one, such as a CI runner or a fresh VM (multipass launch 24.04). It refuses to start
# unless CI=true or SERVER_TEST_THROWAWAY=1. Needs Ubuntu 24.04, sudo without a password, and the
# tools of mise.toml. Takes about 6 minutes on a CI runner: the images are built on the "server".
set -euo pipefail

DIR=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$DIR/../.." && pwd)
PORT=18080

step() { printf '\n== %s\n' "$*"; }
fail() {
  printf '\nFAILED: %s\n' "$*" >&2
  exit 1
}

[ "${CI:-}" = true ] || [ "${SERVER_TEST_THROWAWAY:-}" = 1 ] \
  || fail "this test changes the machine for good; run it on a throwaway one with SERVER_TEST_THROWAWAY=1 (CI sets CI=true)"
sudo -n true 2> /dev/null || fail "needs sudo without a password"

work=$(mktemp -d)
chmod 755 "$work"
tunnel=""
# tunnel.sh runs ssh as its child: stop both.
stop_tunnel() {
  [ -n "$tunnel" ] || return 0
  pkill -P "$tunnel" 2> /dev/null || true
  kill "$tunnel" 2> /dev/null || true
  tunnel=""
}
trap stop_tunnel EXIT
export DEPLOY_KEY=$work/platform-deploy

# The values in a PLAY RECAP line, e.g. "changed" of "platform : ok=60 changed=0 ...".
recap() { grep -E '^platform +: ' "$1" | tail -n 1 | grep -oE "$2=[0-9]+" | cut -d= -f2; }

deploy() {
  local ref=$1 name=$2
  step "4: mise run server:deploy ($name, $ref)"
  (cd "$ROOT" && mise run server:deploy -- -i "$work/inventory.ini" \
    -e app_repo="$work/repo.git" -e app_ref="$ref" -e swap_size=1G) 2>&1 | tee "$work/$name.log"
  [ "$(recap "$work/$name.log" failed)" = 0 ] && [ "$(recap "$work/$name.log" unreachable)" = 0 ] \
    || fail "$name: the deploy failed"
}

health() {
  for _ in $(seq 1 30); do
    curl -fsS "$1/actuator/health" 2> /dev/null | grep '"status":"UP"' > /dev/null && return 0
    sleep 2
  done
  fail "$1/actuator/health is not UP"
}

# A runner comes with Docker's apt source under another name; the docker role adds its own, and
# two sources with different keys make apt fail. A fresh server has neither.
for f in /etc/apt/sources.list.d/*.list; do
  if [ -e "$f" ] && grep -q download.docker.com "$f"; then
    sudo rm -f "$f"
    echo "removed $f (the runner's Docker source)"
  fi
done

# The first deploy upgrades every installed package (the base role). A runner image has hundreds
# installed and a varying number pending, so that took from minutes to the job's timeout, or failed
# in dpkg, with nothing of this repository's in it. The role's own marker skips it, as on a server
# deployed before.
sudo install -d -m 0755 /var/lib/trading-analysis-platform
sudo touch /var/lib/trading-analysis-platform/packages-upgraded

step "1: setup-key.sh"
"$DIR/setup-key.sh" --no-passphrase

step "2: setup-server.sh (with sudo, as on the server's console)"
sudo bash "$DIR/setup-server.sh" "$(cat "$DEPLOY_KEY.pub")"
step "2 again: nothing changes"
sudo bash "$DIR/setup-server.sh" "$(cat "$DEPLOY_KEY.pub")" | tee "$work/setup-again.log"
grep -q "already there" "$work/setup-again.log" || fail "the second run added the key again"
[ "$(sudo grep -c . /home/deploy/.ssh/authorized_keys)" = 1 ] || fail "authorized_keys holds more than one key"

step "3: setup-inventory.sh"
"$DIR/setup-inventory.sh" 127.0.0.1 --inventory "$work/inventory.ini"
cat "$work/inventory.ini"

# The commit under test, and a second one with the same files, in a repository the server clones
# from: nothing comes from GitHub. The platform user clones a repository another user owns, which
# Git refuses without safe.directory (only on this throwaway machine).
step "The repository the server deploys from"
git init -q --bare "$work/repo.git"
# A push starts background maintenance there, whose lock files vanish under the chmod below.
git -C "$work/repo.git" config receive.autogc false
git -C "$ROOT" push -q "$work/repo.git" "HEAD:refs/heads/server-test"
second=$(GIT_AUTHOR_NAME=test GIT_AUTHOR_EMAIL=test@example.com GIT_COMMITTER_NAME=test \
  GIT_COMMITTER_EMAIL=test@example.com git -C "$ROOT" commit-tree "HEAD^{tree}" -p HEAD -m "server test: another commit")
release_tag="v$(cd "$ROOT" && scripts/version.sh)"
git -C "$ROOT" push -q "$work/repo.git" "$second:refs/tags/$release_tag"
chmod -R a+rX "$work/repo.git"
sudo git config --system --add safe.directory '*'

deploy server-test first
grep -q "mise run server:tunnel" "$work/first.log" || fail "the deploy did not print the tunnel command"

deploy server-test second
[ "$(recap "$work/second.log" changed)" = 0 ] || fail "the second deploy changed something; it must report changed=0"

step "The UI through the SSH tunnel: tunnel.sh (local port $PORT)"
"$DIR/tunnel.sh" --inventory "$work/inventory.ini" --port "$PORT" &
tunnel=$!
health "http://127.0.0.1:$PORT"
curl -fsS -o /dev/null "http://127.0.0.1:$PORT/" || fail "the UI does not load through the tunnel"
stop_tunnel
echo "ok"

step "Only SSH is open"
listen=$(sudo ss -Hltn 'sport = :8080' | awk '{ print $4 }')
echo "8080 listens on: $listen"
[ -n "$listen" ] || fail "nothing listens on 8080"
! grep -qv '^127\.0\.0\.1:8080$' <<< "$listen" || fail "8080 listens on more than 127.0.0.1"
sudo ufw status | tee "$work/ufw.txt"
grep -q '^Status: active' "$work/ufw.txt" || fail "ufw is not active"
! grep ALLOW "$work/ufw.txt" | grep -v '^22/tcp' > /dev/null || fail "ufw allows more than 22/tcp"

step "Backup"
sudo -u platform /usr/local/bin/trading-analysis-platform-backup
dump=$(sudo sh -c 'ls -t /srv/trading-analysis-platform/backups/*.sql.gz | head -n 1')
sudo zcat "$dump" | grep 'PostgreSQL database dump' > /dev/null || fail "$dump is not a database dump"
echo "ok: $dump"

deploy "$release_tag" third
[ "$(recap "$work/third.log" changed)" != 0 ] || fail "a deploy of another commit changed nothing"
[ "$(sudo cat /etc/trading-analysis-platform/built-commit)" = "$second" ] || fail "the images were not rebuilt from $second"
health "http://127.0.0.1:8080"
curl -fsS http://127.0.0.1:8080/actuator/info | grep -F "\"version\":\"${release_tag#v}\"" > /dev/null \
  || fail "the platform does not report the version of the tag $release_tag"
echo "ok: rebuilt from $second and up"

step "Key-only SSH (setup-server.sh --key-only-ssh)"
sudo bash "$DIR/setup-server.sh" "$(cat "$DEPLOY_KEY.pub")" --key-only-ssh
sudo sshd -T | grep -x 'passwordauthentication no' > /dev/null || fail "password logins are still on"
"$DIR/setup-inventory.sh" 127.0.0.1 --inventory "$work/inventory.ini"

printf '\nAll server deployment checks passed.\n'
