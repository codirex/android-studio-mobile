#!/usr/bin/env python3
"""Adds or updates a plugin's entry in a catalog index.json (ADR-0049, docs/plugins.md).

    python3 tools/plugin_index.py hello.asmext --url https://example.com/hello.asmext --index index.json

The entry's id, name, version, minApi, author and description are read from the package's
plugin.json; the SHA-256 and the size are computed from the file. Run it again for a new version:
older versions of the same plugin stay in the index, the IDE offers the newest.
"""
import argparse
import hashlib
import json
import pathlib
import sys
import zipfile


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("package", help="the .asmext file")
    parser.add_argument("--url", required=True, help="the https address the package will be downloaded from")
    parser.add_argument("--index", default="index.json", help="the index to update (created if missing)")
    args = parser.parse_args()

    if not args.url.startswith("https://"):
        sys.exit("the url must start with https://")
    package = pathlib.Path(args.package)
    data = package.read_bytes()
    with zipfile.ZipFile(package) as zf:
        manifest = json.loads(zf.read("plugin.json"))

    entry = {
        "id": manifest["id"],
        "name": manifest["name"],
        "version": manifest["version"],
        "minApi": manifest.get("minApi", 1),
        "description": manifest.get("description", ""),
        "author": manifest.get("author", ""),
        "url": args.url,
        "sha256": hashlib.sha256(data).hexdigest(),
        "size": len(data),
    }

    index_path = pathlib.Path(args.index)
    index = json.loads(index_path.read_text()) if index_path.exists() else {"plugins": []}
    plugins = [p for p in index["plugins"] if not (p["id"] == entry["id"] and p["version"] == entry["version"])]
    plugins.append(entry)
    plugins.sort(key=lambda p: (p["id"], p["version"]))
    index["plugins"] = plugins
    index_path.write_text(json.dumps(index, indent=2, ensure_ascii=False) + "\n")
    print(f"{entry['id']} {entry['version']}: sha256 {entry['sha256']}, {entry['size']} bytes -> {index_path}")


if __name__ == "__main__":
    main()
