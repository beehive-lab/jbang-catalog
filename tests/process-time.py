"""Measure whole-process latency for the FirstGpu native image example on CUDA."""

import csv
import os
from pathlib import Path
import statistics
import subprocess
import sys
import time


def main():
    graal = Path(os.environ["GRAALVM_HOME"])
    sdk = Path(os.environ["TORNADOVM_HOME"])
    drivers = "tornado.runtime,tornado.drivers.common,tornado.drivers.cuda"
    flag = "-Dtornado.recover.bailout=false"
    commands = {
        "jvm": [
            graal / "bin/java",
            "--enable-native-access=ALL-UNNAMED," + drivers,
            "-p",
            sdk / "share/java/tornado",
            "--add-modules",
            "jdk.unsupported,java.management,jdk.management," + drivers,
            flag,
            "-cp",
            "first-gpu.jar",
            "FirstGpu",
        ],
        "native": ["./first-gpu", flag],
    }
    output = csv.writer(sys.stdout, lineterminator="\n")
    output.writerow(["pair", "first", "jvm_ms", "native_ms"])
    results = {name: [] for name in commands}
    expected = None
    for pair in range(11):
        order = list(commands) if pair % 2 else list(reversed(commands))
        elapsed = {}
        for name in order:
            start = time.perf_counter_ns()
            run = subprocess.run(
                commands[name], stdout=subprocess.PIPE, text=True, check=True
            )
            elapsed[name] = (time.perf_counter_ns() - start) / 1e6
            line = run.stdout.strip()
            if not line.startswith("PASS   1048576 pixels   ") or not line.endswith(
                "   CUDA"
            ):
                raise RuntimeError(f"Unexpected {name} result: {line!r}")
            if expected is None:
                expected = line
                print(expected, file=sys.stderr)
            if line != expected:
                raise RuntimeError(f"Results differ: {expected!r} vs {line!r}")
        if pair == 0:
            continue  # One untimed pair for file and driver caches.
        for name, value in elapsed.items():
            results[name].append(value)
        output.writerow([pair, order[0], *(f"{elapsed[k]:.3f}" for k in commands)])
    for name, values in results.items():
        print(f"{name} median {statistics.median(values):.3f} ms", file=sys.stderr)


if __name__ == "__main__":
    main()
