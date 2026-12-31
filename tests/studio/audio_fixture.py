"""Generate and identify bounded, synthetic Voice Studio QA WAV fixtures.

This is a developer tool, not a microphone, speech recognizer or audio router.
It never reads the microphone, contacts a service, or modifies an input file.
"""
import argparse
import hashlib
import json
from pathlib import Path
import struct
import sys

RATE = 16000
MAX_FRAMES = RATE * 30
HEADER = struct.Struct("<4sI4s4sIHHIIHH4sI")
MAX_BYTES = HEADER.size + 2 * MAX_FRAMES


def header(frames):
    size = frames * 2
    return HEADER.pack(b"RIFF", size + 36, b"WAVE", b"fmt ", 16,
                       1, 1, RATE, RATE * 2, 2, 16, b"data", size)


def inspect(path):
    # A strict canonical subset avoids ambiguous metadata/chunks and partial reads.
    # Read at most 30 seconds of mono PCM plus one byte to detect overflow.
    with path.open("rb") as source:
        data = source.read(MAX_BYTES + 1)
    if len(data) < HEADER.size + 2 or len(data) > MAX_BYTES:
        raise ValueError("WAV must contain 1 frame to 30 seconds")
    size = len(data) - HEADER.size
    if size % 2 or data[:HEADER.size] != header(size // 2):
        raise ValueError("Expected canonical 16 kHz mono signed 16-bit PCM WAV")
    frames = size // 2
    return {
        "kind": "canonical_pcm_wav",
        "sha256": hashlib.sha256(data).hexdigest(),
        "sample_rate_hz": RATE,
        "channels": 1,
        "sample_width_bytes": 2,
        "frames": frames,
        "duration_ms": frames * 1000 // RATE,
    }


def generate(kind, path):
    payload = bytearray(RATE * 2)
    if kind == "tone":
        # Synthetic 400 Hz triangle test signal, about -24 dBFS peak.
        # Integer arithmetic and short fades give repeatable bytes on all hosts.
        for i in range(RATE):
            phase = i % 40
            value = (20 - abs(phase - 20) * 2) * 100
            fade = min(160, i, RATE - 1 - i)
            struct.pack_into("<h", payload, i * 2, value * fade // 160)
    with path.open("xb") as output:
        output.write(header(RATE))
        output.write(payload)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    inspect_command = commands.add_parser("inspect")
    inspect_command.add_argument("path", type=Path)
    generate_command = commands.add_parser("generate")
    generate_command.add_argument("kind", choices=("silence", "tone"))
    generate_command.add_argument("path", type=Path)
    args = parser.parse_args()
    try:
        if args.command == "generate":
            generate(args.kind, args.path)
        print(json.dumps(inspect(args.path), sort_keys=True))
        return 0
    except (OSError, ValueError) as exc:
        print(f"Fixture refused: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
