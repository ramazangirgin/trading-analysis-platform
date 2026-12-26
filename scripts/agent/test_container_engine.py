"""Tests of scripts/container-engine.sh start, with fake podman, docker and uname on PATH.

    uv run --no-project python -m unittest discover -s scripts/agent -p 'test_*.py'   (mise run agent:test)
"""

import os
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "container-engine.sh"

FAKE_PODMAN = """#!/bin/sh
echo "podman $*" >>"$FAKE_DIR/calls"
case "$1 $2" in
  "machine list") printf '%s' "$FAKE_MACHINES" ;;
  "machine start")
    ps -o pgid= -p "$$" >"$FAKE_DIR/start.pgid"
    [ -z "$FAKE_MACHINES" ] || touch "$FAKE_DIR/started" ;;
  "machine init") echo created >>"$FAKE_DIR/calls" ;;
  *)
    case "$1" in
      info) [ -f "$FAKE_DIR/started" ] || { echo "Cannot connect to Podman" >&2; exit 125; } ;;
      --version) echo "podman version 5" ;;
    esac ;;
esac
"""

FAKE_DOCKER = """#!/bin/sh
echo "docker $*" >>"$FAKE_DIR/calls"
case "$1" in
  info) [ -f "$FAKE_DIR/docker-works" ] || { echo "Cannot connect to the Docker daemon" >&2; exit 1; } ;;
  --version) echo "Docker version 29" ;;
esac
"""

FAKE_UNAME = """#!/bin/sh
echo "$FAKE_UNAME"
"""


class StartModeTest(unittest.TestCase):
    def setUp(self):
        self.dir = Path(tempfile.mkdtemp(prefix="test-engine-"))
        self.addCleanup(shutil.rmtree, self.dir, True)
        self.bin = self.dir / "bin"
        self.bin.mkdir()
        self.tools = self.dir / "tools"
        self.tools.mkdir()
        for name in ("grep", "head", "tail", "awk", "bash", "cat", "touch", "ps"):
            (self.tools / name).symlink_to(shutil.which(name))
        self.fake("uname", FAKE_UNAME)

    def fake(self, name, body):
        (self.bin / name).write_text(body)
        (self.bin / name).chmod(0o755)

    def start(self, **env):
        environment = {
            "PATH": f"{self.bin}:{self.tools}",
            "HOME": str(self.dir),
            "FAKE_DIR": str(self.dir),
            "FAKE_UNAME": "Darwin",
            "FAKE_MACHINES": "",
            **env,
        }
        return subprocess.run(
            [shutil.which("bash"), str(SCRIPT), "start"], env=environment, capture_output=True, text=True, timeout=60
        )

    def calls(self):
        path = self.dir / "calls"
        return path.read_text().splitlines() if path.exists() else []

    def test_a_working_engine_is_left_alone(self):
        self.fake("podman", FAKE_PODMAN)
        (self.dir / "started").touch()
        run = self.start(FAKE_MACHINES="podman-machine-default")
        self.assertEqual(run.returncode, 0, run.stdout + run.stderr)
        self.assertNotIn("podman machine start", self.calls())

    def test_a_stopped_machine_is_started(self):
        self.fake("podman", FAKE_PODMAN)
        run = self.start(FAKE_MACHINES="podman-machine-default")
        self.assertEqual(run.returncode, 0, run.stdout + run.stderr)
        self.assertIn("podman machine start", self.calls())

    def test_the_machine_is_started_outside_the_process_group_of_the_run(self):
        self.fake("podman", FAKE_PODMAN)
        run = self.start(FAKE_MACHINES="podman-machine-default")
        self.assertEqual(run.returncode, 0, run.stdout + run.stderr)
        self.assertNotEqual(int((self.dir / "start.pgid").read_text()), os.getpgrp())

    def test_no_machine_exits_1_and_creates_none(self):
        self.fake("podman", FAKE_PODMAN)
        run = self.start()
        self.assertEqual(run.returncode, 1)
        self.assertIn("mise run setup", run.stdout)
        self.assertFalse([c for c in self.calls() if "machine init" in c or "machine start" in c])

    def test_no_engine_exits_1_and_installs_nothing(self):
        run = self.start()
        self.assertEqual(run.returncode, 1)
        self.assertIn("neither docker nor podman is on PATH", run.stdout)

    def test_a_docker_that_does_not_work_exits_1_with_its_reason(self):
        self.fake("docker", FAKE_DOCKER)
        run = self.start(FAKE_UNAME="Linux")
        self.assertEqual(run.returncode, 1)
        self.assertIn("docker is installed", run.stdout)
        self.assertEqual(self.calls().count("docker info"), 2)

    def test_a_working_docker_is_left_alone(self):
        self.fake("docker", FAKE_DOCKER)
        (self.dir / "docker-works").touch()
        run = self.start(FAKE_UNAME="Linux")
        self.assertEqual(run.returncode, 0, run.stdout + run.stderr)


if __name__ == "__main__":
    unittest.main()
