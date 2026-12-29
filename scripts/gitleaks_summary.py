"""Create a safe, metadata-only summary from a local Gitleaks JSON report."""

import json
import sys
from pathlib import Path


def summarize(findings):
    if not isinstance(findings, list):
        raise ValueError("Expected a list of Gitleaks findings")
    return {
        "findings_count": len(findings),
        "findings": [
            {
                "rule": item["RuleID"],
                "file": item["File"],
                "commit": item.get("Commit", ""),
                "line": item.get("StartLine", 0),
            }
            for item in findings
        ],
    }


def main():
    if len(sys.argv) != 3:
        raise SystemExit("Usage: gitleaks_summary.py report.json summary.json")
    source, destination = map(Path, sys.argv[1:])
    data = json.loads(source.read_text(encoding="utf-8"))
    destination.write_text(
        json.dumps(summarize(data), indent=2) + "\n", encoding="utf-8"
    )


if __name__ == "__main__":
    main()
