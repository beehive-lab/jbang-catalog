# How does your GPU handle four Java loops?

[Leaderboard and raw timings](LEADERBOARD.md) · [Kernels](../gpu/Kernels.java) · [Runner](../gpu/TornadoDemo.java)

From a checkout of this catalog, use JBang and a GPU driver. The first run fetches a JDK if needed and downloads dependencies from Maven Central.

```bash
jbang run doctor
jbang run benchmark --output result.json
python3 challenge/board.py check result.json
```

To compare two GPUs, pick the backend and GPU number printed by `doctor` and choose a different filename for each run. For example, `jbang run benchmark --backend opencl --device 1 --output second.json`. Device numbers count GPUs within each backend. An unavailable device fails the run.

## What counts as a run

Version 1 uses JDK 25, TornadoVM 8.3.1 and the checked-in shapes. The Java reference and the GPU run the same method with deterministic integer inputs. Each run compares every element. A mismatch, compilation error or missing GPU stops the benchmark. Sequential fallback is disabled.

| Workload | Fixed input |
|---|---|
| Image blur | 1024 × 768 output, 7 × 7 filter on a padded grayscale image |
| Matrix multiplication | Two 384 × 384 integer matrices, simple three-loop implementation |
| Vector similarity | 32,768 dot products against one 256-element query |
| Monte Carlo | 65,536 xorshift streams with 128 points each, counting hits in a quarter circle |

The first call is timed separately for each method and plan, after device discovery and graph construction. It may reuse driver caches. Warm numbers are the median of seven wall-clock samples after 16 additional warm-ups. Each pair runs Java first, then GPU with host-to-device and device-to-host transfers. Array setup, result checks, process startup and file I/O are outside the timers. Kernel and transfer counters come from an extra profiled execution. A zero counter may mean a driver did not report it. The raw file uses nanoseconds.

Use these times to understand launch and transfer costs. The Java baseline is single-threaded. Optimized CPU libraries, vector APIs and tuned GPU libraries may behave very differently. The three project measurements come from one Linux i9-13900K host on JDK 25.0.2, with an RTX 4090 (driver 610.57.04, CUDA 12.6) and Intel UHD 770. NVIDIA appears twice because it ran both backends.

## Optional sharing

The benchmark has no submission code. Open the JSON before sharing it. It contains the GPU name, backend, OS family, architecture, logical CPU count, software versions, timings and result checksums. It excludes usernames, hostnames, paths, device IDs and timestamps. Posting to GitHub is public and associates your GitHub account with your post.

To participate, attach the JSON in the [TornadoVM GPU Challenge discussion](https://github.com/beehive-lab/TornadoVM/discussions/1478) or submit it under `challenge/results/community/` as a pull request with a lower-case, hyphenated filename. Include CPU model, driver version, power mode and anything unusual in the description. Leave private identifiers out. Anyone can inspect the JSON without running contributed code.

Maintainers review metadata and checksums with `python3 challenge/board.py check FILE` and regenerate the table with `python3 challenge/board.py build`. Format checks cannot prove a reported time. Keep submissions in the community section until a second person reproduces the same workload on equivalent hardware, shares raw samples and documents the environment and review link. Record those reruns separately under `results/verified/`. Project measurements stay in `results/reference/`.

For a consistency check run `python3 -m unittest discover -s challenge` and `python3 challenge/board.py verify`.

## A visual correctness check

`jbang run mandelbrot` compares the escape count of all 786,432 pixels to Java before writing a PNG. The fixed-point loop returned the same image on the three project configurations. It is separate from the timed challenge.

![Mandelbrot set rendered by the Java GPU kernel](mandelbrot.png)
