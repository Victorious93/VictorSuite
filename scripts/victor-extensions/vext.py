"""Create, check and compare declarative VictorExtensions packages offline."""
import argparse
import json
from pathlib import Path
import sys

from victor_extensions import HOSTS, KINDS, require, review, validate


def create(args):
    kind = KINDS.get(args.output.suffix)
    require(kind, "expected .vext, .vtheme or .vflow")
    defaults = {"VictorSuite": "plugins.summary", "VictorRoot": "toolbox.summary",
                "VictorFiles": "archive.summary"}
    caps = args.request or ([] if kind == "theme" else [defaults[args.host]])
    if kind == "extension":
        content = {"title": args.name, "source": caps[0]}
    elif kind == "flow":
        content = {"steps": caps}
    else:
        content = {"background": "#101820", "foreground": "#F0F5FF", "accent": "#68DFBD"}
    deps = {}
    for item in args.require:
        key, sep, version = item.partition("@")
        require(sep and key not in deps, "use one id@version per dependency")
        deps[key] = version
    doc = dict(schema=1, kind=kind, id=args.id, name=args.name, version=args.version,
               host=args.host, requests=caps, requires=deps, content=content)
    raw = (json.dumps(doc, indent=2) + "\n").encode()
    validate(raw, args.output.suffix)
    with args.output.open("xb") as dest:
        dest.write(raw)
    return {"created": str(args.output), "manifest": doc, "dependenciesChecked": False}


def compare(old, new, host):
    def index(paths):
        return {p["manifest"]["id"]: p for p in review(paths, host)["packages"]}

    before, after = index(old), index(new)
    changes = []
    for key in sorted(before.keys() | after.keys()):
        a, b = before.get(key), after.get(key)
        if a == b:
            continue
        left = a["manifest"] if a else {}
        right = b["manifest"] if b else {}
        previous, current = set(left.get("requests", [])), set(right.get("requests", []))
        changes.append(dict(
            id=key, status="added" if not a else "removed" if not b else "changed",
            before=a, after=b, requestsAdded=sorted(current - previous),
            requestsRemoved=sorted(previous - current),
            sameVersionChangedBytes=bool(a and b and left["version"] == right["version"]),
        ))
    return {"host": host, "changes": changes, "publisherVerified": False, "grants": []}


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="action", required=True)
    new = commands.add_parser("new", help="Create one file without overwriting")
    new.add_argument("output", type=Path)
    new.add_argument("--id", required=True)
    new.add_argument("--name", required=True)
    new.add_argument("--version", default="1.0.0")
    new.add_argument("--request", action="append", help="Repeat for ordered flow steps")
    new.add_argument("--require", action="append", default=[], metavar="ID@VERSION")
    check = commands.add_parser("check", help="Validate one complete host batch")
    check.add_argument("files", nargs="+", type=Path)
    diff = commands.add_parser("diff", help="Compare two complete host batches")
    for flag in ("--old", "--new"):
        diff.add_argument(flag, nargs="+", type=Path, required=True)
    for cmd in (new, check, diff):
        cmd.add_argument("--host", choices=sorted(HOSTS), default="VictorSuite")
    args = parser.parse_args(argv)
    try:
        if args.action == "new":
            result = create(args)
        elif args.action == "check":
            result = review(args.files, args.host)
        else:
            result = compare(args.old, args.new, args.host)
        print(json.dumps(result, indent=2, sort_keys=True))
        return 0
    except (OSError, ValueError, RecursionError) as exc:
        print("Rejected", ascii(str(exc)), file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
