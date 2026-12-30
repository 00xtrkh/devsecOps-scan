"""Produce package/CVE metadata without copying source or advisory descriptions."""

import json
import sys
from collections import Counter
from pathlib import Path


def summarize(path):
    report = json.loads(path.read_text(encoding="utf-8"))
    results = report.get("Results", [])
    if len(results) != 1 or results[0]["Type"] not in {"pom", "npm"}:
        raise ValueError(f"Expected exactly one Maven/npm result in {path}")
    result = results[0]
    packages = result.get("Packages", [])
    if not packages:
        raise ValueError(f"No packages inventoried in {path}")
    findings = result.get("Vulnerabilities") or []
    items = [
        {
            "id": item["VulnerabilityID"],
            "package": item["PkgName"],
            "installed": item["InstalledVersion"],
            "fixed": item.get("FixedVersion", ""),
            "severity": item["Severity"],
        }
        for item in findings
    ]
    items.sort(key=lambda item: (item["package"], item["id"]))
    return {
        "ecosystem": result["Type"],
        "target": result["Target"],
        "package_count": len(packages),
        "relationships": dict(sorted(Counter(
            item.get("Relationship", "unknown") for item in packages
        ).items())),
        "finding_count": len(items),
        "severities": dict(sorted(Counter(
            item["severity"] for item in items
        ).items())),
        "findings": items,
    }


def main():
    if len(sys.argv) != 4:
        raise SystemExit("Usage: trivy_summary.py POM.json NPM.json OUTPUT.json")
    results = [summarize(Path(name)) for name in sys.argv[1:3]]
    if {item["ecosystem"] for item in results} != {"pom", "npm"}:
        raise SystemExit("Both Maven and npm reports are required")
    output = {"tool": "Trivy", "results": results}
    Path(sys.argv[3]).write_text(
        json.dumps(output, indent=2, ensure_ascii=False) + "\n",
        encoding="utf-8",
    )
    for item in results:
        print(
            f"{item['ecosystem']}: {item['package_count']} packages, "
            f"{item['finding_count']} findings"
        )


if __name__ == "__main__":
    main()
