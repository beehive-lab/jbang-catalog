//JAVA 25
//SOURCES Kernels.java
//DEPS io.github.beehive-lab:tornado-runtime:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-drivers-cuda:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-drivers-metal:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-drivers-hip:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-drivers-opencl:8.3.1-jdk22plus
//DEPS com.google.code.gson:gson:2.13.2
//JAVA_OPTIONS --enable-native-access=ALL-UNNAMED -Dtornado.recover.bailout=false
// SPDX-License-Identifier: Apache-2.0

import com.google.gson.GsonBuilder;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import javax.imageio.ImageIO;
import uk.ac.manchester.tornado.api.TaskGraph;
import uk.ac.manchester.tornado.api.TornadoExecutionPlan;
import uk.ac.manchester.tornado.api.common.TornadoDevice;
import uk.ac.manchester.tornado.api.common.TornadoFunctions.Task2;
import uk.ac.manchester.tornado.api.enums.DataTransferMode;
import uk.ac.manchester.tornado.api.enums.ProfilerMode;
import uk.ac.manchester.tornado.api.enums.TornadoDeviceType;
import uk.ac.manchester.tornado.api.runtime.TornadoRuntimeProvider;
import uk.ac.manchester.tornado.api.types.arrays.IntArray;
import uk.ac.manchester.tornado.drivers.cuda.ffm.NVRTCAPI;

public class TornadoDemo {
    static final String VERSION = "8.3.1";
    static final List<String> BACKENDS = List.of("cuda", "metal", "hip", "opencl");
    static final int WARMUPS = 16;
    static final int RUNS = 7;
    record Work(String name, int inputs, int outputs, Task2<IntArray, IntArray> kernel) {}
    record Timing(String workload, int outputs, int checksum, long cpuFirstNs, long gpuFirstNs,
                  long[] cpuNs, long[] gpuNs, long kernelNs, long transferNs) {}
    record Report(int format, String tornado, String jdk, String os, String arch, int cpuThreads,
                  String backend, String gpu, List<Timing> results) {}
    record Options(String command, String backend, int device, Path output) {}

    static Options parse(String[] args) {
        String command = System.getProperty("gpudemo.command", "demo");
        int i = 0;
        if (args.length > 0 && !args[0].startsWith("-")) {
            command = args[i++];
        }
        if (!List.of("doctor", "demo", "mandelbrot", "benchmark").contains(command)) {
            throw new IllegalArgumentException("Unknown command " + command);
        }
        String backend = null;
        int device = 0;
        Path output = null;
        while (i < args.length) {
            String flag = args[i++];
            if (i == args.length || args[i].startsWith("--")) {
                throw new IllegalArgumentException("Missing value for " + flag);
            }
            String value = args[i++];
            switch (flag) {
                case "--backend" -> {
                    backend = value.toLowerCase(Locale.ROOT);
                    if (!BACKENDS.contains(backend)) {
                        throw new IllegalArgumentException("Choose a backend from " + BACKENDS);
                    }
                }
                case "--device" -> {
                    device = Integer.parseInt(value);
                    if (device < 0) {
                        throw new IllegalArgumentException("GPU indexes start at 0");
                    }
                }
                case "--output" -> output = Path.of(value);
                default -> throw new IllegalArgumentException("Unknown option " + flag);
            }
        }
        if (output != null && !command.equals("mandelbrot") && !command.equals("benchmark")) {
            throw new IllegalArgumentException("--output requires benchmark or mandelbrot");
        }
        if (command.equals("mandelbrot") && output == null) {
            output = Path.of("mandelbrot.png");
        }
        if (output != null && Files.exists(output)) {
            throw new IllegalArgumentException("Refusing to replace " + output + ". Choose another --output.");
        }
        return new Options(command, backend, device, output);
    }

    static TornadoDevice select(Options opt) {
        boolean doctor = opt.command.equals("doctor");
        // 8.3.1 does not include HIP in the enabled.backends option validator.
        if (opt.backend != null && !opt.backend.equals("hip")) {
            System.setProperty("tornado.enabled.backends", opt.backend);
        }
        System.setProperty("tornado.recover.bailout", "false");
        var runtime = TornadoRuntimeProvider.getTornadoRuntime();
        TornadoDevice selected = null;
        for (String backend : BACKENDS) {
            for (int i = 0; i < runtime.getNumBackends(); i++) {
                var driver = runtime.getBackend(i);
                if (!runtime.getBackendType(i).name().equalsIgnoreCase(backend) || (opt.backend != null && !opt.backend.equals(backend))) {
                    continue;
                }
                // An installed NVIDIA display driver alone may expose devices without a compiler.
                if (backend.equals("cuda") && driver.getNumDevices() > 0 && !NVRTCAPI.isAvailable()) {
                    if (doctor || "cuda".equals(opt.backend)) {
                        System.err.println("  CUDA requires NVRTC. Install the CUDA toolkit or try --backend opencl.");
                    }
                    continue;
                }
                int gpu = 0;
                for (int j = 0; j < driver.getNumDevices(); j++) {
                    var device = driver.getDevice(j);
                    if (device.getDeviceType() != TornadoDeviceType.GPU) {
                        continue;
                    }
                    if (doctor) {
                        System.out.printf("  --backend %-6s --device %d   %s%n", backend, gpu, device.getPhysicalDevice().getDeviceName());
                    }
                    if (gpu++ == opt.device && selected == null) {
                        selected = device;
                        if (!doctor) {
                            return selected;
                        }
                    }
                }
                if (doctor && gpu == 0) {
                    System.out.printf("  %-6s   no GPU found%n", backend);
                }
            }
        }
        if (selected == null) {
            throw new IllegalStateException("No matching GPU. Check your device index and vendor driver. CUDA needs NVRTC, "
                    + "HIP needs ROCm, Metal needs Apple silicon and OpenCL needs a GPU ICD.");
        }
        return selected;
    }

    static List<Work> workloads(String command) {
        var blur = new Work("blur", (Kernels.WIDTH + 6) * (Kernels.HEIGHT + 6), Kernels.WIDTH * Kernels.HEIGHT, Kernels::blur);
        return switch (command) {
            case "demo" -> List.of(blur);
            case "mandelbrot" -> List.of(new Work("mandelbrot", Kernels.WIDTH, Kernels.WIDTH * Kernels.HEIGHT, Kernels::mandelbrot));
            case "benchmark" -> List.of(blur,
                    new Work("matmul", 2 * Kernels.N * Kernels.N, Kernels.N * Kernels.N, Kernels::matmul),
                    new Work("similarity", 32769 * Kernels.DIMENSIONS, 32768, Kernels::similarity),
                    new Work("monteCarlo", 65536, 65536, Kernels::monteCarlo));
            default -> throw new IllegalArgumentException("No workload for " + command);
        };
    }

    static IntArray input(Work work) {
        var data = new IntArray(work.inputs);
        var random = new Random(42);
        for (int i = 0; i < data.getSize(); i++) {
            data.set(i, switch (work.name) {
                case "mandelbrot" -> i * 13 - 9140;
                case "monteCarlo" -> random.nextInt() | 1;
                case "blur" -> random.nextInt(256);
                default -> random.nextInt(256) - 128;
            });
        }
        return data;
    }

    static void check(IntArray cpu, IntArray gpu) {
        for (int i = 0; i < cpu.getSize(); i++) {
            if (cpu.get(i) != gpu.get(i)) {
                throw new IllegalStateException("Mismatch at " + i + " (Java " + cpu.get(i) + ", GPU " + gpu.get(i) + ")");
            }
        }
    }

    static double medianMs(long[] times) {
        return Arrays.stream(times).sorted().toArray()[times.length / 2] / 1e6;
    }

    static Timing measure(Work work, TornadoDevice device, Path image) throws Exception {
        var data = input(work);
        var reference = new IntArray(work.outputs);
        var actual = new IntArray(work.outputs);
        var graph = new TaskGraph(work.name)
                .transferToDevice(DataTransferMode.EVERY_EXECUTION, data)
                .task("compute", work.kernel, data, actual)
                .transferToHost(DataTransferMode.EVERY_EXECUTION, actual);
        long[] cpu = new long[RUNS];
        long[] gpu = new long[RUNS];
        try (var plan = new TornadoExecutionPlan(graph.snapshot()).withDevice(device)) {
            long start = System.nanoTime();
            work.kernel.apply(data, reference);
            long firstCpu = System.nanoTime() - start;
            start = System.nanoTime();
            plan.execute();
            long firstGpu = System.nanoTime() - start;
            check(reference, actual);
            for (int i = -WARMUPS; i < RUNS; i++) {
                start = System.nanoTime();
                work.kernel.apply(data, reference);
                long host = System.nanoTime() - start;
                start = System.nanoTime();
                plan.execute();
                long elapsed = System.nanoTime() - start;
                check(reference, actual);
                if (i >= 0) {
                    cpu[i] = host;
                    gpu[i] = elapsed;
                }
            }
            // The extra profiled pass is never part of the wall-clock comparison.
            var profile = plan.withProfiler(ProfilerMode.SILENT).execute().getProfilerResult();
            check(reference, actual);
            long kernel = profile.getDeviceKernelTime();
            long transfer = profile.getDataTransfersTime();
            plan.withoutProfiler();
            if (image != null) {
                saveImage(actual, image);
            }
            return new Timing(work.name, work.outputs, Arrays.hashCode(actual.toHeapArray()), firstCpu, firstGpu,
                    cpu, gpu, kernel, transfer);
        }
    }

    static void saveImage(IntArray counts, Path file) throws IOException {
        var image = new BufferedImage(Kernels.WIDTH, Kernels.HEIGHT, BufferedImage.TYPE_INT_RGB);
        int[] palette = {0x080f27, 0x142e58, 0x175089, 0x1378af, 0x00afbf, 0x59d7c6, 0xffefb4, 0xffb567, 0xff784f, 0xb53b67, 0x561d59};
        for (int i = 0; i < counts.getSize(); i++) {
            int age = counts.get(i);
            int rgb = age == Kernels.STEPS ? 0x080f20 : palette[(age - 1) % palette.length];
            image.setRGB(i % Kernels.WIDTH, i / Kernels.WIDTH, rgb);
        }
        try (var stream = Files.newOutputStream(file, StandardOpenOption.CREATE_NEW)) {
            ImageIO.write(image, "png", stream);
        }
        System.out.println("Saved " + file);
    }

    static void run(Options opt) throws Exception {
        System.out.printf("TornadoVM %s   |   Java %s   |   %s %s%n", VERSION, System.getProperty("java.version"),
                System.getProperty("os.name"), System.getProperty("os.arch"));
        var device = select(opt);
        String backend = device.getTornadoVMBackend().name();
        String name = device.getPhysicalDevice().getDeviceName().strip();
        System.out.printf("%s   |   %s%n", name, backend);
        if (opt.command.equals("doctor")) {
            System.out.println("GPU detected. Run demo to verify kernel execution.");
            return;
        }
        var timings = new ArrayList<Timing>();
        System.out.println("Single-thread Java vs GPU including transfers. Median of " + RUNS + " warm runs.");
        for (var work : workloads(opt.command)) {
            Timing t = measure(work, device, opt.command.equals("mandelbrot") ? opt.output : null);
            timings.add(t);
            double host = medianMs(t.cpuNs);
            double gpu = medianMs(t.gpuNs);
            System.out.printf(Locale.ROOT, "%-11s  Java %8.3f ms   GPU %8.3f ms   %6.2fx   PASS (%d values)%n",
                    t.workload, host, gpu, host / gpu, t.outputs);
            System.out.printf(Locale.ROOT, "             First call   Java %.2f ms   GPU %.2f ms%n", t.cpuFirstNs / 1e6, t.gpuFirstNs / 1e6);
        }
        if (opt.command.equals("benchmark") && opt.output != null) {
            var report = new Report(1, VERSION, System.getProperty("java.version"), System.getProperty("os.name"),
                    System.getProperty("os.arch"), Runtime.getRuntime().availableProcessors(), backend, name, timings);
            Files.writeString(opt.output, new GsonBuilder().setPrettyPrinting().create().toJson(report) + System.lineSeparator(),
                    StandardOpenOption.CREATE_NEW);
            System.out.println("Saved " + opt.output + " locally. Nothing was uploaded.");
        }
    }

    public static void main(String[] args) {
        if (List.of(args).contains("--help")) {
            System.out.println("TornadoDemo.java [demo|doctor|benchmark|mandelbrot] [--backend cuda|opencl|hip|metal] [--device N]");
            System.out.println("Optional --output FILE saves benchmark JSON or names the Mandelbrot PNG.");
            return;
        }
        try {
            run(parse(args));
        } catch (Exception | LinkageError e) {
            System.err.println("TornadoVM could not complete the run. " + e);
            if (e.getCause() != null) {
                System.err.println(e.getCause());
            }
            System.err.println("Use doctor to list GPUs, or --help for options.");
            if (Boolean.getBoolean("demo.debug")) {
                e.printStackTrace();
            }
            System.exit(1);
        }
    }
}
