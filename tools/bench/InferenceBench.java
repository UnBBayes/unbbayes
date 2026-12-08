/*
 * Performance study harness for UnBBayes inference (issue #807, part of #804).
 *
 * Not production code: a single-file program run with the JDK source launcher against the core jar.
 * See tools/bench/README.md for how to run it. Every timing printed here is wall-clock time of the
 * public UnBBayes API (or of the "flat" prototype kernel, clearly marked), after JIT warm-up.
 */

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;

import unbbayes.evaluation.ExactEvaluation;
import unbbayes.evaluation.FastLWApproximateEvaluation;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTree;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.Separator;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;

public class InferenceBench {

    static String csvPath = null;
    static int repeats = 7;

    // ------------------------------------------------------------------ networks

    /** Loads a .net file, or builds a synthetic network from a spec "syn:n=200,k=3,p=3,w=10,seed=1". */
    static ProbabilisticNetwork load(String spec) throws Exception {
        if (spec.startsWith("syn:")) {
            return synthetic(spec);
        }
        return (ProbabilisticNetwork) new CountCompatibleNetIO().load(new File(spec));
    }

    static String shortName(String spec) {
        if (spec.startsWith("syn:")) {   // no commas: the name goes into a CSV column
            return "syn-" + spec.substring(4).replace("seed=", "s").replace("=", "").replace(",", "-");
        }
        String n = new File(spec).getName();
        return n.endsWith(".net") ? n.substring(0, n.length() - 4) : n;
    }

    /**
     * Random DAG: node i takes min(p, i) parents drawn uniformly from the previous w nodes, every
     * node has k states and each CPT column is drawn from a flat Dirichlet. The window w bounds the
     * treewidth (roughly w), so it controls the clique sizes.
     */
    static ProbabilisticNetwork synthetic(String spec) throws Exception {
        Map<String, Integer> p = new java.util.HashMap<>();
        for (String kv : spec.substring(4).split(",")) {
            String[] a = kv.split("=");
            p.put(a[0], Integer.parseInt(a[1]));
        }
        int n = p.getOrDefault("n", 100), k = p.getOrDefault("k", 2), maxPar = p.getOrDefault("p", 3);
        int w = p.getOrDefault("w", 10);
        Random r = new Random(p.getOrDefault("seed", 1));
        ProbabilisticNetwork net = new ProbabilisticNetwork(spec);
        List<ProbabilisticNode> nodes = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ProbabilisticNode node = new ProbabilisticNode();
            node.setName("X" + i);
            for (int s = 0; s < k; s++) node.appendState("s" + s);
            node.getProbabilityFunction().addVariable(node);
            net.addNode(node);
            nodes.add(node);
            List<Integer> cand = new ArrayList<>();
            for (int j = Math.max(0, i - w); j < i; j++) cand.add(j);
            Collections.shuffle(cand, r);
            for (int j = 0; j < Math.min(maxPar, cand.size()); j++) {
                net.addEdge(new Edge(nodes.get(cand.get(j)), node));
            }
            PotentialTable t = node.getProbabilityFunction();
            int size = t.tableSize();
            for (int col = 0; col < size; col += k) {
                double sum = 0;
                double[] v = new double[k];
                for (int s = 0; s < k; s++) { v[s] = -Math.log(1 - r.nextDouble()); sum += v[s]; }
                for (int s = 0; s < k; s++) t.setValue(col + s, (float) (v[s] / sum));
            }
        }
        return net;
    }

    static JunctionTreeAlgorithm compile(ProbabilisticNetwork net) {
        JunctionTreeAlgorithm alg = new JunctionTreeAlgorithm(net);
        alg.run();
        return alg;
    }

    // ------------------------------------------------------------------ timing helpers

    interface Task { void run() throws Exception; }

    /**
     * Runs at least {@code warmup} warm-up calls and keeps warming up for 1 s (JIT); then takes
     * {@code reps} samples. A task shorter than 20 ms is repeated inside each sample so that a
     * sample lasts at least 20 ms; the result is the sorted time per call, in nanoseconds.
     */
    static long[] time(int warmup, int reps, Task t) throws Exception {
        long start = System.nanoTime();
        long one = 0;
        int done = 0;
        while (done < Math.max(1, warmup) || (System.nanoTime() - start < 1_000_000_000L && done < 100_000)) {
            long a = System.nanoTime();
            t.run();
            one = System.nanoTime() - a;
            done++;
        }
        int inner = (int) Math.max(1, Math.min(1_000_000, 20_000_000L / Math.max(1, one)));
        long[] ns = new long[reps];
        for (int i = 0; i < reps; i++) {
            long a = System.nanoTime();
            for (int k = 0; k < inner; k++) t.run();
            ns[i] = (System.nanoTime() - a) / inner;
        }
        Arrays.sort(ns);
        return ns;
    }

    static void report(String net, String workload, String param, long[] ns, double unitsPerRun, String unit) {
        double med = ns[ns.length / 2] / 1e6, min = ns[0] / 1e6, max = ns[ns.length - 1] / 1e6;
        String perUnit = unitsPerRun > 0 ? String.format(Locale.ROOT, "%.4f", med * 1000.0 / unitsPerRun) : "";
        String line = String.format(Locale.ROOT, "%s,%s,%s,%d,%.4f,%.4f,%.4f,%s,%s",
                net, workload, param, ns.length, med, min, max, perUnit, unit);
        System.out.println(line);
        if (csvPath != null) {
            try (PrintWriter w = new PrintWriter(new FileWriter(csvPath, true))) { w.println(line); }
            catch (IOException e) { throw new RuntimeException(e); }
        }
    }

    // ------------------------------------------------------------------ structure stats

    static String stats(ProbabilisticNetwork net) {
        IJunctionTree jt = net.getJunctionTree();
        long total = 0, max = 0, sepTotal = 0;
        int maxVars = 0;
        for (Clique c : jt.getCliques()) {
            int s = c.getProbabilityFunction().tableSize();
            total += s; max = Math.max(max, s);
            maxVars = Math.max(maxVars, c.getProbabilityFunction().variableCount());
        }
        for (Separator s : jt.getSeparators()) sepTotal += s.getProbabilityFunction().tableSize();
        int edges = 0;
        for (Node n : net.getNodes()) edges += n.getParents().size();
        return String.format(Locale.ROOT, "nodes=%d edges=%d cliques=%d maxCliqueVars=%d maxCliqueCells=%d totalCliqueCells=%d totalSepCells=%d",
                net.getNodes().size(), edges, jt.getCliques().size(), maxVars, max, total, sepTotal);
    }

    // ------------------------------------------------------------------ evidence cases

    /** Forward-samples nEv nodes' states so every case has non-zero probability. */
    static int[][] cases(ProbabilisticNetwork net, int nCases, int nEv, long seed) {
        FlatModel m = new FlatModel(net);
        Random r = new Random(seed);
        int[][] out = new int[nCases][];
        int[] st = new int[m.n];
        for (int c = 0; c < nCases; c++) {
            m.forwardSample(r, st);
            List<Integer> idx = new ArrayList<>();
            for (int i = 0; i < m.n; i++) idx.add(i);
            Collections.shuffle(idx, r);
            int[] ev = new int[2 * nEv];
            for (int e = 0; e < nEv; e++) { ev[2 * e] = idx.get(e); ev[2 * e + 1] = st[idx.get(e)]; }
            out[c] = ev;
        }
        return out;
    }

    /** One evidence case through the public API: reset, findings, propagate; returns all marginals. */
    static float[][] runCase(JunctionTreeAlgorithm alg, List<Node> nodes, int[] ev, boolean collect) {
        alg.reset();
        for (int e = 0; e < ev.length; e += 2) ((TreeVariable) nodes.get(ev[e])).addFinding(ev[e + 1]);
        alg.propagate();
        if (!collect) return null;
        float[][] m = new float[nodes.size()][];
        for (int i = 0; i < nodes.size(); i++) {
            TreeVariable tv = (TreeVariable) nodes.get(i);
            m[i] = new float[nodes.get(i).getStatesSize()];
            for (int s = 0; s < m[i].length; s++) m[i][s] = tv.getMarginalAt(s);
        }
        return m;
    }

    static double maxDiff(float[][] a, float[][] b) {
        double d = 0;
        for (int i = 0; i < a.length; i++) for (int s = 0; s < a[i].length; s++) d = Math.max(d, Math.abs(a[i][s] - b[i][s]));
        return d;
    }

    // ------------------------------------------------------------------ commands

    /** Junction tree: compile, one full propagation pass, marginal update, one case, batch. */
    static void cmdJT(String spec, int batch, int nEv) throws Exception {
        String name = shortName(spec);
        ProbabilisticNetwork net = load(spec);
        JunctionTreeAlgorithm alg0 = compile(net);
        System.out.println("# " + name + " " + stats(net));
        // compile: a fresh algorithm on the already loaded network (what the editor's Compile does)
        long[] t = time(3, repeats, () -> compile(net));
        report(name, "compile", "", t, 0, "");
        JunctionTreeAlgorithm alg = compile(net);
        IJunctionTree jt = net.getJunctionTree();
        t = time(5, repeats, () -> { alg.reset(); ((JunctionTree) jt).consistency(); });
        report(name, "reset+consistency", "", t, 0, "");
        t = time(5, repeats, () -> alg.reset());
        report(name, "reset", "", t, 0, "");
        t = time(5, repeats, () -> alg.updateMarginals(net));
        report(name, "updateMarginals", "", t, 0, "");
        List<Node> nodes = new ArrayList<>(net.getNodes());
        int[][] one = cases(net, 1, 1, 7);
        t = time(10, repeats, () -> runCase(alg, nodes, one[0], false));
        report(name, "case-1-finding", "", t, 0, "");
        int[][] cs = cases(net, batch, nEv, 11);
        t = time(1, Math.max(3, repeats / 2), () -> { for (int[] c : cs) runCase(alg, nodes, c, false); });
        report(name, "batch-seq", "N=" + batch + ";ev=" + nEv, t, batch, "us/case");
    }

    /**
     * Evidence cases in parallel with one network copy per thread. With the default static
     * singletons the results are checked against a sequential run; the check prints the largest
     * difference found.
     */
    static void cmdParallel(String spec, int batch, int nEv, int threads, boolean singletons) throws Exception {
        String name = shortName(spec);
        ProbabilisticTable.setToUseSingletonInstanceAsTemporaryClone(singletons);
        JunctionTree.setToUseSingletonListsInAbsorb(singletons);
        PotentialTable.setToUseSingletonArrayOfRemovedCellInDataPT(singletons);
        ProbabilisticNetwork ref = load(spec);
        JunctionTreeAlgorithm refAlg = compile(ref);
        List<Node> refNodes = new ArrayList<>(ref.getNodes());
        int[][] cs = cases(ref, batch, nEv, 11);
        float[][][] expected = new float[batch][][];
        for (int i = 0; i < batch; i++) expected[i] = runCase(refAlg, refNodes, cs[i], true);

        ProbabilisticNetwork[] nets = new ProbabilisticNetwork[threads];
        JunctionTreeAlgorithm[] algs = new JunctionTreeAlgorithm[threads];
        List<List<Node>> nodeLists = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            nets[i] = load(spec); algs[i] = compile(nets[i]); nodeLists.add(new ArrayList<>(nets[i].getNodes()));
        }
        ExecutorService ex = Executors.newFixedThreadPool(threads);
        double[] worst = new double[1];
        int[] errors = new int[1];
        Task task = () -> {
            List<Future<double[]>> fs = new ArrayList<>();
            for (int th = 0; th < threads; th++) {
                final int tid = th;
                fs.add(ex.submit(() -> {
                    double w = 0; int err = 0;
                    for (int i = tid; i < batch; i += threads) {
                        try {
                            float[][] got = runCase(algs[tid], nodeLists.get(tid), cs[i], true);
                            w = Math.max(w, maxDiff(got, expected[i]));
                        } catch (Throwable e) { err++; }
                    }
                    return new double[] {w, err};
                }));
            }
            for (Future<double[]> f : fs) { double[] r = f.get(); worst[0] = Math.max(worst[0], r[0]); errors[0] += (int) r[1]; }
        };
        long[] t = time(1, 3, task);
        ex.shutdown();
        report(name, "batch-par-unbbayes", "T=" + threads + ";singletons=" + singletons + ";N=" + batch, t, batch, "us/case");
        System.out.printf(Locale.ROOT, "# %s parallel T=%d singletons=%b maxAbsDiffVsSequential=%.3g exceptions=%d%n",
                name, threads, singletons, worst[0], errors[0]);
        ProbabilisticTable.setToUseSingletonInstanceAsTemporaryClone(true);
        JunctionTree.setToUseSingletonListsInAbsorb(true);
        PotentialTable.setToUseSingletonArrayOfRemovedCellInDataPT(true);
    }

    /** Likelihood weighting through the public sampler, with two consistent findings. */
    static void cmdLW(String spec, int[] sizes) throws Exception {
        String name = shortName(spec);
        ProbabilisticNetwork net = load(spec);
        compile(net);
        List<Node> nodes = new ArrayList<>(net.getNodes());
        int[][] ev = cases(net, 1, 2, 3);
        for (int e = 0; e < ev[0].length; e += 2) ((TreeVariable) nodes.get(ev[0][e])).addFinding(ev[0][e + 1]);
        for (int n : sizes) {
            int reps = n >= 1_000_000 ? 3 : 5;
            long[] t = time(1, reps, () -> {
                LikelihoodWeightingSampling lw = new LikelihoodWeightingSampling();
                lw.setRandom(new Random(5));
                lw.start(net, n);
            });
            report(name, "lw-unbbayes", "n=" + n, t, n, "us/sample");
        }
        // prototype: same algorithm on primitive arrays (precomputed parents and strides)
        FlatModel m = new FlatModel(net);
        int[] evNode = new int[m.n];
        Arrays.fill(evNode, -1);
        for (int e = 0; e < ev[0].length; e += 2) evNode[ev[0][e]] = ev[0][e + 1];
        for (int n : sizes) {
            long[] t = time(2, 5, () -> m.lw(n, evNode, new Random(5), null));
            report(name, "lw-flat-1t", "n=" + n, t, n, "us/sample");
            int threads = Runtime.getRuntime().availableProcessors();
            long[] t2 = time(2, 5, () -> m.lwParallel(n, evNode, 5, threads));
            report(name, "lw-flat-par", "n=" + n + ";T=" + threads, t2, n, "us/sample");
        }
        // agreement: estimate of P(node 0) from the flat sampler vs the exact junction tree
        double[][] est = new double[m.n][];
        m.lw(200_000, evNode, new Random(9), est);
        JunctionTreeAlgorithm alg = compile(net);
        for (int e = 0; e < ev[0].length; e += 2) ((TreeVariable) nodes.get(ev[0][e])).addFinding(ev[0][e + 1]);
        alg.propagate();
        double d = 0;
        for (int i = 0; i < m.n; i++) for (int s = 0; s < est[i].length; s++)
            d = Math.max(d, Math.abs(est[i][s] - ((TreeVariable) nodes.get(i)).getMarginalAt(s)));
        System.out.printf(Locale.ROOT, "# %s flat LW (2e5 samples) max |estimate - exact| = %.4f%n", name, d);
    }

    /** Second-order junction tree: time per call and per iteration. */
    static void cmdSecondOrder(String spec, int iterations) throws Exception {
        String name = shortName(spec);
        ProbabilisticNetwork net = load(spec);
        IterativeSecondOrderJunctionTreeAlgorithm alg = new IterativeSecondOrderJunctionTreeAlgorithm();
        alg.setNet(net);
        alg.setMaxIterations(iterations);
        alg.setMaxTimeMillis(Long.MAX_VALUE);
        alg.setSeed(3);
        alg.run();
        long[] t = time(1, 5, () -> alg.propagate());
        report(name, "second-order", "iterations=" + iterations, t, iterations, "us/iteration");
        // the part of each iteration that is a plain recompilation
        JunctionTreeAlgorithm plain = new JunctionTreeAlgorithm(net);
        t = time(3, repeats, () -> plain.run());
        report(name, "compile-only", "", t, 0, "");
    }

    /** Evaluation (PCC) with likelihood weighting and exact. */
    static void cmdEval(String spec, String target, String[] evidence, int samples) throws Exception {
        String name = shortName(spec);
        ProbabilisticNetwork net = load(spec);
        compile(net);
        List<String> tl = Collections.singletonList(target);
        List<String> el = Arrays.asList(evidence);
        long rows = net.getNode(target).getStatesSize();
        for (String e : evidence) rows *= net.getNode(e).getStatesSize();
        // onlyGCM = true: the confusion matrix of the whole evidence set, as in AirIDExactEvaluationTest
        long[] t = time(1, 3, () -> new FastLWApproximateEvaluation(samples, 1L).evaluate(net, tl, el, true));
        report(name, "eval-lw", "n=" + samples + ";ev=" + evidence.length, t, 0, "");
        t = time(0, 3, () -> new ExactEvaluation().evaluate(net, tl, el, true));
        report(name, "eval-exact", "ev=" + evidence.length + ";rows=" + rows, t, rows, "us/row");
    }

    /** Prototype "flat" junction tree (primitive arrays, precomputed index maps) vs UnBBayes. */
    static void cmdFlat(String spec, int batch, int nEv) throws Exception {
        String name = shortName(spec);
        ProbabilisticNetwork net = load(spec);
        JunctionTreeAlgorithm alg = compile(net);
        FlatJT f = new FlatJT(net);
        List<Node> nodes = new ArrayList<>(net.getNodes());
        int[][] cs = cases(net, batch, nEv, 11);
        // correctness on the first 50 cases
        double worst = 0;
        FlatJT.Work w = f.newWork();
        for (int i = 0; i < Math.min(50, batch); i++) {
            float[][] ref = runCase(alg, nodes, cs[i], true);
            float[][] got = f.run(w, cs[i]);
            worst = Math.max(worst, maxDiff(ref, got));
        }
        System.out.printf(Locale.ROOT, "# %s flat JT vs UnBBayes on %d cases: max |diff| = %.3g; work/span = %.2f (cliques=%d, depth-weighted span)%n",
                name, Math.min(50, batch), worst, f.workOverSpan(), f.nc);
        long[] t = time(2, repeats, () -> { for (int[] c : cs) f.run(w, c); });
        report(name, "batch-flat-1t", "N=" + batch + ";ev=" + nEv, t, batch, "us/case");
        long[] tp = time(2, repeats, () -> { for (int[] c : cs) f.propagateOnly(w, c); });
        report(name, "batch-flat-1t-nomarg", "N=" + batch + ";ev=" + nEv, tp, batch, "us/case");
        int threads = Runtime.getRuntime().availableProcessors();
        for (int th : new int[] {2, 4, 8, threads}) {
            if (th > threads) continue;
            ExecutorService ex = Executors.newFixedThreadPool(th);
            FlatJT.Work[] ws = new FlatJT.Work[th];
            for (int i = 0; i < th; i++) ws[i] = f.newWork();
            final int T = th;
            long[] t2 = time(2, repeats, () -> {
                List<Future<?>> fs = new ArrayList<>();
                for (int k = 0; k < T; k++) {
                    final int tid = k;
                    fs.add(ex.submit(() -> { for (int i = tid; i < batch; i += T) f.run(ws[tid], cs[i]); }));
                }
                for (Future<?> fu : fs) fu.get();
            });
            report(name, "batch-flat-par", "T=" + th + ";N=" + batch, t2, batch, "us/case");
            ex.shutdown();
        }
    }

    /** Single-thread batch with the three static temporaries on or off: the cost of turning them off (#816). */
    static void cmdSeq(String spec, int batch, boolean singletons) throws Exception {
        String name = shortName(spec);
        String load = String.format(Locale.ROOT, ";load=%.1f", load1());
        ProbabilisticTable.setToUseSingletonInstanceAsTemporaryClone(singletons);
        JunctionTree.setToUseSingletonListsInAbsorb(singletons);
        PotentialTable.setToUseSingletonArrayOfRemovedCellInDataPT(singletons);
        ProbabilisticNetwork net = load(spec);
        JunctionTreeAlgorithm alg = compile(net);
        List<Node> nodes = new ArrayList<>(net.getNodes());
        int[][] cs = cases(net, batch, 3, 11);
        long[] t = time(1, repeats, () -> { for (int[] c : cs) runCase(alg, nodes, c, false); });
        report(name, "batch-seq-singletons", "singletons=" + singletons + ";N=" + batch + load, t, batch, "us/case");
    }

    /**
     * The static boolean array used by PotentialTable#sum is cleared over its whole length at every
     * call, and it only grows. Times a batch on a small network before and after one large table
     * (2^bits cells) has been marginalised in the same JVM.
     */
    static void cmdPollute(String spec, int batch, int bits) throws Exception {
        String name = shortName(spec);
        ProbabilisticNetwork net = load(spec);
        JunctionTreeAlgorithm alg = compile(net);
        List<Node> nodes = new ArrayList<>(net.getNodes());
        int[][] cs = cases(net, batch, 3, 11);
        long[] t = time(1, 5, () -> { for (int[] c : cs) runCase(alg, nodes, c, false); });
        report(name, "batch-seq-before-big-table", "N=" + batch, t, batch, "us/case");
        ProbabilisticTable big = new ProbabilisticTable();
        List<ProbabilisticNode> vs = new ArrayList<>();
        for (int i = 0; i < bits; i++) {
            ProbabilisticNode v = new ProbabilisticNode();
            v.setName("B" + i); v.appendState("a"); v.appendState("b");
            big.addVariable(v); vs.add(v);
        }
        big.removeVariable(vs.get(0));
        t = time(1, 5, () -> { for (int[] c : cs) runCase(alg, nodes, c, false); });
        report(name, "batch-seq-after-big-table", "N=" + batch + ";bigCells=2^" + bits, t, batch, "us/case");
    }

    /** Float rounding: UnBBayes and the float flat kernel against the all-double flat kernel. */
    static void cmdPrecision(String spec, int nCases) throws Exception {
        String name = shortName(spec);
        ProbabilisticNetwork net = load(spec);
        JunctionTreeAlgorithm alg = compile(net);
        FlatJT f = new FlatJT(net);
        List<Node> nodes = new ArrayList<>(net.getNodes());
        int[][] cs = cases(net, nCases, 3, 11);
        FlatJT.Work w = f.newWork();
        double uVsD = 0, fVsD = 0, uVsF = 0;
        for (int[] c : cs) {
            float[][] u = runCase(alg, nodes, c, true);
            float[][] fl = f.run(w, c);
            double[][] d = f.runDouble(c);
            for (int i = 0; i < d.length; i++) for (int s = 0; s < d[i].length; s++) {
                uVsD = Math.max(uVsD, Math.abs(u[i][s] - d[i][s]));
                fVsD = Math.max(fVsD, Math.abs(fl[i][s] - d[i][s]));
                uVsF = Math.max(uVsF, Math.abs(u[i][s] - fl[i][s]));
            }
        }
        System.out.printf(Locale.ROOT, "# %s precision on %d cases: max|UnBBayes - double| = %.3g, max|flat float - double| = %.3g, max|UnBBayes - flat float| = %.3g%n",
                name, nCases, uVsD, fVsD, uVsF);
    }

    static double load1() {
        return java.lang.management.ManagementFactory.getOperatingSystemMXBean().getSystemLoadAverage();
    }

    /**
     * One fork of the headline comparison: UnBBayes batch (1 thread), flat kernel batch
     * (1 thread), flat kernel batch (all cores). Run it in several JVMs; the 1-minute load average
     * at the start is recorded in the param column.
     */
    static void cmdHeadline(String spec, int batch, int fork) throws Exception {
        String name = shortName(spec);
        String tag = String.format(Locale.ROOT, "fork=%d;load=%.1f;N=%d", fork, load1(), batch);
        ProbabilisticNetwork net = load(spec);
        JunctionTreeAlgorithm alg = compile(net);
        List<Node> nodes = new ArrayList<>(net.getNodes());
        int[][] cs = cases(net, batch, 3, 11);
        long[] t = time(1, 5, () -> { for (int[] c : cs) runCase(alg, nodes, c, false); });
        report(name, "h-unbbayes-1t", tag, t, batch, "us/case");
        FlatJT f = new FlatJT(net);
        FlatJT.Work w = f.newWork();
        t = time(2, 5, () -> { for (int[] c : cs) f.run(w, c); });
        report(name, "h-flat-1t", tag, t, batch, "us/case");
        t = time(2, 5, () -> { for (int[] c : cs) f.propagateOnly(w, c); });
        report(name, "h-flat-1t-nomarg", tag, t, batch, "us/case");
        t = time(5, 5, () -> { alg.reset(); ((JunctionTree) net.getJunctionTree()).consistency(); });
        report(name, "h-unbbayes-reset+consistency", tag, t, 0, "");
        int th = Runtime.getRuntime().availableProcessors();
        ExecutorService ex = Executors.newFixedThreadPool(th);
        FlatJT.Work[] ws = new FlatJT.Work[th];
        for (int i = 0; i < th; i++) ws[i] = f.newWork();
        t = time(2, 5, () -> {
            List<Future<?>> fs = new ArrayList<>();
            for (int k = 0; k < th; k++) {
                final int tid = k;
                fs.add(ex.submit(() -> { for (int i = tid; i < batch; i += th) f.run(ws[tid], cs[i]); }));
            }
            for (Future<?> fu : fs) fu.get();
        });
        ex.shutdown();
        report(name, "h-flat-" + th + "t", tag, t, batch, "us/case");
    }

    /** Exports structure, calibrated tables, CPTs, cases and the expected marginals as JSON for the Python proxies. */
    static void cmdExport(String spec, String out, int nCases, int nEv) throws Exception {
        ProbabilisticNetwork net = load(spec);
        JunctionTreeAlgorithm alg = compile(net);
        FlatJT f = new FlatJT(net);
        FlatModel m = new FlatModel(net);
        List<Node> nodes = new ArrayList<>(net.getNodes());
        int[][] cs = cases(net, nCases, nEv, 11);
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"name\":\"").append(shortName(spec)).append("\",");
        sb.append("\"cards\":").append(Arrays.toString(m.card)).append(',');
        sb.append("\"cliques\":[");
        for (int c = 0; c < f.nc; c++) {
            if (c > 0) sb.append(',');
            sb.append("{\"vars\":").append(Arrays.toString(f.vars[c])).append(",\"parent\":").append(f.parent[c])
              .append(",\"sepVars\":").append(f.sepVars[c] == null ? "[]" : Arrays.toString(f.sepVars[c]))
              .append(",\"values\":").append(floats(f.init[c])).append(",\"sepValues\":")
              .append(f.sepInit[c] == null ? "[]" : floats(f.sepInit[c])).append('}');
        }
        sb.append("],\"order\":").append(Arrays.toString(f.order)).append(',');
        sb.append("\"cpts\":[");
        for (int i = 0; i < m.n; i++) {
            if (i > 0) sb.append(',');
            sb.append("{\"vars\":").append(Arrays.toString(m.tabVars[i])).append(",\"values\":").append(floats(m.cpt[i])).append('}');
        }
        sb.append("],\"topo\":").append(Arrays.toString(m.topo)).append(',');
        sb.append("\"cases\":[");
        for (int i = 0; i < nCases; i++) { if (i > 0) sb.append(','); sb.append(Arrays.toString(cs[i])); }
        sb.append("],\"expected\":[");
        for (int i = 0; i < Math.min(20, nCases); i++) {
            if (i > 0) sb.append(',');
            float[][] mm = runCase(alg, nodes, cs[i], true);
            sb.append('[');
            for (int v = 0; v < mm.length; v++) { if (v > 0) sb.append(','); sb.append(floats(mm[v])); }
            sb.append(']');
        }
        sb.append("],\"expectedLW\":[");
        float[][] lwExact = runCase(alg, nodes, Arrays.copyOf(cs[0], Math.min(4, cs[0].length)), true);
        for (int v = 0; v < lwExact.length; v++) { if (v > 0) sb.append(','); sb.append(floats(lwExact[v])); }
        sb.append("]}");
        try (PrintWriter w = new PrintWriter(out)) { w.print(sb); }
        System.out.println("# exported " + out + " " + stats(net));
    }

    static String floats(float[] a) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < a.length; i++) { if (i > 0) sb.append(','); sb.append(a[i]); }
        return sb.append(']').toString();
    }

    static void cmdStats(String[] specs) throws Exception {
        for (String s : specs) {
            ProbabilisticNetwork net = load(s);
            long a = System.nanoTime();
            compile(net);
            System.out.printf(Locale.ROOT, "%s,%s,firstCompileMs=%.1f%n", shortName(s), stats(net), (System.nanoTime() - a) / 1e6);
        }
    }

    // ------------------------------------------------------------------ prototype: flat model (sampling)

    /** The network as primitive arrays: topological order, parents, CPT strides. */
    static class FlatModel {
        final int n;
        final int[] card, topo;
        final int[][] tabVars;     // variable order of each node's CPT (node itself first)
        final int[][] tabStride;   // stride of each variable in that CPT
        final float[][] cpt;

        FlatModel(ProbabilisticNetwork net) {
            List<Node> nodes = new ArrayList<>(net.getNodes());
            n = nodes.size();
            Map<Node, Integer> idx = new IdentityHashMap<>();
            for (int i = 0; i < n; i++) idx.put(nodes.get(i), i);
            card = new int[n]; tabVars = new int[n][]; tabStride = new int[n][]; cpt = new float[n][];
            for (int i = 0; i < n; i++) {
                card[i] = nodes.get(i).getStatesSize();
                PotentialTable t = ((ProbabilisticNode) nodes.get(i)).getProbabilityFunction();
                int nv = t.variableCount();
                tabVars[i] = new int[nv]; tabStride[i] = new int[nv];
                int stride = 1;
                for (int v = 0; v < nv; v++) {
                    INode var = t.getVariableAt(v);
                    tabVars[i][v] = idx.get(var);
                    tabStride[i][v] = stride;
                    stride *= var.getStatesSize();
                }
                cpt[i] = Arrays.copyOf(t.getValues(), t.tableSize());
            }
            // Kahn's algorithm
            int[] indeg = new int[n];
            List<List<Integer>> ch = new ArrayList<>();
            for (int i = 0; i < n; i++) ch.add(new ArrayList<>());
            for (int i = 0; i < n; i++) for (int v = 1; v < tabVars[i].length; v++) { indeg[i]++; ch.get(tabVars[i][v]).add(i); }
            topo = new int[n];
            int head = 0, tail = 0;
            for (int i = 0; i < n; i++) if (indeg[i] == 0) topo[tail++] = i;
            while (head < tail) { int u = topo[head++]; for (int c : ch.get(u)) if (--indeg[c] == 0) topo[tail++] = c; }
        }

        int base(int i, int[] st) {
            int b = 0;
            for (int v = 1; v < tabVars[i].length; v++) b += st[tabVars[i][v]] * tabStride[i][v];
            return b;
        }

        void forwardSample(Random r, int[] st) {
            for (int i : topo) {
                int b = base(i, st);
                double u = r.nextDouble(), acc = 0;
                int s = card[i] - 1;
                for (int k = 0; k < card[i]; k++) { acc += cpt[i][b + k]; if (u < acc) { s = k; break; } }
                st[i] = s;
            }
        }

        /** Likelihood weighting; if est != null, fills weighted marginal estimates. Returns total weight. */
        double lw(int nSamples, int[] evState, Random r, double[][] est) {
            int[] st = new int[n];
            double total = 0;
            if (est != null) for (int i = 0; i < n; i++) est[i] = new double[card[i]];
            for (int k = 0; k < nSamples; k++) {
                double w = 1;
                for (int i : topo) {
                    int b = base(i, st);
                    if (evState[i] >= 0) { st[i] = evState[i]; w *= cpt[i][b + evState[i]]; continue; }
                    double u = r.nextDouble(), acc = 0;
                    int s = card[i] - 1;
                    for (int q = 0; q < card[i]; q++) { acc += cpt[i][b + q]; if (u < acc) { s = q; break; } }
                    st[i] = s;
                }
                total += w;
                if (est != null) for (int i = 0; i < n; i++) est[i][st[i]] += w;
            }
            if (est != null) for (int i = 0; i < n; i++) for (int s = 0; s < card[i]; s++) est[i][s] /= total;
            return total;
        }

        double lwParallel(int nSamples, int[] evState, long seed, int threads) throws Exception {
            ExecutorService ex = Executors.newFixedThreadPool(threads);
            List<Future<Double>> fs = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                final int tid = t;
                int share = nSamples / threads + (t < nSamples % threads ? 1 : 0);
                fs.add(ex.submit(() -> lw(share, evState, new Random(seed * 1000 + tid), null)));
            }
            double tot = 0;
            for (Future<Double> f : fs) tot += f.get();
            ex.shutdown();
            return tot;
        }
    }

    // ------------------------------------------------------------------ prototype: flat junction tree

    /**
     * The compiled junction tree copied into primitive arrays, with precomputed index maps from
     * each clique cell to its separator cell. Propagation is the same Hugin scheme as
     * JunctionTree#absorb (collect to the root, then distribute), in float.
     */
    static class FlatJT {
        final int nc, nNodes;
        final int[][] vars;          // clique variable (node index) list
        final int[] parent;          // parent clique, -1 for the root
        final int[][] sepVars;       // separator variables to the parent
        final int[][] mapSelf;       // clique cell -> separator cell (separator with parent)
        final int[][] mapParent;     // parent cell -> separator cell (separator with this clique)
        final float[][] init, sepInit;
        final int[] order;           // pre-order (parents before children)
        final int[] homeClique;      // a clique containing each node (smallest)
        final int[][] homeMap;       // cell of home clique -> state of the node
        final int[] card;

        FlatJT(ProbabilisticNetwork net) {
            List<Node> nodes = new ArrayList<>(net.getNodes());
            nNodes = nodes.size();
            Map<Node, Integer> idx = new IdentityHashMap<>();
            for (int i = 0; i < nNodes; i++) idx.put(nodes.get(i), i);
            card = new int[nNodes];
            for (int i = 0; i < nNodes; i++) card[i] = nodes.get(i).getStatesSize();
            IJunctionTree jt = net.getJunctionTree();
            List<Clique> cl = jt.getCliques();
            nc = cl.size();
            Map<Clique, Integer> cidx = new IdentityHashMap<>();
            for (int i = 0; i < nc; i++) cidx.put(cl.get(i), i);
            vars = new int[nc][]; parent = new int[nc]; sepVars = new int[nc][];
            init = new float[nc][]; sepInit = new float[nc][];
            mapSelf = new int[nc][]; mapParent = new int[nc][];
            for (int c = 0; c < nc; c++) {
                PotentialTable t = cl.get(c).getProbabilityFunction();
                vars[c] = new int[t.variableCount()];
                for (int v = 0; v < vars[c].length; v++) vars[c][v] = idx.get((Node) t.getVariableAt(v));
                init[c] = Arrays.copyOf(t.getValues(), t.tableSize());
                parent[c] = -1;
            }
            List<Integer> pre = new ArrayList<>();
            // walk from every clique that has no parent (the root, plus any disconnected roots)
            boolean[] seen = new boolean[nc];
            for (int r = 0; r < nc; r++) {
                if (seen[r] || cl.get(r).getParent() != null) continue;
                List<Integer> stack = new ArrayList<>();
                stack.add(r);
                while (!stack.isEmpty()) {
                    int c = stack.remove(stack.size() - 1);
                    if (seen[c]) continue;
                    seen[c] = true;
                    pre.add(c);
                    for (Clique ch : cl.get(c).getChildren()) {
                        int d = cidx.get(ch);
                        parent[d] = c;
                        Separator s = jt.getSeparator(cl.get(c), ch);
                        PotentialTable st = s.getProbabilityFunction();
                        sepVars[d] = new int[st.variableCount()];
                        for (int v = 0; v < sepVars[d].length; v++) sepVars[d][v] = idx.get((Node) st.getVariableAt(v));
                        sepInit[d] = Arrays.copyOf(st.getValues(), Math.max(st.tableSize(), 0));
                        stack.add(d);
                    }
                }
            }
            order = pre.stream().mapToInt(Integer::intValue).toArray();
            for (int d = 0; d < nc; d++) {
                if (parent[d] < 0) continue;
                mapSelf[d] = indexMap(vars[d], sepVars[d]);
                mapParent[d] = indexMap(vars[parent[d]], sepVars[d]);
            }
            homeClique = new int[nNodes]; homeMap = new int[nNodes][];
            for (int i = 0; i < nNodes; i++) {
                int best = -1;
                for (int c = 0; c < nc; c++) {
                    for (int v : vars[c]) if (v == i && (best < 0 || init[c].length < init[best].length)) best = c;
                }
                homeClique[i] = best;
                homeMap[i] = indexMap(vars[best], new int[] {i});
            }
        }

        /** For each cell of a table over {@code from}, the cell of the table over {@code to} (a subset). */
        int[] indexMap(int[] from, int[] to) {
            int size = 1;
            for (int v : from) size *= card[v];
            int[] toStride = new int[from.length];
            int s = 1;
            for (int j = 0; j < to.length; j++) {
                for (int v = 0; v < from.length; v++) if (from[v] == to[j]) toStride[v] = s;
                s *= card[to[j]];
            }
            int[] map = new int[size];
            int[] coord = new int[from.length];
            int lin = 0;
            for (int i = 0; i < size; i++) {
                map[i] = lin;
                for (int v = 0; v < from.length; v++) {      // odometer, variable 0 fastest
                    coord[v]++;
                    lin += toStride[v];
                    if (coord[v] < card[from[v]]) break;
                    lin -= toStride[v] * coord[v];
                    coord[v] = 0;
                }
            }
            return map;
        }

        class Work {
            final float[][] tab = new float[nc][], sep = new float[nc][], tmp = new float[nc][];
            Work() {
                for (int c = 0; c < nc; c++) {
                    tab[c] = init[c].clone();
                    if (sepInit[c] != null) { sep[c] = sepInit[c].clone(); tmp[c] = new float[sepInit[c].length]; }
                }
            }
        }

        Work newWork() { return new Work(); }

        void absorbUp(Work w, int d) {          // parent <- child d
            float[] cd = w.tab[d], s = w.sep[d], ns = w.tmp[d], cp = w.tab[parent[d]];
            int[] ms = mapSelf[d], mp = mapParent[d];
            Arrays.fill(ns, 0f);
            for (int i = 0; i < cd.length; i++) ns[ms[i]] += cd[i];
            for (int j = 0; j < ns.length; j++) { float o = s[j]; float nv = ns[j]; ns[j] = o != 0 ? nv / o : 0; s[j] = nv; }
            for (int i = 0; i < cp.length; i++) cp[i] *= ns[mp[i]];
        }

        void absorbDown(Work w, int d) {        // child d <- parent
            float[] cd = w.tab[d], s = w.sep[d], ns = w.tmp[d], cp = w.tab[parent[d]];
            int[] ms = mapSelf[d], mp = mapParent[d];
            Arrays.fill(ns, 0f);
            for (int i = 0; i < cp.length; i++) ns[mp[i]] += cp[i];
            for (int j = 0; j < ns.length; j++) { float o = s[j]; float nv = ns[j]; ns[j] = o != 0 ? nv / o : 0; s[j] = nv; }
            for (int i = 0; i < cd.length; i++) cd[i] *= ns[ms[i]];
        }

        static void normalize(float[] t) {
            double sum = 0;
            for (float v : t) sum += v;
            if (sum == 0) return;
            float inv = (float) (1 / sum);
            for (int i = 0; i < t.length; i++) t[i] *= inv;
        }

        void propagateOnly(Work w, int[] ev) {
            for (int c = 0; c < nc; c++) {
                System.arraycopy(init[c], 0, w.tab[c], 0, init[c].length);
                if (sepInit[c] != null) System.arraycopy(sepInit[c], 0, w.sep[c], 0, sepInit[c].length);
            }
            for (int e = 0; e < ev.length; e += 2) {
                int node = ev[e], state = ev[e + 1], c = homeClique[node];
                int[] hm = homeMap[node];
                float[] t = w.tab[c];
                for (int i = 0; i < t.length; i++) if (hm[i] != state) t[i] = 0;
            }
            for (int k = nc - 1; k >= 0; k--) {              // collect: reverse pre-order
                int d = order[k];
                if (parent[d] >= 0) { normalize(w.tab[d]); absorbUp(w, d); }
            }
            for (int k = 0; k < nc; k++) if (parent[order[k]] < 0) normalize(w.tab[order[k]]);
            for (int k = 0; k < nc; k++) {                   // distribute: pre-order
                int d = order[k];
                if (parent[d] >= 0) absorbDown(w, d);
            }
        }

        float[][] run(Work w, int[] ev) {
            propagateOnly(w, ev);
            float[][] m = new float[nNodes][];
            for (int i = 0; i < nNodes; i++) {
                float[] t = w.tab[homeClique[i]];
                int[] hm = homeMap[i];
                double[] acc = new double[card[i]];
                double sum = 0;
                for (int c = 0; c < t.length; c++) { acc[hm[c]] += t[c]; sum += t[c]; }
                m[i] = new float[card[i]];
                for (int s = 0; s < card[i]; s++) m[i][s] = (float) (acc[s] / sum);
            }
            return m;
        }

        /** The same propagation entirely in double (tables, separators, sums): a reference for float rounding. */
        double[][] runDouble(int[] ev) {
            double[][] tab = new double[nc][], sep = new double[nc][];
            for (int c = 0; c < nc; c++) {
                tab[c] = new double[init[c].length];
                for (int i = 0; i < tab[c].length; i++) tab[c][i] = init[c][i];
                if (sepInit[c] != null) { sep[c] = new double[sepInit[c].length]; for (int i = 0; i < sep[c].length; i++) sep[c][i] = sepInit[c][i]; }
            }
            for (int e = 0; e < ev.length; e += 2) {
                int[] hm = homeMap[ev[e]];
                double[] t = tab[homeClique[ev[e]]];
                for (int i = 0; i < t.length; i++) if (hm[i] != ev[e + 1]) t[i] = 0;
            }
            for (int k = nc - 1; k >= 0; k--) {
                int d = order[k];
                if (parent[d] < 0) continue;
                normalizeD(tab[d]);
                messageD(tab[d], mapSelf[d], sep[d], tab[parent[d]], mapParent[d]);
            }
            for (int k = 0; k < nc; k++) if (parent[order[k]] < 0) normalizeD(tab[order[k]]);
            for (int k = 0; k < nc; k++) {
                int d = order[k];
                if (parent[d] >= 0) messageD(tab[parent[d]], mapParent[d], sep[d], tab[d], mapSelf[d]);
            }
            double[][] m = new double[nNodes][];
            for (int i = 0; i < nNodes; i++) {
                double[] t = tab[homeClique[i]];
                int[] hm = homeMap[i];
                m[i] = new double[card[i]];
                double sum = 0;
                for (int c = 0; c < t.length; c++) { m[i][hm[c]] += t[c]; sum += t[c]; }
                for (int s2 = 0; s2 < card[i]; s2++) m[i][s2] /= sum;
            }
            return m;
        }

        static void normalizeD(double[] t) {
            double sum = 0;
            for (double v : t) sum += v;
            if (sum == 0) return;
            for (int i = 0; i < t.length; i++) t[i] /= sum;
        }

        /** Hugin message from table {@code from} (map fm) through separator s into table {@code to} (map tm). */
        static void messageD(double[] from, int[] fm, double[] s, double[] to, int[] tm) {
            double[] ns = new double[s.length];
            for (int i = 0; i < from.length; i++) ns[fm[i]] += from[i];
            for (int j = 0; j < ns.length; j++) { double o = s[j], nv = ns[j]; ns[j] = o != 0 ? nv / o : 0; s[j] = nv; }
            for (int i = 0; i < to.length; i++) to[i] *= ns[tm[i]];
        }

        /**
         * Total absorb work (cells touched) over the work on the critical path when every clique
         * at the same depth could run at once: an upper bound on the speedup of parallel cliques.
         */
        double workOverSpan() {
            double[] cost = new double[nc];
            double total = 0;
            for (int d = 0; d < nc; d++) {
                if (parent[d] < 0) continue;
                cost[d] = init[d].length + init[parent[d]].length;
                total += cost[d];
            }
            // longest root-to-leaf path weighted by cost (collect and distribute both follow it)
            double[] path = new double[nc];
            double span = 0;
            for (int k = 0; k < nc; k++) {
                int d = order[k];
                path[d] = (parent[d] >= 0 ? path[parent[d]] : 0) + cost[d];
                span = Math.max(span, path[d]);
            }
            return span == 0 ? 1 : total / span;
        }
    }

    // ------------------------------------------------------------------ main

    public static void main(String[] a) throws Exception {
        Locale.setDefault(Locale.ROOT);
        List<String> args = new ArrayList<>(Arrays.asList(a));
        for (int i = 0; i < args.size(); i++) {
            if (args.get(i).equals("--csv")) { csvPath = args.get(i + 1); args.remove(i); args.remove(i); i--; }
            else if (args.get(i).equals("--repeats")) { repeats = Integer.parseInt(args.get(i + 1)); args.remove(i); args.remove(i); i--; }
        }
        String cmd = args.get(0);
        switch (cmd) {
            case "stats": cmdStats(args.subList(1, args.size()).toArray(new String[0])); break;
            case "jt": cmdJT(args.get(1), Integer.parseInt(args.get(2)), Integer.parseInt(args.get(3))); break;
            case "par": cmdParallel(args.get(1), Integer.parseInt(args.get(2)), Integer.parseInt(args.get(3)),
                    Integer.parseInt(args.get(4)), Boolean.parseBoolean(args.get(5))); break;
            case "lw": {
                int[] sizes = Arrays.stream(args.get(2).split(",")).mapToInt(Integer::parseInt).toArray();
                cmdLW(args.get(1), sizes); break;
            }
            case "so": cmdSecondOrder(args.get(1), Integer.parseInt(args.get(2))); break;
            case "eval": cmdEval(args.get(1), args.get(2), args.get(3).split(","), Integer.parseInt(args.get(4))); break;
            case "flat": cmdFlat(args.get(1), Integer.parseInt(args.get(2)), Integer.parseInt(args.get(3))); break;
            case "seq": cmdSeq(args.get(1), Integer.parseInt(args.get(2)), Boolean.parseBoolean(args.get(3))); break;
            case "precision": cmdPrecision(args.get(1), Integer.parseInt(args.get(2))); break;
            case "headline": cmdHeadline(args.get(1), Integer.parseInt(args.get(2)), Integer.parseInt(args.get(3))); break;
            case "pollute": cmdPollute(args.get(1), Integer.parseInt(args.get(2)), Integer.parseInt(args.get(3))); break;
            case "export": cmdExport(args.get(1), args.get(2), Integer.parseInt(args.get(3)), Integer.parseInt(args.get(4))); break;
            default: throw new IllegalArgumentException(cmd);
        }
        System.exit(0);
    }
}
