# TornadoVM GPU Challenge

Run four Java kernels on your GPU and [check your results](README.md). Each table sorts by median GPU time including transfers. Lower is faster. The CPU column uses one Java thread. Compare rows within a workload. The first call includes compilation when required. Raw files contain every timed sample.

## Project runs

### blur

| GPU | Backend | First GPU (ms) | Warm GPU (ms) | Warm Java (ms) | Raw |
|---|---|---:|---:|---:|---|
| NVIDIA GeForce RTX 4090 | CUDA | 206.887 | 0.413 | 8.079 | [JSON](results/reference/rtx4090-cuda.json) |
| NVIDIA GeForce RTX 4090 | OPENCL | 131.716 | 0.942 | 8.158 | [JSON](results/reference/rtx4090-opencl.json) |
| Intel(R) UHD Graphics 770 | OPENCL | 122.073 | 2.219 | 8.331 | [JSON](results/reference/uhd770-opencl.json) |

### matmul

| GPU | Backend | First GPU (ms) | Warm GPU (ms) | Warm Java (ms) | Raw |
|---|---|---:|---:|---:|---|
| NVIDIA GeForce RTX 4090 | CUDA | 11.564 | 0.177 | 31.419 | [JSON](results/reference/rtx4090-cuda.json) |
| NVIDIA GeForce RTX 4090 | OPENCL | 19.566 | 0.459 | 33.774 | [JSON](results/reference/rtx4090-opencl.json) |
| Intel(R) UHD Graphics 770 | OPENCL | 12.506 | 3.411 | 33.738 | [JSON](results/reference/uhd770-opencl.json) |

### similarity

| GPU | Backend | First GPU (ms) | Warm GPU (ms) | Warm Java (ms) | Raw |
|---|---|---:|---:|---:|---|
| NVIDIA GeForce RTX 4090 | CUDA | 8.596 | 1.846 | 4.105 | [JSON](results/reference/rtx4090-cuda.json) |
| NVIDIA GeForce RTX 4090 | OPENCL | 6.375 | 2.351 | 4.025 | [JSON](results/reference/rtx4090-opencl.json) |
| Intel(R) UHD Graphics 770 | OPENCL | 11.670 | 3.345 | 4.360 | [JSON](results/reference/uhd770-opencl.json) |

### monteCarlo

| GPU | Backend | First GPU (ms) | Warm GPU (ms) | Warm Java (ms) | Raw |
|---|---|---:|---:|---:|---|
| NVIDIA GeForce RTX 4090 | CUDA | 8.317 | 0.105 | 11.448 | [JSON](results/reference/rtx4090-cuda.json) |
| NVIDIA GeForce RTX 4090 | OPENCL | 15.026 | 0.266 | 11.402 | [JSON](results/reference/rtx4090-opencl.json) |
| Intel(R) UHD Graphics 770 | OPENCL | 7.022 | 0.914 | 11.465 | [JSON](results/reference/uhd770-opencl.json) |

## Independently reproduced runs

No results yet.

## Community reports

No results yet.
