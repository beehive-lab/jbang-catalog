# Run the pixel check as a GraalVM native executable

[FirstGpu.java](starter/src/main/java/FirstGpu.java) inverts 1,048,576 pixels on a GPU and checks each one on the host. GraalVM builds the host program ahead of time. TornadoVM reads the kernel bytecode from the executable and generates CUDA source when the program runs. The NVIDIA driver and NVRTC must still be available.

## Build from the catalog root

This recipe uses Linux x86-64, GraalVM Community for JDK 25 with Native Image and its [build prerequisites](https://www.graalvm.org/latest/reference-manual/native-image/), a working NVIDIA GPU and [TornadoVM 8.3.1, jdk22plus CUDA](https://github.com/beehive-lab/TornadoVM/releases/download/v8.3.1/tornadovm-8.3.1-jdk22plus-cuda-linux-amd64.tar.gz). The SDK archive's SHA-256 is `1984386b4921ab9242546e363d5211fed8f13eeaf31e8bc668415ff4d5479f64`. Set `GRAALVM_HOME` and `TORNADOVM_HOME` to the two unpacked installations. Use absolute paths.

```bash
export JAVA_HOME="$GRAALVM_HOME"
export PATH="$JAVA_HOME/bin:$TORNADOVM_HOME/bin:$PATH"
catalog=$PWD
build=$(mktemp -d)
cp gpu/starter/src/main/java/FirstGpu.java "$build/"
cd "$build"
mkdir classes
javac --module-path "$TORNADOVM_HOME/share/java/tornado" \
  --add-modules tornado.api -d classes FirstGpu.java
jar --create --file first-gpu.jar -C classes .
tornado-native-image -cp first-gpu.jar -o first-gpu FirstGpu
./first-gpu -Dtornado.recover.bailout=false -Dtornado.print.kernel=true
```

The wrapper runs the program with GraalVM's [tracing agent](https://www.graalvm.org/latest/reference-manual/native-image/metadata/AutomaticMetadataCollection/) before building. Check that **both** the tracing run and the native executable print `PASS`. A successful image build alone can hide a failed trace. The generated `first-gpu.native-config/reachability-metadata.json` includes `FirstGpu.class` as a resource, reflection metadata and foreign downcalls. Trace each path your own application needs.

```text
extern "C" __global__ void FirstGpu_invert(…)
…
PASS   1048576 pixels   NVIDIA GeForce RTX 4090   CUDA
```

To check deployment, copy just the executable into an empty directory. This command assumes the system loader can find CUDA and NVRTC without `LD_LIBRARY_PATH`.

```bash
deploy=$(mktemp -d)
cp first-gpu "$deploy/"
(cd "$deploy" && env -i PATH=/nonexistent HOME="$deploy" ./first-gpu \
  -Dtornado.recover.bailout=false -Dtornado.print.kernel=true)
```

On the test host this printed the kernel and passed. A separate `strace -f -e trace=openat,execve` run showed the process opening `libcuda.so.1` and `libnvrtc.so`. It did not open a JVM library, JAR or external `FirstGpu.class`.

## What does a fresh process cost?

From the build directory, with the environment above, run `python3 "$catalog/tests/process-time.py"`. The [script](../tests/process-time.py) checks both outputs, discards the first pair, then alternates launch order across ten pairs. Each process includes device setup, compilation, transfers, one kernel, validation and exit. The OS and CUDA caches can be warm. Build time and the tracing run are excluded.

| Host | Median elapsed | Range |
|---|---:|---:|
| GraalVM JVM, same JAR | 521.6 ms | 515.2–530.1 ms |
| Native Image, 32,049,416 bytes | 278.9 ms | 268.2–282.3 ms |

[All ten pairs](process-time.csv) were measured on one Linux i9-13900K with an RTX 4090, NVIDIA driver 610.57.04, CUDA Toolkit 12.6 and GraalVM CE 25.0.2+10.1. These numbers describe single invocations of this example. A long-lived service amortizes startup and should measure its steady state separately.
