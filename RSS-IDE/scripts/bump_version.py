#!/usr/bin/env python3
"""
Mandatory version increment helper for Veylo (kg.fs.veylo.rss).
Increments VERSION_CODE by 1 and the last numeric component of VERSION_NAME by 1
inside RSS-IDE/version.properties.
"""

from pathlib import Path
import re
import sys


def increment_version_name(current_name: str) -> str:
    parts = current_name.strip().lstrip("vV").split(".")
    if not parts or not all(re.fullmatch(r"\d+", p) for p in parts):
        raise ValueError(f"Unsupported VERSION_NAME format: '{current_name}'")
    parts[-1] = str(int(parts[-1]) + 1)
    return ".".join(parts)


def main() -> int:
    repo_root = Path(__file__).resolve().parent.parent
    props_path = Path(sys.argv[1]) if len(sys.argv) > 1 else (repo_root / "version.properties")
    if not props_path.exists():
        print(f"ERROR: {props_path} does not exist.", file=sys.stderr)
        return 1

    raw_lines = props_path.read_text(encoding="utf-8").splitlines()
    values: dict[str, str] = {}
    for line in raw_lines:
        stripped = line.strip()
        if not stripped or stripped.startswith("#") or "=" not in stripped:
            continue
        k, v = stripped.split("=", 1)
        values[k.strip()] = v.strip()

    old_code = int(values["VERSION_CODE"])
    old_name = values["VERSION_NAME"]
    new_code = old_code + 1
    new_name = increment_version_name(old_name)

    updated_lines = []
    for line in raw_lines:
        if line.startswith("VERSION_CODE="):
            updated_lines.append(f"VERSION_CODE={new_code}")
        elif line.startswith("VERSION_NAME="):
            updated_lines.append(f"VERSION_NAME={new_name}")
        else:
            updated_lines.append(line)

    props_path.write_text("\n".join(updated_lines) + "\n", encoding="utf-8")
    print(f"Bumped Veylo version: {old_name} ({old_code}) -> {new_name} ({new_code})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
