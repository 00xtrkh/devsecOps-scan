"""Validate two CycloneDX SBOMs and summarize their Trivy scans safely."""

import json
import sys
from collections import Counter
from pathlib import Path


def summarize(bom_path, scan_path, ecosystem, result_type, samples):
    bom = json.loads(bom_path.read_text(encoding="utf-8"))
    if bom.get("bomFormat") != "CycloneDX" or bom.get("specVersion") != "1.7":
        raise ValueError(f"Invalid CycloneDX 1.7 SBOM: {bom_path}")

    components = bom.get("components", [])
    libraries = [item for item in components if item.get("type") == "library"]
    refs = [item.get("bom-ref") for item in components]
    if not libraries or not bom.get("dependencies") or not all(refs):
        raise ValueError(f"Empty or incomplete SBOM: {bom_path}")
    if len(refs) != len(set(refs)):
        raise ValueError(f"Duplicate component references: {bom_path}")
    if not all(item.get("purl", "").startswith(f"pkg:{ecosystem}/") for item in libraries):
        raise ValueError(f"Unexpected package ecosystem: {bom_path}")

    scan = json.loads(scan_path.read_text(encoding="utf-8"))
    results = scan.get("Results", [])
    if len(results) != 1 or results[0].get("Type") != result_type:
        raise ValueError(f"Unexpected Trivy SBOM results: {scan_path}")
    result = results[0]
    if len(result.get("Packages", [])) != len(libraries):
        raise ValueError(f"Incomplete Trivy package inventory: {scan_path}")

    findings = result.get("Vulnerabilities") or []
    selected = [
        {"name": item["name"], "version": item["version"], "purl": item["purl"]}
        for item in libraries
        if item.get("name") in samples
    ]
    selected.sort(key=lambda item: item["name"])
    return {
        "source": bom["metadata"]["component"]["name"],
        "format": f"{bom['bomFormat']} {bom['specVersion']}",
        "ecosystem": ecosystem,
        "component_count": len(components),
        "library_count": len(libraries),
        "dependency_entries": len(bom["dependencies"]),
        "vulnerability_count": len(findings),
        "severities": dict(sorted(Counter(item["Severity"] for item in findings).items())),
        "examples": selected,
    }


def main():
    if len(sys.argv) != 6:
        raise SystemExit(
            "Usage: sbom_summary.py BACKEND.cdx.json FRONTEND.cdx.json "
            "BACKEND-trivy.json FRONTEND-trivy.json OUTPUT.json"
        )

    backend = summarize(
        Path(sys.argv[1]), Path(sys.argv[3]), "maven", "jar",
        {"commons-text", "log4j-core", "tomcat-embed-core"},
    )
    frontend = summarize(
        Path(sys.argv[2]), Path(sys.argv[4]), "npm", "node-pkg",
        {"axios", "follow-redirects", "react", "vite"},
    )
    output = {"generator": "Syft 1.58.0", "scanner": "Trivy 0.77.0", "results": [backend, frontend]}
    Path(sys.argv[5]).write_text(
        json.dumps(output, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
    )
    for item in output["results"]:
        print(
            f"{item['ecosystem']}: {item['library_count']} libraries, "
            f"{item['vulnerability_count']} vulnerability records"
        )


if __name__ == "__main__":
    main()
