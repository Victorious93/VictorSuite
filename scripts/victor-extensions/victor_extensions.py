"""Offline VictorExtensions v1 preview. Validation never grants access."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import sys
import unicodedata

MAX_BYTES = 65536
KINDS = {".vext": "extension", ".vtheme": "theme", ".vflow": "flow"}
HOSTS = {
    "VictorRoot": {"toolbox.summary", "modules.summary"},
    "VictorFiles": {"archive.summary", "selection.summary"},
    "VictorSuite": {"toolbox.summary", "plugins.summary"},
}
ID = r"[a-z][a-z0-9-]{0,31}(?:\.[a-z][a-z0-9-]{0,31}){1,3}"
VERSION = r"(?:0|[1-9][0-9]{0,5})(?:\.(?:0|[1-9][0-9]{0,5})){2}"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def unique_object(pairs):
    obj = dict(pairs)
    require(len(obj) == len(pairs), "duplicate JSON key")
    return obj


def label(value):
    require(isinstance(value, str) and 1 <= len(value) <= 80
            and value.strip() == value and all(c.isprintable() for c in value)
            and unicodedata.normalize("NFC", value) == value, "invalid display label")


def match(value, pattern, message):
    require(isinstance(value, str) and re.fullmatch(pattern, value), message)


def strings(value, limit):
    require(isinstance(value, list) and len(value) <= limit
            and all(isinstance(v, str) for v in value)
            and len(set(value)) == len(value), "expected unique string array")
    return set(value)


def validate(raw, suffix):
    require(0 < len(raw) <= MAX_BYTES, "package must be 1–65536 bytes")
    doc = json.loads(raw.decode("utf-8"), object_pairs_hook=unique_object)
    fields = {"schema", "kind", "id", "version", "name", "host",
              "requests", "requires", "content"}
    require(isinstance(doc, dict) and set(doc) == fields, "missing or unknown fields")
    require(type(doc["schema"]) is int and doc["schema"] == 1, "unsupported schema")
    require(suffix in KINDS and doc["kind"] == KINDS[suffix], "file type mismatch")
    match(doc["id"], ID, "invalid package ID")
    match(doc["version"], VERSION, "expected major.minor.patch")
    label(doc["name"])
    host = doc["host"]
    require(isinstance(host, str) and host in HOSTS, "unsupported host")
    requested = strings(doc["requests"], 8)
    require(requested <= HOSTS[host], "unsupported capability for host")
    deps = doc["requires"]
    require(isinstance(deps, dict) and len(deps) <= 16, "invalid dependency map")
    for key, version in deps.items():
        match(key, ID, "invalid dependency ID")
        match(version, VERSION, "dependency needs an exact version")
        require(key != doc["id"], "self dependency")
    content = doc["content"]
    require(isinstance(content, dict), "invalid content")
    if suffix == ".vtheme":
        require(not requested and set(content) == {"background", "foreground", "accent"},
                "theme requires three colors and no capabilities")
        for color in content.values():
            match(color, r"#[0-9a-fA-F]{6}", "invalid RGB color")
    elif suffix == ".vext":
        require(set(content) == {"title", "source"}, "invalid summary card")
        label(content["title"])
        require(isinstance(content["source"], str) and requested == {content["source"]},
                "card must request exactly its source")
    else:
        require(set(content) == {"steps"}, "invalid diagnostic flow")
        require(requested and strings(content["steps"], 8) == requested,
                "steps and requests must match")
    return doc


def review(paths, host=None):
    require(1 <= len(paths) <= 128, "select 1–128 packages")
    packages = {}
    for path in paths:
        require(path.is_file(), "expected regular file")
        with path.open("rb") as src:
            raw = src.read(MAX_BYTES + 1)
        doc = validate(raw, path.suffix)
        host = host or doc["host"]
        require(doc["host"] == host, "host mismatch")
        require(doc["id"] not in packages, "duplicate package ID")
        packages[doc["id"]] = (doc, hashlib.sha256(raw).hexdigest())

    ordered, visiting, done = [], set(), set()

    def visit(key):
        if key in done:
            return
        require(key not in visiting, "dependency cycle at " + key)
        visiting.add(key)
        doc, digest = packages[key]
        for dep, version in sorted(doc["requires"].items()):
            require(dep in packages, "missing dependency " + dep)
            require(packages[dep][0]["version"] == version, "version mismatch for " + dep)
            visit(dep)
        visiting.remove(key)
        done.add(key)
        ordered.append({"manifest": doc, "sha256": digest})

    for key in sorted(packages):
        visit(key)
    return {"host": host, "publisherVerified": False, "grants": [], "packages": ordered}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--host", choices=sorted(HOSTS))
    parser.add_argument("files", type=Path, nargs="+")
    args = parser.parse_args()
    try:
        print(json.dumps(review(args.files, args.host), indent=2, sort_keys=True))
    except (OSError, ValueError, RecursionError) as exc:
        print("Rejected", ascii(str(exc)), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
