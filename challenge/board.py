#!/usr/bin/env python3
"""Validate opt-in, local benchmark files and render the Markdown leaderboard."""
import argparse
import json
import re
import statistics
from pathlib import Path

ROOT = Path(__file__).resolve().parent
# Format 1 uses Random(42), fixed shapes and exact integer comparisons.
EXPECTED = {
    "blur": (786432, 1485694461),
    "matmul": (147456, -808610426),
    "similarity": (32768, 1041407109),
    "monteCarlo": (65536, -1132834421),
}
GROUPS = {"reference": "Project runs", "verified": "Independently reproduced runs", "community": "Community reports"}
METADATA = {"format", "tornado", "jdk", "os", "arch", "cpuThreads", "backend", "gpu", "results"}
MEASUREMENTS = {"workload", "outputs", "checksum", "cpuFirstNs", "gpuFirstNs", "cpuNs", "gpuNs", "kernelNs", "transferNs"}


def fail_unless(condition, message):
    if not condition:
        raise ValueError(message)


def unique(pairs):
    fail_unless(len(pairs) == len(dict(pairs)), "Duplicate JSON key")
    return dict(pairs)


def validate(report):
    fail_unless(type(report) is dict and set(report) == METADATA, "Unexpected report keys")
    fail_unless(type(report["format"]) is int and report["format"] == 1 and report["tornado"] == "8.3.1", "Wrong version")
    fail_unless(report["backend"] in ("CUDA", "METAL", "HIP", "OPENCL"), "Unknown backend")
    fail_unless(type(report["cpuThreads"]) is int and 1 <= report["cpuThreads"] <= 65536, "Invalid CPU count")
    for name in ("jdk", "gpu", "os", "arch"):
        value = report[name]
        fail_unless(isinstance(value, str) and re.fullmatch(r"[\w .()+,®™:/-]{1,120}", value)
                    and value.strip(), "Invalid " + name)
    fail_unless(re.fullmatch(r"25([.+-][\w.-]+)?", report["jdk"]), "Use JDK 25 for format 1")
    fail_unless(type(report["results"]) is list and len(report["results"]) == len(EXPECTED), "Missing workloads")
    for sample, (name, (size, checksum)) in zip(report["results"], EXPECTED.items()):
        fail_unless(type(sample) is dict and set(sample) == MEASUREMENTS, "Unexpected measurement keys")
        fail_unless(sample["workload"] == name and type(sample["outputs"]) is int and sample["outputs"] == size
                    and type(sample["checksum"]) is int and sample["checksum"] == checksum, "Invalid output for " + name)
        for key in ("cpuNs", "gpuNs"):
            times = sample[key]
            fail_unless(type(times) is list and len(times) == 7 and all(type(x) is int and 0 < x <= 600_000_000_000
                        for x in times), "Expected seven valid samples in " + key)
        for key in ("cpuFirstNs", "gpuFirstNs", "kernelNs", "transferNs"):
            minimum = 0 if key in ("kernelNs", "transferNs") else 1
            fail_unless(type(sample[key]) is int and minimum <= sample[key] <= 600_000_000_000, "Invalid " + key)
    return report


def load(path):
    fail_unless(path.is_file() and not path.is_symlink() and path.stat().st_size <= 16384, "Expected a small JSON file")
    return validate(json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique))


def render():
    lines = [
        "# TornadoVM GPU Challenge", "",
        "Run four Java kernels on your GPU and [check your results](README.md). "
        "Each table sorts by median GPU time including transfers. Lower is faster. "
        "The CPU column uses one Java thread. Compare rows within a workload. "
        "The first call includes compilation when required. Raw files contain every timed sample.", "",
    ]
    for group, heading in GROUPS.items():
        lines += ["## " + heading, ""]
        runs = []
        for path in sorted((ROOT / "results" / group).glob("*.json")):
            fail_unless(re.fullmatch(r"[a-z0-9-]+\.json", path.name), "Use a simple report name")
            runs.append((path.relative_to(ROOT), load(path)))
        if not runs:
            lines += ["No results yet.", ""]
            continue
        for i, name in enumerate(EXPECTED):
            lines += ["### " + name, "", "| GPU | Backend | First GPU (ms) | Warm GPU (ms) | Warm Java (ms) | Raw |",
                      "|---|---|---:|---:|---:|---|"]
            for path, report in sorted(runs, key=lambda pair: statistics.median(pair[1]["results"][i]["gpuNs"])):
                row = report["results"][i]
                lines.append(f'| {report["gpu"]} | {report["backend"]} | {row["gpuFirstNs"]/1e6:.3f} '
                             f'| {statistics.median(row["gpuNs"])/1e6:.3f} | {statistics.median(row["cpuNs"])/1e6:.3f} '
                             f'| [JSON]({path.as_posix()}) |')
            lines.append("")
    return "\n".join(lines)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["check", "build", "verify"])
    parser.add_argument("files", nargs="*", type=Path)
    args = parser.parse_args()
    try:
        if args.action == "check":
            if not args.files:
                parser.error("Specify a report to check")
            for path in args.files:
                load(path)
                print("Valid format and output checksums:", path)
        else:
            if args.files:
                parser.error("Only check takes files")
            board = ROOT / "LEADERBOARD.md"
            content = render()
            if args.action == "build":
                board.write_text(content, encoding="utf-8")
            else:
                fail_unless(board.read_text(encoding="utf-8") == content, "Regenerate the leaderboard")
    except (OSError, ValueError, RecursionError) as error:
        parser.error(str(error))
