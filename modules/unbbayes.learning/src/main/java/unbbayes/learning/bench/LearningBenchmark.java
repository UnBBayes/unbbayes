package unbbayes.learning.bench;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import unbbayes.learning.bootstrap.AveragedNetworkLearner;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The structure learning benchmark (issue #828): known networks from the bnlearn repository,
 * data sampled from them at several sizes and seeds, every learner run on the same data, and the
 * results scored the same way (SHD on the DAG and on the CPDAG, skeleton precision and recall,
 * held-out log-likelihood, BIC and runtime).
 * <p>
 * Command line (the plug-in's jar and the core on the class path; {@code bench/run.sh} does it all):
 *
 * <pre>
 * LearningBenchmark sample --work DIR [options]   load the networks, write train/test CSV files
 * LearningBenchmark run    --work DIR [options]   run the learners, score them and the external
 *                                                 results in DIR/external, write CSV and Markdown
 * options: --networks asia,sachs,child,insurance,alarm  --sizes 100,1000,10000  --seeds 1,2,3
 *          --learners k2-random,k2-true,b,hc-bdeu,tabu-bdeu,tabu-bic,ges-bdeu,ges-bic,mmhc-bdeu,mmhc-bic,cbl-a,cbl-b,boot-tabu-bic,boot-tabu-bic-d75  --timeout 600 (seconds per run)
 *          --download true (download Asia and Alarm, which are not bundled; off by default)
 *          --cache DIR (downloaded networks; default DIR/networks)
 *          --csv FILE  --markdown FILE (default DIR/results.csv, DIR/results.md)
 * </pre>
 *
 * Data are reproducible: the training cases of seed {@code s} are the first {@code n} of 10,000
 * drawn with {@code new Random(s)}, so smaller samples are prefixes of larger ones; the held-out
 * set is 10,000 cases drawn with {@code new Random(-1)}. The variables are presented to every
 * learner (and written to the CSV files) in a random order drawn from the seed.
 * <p>
 * From Java, build a benchmark, {@link #addLearner(StructureLearner) add learners} and call
 * {@link #run()}.
 */
public class LearningBenchmark {

	/** The size of the held-out set used for the log-likelihood. */
	public static final int TEST_SIZE = 10000;

	/** The seed of the held-out set. */
	public static final long TEST_SEED = -1;

	/** The name of the reference row that scores the true structure, fitted to the data. */
	public static final String TRUE_STRUCTURE = "Reference: true structure";

	/** The name of the reference row that scores the graph with no arcs, fitted to the data. */
	public static final String EMPTY_GRAPH = "Reference: no arcs";

	/** The name of the reference row that scores the true network with its own tables. */
	public static final String TRUE_NETWORK = "Reference: true network";

	/** The equivalent sample size of the BDeu prior used to fit tables for the held-out score. */
	public static final double FIT_ESS = 1;

	private List<String> networks = BenchmarkNetworks.names();
	private List<Integer> sizes = Arrays.asList(100, 1000, 10000);
	private List<Long> seeds = Arrays.asList(1L, 2L, 3L);
	private final List<StructureLearner> learners = new ArrayList<StructureLearner>();
	private File work = new File("bench-work");
	private File cache;
	private boolean download;
	private long timeoutSeconds = 600;
	private PrintStream log = System.err;
	private final Map<String, ProbabilisticNetwork> localNetworks = new LinkedHashMap<String, ProbabilisticNetwork>();

	/** One scored run: a learner on one sample. */
	public static final class Result {
		/** Network name. */
		public String network;
		/** Training cases. */
		public int size;
		/** Seed. */
		public long seed;
		/** Learner name. */
		public String learner;
		/** "ok", "cyclic", "error", "timeout" or "skipped". */
		public String status = "ok";
		/** Seconds of structure search (NaN for references). */
		public double seconds = Double.NaN;
		/** Learned arcs. */
		public int arcs = -1;
		/** SHD of the DAGs. */
		public int shd = -1;
		/** SHD of the CPDAGs. */
		public int shdCpdag = -1;
		/** Skeleton precision. */
		public double precision = Double.NaN;
		/** Skeleton recall. */
		public double recall = Double.NaN;
		/** Mean held-out log-likelihood per case (nats), tables fitted with BDeu ESS {@link LearningBenchmark#FIT_ESS}. */
		public double testLogLikelihood = Double.NaN;
		/** BIC on the training data, divided by the number of training cases. */
		public double bicPerCase = Double.NaN;
		/** Why the run failed, if it did. */
		public String message = "";

		static final String HEADER = "network,size,seed,learner,status,seconds,arcs,shd,shd_cpdag,"
				+ "skeleton_precision,skeleton_recall,test_loglik_per_case,bic_per_case,message";

		String toCsv() {
			return network + "," + size + "," + seed + "," + learner.replace(',', ';') + "," + status + "," + number(seconds, 3) + ","
					+ (arcs < 0 ? "" : arcs) + "," + (shd < 0 ? "" : shd) + "," + (shdCpdag < 0 ? "" : shdCpdag) + ","
					+ number(precision, 4) + "," + number(recall, 4) + "," + number(testLogLikelihood, 5) + ","
					+ number(bicPerCase, 5) + "," + message.replace(',', ';').replace('\n', ' ');
		}
	}

	/** The number of resamples of the bootstrap entry ({@code boot-tabu-bic}, #833). */
	public static final int BOOTSTRAP_REPLICATES = 50;

	/** @return the learners of the plug-in that the benchmark runs by default, by command-line key. */
	public static Map<String, StructureLearner> defaultLearners() {
		Map<String, StructureLearner> ret = new LinkedHashMap<String, StructureLearner>();
		ret.put("k2-random", UnBBayesLearner.k2RandomOrder());
		ret.put("k2-true", UnBBayesLearner.k2TrueOrder());
		ret.put("b", UnBBayesLearner.b());
		ret.put("hc-bdeu", UnBBayesLearner.hillClimbingBdeu());
		ret.put("tabu-bdeu", UnBBayesLearner.tabuBdeu());
		ret.put("tabu-bic", UnBBayesLearner.tabuBic());
		ret.put("ges-bdeu", UnBBayesLearner.gesBdeu());
		ret.put("ges-bic", UnBBayesLearner.gesBic());
		ret.put("mmhc-bdeu", UnBBayesLearner.mmhcBdeu());
		ret.put("mmhc-bic", UnBBayesLearner.mmhcBic());
		ret.put("pc-stable", UnBBayesLearner.pcStable());
		ret.put("cbl-a", UnBBayesLearner.cblA());
		ret.put("cbl-b", UnBBayesLearner.cblB());
		// bootstrap model averaging (#833): tabu (BIC) on BOOTSTRAP_REPLICATES resamples, arcs in more than half
		ret.put("boot-tabu-bic", new AveragedNetworkLearner(UnBBayesLearner.tabuBic(), BOOTSTRAP_REPLICATES, 0.5));
		// the same, orienting only arcs with a direction above 0.75 (the others stay undirected)
		ret.put("boot-tabu-bic-d75",
				new AveragedNetworkLearner(UnBBayesLearner.tabuBic(), BOOTSTRAP_REPLICATES, 0.5, 0.75));
		return ret;
	}

	/** Adds a learner to run. */
	public LearningBenchmark addLearner(StructureLearner learner) {
		learners.add(learner);
		return this;
	}

	/** Sets the networks (names from {@link BenchmarkNetworks#names()}). */
	public LearningBenchmark setNetworks(List<String> networks) {
		this.networks = new ArrayList<String>(networks);
		return this;
	}

	/**
	 * Registers a network that is not downloaded (for tests, or a network of your own). It is run
	 * only if its name is in {@link #setNetworks(List)}.
	 */
	public LearningBenchmark addNetwork(String name, ProbabilisticNetwork net) {
		localNetworks.put(name, net);
		return this;
	}

	/** Sets the training sizes (each at most {@link #TEST_SIZE}). */
	public LearningBenchmark setSizes(List<Integer> sizes) {
		for (int n : sizes) {
			if (n <= 0 || n > TEST_SIZE) {
				throw new IllegalArgumentException("size " + n + " is not in 1.." + TEST_SIZE);
			}
		}
		this.sizes = new ArrayList<Integer>(sizes);
		Collections.sort(this.sizes);
		return this;
	}

	/** Sets the seeds. */
	public LearningBenchmark setSeeds(List<Long> seeds) {
		this.seeds = new ArrayList<Long>(seeds);
		return this;
	}

	/** Sets the work folder (data files, external results, default outputs). */
	public LearningBenchmark setWork(File work) {
		this.work = work;
		return this;
	}

	/** Sets the folder of downloaded networks (default: {@code work/networks}). */
	public LearningBenchmark setCache(File cache) {
		this.cache = cache;
		return this;
	}

	/**
	 * Lets the benchmark download the networks that are not bundled (Asia and Alarm) into the cache folder. Off by
	 * default: the bundled networks ({@link BenchmarkNetworks#bundled()}) need no network access.
	 */
	public LearningBenchmark setDownload(boolean download) {
		this.download = download;
		return this;
	}

	/** Sets the time limit of one learner on one sample, in seconds. */
	public LearningBenchmark setTimeoutSeconds(long timeoutSeconds) {
		this.timeoutSeconds = timeoutSeconds;
		return this;
	}

	/** Sets where progress goes (default {@code System.err}). */
	public LearningBenchmark setLog(PrintStream log) {
		this.log = log;
		return this;
	}

	private File cache() {
		return cache != null ? cache : new File(work, "networks");
	}

	/** The data of one network: the truth, the held-out set and the 10,000 training cases per seed. */
	static final class NetworkData {
		final String name;
		final DiscreteBayesNet truth;
		final Dataset test;
		final Map<Long, Dataset> train = new LinkedHashMap<Long, Dataset>();

		NetworkData(String name, DiscreteBayesNet truth, List<Long> seeds) {
			this.name = name;
			this.truth = truth;
			this.test = truth.sample(TEST_SIZE, new Random(TEST_SEED));
			for (long seed : seeds) {
				train.put(seed, truth.sample(TEST_SIZE, new Random(seed)));
			}
		}
	}

	/** @return a random permutation of the columns, drawn from the seed. */
	static int[] presentationOrder(int columns, long seed) {
		List<Integer> order = new ArrayList<Integer>();
		for (int c = 0; c < columns; c++) {
			order.add(c);
		}
		Collections.shuffle(order, new Random(seed * 7919L + 17));
		int[] ret = new int[columns];
		for (int c = 0; c < columns; c++) {
			ret[c] = order.get(c);
		}
		return ret;
	}

	NetworkData load(String name) throws IOException {
		ProbabilisticNetwork net = localNetworks.containsKey(name) ? localNetworks.get(name)
				: download ? BenchmarkNetworks.loadOrDownload(name, cache()) : BenchmarkNetworks.load(name);
		return new NetworkData(name, DiscreteBayesNet.fromNetwork(net), seeds);
	}

	/** @return the training file of a network, size and seed, under the work folder. */
	public static File trainFile(File work, String network, int size, long seed) {
		return new File(work, "data/" + network + "/train_n" + size + "_s" + seed + ".csv");
	}

	/**
	 * Writes the data the external baselines read: {@code data/<network>/train_n<size>_s<seed>.csv}
	 * (columns in the presentation order) and {@code data/<network>/test.csv}, plus
	 * {@code data/manifest.csv} listing network, size, seed and file.
	 */
	public void sample() throws IOException {
		File manifestFile = new File(work, "data/manifest.csv");
		manifestFile.getParentFile().mkdirs();
		try (PrintWriter manifest = new PrintWriter(new OutputStreamWriter(new FileOutputStream(manifestFile), StandardCharsets.UTF_8))) {
			manifest.println("network,size,seed,file");
			for (String name : networks) {
				NetworkData data = load(name);
				File folder = new File(work, "data/" + name);
				folder.mkdirs();
				data.test.writeCsv(new File(folder, "test.csv"));
				for (Map.Entry<Long, Dataset> entry : data.train.entrySet()) {
					int[] order = presentationOrder(data.truth.getDag().size(), entry.getKey());
					for (int size : sizes) {
						File file = trainFile(work, name, size, entry.getKey());
						entry.getValue().head(size).writeCsv(file, order);
						manifest.println(name + "," + size + "," + entry.getKey() + "," + work.toURI().relativize(file.toURI()).getPath());
					}
				}
				log.println("sampled " + name);
			}
		}
	}

	/**
	 * Runs every learner on every sample, scores the references and the external results found in
	 * {@code work/external}, and returns all the rows.
	 */
	public List<Result> run() throws Exception {
		List<Result> results = new ArrayList<Result>();
		List<ExternalResults.Run> external = ExternalResults.readAll(new File(work, "external"));
		ExecutorService executor = newExecutor();
		for (String name : networks) {
			NetworkData data = load(name);
			Dag truth = data.truth.getDag();
			int[] trueOrder = truth.topologicalOrder();
			// learners that timed out on this network are not run on larger samples
			Map<String, Integer> timedOutAt = new LinkedHashMap<String, Integer>();
			for (int size : sizes) {
				for (long seed : seeds) {
					Dataset train = data.train.get(seed).head(size);
					LearningTask task = new LearningTask(name, train, seed, trueOrder, presentationOrder(truth.size(), seed));
					Result trueNetwork = score(reference(TRUE_NETWORK, task), truth, truth, train, data.test, Double.NaN);
					trueNetwork.testLogLikelihood = data.truth.logLikelihood(data.test) / data.test.size();
					results.add(trueNetwork);
					results.add(score(reference(TRUE_STRUCTURE, task), truth, truth, train, data.test, Double.NaN));
					results.add(score(reference(EMPTY_GRAPH, task), new Dag(truth.getNames()), truth, train, data.test, Double.NaN));
					for (StructureLearner learner : learners) {
						Result row = reference(learner.getName(), task);
						Integer limit = timedOutAt.get(learner.getName());
						if (limit != null && size >= limit) {
							row.status = "skipped";
							row.message = "timed out at " + limit + " cases";
							results.add(row);
							continue;
						}
						long start = System.nanoTime();
						Future<Dag> future = executor.submit(() -> learner.learn(task));
						try {
							Dag dag = future.get(timeoutSeconds, TimeUnit.SECONDS);
							results.add(score(row, dag, truth, train, data.test, (System.nanoTime() - start) / 1e9));
						} catch (TimeoutException e) {
							future.cancel(true);
							// the learner may not stop: leave its thread behind and start a new one
							executor.shutdownNow();
							executor = newExecutor();
							row.status = "timeout";
							row.seconds = timeoutSeconds;
							row.message = "over " + timeoutSeconds + " s";
							timedOutAt.put(learner.getName(), size);
							results.add(row);
						} catch (Exception e) {
							Throwable cause = e.getCause() != null ? e.getCause() : e;
							row.status = "error";
							row.message = cause.toString();
							results.add(row);
						}
						log.println(String.format(Locale.ROOT, "%s n=%d seed=%d %s: %s %s", name, size, seed,
								learner.getName(), row.status, row.status.equals("ok") ? "SHD " + row.shd : row.message));
					}
					for (ExternalResults.Run run : external) {
						if (run.network.equals(name) && run.size == size && run.seed == seed) {
							Result row = reference(run.learner, task);
							row.status = run.status;
							row.message = run.message;
							if ("ok".equals(run.status)) {
								try {
									score(row, run.toDag(truth.getNames()), truth, train, data.test, run.seconds);
								} catch (RuntimeException e) {
									row.status = "error";
									row.message = e.toString();
								}
							} else {
								row.seconds = run.seconds;
							}
							results.add(row);
						}
					}
				}
			}
		}
		executor.shutdownNow();
		return results;
	}

	private static ExecutorService newExecutor() {
		return Executors.newSingleThreadExecutor(r -> {
			Thread t = new Thread(r, "learning-benchmark");
			t.setDaemon(true);
			return t;
		});
	}

	private static Result reference(String learner, LearningTask task) {
		Result row = new Result();
		row.network = task.getNetwork();
		row.size = task.getData().size();
		row.seed = task.getSeed();
		row.learner = learner;
		return row;
	}

	/**
	 * Fills the metrics of a row from a learned structure and the true one. A partially directed
	 * result (undirected edges) is scored as is for SHD and the skeleton, and through its DAG
	 * extension ({@link StructureMetrics#extend(Dag)}) for the CPDAG SHD, log-likelihood and BIC.
	 */
	static Result score(Result row, Dag learned, Dag truth, Dataset train, Dataset test, double seconds) {
		row.seconds = seconds;
		row.arcs = StructureMetrics.adjacencyCount(learned);
		row.shd = StructureMetrics.shd(truth, learned);
		row.precision = StructureMetrics.skeletonPrecision(truth, learned);
		row.recall = StructureMetrics.skeletonRecall(truth, learned);
		Dag dag = learned;
		if (!learned.isAcyclic()) {
			StructureMetrics.Extension extension = StructureMetrics.extend(learned);
			if (extension == null) {
				row.status = "cyclic";
				row.message = "the learned arcs form a cycle";
				return row;
			}
			dag = extension.dag;
			if (!extension.consistent) {
				row.message = "undirected edges have no consistent extension; oriented along the arcs";
			}
		}
		row.shdCpdag = StructureMetrics.shdCpdag(truth, dag);
		row.testLogLikelihood = DiscreteBayesNet.fit(dag, train, FIT_ESS).logLikelihood(test) / test.size();
		row.bicPerCase = DiscreteBayesNet.bic(dag, train) / train.size();
		return row;
	}

	/** Writes the rows as CSV (header {@code network,size,seed,learner,status,...}). */
	public static void writeCsv(List<Result> results, File file) throws IOException {
		mkParent(file);
		try (PrintWriter out = new PrintWriter(new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
			out.println(Result.HEADER);
			for (Result row : results) {
				out.println(row.toCsv());
			}
		}
	}

	private static void mkParent(File file) {
		File parent = file.getAbsoluteFile().getParentFile();
		if (parent != null) {
			parent.mkdirs();
		}
	}

	/**
	 * Writes the Markdown results page: a headline table (CPDAG SHD at the largest size) and one
	 * table per network with every metric, averaged over the seeds.
	 * 
	 * @param results the rows of {@link #run()}.
	 * @param file    the page to write.
	 * @param preface text put under the title (how the page was made), may be empty.
	 */
	public void writeMarkdown(List<Result> results, File file, String preface) throws IOException {
		mkParent(file);
		Set<String> learnerNames = new LinkedHashSet<String>();
		for (Result row : results) {
			learnerNames.add(row.learner);
		}
		int largest = sizes.get(sizes.size() - 1);
		try (PrintWriter out = new PrintWriter(new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
			out.println("# Learning benchmark: results");
			out.println();
			out.println("<!-- Generated by LearningBenchmark (modules/unbbayes.learning/bench/run.sh). Do not edit by hand. -->");
			out.println();
			if (!preface.isEmpty()) {
				out.println(preface);
				out.println();
			}
			out.println("Means over seeds " + seeds + "; \u00b1 is the standard deviation. SHD counts node pairs that differ "
					+ "(missing, extra or reversed arc: 1 each); lower is better. Log-likelihood is per held-out case, "
					+ "in nats (higher is better). BIC is per training case (higher is better). "
					+ "Method and analysis: [learning-benchmark.md](learning-benchmark.md).");
			out.println();
			out.println("## CPDAG SHD at " + String.format(Locale.ROOT, "%,d", largest) + " cases");
			out.println();
			StringBuilder header = new StringBuilder("| Learner |");
			StringBuilder rule = new StringBuilder("|---|");
			for (String name : networks) {
				header.append(' ').append(name).append(" |");
				rule.append("---:|");
			}
			out.println(header);
			out.println(rule);
			for (String learner : learnerNames) {
				if (learner.equals(TRUE_NETWORK) || learner.equals(TRUE_STRUCTURE)) {
					continue;
				}
				StringBuilder line = new StringBuilder("| " + learner + " |");
				for (String name : networks) {
					List<Result> rows = select(results, name, largest, learner);
					line.append(' ').append(rows.isEmpty() ? "" : cell(rows, r -> r.shdCpdag < 0 ? Double.NaN : r.shdCpdag, 1, true)).append(" |");
				}
				out.println(line);
			}
			for (String name : networks) {
				List<Result> truthRows = select(results, name, sizes.get(0), TRUE_NETWORK);
				out.println();
				out.println("## " + name);
				out.println();
				if (!truthRows.isEmpty()) {
					Result t = truthRows.get(0);
					out.println(String.format(Locale.ROOT, "%d arcs. Held-out log-likelihood of the true network with its own tables: %.4f per case.",
							t.arcs, t.testLogLikelihood));
					out.println();
				}
				out.println("| Learner | Cases | Runs ok | Arcs | SHD | CPDAG SHD | Skeleton precision | Skeleton recall | Held-out log-lik. | BIC | Time (s) |");
				out.println("|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|");
				for (String learner : learnerNames) {
					if (learner.equals(TRUE_NETWORK)) {
						continue;
					}
					for (int size : sizes) {
						List<Result> rows = select(results, name, size, learner);
						if (rows.isEmpty()) {
							continue;
						}
						List<Result> ok = new ArrayList<Result>();
						Set<String> problems = new LinkedHashSet<String>();
						for (Result r : rows) {
							if ("ok".equals(r.status)) {
								ok.add(r);
							} else {
								problems.add(r.status);
							}
						}
						String runs = ok.size() + "/" + rows.size() + (problems.isEmpty() ? "" : " (" + String.join(", ", problems) + ")");
						boolean reference = learner.startsWith("Reference:");
						out.println("| " + learner + " | " + String.format(Locale.ROOT, "%,d", size) + " | " + runs + " | "
								+ cell(ok, r -> r.arcs, 1, false) + " | " + cell(ok, r -> r.shd, 1, true) + " | "
								+ cell(ok, r -> r.shdCpdag, 1, true) + " | " + cell(ok, r -> r.precision, 2, false) + " | "
								+ cell(ok, r -> r.recall, 2, false) + " | " + cell(ok, r -> r.testLogLikelihood, 4, false) + " | "
								+ cell(ok, r -> r.bicPerCase, 4, false) + " | "
								+ (reference ? "" : cell(timed(rows), r -> r.seconds, 2, false)) + " |");
					}
				}
			}
		}
	}

	/** Rows that have a time: ok runs and time-outs (which count at the limit). */
	private static List<Result> timed(List<Result> rows) {
		List<Result> ret = new ArrayList<Result>();
		for (Result r : rows) {
			if (("ok".equals(r.status) || "cyclic".equals(r.status) || "timeout".equals(r.status)) && !Double.isNaN(r.seconds)) {
				ret.add(r);
			}
		}
		return ret;
	}

	private static List<Result> select(List<Result> results, String network, int size, String learner) {
		List<Result> ret = new ArrayList<Result>();
		for (Result r : results) {
			if (r.network.equals(network) && r.size == size && r.learner.equals(learner)) {
				ret.add(r);
			}
		}
		return ret;
	}

	/** A metric of a row. */
	interface Metric {
		double of(Result row);
	}

	/** @return the mean of the metric over the rows, with the standard deviation if asked. */
	static String cell(List<Result> rows, Metric metric, int decimals, boolean withSd) {
		double sum = 0;
		int count = 0;
		for (Result r : rows) {
			double v = metric.of(r);
			if (!Double.isNaN(v)) {
				sum += v;
				count++;
			}
		}
		if (count == 0) {
			return "\u2013";
		}
		double mean = sum / count;
		String ret = String.format(Locale.ROOT, "%." + decimals + "f", mean);
		if (withSd && count > 1) {
			double squares = 0;
			for (Result r : rows) {
				double v = metric.of(r);
				if (!Double.isNaN(v)) {
					squares += (v - mean) * (v - mean);
				}
			}
			ret += String.format(Locale.ROOT, " \u00b1 %." + decimals + "f", Math.sqrt(squares / (count - 1)));
		}
		return ret;
	}

	private static String number(double value, int decimals) {
		return Double.isNaN(value) ? "" : String.format(Locale.ROOT, "%." + decimals + "f", value);
	}

	/**
	 * Command-line entry point; see the class comment. Exits with status 0 on success, 2 on bad
	 * arguments.
	 */
	public static void main(String[] args) throws Exception {
		// the learners print progress on stdout: keep stdout for nothing, so logs stay readable
		PrintStream err = System.err;
		System.setOut(new PrintStream(new java.io.OutputStream() {
			@Override
			public void write(int b) {
			}
		}));
		if (args.length == 0 || !(args[0].equals("sample") || args[0].equals("run"))) {
			err.println("usage: LearningBenchmark sample|run --work DIR [--networks a,b] [--sizes 100,1000] [--seeds 1,2]"
					+ " [--learners " + String.join(",", defaultLearners().keySet()) + "] [--timeout SECONDS]"
					+ " [--download true] [--cache DIR] [--csv FILE] [--markdown FILE] [--preface TEXT]");
			System.exit(2);
		}
		Map<String, String> options = new LinkedHashMap<String, String>();
		for (int i = 1; i + 1 < args.length; i += 2) {
			if (!args[i].startsWith("--")) {
				throw new IllegalArgumentException("expected an option, found " + args[i]);
			}
			options.put(args[i].substring(2), args[i + 1]);
		}
		LearningBenchmark bench = new LearningBenchmark();
		File work = new File(options.containsKey("work") ? options.get("work") : "bench-work");
		bench.setWork(work);
		if (options.containsKey("download")) {
			bench.setDownload(Boolean.parseBoolean(options.get("download")));
		}
		if (options.containsKey("cache")) {
			bench.setCache(new File(options.get("cache")));
		}
		if (options.containsKey("networks")) {
			bench.setNetworks(Arrays.asList(options.get("networks").split(",")));
		}
		if (options.containsKey("sizes")) {
			List<Integer> sizes = new ArrayList<Integer>();
			for (String s : options.get("sizes").split(",")) {
				sizes.add(Integer.parseInt(s.trim()));
			}
			bench.setSizes(sizes);
		}
		if (options.containsKey("seeds")) {
			List<Long> seeds = new ArrayList<Long>();
			for (String s : options.get("seeds").split(",")) {
				seeds.add(Long.parseLong(s.trim()));
			}
			bench.setSeeds(seeds);
		}
		if (options.containsKey("timeout")) {
			bench.setTimeoutSeconds(Long.parseLong(options.get("timeout")));
		}
		if (args[0].equals("sample")) {
			bench.sample();
			return;
		}
		Map<String, StructureLearner> known = defaultLearners();
		String keys = options.containsKey("learners") ? options.get("learners") : String.join(",", known.keySet());
		for (String key : keys.split(",")) {
			key = key.trim();
			if (key.isEmpty() || key.equals("none")) {
				continue;
			}
			StructureLearner learner = known.get(key);
			if (learner == null) {
				throw new IllegalArgumentException("unknown learner " + key + "; known: " + known.keySet());
			}
			bench.addLearner(learner);
		}
		List<Result> results = bench.run();
		File csv = new File(options.containsKey("csv") ? options.get("csv") : new File(work, "results.csv").getPath());
		File markdown = new File(options.containsKey("markdown") ? options.get("markdown") : new File(work, "results.md").getPath());
		writeCsv(results, csv);
		bench.writeMarkdown(results, markdown, options.containsKey("preface") ? options.get("preface") : "");
		err.println("wrote " + csv + " and " + markdown);
	}
}
