# Run Java on your GPU with JBang

Try [TornadoVM](https://github.com/beehive-lab/TornadoVM) without installing its SDK. The demo runs a 7 × 7 blur and checks every one of the 786,432 output pixels against single-thread Java.

```bash
jbang demo@beehive-lab
```

For the [pinned challenge version](https://github.com/beehive-lab/TornadoVM/discussions/1478), run `jbang demo@beehive-lab/jbang-catalog/f0cecca32098b257448870510f16ae3728b2c4b5`. This also works while the short names await catalog review.

To run the blur you need [JBang](https://www.jbang.dev/download/), network access on first use and a GPU runtime. JBang selects JDK 25 and downloads TornadoVM from Maven Central. Inspect the source before trusting a remote script. In a clone of this catalog, use `jbang run demo` or `jbang run doctor` to test local changes.

| Command | What you get |
|---|---|
| `jbang emit@beehive-lab metal blur` | Generated GPU source, no GPU required |
| `jbang doctor@beehive-lab` | Visible GPUs and device indexes |
| `jbang demo@beehive-lab` | CPU and GPU times including transfers, plus a correctness check |
| `jbang mandelbrot@beehive-lab` | An exact pixel check and a new `mandelbrot.png` |
| `jbang benchmark@beehive-lab --output result.json` | Four workloads for the [GPU Challenge](challenge/README.md) |
| `jbang starter@beehive-lab my-gpu-app` | A [Maven project](gpu/starter) you can edit. Run `mvn -q compile exec:exec` inside it with JDK 25 |
| `jbang jitllm@beehive-lab -m model.gguf -p "Hello!"` | [Local LLM inference](https://github.com/beehive-lab/jitllm/discussions/373) with your GGUF file and JDK 22+ |
| `jbang gpullama3@beehive-lab` | Earlier name for the same jitLLM script |

## See what the Java loop becomes

No GPU or TornadoVM SDK is needed for source generation. Try the pinned version with `jbang emit@beehive-lab/jbang-catalog/f24c5937615e84f562cb38a59fa93152e268d59a opencl blur`. In a clone of the catalog, try the same [Java blur](gpu/Kernels.java) on two targets.

```bash
jbang run emit cuda blur
jbang run emit opencl blur
```

Compare how the two kernels compute the pixel index. CUDA uses `blockIdx` and `threadIdx`, while OpenCL uses `get_global_id`. Choose `cuda`, `opencl`, `metal` or `hip` and one of `blur`, `matmul`, `similarity`, `monteCarlo` or `mandelbrot`. The [compiler script](gpu/Emit.java) emits source to stdout and diagnostics to stderr. This checks code generation only. To check the results on a GPU, use the demo or benchmark.

For a host without a JDK at deployment time, [build the pixel check as a GraalVM native executable](gpu/NATIVE_IMAGE.md). The CUDA driver and NVRTC are still required.

## Pick a device

The GPU demos try CUDA (NVIDIA driver and NVRTC from the CUDA Toolkit), Metal (Apple silicon), HIP (experimental, Linux with ROCm) and OpenCL (GPU vendor ICD), in that order. Use `--backend opencl --device 0` to select a GPU explicitly. Device numbers are per backend. Use `--help` for options. The separate jitLLM alias accepts `--cuda`, `--metal` or `--opencl`.

The demo checks the whole output and will fail if the GPU cannot run the kernel. If discovery succeeds but compilation fails, check your GPU toolkit and try another backend listed by `doctor`. Timings include transfers. First calls can take longer than a CPU run, especially for small inputs.

[Read the Java loops](gpu/Kernels.java) · [Compare GPU runs](challenge/LEADERBOARD.md) · [Try the standalone script](gpu/starter/src/main/java/FirstGpu.java)

## Test locally

```bash
tests/emit.sh                   # five Java methods for each of four targets
tests/smoke.sh --no-gpu          # CLI errors and Maven compilation
tests/smoke.sh --backend cuda    # also run the examples and check the report
python3 -m unittest discover -s challenge
python3 challenge/board.py verify
```

Use JDK 25, JBang, Maven, Bash and Python 3.9+. The demos never upload measurements.
