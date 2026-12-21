#!/usr/bin/env bash
# Checks source generation only. JBang and JDK 25 are enough.
set -eu
cd "$(dirname "$0")/.."
unset TORNADOVM_HOME TORNADO_SDK
export CUDA_VISIBLE_DEVICES="" HIP_VISIBLE_DEVICES="" OCL_ICD_VENDORS=/nonexistent
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
for target in cuda opencl metal hip; do
    case $target in
        cuda)   signature='extern "C" __global__ void'; extra='blockIdx.' ;;
        opencl) signature='__kernel void'; extra='get_global_id(' ;;
        hip)    signature='extern "C" __global__ void'; extra='tc_isnan(' ;;
        metal)  signature='kernel void'; extra='thread_position_in_grid' ;;
    esac
    for method in blur matmul similarity monteCarlo mandelbrot; do
        jbang run emit "$target" "$method" > "$scratch/source"
        grep -Fq "$signature Kernels_$method(" "$scratch/source"
        grep -Fq "$extra" "$scratch/source"
        echo "PASS $target $method"
    done
done
jbang run emit > "$scratch/default"
grep -Fq '__global__ void Kernels_blur(' "$scratch/default"
jbang run emit --help > "$scratch/help"
grep -Fq 'Usage: emit' "$scratch/help"
reject() {
    if jbang run emit "$@" >"$scratch/stdout" 2>"$scratch/stderr"; then
        echo "Expected invalid arguments to fail: $*" >&2
        exit 1
    fi
    grep -Fq 'Choose a target' "$scratch/stderr"
    test ! -s "$scratch/stdout"
}
reject bogus
reject metal invalid
reject opencl blur extra
