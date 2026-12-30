"""Tests du seuil de blocage Dockerfile, sans image ni secret réel."""

import json
import tempfile
import unittest
from pathlib import Path

import container_summary


class ContainerGateTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.backend = self._write("backend.json", {
            "Metadata": {"OS": {"Family": "debian", "Name": "12"}},
            "Results": [{"Type": "jar", "Packages": [{"Name": "example"}],
                         "Vulnerabilities": []}],
        })
        self.frontend = self._write("frontend.json", {
            "Metadata": {"OS": {"Family": "alpine", "Name": "3"}},
            "Results": [{"Type": "alpine", "Packages": [{"Name": "example"}],
                         "Vulnerabilities": []}],
        })
        self.db = self._write("db.json", {
            "Metadata": {"OS": {"Family": "alpine", "Name": "3"}},
            "Results": [{"Type": "alpine", "Packages": [{"Name": "example"}],
                         "Vulnerabilities": []}],
        })
        self.front_config = self._config("frontend-config.json", "DS-0026", "LOW")
        self.output = self.root / "summary.json"

    def _write(self, name, data):
        path = self.root / name
        path.write_text(json.dumps(data), encoding="utf-8")
        return path

    def _config(self, name, rule, severity):
        return self._write(name, {
            "Results": [{"Target": "Dockerfile", "Misconfigurations": [
                {"ID": rule, "Severity": severity,
                 "Message": "secret value only in raw scan"}
            ]}]
        })

    def _run(self, back_config):
        container_summary.main([
            "container_summary.py", str(self.backend), str(self.frontend),
            str(self.db), str(back_config), str(self.front_config),
            str(self.output),
        ])

    def test_low_healthcheck_remains_informative(self):
        self._run(self._config("backend-config.json", "DS-0026", "LOW"))
        self.assertEqual("passed", json.loads(self.output.read_text())["security_gate"]["status"])

    def test_root_user_blocks_and_keeps_metadata(self):
        with self.assertRaisesRegex(ValueError, "Docker Security Gate blocked"):
            self._run(self._config("backend-config.json", "DS-0002", "HIGH"))
        result = json.loads(self.output.read_text())
        self.assertEqual("blocked", result["security_gate"]["status"])
        self.assertEqual([{"dockerfile": "backend", "rule": "DS-0002", "severity": "HIGH"}],
                         result["security_gate"]["blocking"])

    def test_secret_in_dockerfile_blocks(self):
        with self.assertRaisesRegex(ValueError, "Docker Security Gate blocked"):
            self._run(self._config("backend-config.json", "DS-0031", "CRITICAL"))
        self.assertNotIn("secret value", self.output.read_text())

    def test_invalid_scan_fails_closed(self):
        self._write("backend.json", {
            "Metadata": {"OS": {"Family": "debian", "Name": "12"}},
            "Results": [],
        })
        with self.assertRaisesRegex(ValueError, "inventaire jar absent"):
            self._run(self._config("backend-config.json", "DS-0026", "LOW"))
        self.assertFalse(self.output.exists())


if __name__ == "__main__":
    unittest.main()
