//JAVA 25
//DEPS io.github.beehive-lab:tornado-runtime:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-drivers-cuda:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-drivers-opencl:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-drivers-metal:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-drivers-hip:8.3.1-jdk22plus
//JAVA_OPTIONS --enable-native-access=ALL-UNNAMED -Dtornado.recover.bailout=false
// SPDX-License-Identifier: Apache-2.0
import uk.ac.manchester.tornado.api.TaskGraph;
import uk.ac.manchester.tornado.api.TornadoExecutionPlan;
import uk.ac.manchester.tornado.api.annotations.Parallel;
import uk.ac.manchester.tornado.api.common.TornadoDevice;
import uk.ac.manchester.tornado.api.enums.DataTransferMode;
import uk.ac.manchester.tornado.api.enums.TornadoDeviceType;
import uk.ac.manchester.tornado.api.runtime.TornadoRuntimeProvider;
import uk.ac.manchester.tornado.api.types.arrays.IntArray;

public class FirstGpu {
    static void invert(IntArray pixels, IntArray output) {
        for (@Parallel int i = 0; i < pixels.getSize(); i++) {
            output.set(i, 255 - pixels.get(i));
        }
    }

    static TornadoDevice findGpu() {
        var runtime = TornadoRuntimeProvider.getTornadoRuntime();
        for (int i = 0; i < runtime.getNumBackends(); i++) {
            for (var device : runtime.getBackend(i).getAllDevices()) {
                if (device.getDeviceType() == TornadoDeviceType.GPU) {
                    return device;
                }
            }
        }
        throw new IllegalStateException("No GPU found. Check the vendor driver and GPU access.");
    }

    public static void main(String[] args) throws Exception {
        var device = findGpu();
        var pixels = new IntArray(1024 * 1024);
        var output = new IntArray(pixels.getSize());
        for (int i = 0; i < pixels.getSize(); i++) {
            pixels.set(i, i % 256);
        }
        var graph = new TaskGraph("image")
                .transferToDevice(DataTransferMode.EVERY_EXECUTION, pixels)
                .task("invert", FirstGpu::invert, pixels, output)
                .transferToHost(DataTransferMode.EVERY_EXECUTION, output);
        try (var plan = new TornadoExecutionPlan(graph.snapshot()).withDevice(device)) {
            plan.execute();
        }
        for (int i = 0; i < pixels.getSize(); i++) {
            if (output.get(i) != 255 - (i % 256)) {
                throw new AssertionError("Mismatch at pixel " + i);
            }
        }
        System.out.printf("PASS   %d pixels   %s   %s%n", pixels.getSize(),
                device.getPhysicalDevice().getDeviceName(), device.getTornadoVMBackend());
    }
}
