#!/usr/bin/env python3
"""Valide les scans Trivy des images du labo et publie des métadonnées sans secrets."""

import json
import sys
from collections import Counter
from pathlib import Path

BLOCKING_SEVERITIES = {"HIGH", "CRITICAL"}
VALID_SEVERITIES = {"UNKNOWN", "LOW", "MEDIUM", "HIGH", "CRITICAL"}


def load(path):
    data = json.loads(Path(path).read_text(encoding="utf-8"))
    if not isinstance(data, dict) or not isinstance(data.get("Results"), list):
        raise ValueError(f"{path}: rapport Trivy invalide")
    return data


def image_summary(path, expected_os, required_type):
    data = load(path)
    os_info = data.get("Metadata", {}).get("OS", {})
    if os_info.get("Family") != expected_os:
        raise ValueError(f"{path}: OS attendu {expected_os}, trouvé {os_info}")
    results = data["Results"]
    if not any(result.get("Type") == required_type and result.get("Packages") for result in results):
        raise ValueError(f"{path}: inventaire {required_type} absent ou vide")
    output = {}
    for result in results:
        kind = result.get("Type")
        if not kind or kind in output:
            raise ValueError(f"{path}: type de résultat absent ou dupliqué")
        vulnerabilities = result.get("Vulnerabilities") or []
        if any(not item.get("VulnerabilityID") or not item.get("Severity") for item in vulnerabilities):
            raise ValueError(f"{path}: avis incomplet")
        output[kind] = {
            "packages": len(result.get("Packages") or []),
            "advisories": len(vulnerabilities),
            "severity": dict(sorted(Counter(item["Severity"] for item in vulnerabilities).items())),
        }
    return {"os": os_info, "by_type": output}


def config_summary(path):
    data = load(path)
    results = data["Results"]
    if not results or not any(result.get("Target", "").endswith("Dockerfile") for result in results):
        raise ValueError(f"{path}: Dockerfile non analysé")
    findings = [item for result in results for item in result.get("Misconfigurations") or []]
    if any(not item.get("ID") or item.get("Severity") not in VALID_SEVERITIES for item in findings):
        raise ValueError(f"{path}: règle de configuration sans identifiant/gravité valide")
    blocking = sorted(
        {(item["ID"], item["Severity"]) for item in findings
         if item["Severity"] in BLOCKING_SEVERITIES}
    )
    return {
        "findings": len(findings),
        "rules": sorted({item["ID"] for item in findings}),
        "blocking": [{"rule": rule, "severity": severity} for rule, severity in blocking],
    }


def main(argv):
    if len(argv) != 7:
        raise SystemExit(
            "usage: container_summary.py BACKEND_IMAGE FRONTEND_IMAGE DB_IMAGE "
            "BACKEND_CONFIG FRONTEND_CONFIG OUTPUT"
        )
    result = {
        "backend": image_summary(argv[1], "debian", "jar"),
        "frontend": image_summary(argv[2], "alpine", "alpine"),
        "db": image_summary(argv[3], "alpine", "alpine"),
        "dockerfiles": {
            "backend": config_summary(argv[4]),
            "frontend": config_summary(argv[5]),
        },
    }
    blocking = [
        {"dockerfile": name, **finding}
        for name, config in result["dockerfiles"].items()
        for finding in config["blocking"]
    ]
    result["security_gate"] = {
        "policy": "block HIGH/CRITICAL Dockerfile misconfigurations",
        "status": "blocked" if blocking else "passed",
        "blocking": blocking,
    }
    Path(argv[6]).write_text(json.dumps(result, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    for name in ("backend", "frontend", "db"):
        print(f"{name}: {result[name]['os']['Family']} {result[name]['os']['Name']}")
        for kind, counts in result[name]["by_type"].items():
            print(f"  {kind}: {counts['packages']} packages, {counts['advisories']} advisories")
    for name, config in result["dockerfiles"].items():
        print(f"{name} Dockerfile: {config['findings']} findings ({', '.join(config['rules'])})")
    if blocking:
        raise ValueError(f"Docker Security Gate blocked: {blocking}")
    print("Docker Security Gate passed: no HIGH/CRITICAL Dockerfile misconfigurations")


if __name__ == "__main__":
    try:
        main(sys.argv)
    except (OSError, ValueError, KeyError, TypeError) as error:
        raise SystemExit(str(error)) from error
