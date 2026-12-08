/*
 * SIMD (Java Vector API, incubating) and intra-table multi-threading ceilings for the two
 * junction-tree kernels (issue #807). Not production code; needs JDK 16+ and
 * --add-modules jdk.incubator.vector. See tools/bench/README.md.
 *
 * Kernels, on one clique table of T float cells and a separator of S cells:
 *   gather-mul  : clique[i] *= ratio[map[i]]          (the "multiply the separator ratio in" step)
 *   scatter-sum : sep[map[i]] += clique[i]            (the marginalisation step, general index map)
 *   block-sum   : sep[j] = sum of a contiguous block  (marginalisation when the summed-out variables
 *                                                      are the fastest ones: a plain reduction)
 *   bcast-mul   : clique[j*L + l] *= ratio[j]         (multiplication when the separator variables
 *                                                      are the slowest ones: a broadcast)
 */

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ForkJoinPool;
import java.util.stream.IntStream;

import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.VectorOperators;
import jdk.incubator.vector.VectorSpecies;

public class VectorBench {
    static final VectorSpecies<Float> SP = FloatVector.SPECIES_PREFERRED;

    interface Task { void run(); }

    static double timeNsPerCall(Task t) {
        long start = System.nanoTime();
        long one = 0; int n = 0;
        while (n < 5 || (System.nanoTime() - start < 500_000_000L && n < 200_000)) {
            long a = System.nanoTime(); t.run(); one = System.nanoTime() - a; n++;
        }
        int inner = (int) Math.max(1, 20_000_000L / Math.max(1, one));
        double[] xs = new double[7];
        for (int r = 0; r < xs.length; r++) {
            long a = System.nanoTime();
            for (int k = 0; k < inner; k++) t.run();
            xs[r] = (System.nanoTime() - a) / (double) inner;
        }
        Arrays.sort(xs);
        return xs[xs.length / 2];
    }

    static void row(String kernel, String impl, int T, double ns) {
        System.out.printf(Locale.ROOT, "%s,%s,%d,%.4f,%.4f%n", kernel, impl, T, ns / 1e6, ns / T);
    }

    public static void main(String[] args) {
        System.out.println("# species=" + SP + " lanes=" + SP.length() + " cpus=" + Runtime.getRuntime().availableProcessors()
                + " java=" + System.getProperty("java.version"));
        System.out.println("kernel,impl,cells,median_ms,ns_per_cell");
        Random r = new Random(1);
        int threads = Runtime.getRuntime().availableProcessors();
        ForkJoinPool pool = new ForkJoinPool(threads);
        for (int T : new int[] {1 << 10, 1 << 14, 1 << 17, 1 << 20, 1 << 23}) {
            int nvars = Integer.numberOfTrailingZeros(T);
            int S = 1 << ((nvars + 1) / 2);   // separator over every other binary variable
            int L = T / S;
            float[] clique = new float[T];
            for (int i = 0; i < T; i++) clique[i] = r.nextFloat() + 0.5f;
            float[] ratio = new float[S];
            for (int j = 0; j < S; j++) ratio[j] = 1f;  // keep values bounded across repetitions
            float[] sep = new float[S];
            // general index map: separator = every other binary variable (interleaved, non-contiguous)
            int nv = Integer.numberOfTrailingZeros(T);
            int[] map = new int[T];
            for (int i = 0; i < T; i++) {
                int s = 0, bit = 0;
                for (int v = 0; v < nv; v += 2) { s |= ((i >> v) & 1) << bit; bit++; }
                map[i] = s;
            }
            // gather-mul
            row("gather-mul", "scalar", T, timeNsPerCall(() -> { for (int i = 0; i < T; i++) clique[i] *= ratio[map[i]]; }));
            row("gather-mul", "vector", T, timeNsPerCall(() -> {
                int i = 0, up = SP.loopBound(T);
                for (; i < up; i += SP.length()) {
                    FloatVector g = FloatVector.fromArray(SP, ratio, 0, map, i);
                    FloatVector.fromArray(SP, clique, i).mul(g).intoArray(clique, i);
                }
                for (; i < T; i++) clique[i] *= ratio[map[i]];
            }));
            row("gather-mul", "threads-" + threads, T, timeNsPerCall(() -> pool.submit(() ->
                    IntStream.range(0, threads).parallel().forEach(t -> {
                        int lo = (int) ((long) T * t / threads), hi = (int) ((long) T * (t + 1) / threads);
                        for (int i = lo; i < hi; i++) clique[i] *= ratio[map[i]];
                    })).join()));
            // scatter-sum
            row("scatter-sum", "scalar", T, timeNsPerCall(() -> {
                Arrays.fill(sep, 0f);
                for (int i = 0; i < T; i++) sep[map[i]] += clique[i];
            }));
            // block-sum (separator = slowest variables)
            row("block-sum", "scalar", T, timeNsPerCall(() -> {
                for (int j = 0; j < S; j++) { float s = 0; int b = j * L; for (int l = 0; l < L; l++) s += clique[b + l]; sep[j] = s; }
            }));
            row("block-sum", "vector", T, timeNsPerCall(() -> {
                for (int j = 0; j < S; j++) {
                    int b = j * L, l = 0, up = SP.loopBound(L);
                    FloatVector acc = FloatVector.zero(SP);
                    for (; l < up; l += SP.length()) acc = acc.add(FloatVector.fromArray(SP, clique, b + l));
                    float s = acc.reduceLanes(VectorOperators.ADD);
                    for (; l < L; l++) s += clique[b + l];
                    sep[j] = s;
                }
            }));
            // bcast-mul (separator = slowest variables)
            row("bcast-mul", "scalar", T, timeNsPerCall(() -> {
                for (int j = 0; j < S; j++) { float f = ratio[j]; int b = j * L; for (int l = 0; l < L; l++) clique[b + l] *= f; }
            }));
            row("bcast-mul", "vector", T, timeNsPerCall(() -> {
                for (int j = 0; j < S; j++) {
                    FloatVector f = FloatVector.broadcast(SP, ratio[j]);
                    int b = j * L, l = 0, up = SP.loopBound(L);
                    for (; l < up; l += SP.length()) FloatVector.fromArray(SP, clique, b + l).mul(f).intoArray(clique, b + l);
                    for (; l < L; l++) clique[b + l] *= ratio[j];
                }
            }));
        }
        pool.shutdown();
    }
}
