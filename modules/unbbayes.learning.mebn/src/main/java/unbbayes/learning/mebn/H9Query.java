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
		Prepared p = new Prepared();
		p.query = fx.getJSONArray("queries").getJSONObject(index);
		p.attr = p.query.getString("attr");
		JSONArray order = fx.getJSONObject("states").getJSONArray("order");
		List<String> before = new ArrayList<String>();
		for (int k = 0; k < order.length() && !order.getString(k).equals(p.attr); k++) {
			before.add(order.getString(k));
		}
		p.exporter = new TheoryExporter();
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
		return new JSONObject().put("key", key(theoryName, caseName, index)).put("kind", kind(p.query)).put("attr", p.attr)
				.put("entity", p.query.getString("entity")).put("difference", worst).put("seconds", (System.currentTimeMillis() - start) / 1000.0)
				.put("largest_clique_cells", r.largestCliqueCells).put("total_clique_cells", r.totalCliqueCells).put("hub_count_nodes", RoundTrip.lastHubCountNodes).put("hub_count_families", new JSONArray(RoundTrip.lastHubFamilies))
				.put("triangulation", RoundTrip.lastTriangulation == null ? JSONObject.NULL : RoundTrip.lastTriangulation);
	}

	/** One form of one query, as {@link #compare} runs it: the posterior, or why none (an out-of-memory error), and the size of the largest clique. */
	private static final class Form {
		double[] marginals;
		long cells = -1;
		String error;
		/** {@code out_of_memory}: the form did not fit; {@code not_built}: the build or the inference threw, which is not a size question (R34). */
		String errorKind;
		double seconds;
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

	private static void putForm(JSONObject out, String name, Form f, JSONArray expected) {
		out.put(name + "_largest_clique_cells", f.cells < 0 ? JSONObject.NULL : f.cells).put(name + "_seconds", f.seconds);
		if (f.error != null) {
			out.put(name + "_error", f.error).put(name + "_error_kind", f.errorKind);
		} else {
			double worst = 0;
			for (int i = 0; i < expected.length(); i++) {
				worst = Math.max(worst, Math.abs(expected.getDouble(i) - f.marginals[i]));
			}
			out.put(name + "_vs_learner", worst);
		}
	}

	/**
	 * One query answered by the hub-count form (the default) and then by the direct form ({@code h9.hubcounts=false}) in this JVM, for the hub-vs-direct
	 * comparison of R28 (#2297): the largest clique of each form, the difference of each posterior to the learner's, and, when both answered, the
	 * measured difference between the two ({@code hub_vs_direct}, the worst over the states). A form that runs out of memory has an
	 * {@code *_error} and no difference; the query is then unchecked, never counted as agreeing. {@code onHub} gets the record after the hub half
	 * (the driver keeps it if the direct half is killed by the memory cap).
	 */
	public static JSONObject compare(File h9dir, String theoryName, String caseName, int index, java.util.function.Consumer<JSONObject> onHub) throws Exception {
		return compare(h9dir, theoryName, caseName, index, false, onHub);
	}

	/**
	 * As {@link #compare(File, String, String, int, java.util.function.Consumer)}; with {@code directFirst} the direct form runs first, on a heap that
	 * the hub form has not touched (the driver's retry of a direct half that ran out of memory behind the hub half), and then the hub form.
	 * {@code onHub} is then not called.
	 */
	public static JSONObject compare(File h9dir, String theoryName, String caseName, int index, boolean directFirst, java.util.function.Consumer<JSONObject> onHub) throws Exception {
		File dir = new File(h9dir, theoryName);
		JSONObject fx = read(new File(dir, caseName.endsWith(".json") ? caseName : caseName + ".json"));
		JSONObject query = fx.getJSONArray("queries").getJSONObject(index);
		JSONArray expected = query.getJSONArray("expected");
		JSONObject out = new JSONObject().put("key", key(theoryName, caseName, index)).put("kind", kind(query)).put("pruner", RoundTrip.pruner());
		out.put("order", directFirst ? "direct_first" : "hub_first");
		Form hub;
		Form direct;
		double[] hubMarginals;
		if (directFirst) {
			direct = answer(h9dir, theoryName, caseName, index, false);
			hub = answer(h9dir, theoryName, caseName, index, true);
			hubMarginals = hub.marginals;
		} else {
			hub = answer(h9dir, theoryName, caseName, index, true);
			putForm(out, "hub", hub, expected);
			if (onHub != null) {
				onHub.accept(new JSONObject(out.toString()));
			}
			hubMarginals = hub.marginals;
			hub = null;
			System.gc(); // the hub form's tables are not needed for the direct half
			direct = answer(h9dir, theoryName, caseName, index, false);
		}
		if (directFirst) {
			putForm(out, "hub", hub, expected);
		}
		putForm(out, "direct", direct, expected);
		if (hubMarginals != null && direct.marginals != null) {
			double worst = 0;
			for (int i = 0; i < hubMarginals.length; i++) {
				worst = Math.max(worst, Math.abs(hubMarginals[i] - direct.marginals[i]));
			}
			out.put("hub_vs_direct", worst);
		}
		return out;
	}

	/** The largest clique of one query, triangulated before inference (no tables, no propagation). */
	public static JSONObject sizes(File h9dir, String theoryName, String caseName, int index) throws Exception {
		File dir = new File(h9dir, theoryName);
		JSONObject theory = read(new File(dir, "theory.json"));
		JSONObject fx = read(new File(dir, caseName.endsWith(".json") ? caseName : caseName + ".json"));
		Prepared p = prepare(theory, theoryName, fx, index);
		long cells = RoundTrip.largestCliqueBeforeInference(p.mebn, p.exporter, p.attr, p.query.getString("entity"));
		return new JSONObject().put("key", key(theoryName, caseName, index)).put("kind", kind(p.query))
				.put("largest_clique_cells", cells).put("hub_count_nodes", RoundTrip.lastHubCountNodes).put("hub_count_families", new JSONArray(RoundTrip.lastHubFamilies))
				.put("triangulation", RoundTrip.lastTriangulation == null ? JSONObject.NULL : RoundTrip.lastTriangulation);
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
	 * {@code H9Query --engine} prints the engine this JVM runs on (one {@code H9E {json}} line); {@code H9Query H9DIR THEORY CASE INDEX} answers one query; {@code H9Query --sizes H9DIR [THEORY-PREFIX]} prints the largest clique, triangulated before
	 * inference, of every query of every case in one JVM, one {@code H9S {json}} line each (a query that cannot be built prints its error).
	 */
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
		if ((args.length == 5 || args.length == 6) && args[0].equals("--compare")) {
			boolean directFirst = args.length == 6 && args[5].equals("direct-first");
			// the last "H9D" line is the whole record; the first is the hub half alone, which stays if the direct half is killed from outside
			JSONObject both = compare(new File(args[1]), args[2], args[3], Integer.parseInt(args[4]), directFirst, hubHalf -> {
				System.out.println("H9D " + hubHalf);
				System.out.flush();
			});
			System.out.println("H9D " + both);
			System.exit(0);
		}
		if (args.length != 4) {
			System.err.println("usage: H9Query --engine | H9Query H9DIR THEORY CASE INDEX | H9Query --sizes H9DIR [THEORY-PREFIX] | H9Query --compare H9DIR THEORY CASE INDEX [direct-first]");
			System.exit(2);
		}
		JSONObject out = run(new File(args[0]), args[1], args[2], Integer.parseInt(args[3]));
		System.out.println("H9Q " + out);
		System.exit(0);
	}
}
