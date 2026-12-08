package unbbayes.learning.bench;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Structures learned outside UnBBayes (pgmpy, R bnlearn), read back so that the benchmark scores
 * them exactly as it scores its own learners (issue #828). The baseline scripts write one text file
 * per run under {@code <work>/external/<tool>/}, of {@code key=value} lines:
 *
 * <pre>
 * learner=pgmpy HC (BIC)
 * network=asia
 * size=1000
 * seed=1
 * status=ok            (or error / timeout; then no arcs)
 * seconds=0.42         (time of the structure search alone)
 * arc=smoke,lung       (one line per arc: from,to)
 * </pre>
 */
public final class ExternalResults {

	/** One run of an external learner. */
	public static final class Run {
		/** The learner's name in the results. */
		public String learner;
		/** The network name. */
		public String network;
		/** The number of training cases. */
		public int size;
		/** The seed. */
		public long seed;
		/** "ok", "error" or "timeout". */
		public String status = "ok";
		/** Seconds the structure search took, as the script measured it. */
		public double seconds = Double.NaN;
		/** Arcs as {from, to} names. */
		public final List<String[]> arcs = new ArrayList<String[]>();
		/** An error message, if any. */
		public String message = "";

		/** @return the arcs as a graph over these names; unknown names are an error. */
		public Dag toDag(String[] names) {
			Dag dag = new Dag(names);
			for (String[] arc : arcs) {
				dag.addArc(arc[0], arc[1]);
			}
			return dag;
		}
	}

	private ExternalResults() {
	}

	/** @return every run found under {@code folder} (searched recursively for {@code *.txt}). */
	public static List<Run> readAll(File folder) throws IOException {
		List<Run> ret = new ArrayList<Run>();
		File[] files = folder.listFiles();
		if (files == null) {
			return ret;
		}
		Arrays.sort(files);
		for (File file : files) {
			if (file.isDirectory()) {
				ret.addAll(readAll(file));
			} else if (file.getName().endsWith(".txt")) {
				ret.add(read(file));
			}
		}
		return ret;
	}

	/** Reads one result file. */
	public static Run read(File file) throws IOException {
		Run run = new Run();
		try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
			String line;
			while ((line = in.readLine()) != null) {
				int eq = line.indexOf('=');
				if (eq < 0) {
					continue;
				}
				String key = line.substring(0, eq).trim(), value = line.substring(eq + 1).trim();
				if ("learner".equals(key)) {
					run.learner = value;
				} else if ("network".equals(key)) {
					run.network = value;
				} else if ("size".equals(key)) {
					run.size = Integer.parseInt(value);
				} else if ("seed".equals(key)) {
					run.seed = Long.parseLong(value);
				} else if ("status".equals(key)) {
					run.status = value;
				} else if ("seconds".equals(key)) {
					run.seconds = Double.parseDouble(value);
				} else if ("message".equals(key)) {
					run.message = value;
				} else if ("arc".equals(key)) {
					String[] parts = value.split(",");
					if (parts.length != 2) {
						throw new IOException(file + ": bad arc " + value);
					}
					run.arcs.add(new String[] { parts[0].trim(), parts[1].trim() });
				}
			}
		}
		if (run.learner == null || run.network == null || run.size <= 0) {
			throw new IOException(file + " lacks learner, network or size");
		}
		return run;
	}
}
