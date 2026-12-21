#!/usr/bin/env python3
"""Keeps two defects from coming back (ADR-0048): threads nobody owns, and files written in place.

It counts risky calls per file and compares them with tools/policy-baseline.json. A file may use
fewer than its baseline, never more, and a file that is not listed may use none. Run from anywhere:
    python3 tools/check_policies.py            check
    python3 tools/check_policies.py --update   rewrite the baseline after a deliberate change

Rules:
  thread    `new Thread(` and `Executors.new...`: background work goes through a Realm
            (core:concurrency) or an owned executor that is shut down (ADR-0004, ADR-0048).
  rename    `File.renameTo(`: it only returns false on failure; use Files.move or AtomicFiles.
  write     `Files.write(`: replaces a file in place; user content goes through AtomicFiles.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BASELINE = ROOT / "tools" / "policy-baseline.json"
SKIPPED = {"build", ".git", ".gradle", "tools", "docs", "build-logic"}
RULES = {
    "thread": re.compile(r"\bnew\s+Thread\s*\(|\bExecutors\s*\.\s*new\w+\s*\(|\bnew\s+ThreadPoolExecutor\s*\("),
    "rename": re.compile(r"\.renameTo\s*\("),
    "write": re.compile(r"\bFiles\s*\.\s*write\s*\("),
}
ADVICE = {
    "thread": "run it on a Realm or an owned, shut-down executor (ADR-0048)",
    "rename": "use Files.move or AtomicFiles (ADR-0048)",
    "write": "use AtomicFiles.write for content the user would miss (ADR-0048)",
}


def count():
    found = {}
    for path in ROOT.rglob("*.java"):
        rel = path.relative_to(ROOT)
        if rel.parts[0] in SKIPPED or "build" in rel.parts or "test" in rel.parts:
            continue
        text = re.sub(r"//[^\n]*|/\*.*?\*/", "", path.read_text(encoding="utf-8"), flags=re.S)
        for rule, pattern in RULES.items():
            n = len(pattern.findall(text))
            if n:
                found.setdefault(str(rel), {})[rule] = n
    return found


def main():
    found = count()
    if "--update" in sys.argv:
        BASELINE.write_text(json.dumps(found, indent=2, sort_keys=True) + "\n", encoding="utf-8")
        print(f"Baseline written for {len(found)} file(s).")
        return 0
    allowed = json.loads(BASELINE.read_text(encoding="utf-8")) if BASELINE.exists() else {}
    errors, shrunk = [], []
    for rel, rules in sorted(found.items()):
        for rule, n in sorted(rules.items()):
            limit = allowed.get(rel, {}).get(rule, 0)
            if n > limit:
                errors.append(f"{rel}: {n} use(s) of '{rule}', the baseline allows {limit}; {ADVICE[rule]}")
    for rel, rules in sorted(allowed.items()):
        for rule, limit in sorted(rules.items()):
            if found.get(rel, {}).get(rule, 0) < limit:
                shrunk.append(f"{rel} ({rule}: {limit} -> {found.get(rel, {}).get(rule, 0)})")
    if errors:
        print(f"Policy check failed ({len(errors)} problem(s)):")
        for error in errors:
            print(f"  - {error}")
        return 1
    if shrunk:
        print("Policy check passed; these use fewer than the baseline, run --update to lock it in:")
        for line in shrunk:
            print(f"  - {line}")
    else:
        print("Policy check passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
