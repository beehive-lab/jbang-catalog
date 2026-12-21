//JAVA 25
//SOURCES Kernels.java
//DEPS io.github.beehive-lab:tornado-api:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tc-runtime:8.3.1-jdk22plus
// SPDX-License-Identifier: Apache-2.0
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import uk.ac.manchester.tornado.api.types.arrays.IntArray;
import uk.ac.manchester.tornado.tc.runtime.tools.Tc;

/** Show the GPU source for a demo method without loading a GPU driver. */
public class Emit {
    static final List<String> TARGETS = List.of("cuda", "opencl", "metal", "hip");
    static final List<String> METHODS = List.of("blur", "matmul", "similarity", "monteCarlo", "mandelbrot");

    private static String location(Class<?> cls) throws Exception {
        return Path.of(cls.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
    }

    public static void main(String[] args) throws Exception {
        String target = args.length > 0 ? args[0] : "cuda";
        String method = args.length > 1 ? args[1] : "blur";
        if (target.equals("--help")) {
            System.out.println("Usage: emit [cuda|opencl|metal|hip] [blur|matmul|similarity|monteCarlo|mandelbrot]");
            System.out.println("Defaults to CUDA and blur. Prints GPU source without executing it.");
            return;
        }
        if (args.length > 2 || !TARGETS.contains(target) || !METHODS.contains(method)) {
            System.err.println("Choose a target from " + TARGETS + " and a method from " + METHODS);
            System.exit(2);
        }
        var path = location(Kernels.class) + File.pathSeparator + location(IntArray.class);
        Tc.main(new String[]{"emit", "--target", target, "--cp", path, "Kernels", method});
    }
}
