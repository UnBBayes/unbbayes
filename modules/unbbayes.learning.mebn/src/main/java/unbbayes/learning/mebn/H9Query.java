package unbbayes.learning.mebn;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * One H9 query in its own JVM (R27): {@code java -Xmx19g ... H9Query H9DIR THEORY CASE INDEX} loads the theory and the case, answers query INDEX
 * through the engine as H9Test does, and prints one line {@code H9Q {json}} with the difference to the learner's posterior (the worst over the
 * states), the time, and the cells of the largest clique and of all cliques of the junction tree. {@code python -m mebn_learning.h9_run} starts it
 * once per query and measures the process's peak memory from outside. A query that cannot be answered ends the JVM (an OutOfMemoryError is
 * reported by the driver as an R23 row).
 * <p>
 * The record names its form ({@code form}: {@code direct} or {@code hub}). The memory run measures each query in both forms, each in its own JVM
 * (R45 on #2076): the direct form with {@code -Dh9.hubcounts=false}, which H9 judges, and the hub form, the exporter's default, reported beside it.
 */
public final class H9Query {

	private H9Query() {
	}

	private static JSONObject read(File f) throws Exception {
		return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
	}

	/** A query loaded with its theory and findings, ready for the engine. */
	private static final class Prepared {
		TheoryExporter exporter;
		MultiEntityBayesianNetwork mebn;
		JSONObject query;
		String attr;
	}

	private static Prepared prepare(JSONObject theory, String theoryName, JSONObject fx, int index) throws Exception {
		return prepare(theory, theoryName, fx, index, null);
	}

	/**
	 * @param hubCounts the form to export: {@code true} the hub form, {@code false} the direct form ({@code h9.hubcounts=false}), {@code null} the
	 *            exporter's default (the hub form unless {@code -Dh9.hubcounts=false} is set for the JVM)
	 */
	private static Prepared prepare(JSONObject theory, String theoryName, JSONObject fx, int index, Boolean hubCounts) throws Exception {
		Prepared p = new Prepared();
		p.query = fx.getJSONArray("queries").getJSONObject(index);
		p.attr = p.query.getString("attr");
		JSONArray order = fx.getJSONObject("states").getJSONArray("order");
		List<String> before = new ArrayList<String>();
		for (int k = 0; k < order.length() && !order.getString(k).equals(p.attr); k++) {
			before.add(order.getString(k));
		}
		p.exporter = new TheoryExporter();
		if (hubCounts != null) {
			p.exporter.setHubCounts(hubCounts.booleanValue());
		}
		p.mebn = p.exporter.export(theory, theoryName);
		if (p.query.has("evidence")) {
			Findings.load(p.mebn, fx, new ArrayList<String>());
			JSONArray ev = p.query.getJSONArray("evidence");
			for (int e = 0; e < ev.length(); e++) {
				JSONObject o = ev.getJSONObject(e);
				Findings.observe(p.mebn, o.getString("attr"), o.getString("entity"), o.getInt("state"));
			}
		} else {
			Findings.load(p.mebn, fx, before);
		}
		return p;
	}

	private static String key(String theoryName, String caseName, int index) {
		return theoryName + ":" + caseName.replace(".json", "") + ":" + index;
	}

	public static JSONObject run(File h9dir, String theoryName, String caseName, int index) throws Exception {
		long start = System.currentTimeMillis();
		File dir = new File(h9dir, theoryName);
		JSONObject theory = read(new File(dir, "theory.json"));
		JSONObject fx = read(new File(dir, caseName.endsWith(".json") ? caseName : caseName + ".json"));
		Prepared p = prepare(theory, theoryName, fx, index);
		RoundTrip.Result r = RoundTrip.query(p.mebn, p.exporter, p.attr, p.query.getString("entity"));
		JSONArray expected = p.query.getJSONArray("expected");
		double worst = 0;
		for (int i = 0; i < expected.length(); i++) {
			worst = Math.max(worst, Math.abs(expected.getDouble(i) - r.marginals[i]));
		}
		return withDouble(new JSONObject(), r.doubleMarginals, r.doubleError, expected).put("key", key(theoryName, caseName, index)).put("form", p.exporter.isHubCounts() ? "hub" : "direct").put("kind", kind(p.query)).put("attr", p.attr)
				.put("entity", p.query.getString("entity")).put("difference", worst).put("seconds", (System.currentTimeMillis() - start) / 1000.0)
				.put("largest_clique_cells", r.largestCliqueCells).put("total_clique_cells", r.totalCliqueCells).put("hub_count_nodes", RoundTrip.lastHubCountNodes).put("hub_count_families", new JSONArray(RoundTrip.lastHubFamilies))
				.put("triangulation", RoundTrip.lastTriangulation == null ? JSONObject.NULL : RoundTrip.lastTriangulation);
	}

	/** One form of one query, as {@link #form} runs it: the posterior, or why none (an out-of-memory error), and the size of the largest clique. */
	private static final class Form {
		double[] marginals;
		long cells = -1;
		String error;
		/** {@code out_of_memory}: the form did not fit; {@code not_built}: the build or the inference threw, which is not a size question (R34). */
		String errorKind;
		double seconds;
		/** R43: the posterior in double precision (a record beside {@link #marginals}), or why there is none. */
		double[] doubleMarginals;
		String doubleError;
	}

	/**
	 * R43: the double-precision record of a posterior, next to the float32 one: {@code double_vs_learner} (its worst difference to the learner's
	 * expected values), {@code double_marginals}, and {@code double_error} when it could not be computed (then the first two are null). Never read
	 * as a verdict: the float32 difference is the one the run is judged on.
	 */
	static JSONObject withDouble(JSONObject out, double[] doubleMarginals, String doubleError, JSONArray expected) {
		if (doubleMarginals == null) {
			return out.put("double_vs_learner", JSONObject.NULL).put("double_marginals", JSONObject.NULL).put("double_error", doubleError == null ? "not computed" : doubleError);
		}
		double worst = 0;
		for (int i = 0; i < expected.length(); i++) {
			worst = Math.max(worst, Math.abs(expected.getDouble(i) - doubleMarginals[i]));
		}
		return out.put("double_vs_learner", worst).put("double_marginals", new JSONArray(doubleMarginals)).put("double_error", JSONObject.NULL);
	}

	private static Form answer(File h9dir, String theoryName, String caseName, int index, boolean hubCounts) throws Exception {
		String before = System.getProperty("h9.hubcounts");
		if (hubCounts) {
			System.clearProperty("h9.hubcounts");
		} else {
			System.setProperty("h9.hubcounts", "false");
		}
		Form f = new Form();
		long start = System.currentTimeMillis();
		Prepared p = null;
		try {
			File dir = new File(h9dir, theoryName);
			p = prepare(read(new File(dir, "theory.json")), theoryName, read(new File(dir, caseName.endsWith(".json") ? caseName : caseName + ".json")), index);
			RoundTrip.Result r = RoundTrip.query(p.mebn, p.exporter, p.attr, p.query.getString("entity"));
			f.marginals = r.marginals;
			f.doubleMarginals = r.doubleMarginals;
			f.doubleError = r.doubleError;
			f.cells = r.largestCliqueCells;
		} catch (OutOfMemoryError e) {
			f.error = "OutOfMemoryError";
			f.errorKind = "out_of_memory";
			f.marginals = null;
			if (p != null) { // the triangulation alone is far smaller than the tables: the size of what did not fit
				try {
					f.cells = RoundTrip.largestCliqueBeforeInference(p.mebn, p.exporter, p.attr, p.query.getString("entity"));
				} catch (Throwable t) {
					f.cells = -1;
				}
			}
		} catch (Exception | StackOverflowError e) {
			f.error = e.toString();
			f.errorKind = "not_built";
			f.marginals = null;
		} finally {
			if (before == null) {
				System.clearProperty("h9.hubcounts");
			} else {
				System.setProperty("h9.hubcounts", before);
			}
		}
		f.seconds = (System.currentTimeMillis() - start) / 1000.0;
		return f;
	}

	/**
	 * One form of one query in this JVM (R28 comparison, #2297; R33, R34): {@code hub} is the default exporter, otherwise the direct form
	 * ({@code h9.hubcounts=false}). The record has the largest clique, the posterior, its difference to the learner's and the time; a form that runs
	 * out of memory has {@code error_kind: out_of_memory} (and the size of its triangulation, when that fits), any other exception {@code error_kind:
	 * not_built} with the error, which is not a size question. The driver starts one JVM per form, so one form's memory never counts against the
	 * other's, and compares the two posteriors itself.
	 */
	public static JSONObject form(File h9dir, String theoryName, String caseName, int index, boolean hubCounts) throws Exception {
		File dir = new File(h9dir, theoryName);
		JSONObject fx = read(new File(dir, caseName.endsWith(".json") ? caseName : caseName + ".json"));
		JSONObject query = fx.getJSONArray("queries").getJSONObject(index);
		JSONArray expected = query.getJSONArray("expected");
		Form f = answer(h9dir, theoryName, caseName, index, hubCounts);
		JSONObject out = new JSONObject().put("key", key(theoryName, caseName, index)).put("form", hubCounts ? "hub" : "direct")
				.put("kind", kind(query)).put("pruner", RoundTrip.pruner()).put("seconds", f.seconds)
				.put("largest_clique_cells", f.cells < 0 ? JSONObject.NULL : f.cells)
				.put("triangulation", RoundTrip.lastTriangulation == null ? JSONObject.NULL : RoundTrip.lastTriangulation);
		if (f.error != null) {
			return out.put("error", f.error).put("error_kind", f.errorKind);
		}
		double worst = 0;
		for (int i = 0; i < expected.length(); i++) {
			worst = Math.max(worst, Math.abs(expected.getDouble(i) - f.marginals[i]));
		}
		return withDouble(out, f.doubleMarginals, f.doubleError, expected).put("vs_learner", worst).put("marginals", new JSONArray(f.marginals));
	}

	/**
	 * The largest clique of one query in both forms, each triangulated before inference (no tables, no propagation; R45 on #2076). The direct form
	 * ({@code h9.hubcounts=false}) is the one H9 judges and the hub form is reported beside it, so the size cap must see both:
	 * {@code largest_clique_cells} is the larger of the two, the value the cap compares with L, and {@code direct_largest_clique_cells} and
	 * {@code hub_largest_clique_cells} are each form's own. {@code triangulation} is the direct form's report and {@code hub_triangulation} the hub
	 * form's; the hub counts are the hub form's. A form that cannot be built throws: the query has no size.
	 */
	public static JSONObject sizes(File h9dir, String theoryName, String caseName, int index) throws Exception {
		File dir = new File(h9dir, theoryName);
		JSONObject theory = read(new File(dir, "theory.json"));
		JSONObject fx = read(new File(dir, caseName.endsWith(".json") ? caseName : caseName + ".json"));
		Prepared d = prepare(theory, theoryName, fx, index, Boolean.FALSE);
		long direct = RoundTrip.largestCliqueBeforeInference(d.mebn, d.exporter, d.attr, d.query.getString("entity"));
		Object directTriangulation = RoundTrip.lastTriangulation == null ? JSONObject.NULL : RoundTrip.lastTriangulation;
		Prepared h = prepare(theory, theoryName, fx, index, Boolean.TRUE);
		long hub = RoundTrip.largestCliqueBeforeInference(h.mebn, h.exporter, h.attr, h.query.getString("entity"));
		return new JSONObject().put("key", key(theoryName, caseName, index)).put("kind", kind(d.query))
				.put("largest_clique_cells", Math.max(direct, hub)).put("direct_largest_clique_cells", direct).put("hub_largest_clique_cells", hub)
				.put("larger_form", direct > hub ? "direct" : hub > direct ? "hub" : "equal")
				.put("hub_count_nodes", RoundTrip.lastHubCountNodes).put("hub_count_families", new JSONArray(RoundTrip.lastHubFamilies))
				.put("triangulation", directTriangulation)
				.put("hub_triangulation", RoundTrip.lastTriangulation == null ? JSONObject.NULL : RoundTrip.lastTriangulation);
	}

	/** The kind of a query as H9Test reports it: a hidden-cause query is split by whether it has any other evidence. */
	static String kind(JSONObject query) {
		String kind = query.optString("kind", "all_causes");
		if (kind.equals("hidden_cause")) {
			return query.getJSONArray("evidence").length() == 0 ? "hidden_cause, no other evidence" : "hidden_cause, with evidence";
		}
		return kind;
	}

	private static String where(Class<?> c) {
		java.security.CodeSource cs = c.getProtectionDomain().getCodeSource();
		return cs == null || cs.getLocation() == null ? "unknown" : cs.getLocation().getPath();
	}

	/**
	 * The engine this JVM runs on: where the core and the MEBN plug-in are loaded from, and whether each has the fix that H9 needs, found by
	 * reflection: {@code PotentialTable.NORMALIZE_TOLERANCE} (#2124, the normalisation tolerance of 1e-6 for #2091) and
	 * {@code SSBNNode.getAllArgumentsForMFrag(MFrag)} (#2093, two inputs of one resident bound to one SSBN node), and the minimum-fill triangulation of
	 * #2109/#2116 ({@code JunctionTreeAlgorithm.getMinFillNode(List)}), which changes the clique sizes the harness measures.
	 */
	public static JSONObject engine() {
		boolean core;
		try {
			unbbayes.prs.bn.PotentialTable.class.getDeclaredField("NORMALIZE_TOLERANCE");
			core = true;
		} catch (NoSuchFieldException e) {
			core = false;
		}
		boolean minFill;
		try {
			unbbayes.prs.bn.JunctionTreeAlgorithm.class.getDeclaredMethod("getMinFillNode", java.util.List.class);
			minFill = true;
		} catch (NoSuchMethodException e) {
			minFill = false;
		}
		boolean restarts;
		JSONObject constants = new JSONObject();
		try {
			unbbayes.prs.bn.JunctionTreeAlgorithm.class.getMethod("getLastTriangulationReport");
			restarts = true;
			for (String name : new String[] { "DEFAULT_TRIANGULATION_RESTARTS", "DEFAULT_TRIANGULATION_PATIENCE", "DEFAULT_TRIANGULATION_RESTART_SEED",
					"DEFAULT_TRIANGULATION_RESTART_THRESHOLD_CELLS", "DEFAULT_TRIANGULATION_SAFETY_NET_MILLIS" }) {
				constants.put(name, unbbayes.prs.bn.JunctionTreeAlgorithm.class.getField(name).get(null));
			}
		} catch (NoSuchMethodException e) {
			restarts = false;
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
		boolean plugin;
		try {
			unbbayes.prs.mebn.ssbn.SSBNNode.class.getMethod("getAllArgumentsForMFrag", unbbayes.prs.mebn.MFrag.class);
			plugin = true;
		} catch (NoSuchMethodException e) {
			plugin = false;
		}
		return new JSONObject().put("core_source", where(unbbayes.prs.bn.PotentialTable.class)).put("core_has_2124_tolerance", core).put("core_has_2109_min_fill", minFill).put("core_has_2151_restarts", restarts).put("exporter_hub_counts_default", new TheoryExporter().isHubCounts() && !new TheoryExporter().isAnyChain()).put("triangulation_constants", constants)
				.put("plugin_source", where(unbbayes.prs.mebn.ssbn.SSBNNode.class)).put("plugin_has_2093", plugin)
				.put("harness_source", where(H9Query.class)).put("pruner", RoundTrip.pruner()).put("pruner_forced", System.getProperty("h9.pruner") == null ? JSONObject.NULL : System.getProperty("h9.pruner")).put("java", System.getProperty("java.version"));
	}

	/**
	 * {@code H9Query --engine} prints the engine this JVM runs on (one {@code H9E {json}} line); {@code H9Query H9DIR THEORY CASE INDEX} answers one query in the
	 * JVM's form (the direct form with {@code -Dh9.hubcounts=false}, else the hub form); {@code H9Query --sizes H9DIR [THEORY-PREFIX]} prints the largest clique, triangulated before
	 * inference, of every query of every case in both forms in one JVM, one {@code H9S {json}} line each (a query that cannot be built prints its error).
	 */
	/**
	 * R31's pruner identity for one query in one form: the pruning input of the SSBN, the nodes the core's pruner removes and the nodes the old
	 * route-enumerating pruner ({@code -Dh9.oldpruner=CLASS}) removes, with the old one bounded to {@code boundMillis}.
	 */
	public static JSONObject prune(File h9dir, String theoryName, String caseName, int index, boolean hubCounts, long boundMillis) throws Exception {
		String before = System.getProperty("h9.hubcounts");
		if (hubCounts) {
			System.clearProperty("h9.hubcounts");
		} else {
			System.setProperty("h9.hubcounts", "false");
		}
		JSONObject out = new JSONObject().put("key", key(theoryName, caseName, index)).put("form", hubCounts ? "hub" : "direct");
		final JSONObject[] result = new JSONObject[1];
		try {
			File dir = new File(h9dir, theoryName);
			Prepared p = prepare(read(new File(dir, "theory.json")), theoryName, read(new File(dir, caseName.endsWith(".json") ? caseName : caseName + ".json")), index);
			RoundTrip.pruneProbe = ssbn -> {
				try {
					result[0] = PrunerIdentity.compare(ssbn, boundMillis);
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			};
			try {
				RoundTrip.query(p.mebn, p.exporter, p.attr, p.query.getString("entity"));
				out.put("status", "not_pruned");
			} catch (RuntimeException e) {
				boolean done = false;
				for (Throwable t = e; t != null && !done; t = t.getCause()) {
					done = t instanceof RoundTrip.ProbeDone;
				}
				if (!done) {
					throw e;
				}
			}
			if (result[0] != null) {
				for (String k : result[0].keySet()) {
					out.put(k, result[0].get(k));
				}
			}
		} catch (Exception | StackOverflowError e) {
			out.put("status", "not_built").put("error", e.toString());
		} catch (OutOfMemoryError e) {
			out.put("status", "out_of_memory");
		} finally {
			RoundTrip.pruneProbe = null;
			if (before == null) {
				System.clearProperty("h9.hubcounts");
			} else {
				System.setProperty("h9.hubcounts", before);
			}
		}
		return out;
	}

	public static void main(String[] args) throws Exception {
		if (args.length == 1 && args[0].equals("--engine")) {
			System.out.println("H9E " + engine());
			System.exit(0);
		}
		if (args.length >= 2 && args[0].equals("--sizes")) {
			String only = args.length > 2 ? args[2] : "h9-";
			File[] theories = new File(args[1]).listFiles(f -> f.isDirectory() && f.getName().startsWith(only));
			java.util.Arrays.sort(theories);
			for (File t : theories) {
				File[] cases = t.listFiles(f -> f.getName().startsWith("case-") && f.getName().endsWith(".json"));
				java.util.Arrays.sort(cases);
				for (File c : cases) {
					int n = read(c).getJSONArray("queries").length();
					for (int q = 0; q < n; q++) {
						JSONObject out;
						try {
							out = sizes(new File(args[1]), t.getName(), c.getName(), q);
						} catch (Throwable e) {
							out = new JSONObject().put("key", key(t.getName(), c.getName(), q)).put("error", String.valueOf(e));
						}
						System.out.println("H9S " + out);
						System.out.flush();
					}
				}
			}
			System.exit(0);
		}
		if ((args.length == 6 || args.length == 7) && args[0].equals("--prune") && (args[1].equals("hub") || args[1].equals("direct"))) {
			long bound = (args.length == 7 ? Long.parseLong(args[6]) : 120L) * 1000L;
			JSONObject out = prune(new File(args[2]), args[3], args[4], Integer.parseInt(args[5]), args[1].equals("hub"), bound);
			System.out.println("H9P " + out);
			System.out.flush();
			Runtime.getRuntime().halt(0); // the old pruner's thread may still be running after a time out
		}
		if (args.length == 6 && args[0].equals("--form") && (args[1].equals("hub") || args[1].equals("direct"))) {
			JSONObject out = form(new File(args[2]), args[3], args[4], Integer.parseInt(args[5]), args[1].equals("hub"));
			System.out.println("H9F " + out);
			System.exit(0);
		}
		if (args.length != 4) {
			System.err.println("usage: H9Query --engine | H9Query H9DIR THEORY CASE INDEX | H9Query --sizes H9DIR [THEORY-PREFIX] | H9Query --form hub|direct H9DIR THEORY CASE INDEX");
			System.exit(2);
		}
		JSONObject out = run(new File(args[0]), args[1], args[2], Integer.parseInt(args[3]));
		System.out.println("H9Q " + out);
		System.exit(0);
	}
}
