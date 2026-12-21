#!/usr/bin/env bash
# Hardware checks require a GPU, JDK 25, JBang, Maven and Python 3.
set -eu
cd "$(dirname "$0")/.."
unset TORNADOVM_HOME TORNADO_SDK
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
reject() {
    if "$@" >"$scratch/error" 2>&1; then
        echo "Expected a nonzero exit from $*" >&2
        exit 1
    fi
    if grep -q 'PASS' "$scratch/error"; then
        cat "$scratch/error" >&2
        exit 1
    fi
}
reject jbang run demo --backend unavailable
reject jbang run demo --device -1
reject jbang run benchmark --output
reject jbang run demo --output "$scratch/test"
reject jbang run starter "$scratch"
jbang run starter "$scratch/demo"
cmp gpu/starter/pom.xml "$scratch/demo/pom.xml"
cmp gpu/starter/src/main/java/FirstGpu.java "$scratch/demo/src/main/java/FirstGpu.java"
if [ "${1:-}" = "--no-gpu" ]; then
    (cd "$scratch/demo" && mvn -q compile)
    exit 0
fi
jbang run doctor
jbang run demo "$@"
jbang run benchmark "$@" --output "$scratch/run.json"
python3 challenge/board.py check "$scratch/run.json"
reject jbang run benchmark --output "$scratch/run.json"
jbang run mandelbrot "$@" --output "$scratch/image.png"
python3 - "$scratch/image.png" <<'PY'
from pathlib import Path
import struct, sys
data = Path(sys.argv[1]).read_bytes()
assert data.startswith(b'\x89PNG\r\n\x1a\n')
assert struct.unpack('>II', data[16:24]) == (1024, 768)
PY
reject jbang run mandelbrot --output "$scratch/image.png"
reject jbang run demo --device 99999
(cd "$scratch/demo" && mvn -q compile exec:exec)
