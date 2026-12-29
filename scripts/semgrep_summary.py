"""Publish finding metadata without the matched source lines or secret values."""

import json
import sys
from pathlib import Path


def main():
    if len(sys.argv) != 3:
        raise SystemExit("Usage: semgrep_summary.py INPUT.json OUTPUT.json")

    report = json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
    findings = [
        {
            "rule": item["check_id"],
            "path": item["path"],
            "line": item["start"]["line"],
            "severity": item["extra"]["severity"],
        }
        for item in report["results"]
    ]
    findings.sort(key=lambda item: (item["path"], item["line"], item["rule"]))
    summary = {
        "tool": "Semgrep",
        "version": report.get("version"),
        "findings_count": len(findings),
        "errors_count": len(report.get("errors", [])),
        "findings": findings,
    }
    Path(sys.argv[2]).write_text(
        json.dumps(summary, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
    )
    print(json.dumps(summary, indent=2, ensure_ascii=False))
    if summary["errors_count"]:
        raise SystemExit("Semgrep reported scan errors; inspect the private raw report")


if __name__ == "__main__":
    main()
