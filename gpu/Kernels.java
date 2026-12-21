// SPDX-License-Identifier: Apache-2.0
import uk.ac.manchester.tornado.api.annotations.Parallel;
import uk.ac.manchester.tornado.api.types.arrays.IntArray;

/** Deterministic integer workloads. The host calls exactly the same methods as the GPU. */
final class Kernels {
    static final int WIDTH = 1024;
    static final int HEIGHT = 768;
    static final int N = 384;
    static final int DIMENSIONS = 256;
    static final int STEPS = 128;

    // A 7x7 box blur on an image with a three-pixel halo.
    static void blur(IntArray pixels, IntArray result) {
        for (@Parallel int y = 0; y < HEIGHT; y++) {
            for (@Parallel int x = 0; x < WIDTH; x++) {
                int sum = 0;
                for (int dy = 0; dy < 7; dy++) {
                    for (int dx = 0; dx < 7; dx++) {
                        sum += pixels.get((y + dy) * (WIDTH + 6) + x + dx);
                    }
                }
                result.set(y * WIDTH + x, sum / 49);
            }
        }
    }

    // Two square matrices, stored consecutively in one array.
    static void matmul(IntArray ab, IntArray result) {
        for (@Parallel int i = 0; i < N; i++) {
            for (@Parallel int j = 0; j < N; j++) {
                int sum = 0;
                for (int k = 0; k < N; k++) {
                    sum += ab.get(i * N + k) * ab.get(N * N + k * N + j);
                }
                result.set(i * N + j, sum);
            }
        }
    }

    // Maximum inner product search. Row zero is the query.
    static void similarity(IntArray vectors, IntArray result) {
        for (@Parallel int i = 0; i < result.getSize(); i++) {
            int dot = 0;
            for (int d = 0; d < DIMENSIONS; d++) {
                dot += vectors.get(d) * vectors.get((i + 1) * DIMENSIONS + d);
            }
            result.set(i, dot);
        }
    }

    // Monte Carlo estimate of pi. Independent xorshift32 streams, 15-bit coordinates.
    static void monteCarlo(IntArray seeds, IntArray hits) {
        for (@Parallel int i = 0; i < seeds.getSize(); i++) {
            int state = seeds.get(i);
            int count = 0;
            for (int k = 0; k < STEPS; k++) {
                state ^= state << 13;
                state ^= state >>> 17;
                state ^= state << 5;
                int x = state & 32767;
                int y = (state >>> 16) & 32767;
                if (x * x + y * y < 1073741824) {
                    count++;
                }
            }
            hits.set(i, count);
        }
    }

    // Fixed point keeps boundary pixels identical across different float implementations.
    static void mandelbrot(IntArray columns, IntArray result) {
        for (@Parallel int y = 0; y < HEIGHT; y++) {
            for (@Parallel int x = 0; x < WIDTH; x++) {
                int a = 0;
                int b = 0;
                int iterations = 0;
                int cx = columns.get(x);
                int cy = (y - HEIGHT / 2) * 13;
                while (iterations < STEPS && a * a + b * b <= 4 * 4096 * 4096) {
                    int next = ((a * a - b * b) >> 12) + cx;
                    b = ((a * b) >> 11) + cy;
                    a = next;
                    iterations++;
                }
                result.set(y * WIDTH + x, iterations);
            }
        }
    }
}
