"""Tests of lib.sh: retries of gh and git calls, and the announced exits.

    uv run --no-project python -m unittest discover -s scripts/agent -p 'test_*.py'   (mise run agent:test)

Bash snippets source lib.sh with a fake gh and git on PATH that fail a given number of times.
"""

import os
import re
import subprocess
import tempfile
import unittest
from pathlib import Path

AGENT_DIR = Path(__file__).resolve().parent

FAKE_COMMAND = """#!/bin/sh
counter="$FAKE_DIR/$(basename "$0").count"
n=$(cat "$counter" 2>/dev/null || echo 0)
n=$((n + 1))
echo "$n" >"$counter"
if [ "$n" -le "${FAKE_FAILS:-0}" ]; then
  echo "$FAKE_STDERR" >&2
  [ -z "${FAKE_SLEEP:-}" ] || sleep "$FAKE_SLEEP"
  exit "${FAKE_STATUS:-1}"
fi
echo ok
"""

CONNECTION_RESET = "fatal: unable to access 'https://github.com/o/r.git/': Connection reset by peer"


class LibTest(unittest.TestCase):
    def setUp(self):
        self.dir = Path(tempfile.mkdtemp(prefix="test-lib-"))
        self.addCleanup(subprocess.run, ["rm", "-rf", str(self.dir)])
        bin_dir = self.dir / "bin"
        bin_dir.mkdir()
        for name in ("gh", "git"):
            (bin_dir / name).write_text(FAKE_COMMAND)
            (bin_dir / name).chmod(0o755)

    def run_snippet(self, body, **env):
        script = self.dir / "snippet.sh"
        script.write_text(f'. "$AGENT_SCRIPTS/lib.sh"\n{body}\n')
        environment = {
            **os.environ,
            "PATH": f"{self.dir / 'bin'}:{os.environ['PATH']}",
            "AGENT_SCRIPTS": str(AGENT_DIR),
            "AGENT_REPO_ROOT": str(self.dir),
            "AGENT_TMP": str(self.dir / "tmp"),
            "AGENT_RETRY_DELAY": "0",
            "FAKE_DIR": str(self.dir),
            "FAKE_STDERR": CONNECTION_RESET,
            **env,
        }
        return subprocess.run(["bash", str(script)], env=environment, capture_output=True, text=True, timeout=60)

    def calls(self, name):
        return int((self.dir / f"{name}.count").read_text())

    def test_a_transient_error_is_retried_until_it_succeeds(self):
        run = self.run_snippet("gh pr list", FAKE_FAILS="2")
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertEqual(self.calls("gh"), 3)
        self.assertIn("agent: >> retrying gh pr (1 of 3): ", run.stderr)
        self.assertIn("agent: >> retrying gh pr (2 of 3): ", run.stderr)
        self.assertEqual(run.stdout.strip(), "ok")

    def test_a_rejected_push_is_called_once_and_keeps_its_status(self):
        run = self.run_snippet(
            'git push origin x || echo "status=$?"', FAKE_FAILS="5", FAKE_STATUS="1", FAKE_STDERR=" ! [rejected] x -> x"
        )
        self.assertEqual(self.calls("git"), 1)
        self.assertIn("status=1", run.stdout)
        self.assertNotIn("retrying", run.stderr)

    def test_an_http_404_is_called_once(self):
        run = self.run_snippet(
            'gh api x || echo "status=$?"', FAKE_FAILS="5", FAKE_STATUS="1", FAKE_STDERR="gh: Not Found (HTTP 404)"
        )
        self.assertEqual(self.calls("gh"), 1)
        self.assertIn("status=1", run.stdout)

    def test_retries_limit_the_calls(self):
        run = self.run_snippet('gh api x || echo "status=$?"', FAKE_FAILS="9", AGENT_RETRIES="1")
        self.assertEqual(self.calls("gh"), 2)
        self.assertIn("status=1", run.stdout)

    def test_an_attempt_over_the_call_timeout_is_transient(self):
        run = self.run_snippet("gh api x", FAKE_FAILS="1", FAKE_SLEEP="30", FAKE_STDERR="", AGENT_CALL_TIMEOUT="1")
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertEqual(self.calls("gh"), 2)
        self.assertIn("agent: >> retrying gh api (1 of 3): timed out after 1s", run.stderr)

    def test_git_without_a_remote_is_not_wrapped(self):
        run = self.run_snippet('git -C . status || echo "status=$?"', FAKE_FAILS="5")
        self.assertEqual(self.calls("git"), 1)
        self.assertIn("status=1", run.stdout)

    def test_git_options_before_the_subcommand_are_skipped(self):
        run = self.run_snippet("git -c http.x=y -C . fetch origin", FAKE_FAILS="1")
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertEqual(self.calls("git"), 2)

    def test_a_failing_command_is_announced_once(self):
        run = self.run_snippet("echo before\nfalse\necho after")
        self.assertEqual(run.returncode, 86)
        self.assertNotIn("after", run.stdout)
        failed = [line for line in run.stderr.splitlines() if "failed:" in line]
        self.assertEqual(len(failed), 1, run.stderr)
        self.assertRegex(failed[0], r"^agent: >> failed: snippet\.sh: false exited 1 \(snippet\.sh:\d+\)$")

    def test_die_is_announced_with_the_step(self):
        run = self.run_snippet('step_begin "review R1"\ndie "boom"')
        self.assertEqual(run.returncode, 86)
        self.assertIn("agent: >> failed: review R1: boom", run.stderr)
        self.assertEqual(run.stderr.count("failed:"), 1)

    def test_a_child_that_exited_86_is_not_announced_again(self):
        (self.dir / "child.sh").write_text("exit 86\n")
        run = self.run_snippet(f'bash "{self.dir / "child.sh"}"')
        self.assertEqual(run.returncode, 86)
        self.assertNotIn("failed:", run.stderr)

    def test_a_stop_status_is_kept_without_a_failed_line(self):
        run = self.run_snippet("exit 87")
        self.assertEqual(run.returncode, 87)
        self.assertNotIn("failed:", run.stderr)

    def test_a_helper_writes_no_failed_line(self):
        run = self.run_snippet("false", AGENT_NO_ANNOUNCE="1")
        self.assertEqual(run.returncode, 1)
        self.assertNotRegex(run.stderr, re.compile(r"failed:"))

<<<<<<< HEAD
    def fake_scripts(self, engine_exit):
        scripts = self.dir / "scripts"
        scripts.mkdir(exist_ok=True)
        engine = scripts / "container-engine.sh"
        engine.write_text(f'#!/bin/sh\necho "$@" >>"$FAKE_DIR/engine.calls"\necho "engine says no"\nexit {engine_exit}\n')
        engine.chmod(0o755)
        (scripts / "container-env.sh").write_text(': "${DOCKER_HOST:=unix:///fake.sock}"\nexport DOCKER_HOST\n')

    def test_require_containers_starts_the_engine_and_exports_the_environment(self):
        self.fake_scripts(0)
        run = self.run_snippet('require_containers\necho "$DOCKER_HOST $E2E_PORT"', DOCKER_HOST="", E2E_PORT="")
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertEqual((self.dir / "engine.calls").read_text().strip(), "start")
        host, port = run.stdout.split()
        self.assertEqual(host, "unix:///fake.sock")
        self.assertTrue(port.isdigit() and int(port) > 0)

    def test_require_containers_sets_docker_host_before_the_engine_check(self):
        self.fake_scripts(0)
        engine = self.dir / "scripts" / "container-engine.sh"
        engine.write_text('#!/bin/sh\necho "$DOCKER_HOST" >"$FAKE_DIR/engine.host"\n')
        run = self.run_snippet("require_containers", DOCKER_HOST="", E2E_PORT="")
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertEqual((self.dir / "engine.host").read_text().strip(), "unix:///fake.sock")

    def test_require_containers_keeps_a_set_docker_host_and_e2e_port(self):
        self.fake_scripts(0)
        run = self.run_snippet(
            'require_containers\necho "$DOCKER_HOST $E2E_PORT"', DOCKER_HOST="unix:///mine.sock", E2E_PORT="9123"
        )
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertEqual(run.stdout.strip(), "unix:///mine.sock 9123")

    def test_require_containers_ends_the_step_with_the_engines_message(self):
        self.fake_scripts(1)
        run = self.run_snippet('step_begin "implement"\nrequire_containers\necho after')
        self.assertEqual(run.returncode, 86)
        self.assertNotIn("after", run.stdout)
        self.assertIn("agent: >> failed: implement: no working container engine", run.stderr)
        self.assertIn("agent: engine says no", run.stderr)

    def test_require_containers_does_nothing_without_local_tests(self):
        self.fake_scripts(1)
        run = self.run_snippet("require_containers\necho after", AGENT_LOCAL_TESTS="0")
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertFalse((self.dir / "engine.calls").exists())

    def fake_local_tests(self, app):
        scripts = self.dir / "scripts"
        scripts.mkdir(exist_ok=True)
        changes = scripts / "ci-changes.sh"
        changes.write_text(f"#!/bin/sh\necho app={app}\necho runner={app}\n")
        changes.chmod(0o644)
        mise = self.dir / "bin" / "mise"
        mise.write_text(
            """#!/bin/sh
key=$(echo "$*" | tr ' ' '_')
echo "$*" >>"$FAKE_DIR/mise.calls"
n=$(cat "$FAKE_DIR/$key.runs" 2>/dev/null || echo 0)
n=$((n + 1))
echo "$n" >"$FAKE_DIR/$key.runs"
case " $FAKE_FAIL " in
  *" $key "*)
    if [ "$n" -le "${FAKE_FAIL_RUNS:-99}" ]; then
      echo "excerpt of $key"
      exit 1
    fi
    ;;
esac
echo "ok: $key"
"""
        )
        mise.chmod(0o755)

    def mise_calls(self):
        path = self.dir / "mise.calls"
        return path.read_text().splitlines() if path.exists() else []

    RUN_TASKS = ["run gradle build", "run runner-test", "run e2e"]

    def test_local_tests_run_nothing_for_a_change_without_the_application(self):
        self.fake_local_tests("false")
        run = self.run_snippet('local_tests\necho "result=$AGENT_LOCAL_RESULT"')
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertEqual(self.mise_calls(), [])
        self.assertIn("result=not run (no application change)", run.stdout)

    def test_local_tests_do_nothing_without_local_tests(self):
        self.fake_local_tests("true")
        run = self.run_snippet("local_tests\necho done", AGENT_LOCAL_TESTS="0")
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertEqual(self.mise_calls(), [])

    def test_local_tests_run_the_three_tasks_for_an_application_change(self):
        self.fake_local_tests("true")
        run = self.run_snippet('local_tests\necho "result=$AGENT_LOCAL_RESULT"\ncat "$AGENT_TMP/local-tests.txt"')
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertEqual(self.mise_calls(), self.RUN_TASKS)
        self.assertIn("result=passed", run.stdout)
        self.assertNotIn("ok:", run.stdout)
        self.assertIn("agent: >> local tests passed", run.stderr)

    def test_local_tests_run_every_task_after_a_failure_and_keep_only_the_failed_excerpts(self):
        self.fake_local_tests("true")
        run = self.run_snippet(
            'local_tests || echo "status=$?"\necho "result=$AGENT_LOCAL_RESULT"\ncat "$AGENT_TMP/local-tests.txt"',
            FAKE_FAIL="run_gradle_build run_e2e",
        )
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertEqual(self.mise_calls(), self.RUN_TASKS)
        self.assertIn("status=1", run.stdout)
        self.assertIn("result=failed: gradle build, e2e", run.stdout)
        self.assertIn("excerpt of run_gradle_build", run.stdout)
        self.assertIn("excerpt of run_e2e", run.stdout)
        self.assertNotIn("ok:", run.stdout)
        self.assertNotIn("runner-test", run.stdout)

    def repair_snippet(self):
        return (
            'run_agent() { echo "$*" >>"$FAKE_DIR/agent.calls"; }\n'
            'AGENT_MODEL=""\n'
            'local_tests_repaired .plans/1-x.md fix-R1\n'
            'echo "result=$AGENT_LOCAL_RESULT"\n'
            'echo "fix=$AGENT_LOCAL_FIX_RESULT"'
        )

    def test_a_passing_local_run_starts_no_repair_agent(self):
        self.fake_local_tests("true")
        run = self.run_snippet(self.repair_snippet())
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertFalse((self.dir / "agent.calls").exists())
        self.assertEqual(run.stdout.splitlines()[-1], "fix=")

    def test_a_failing_local_run_starts_exactly_one_repair_agent(self):
        self.fake_local_tests("true")
        run = self.run_snippet(self.repair_snippet(), FAKE_FAIL="run_e2e")
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertEqual(len((self.dir / "agent.calls").read_text().splitlines()), 1)
        self.assertEqual(self.mise_calls(), self.RUN_TASKS * 2)
        self.assertIn("result=failed: e2e, still failing after one repair run: e2e", run.stdout)
        prompt = (self.dir / "tmp" / "local-fix-fix-R1.md").read_text()
        self.assertIn("excerpt of run_e2e", prompt)
        self.assertIn("The plan: .plans/1-x.md", prompt)

    def test_a_repaired_local_run_says_so(self):
        self.fake_local_tests("true")
        run = self.run_snippet(self.repair_snippet(), FAKE_FAIL="run_e2e", FAKE_FAIL_RUNS="1")
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertIn("result=failed: e2e, passed after one repair run", run.stdout)
        self.assertIn("fix=" + str(self.dir / "tmp" / "local-fix-fix-R1.json"), run.stdout)
=======
    def test_every_prompt_has_the_reading_rule_once_with_the_base_replaced(self):
        for name in ("implement.md", "review.md", "fix.md", "fix-ci.md"):
            with self.subTest(prompt=name):
                run = self.run_snippet(f'AGENT_BASE_BRANCH=main\nprompt "{name}"')
                self.assertEqual(run.returncode, 0, run.stderr)
                self.assertEqual(run.stdout.count("## What to read"), 1)
                self.assertNotIn("{{BASE}}", run.stdout)
>>>>>>> origin/main


if __name__ == "__main__":
    unittest.main()
