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

	public static JSONObject run(File h9dir, String theoryName, String caseName, int index) throws Exception {
		long start = System.currentTimeMillis();
		File dir = new File(h9dir, theoryName);
		JSONObject theory = read(new File(dir, "theory.json"));
		JSONObject fx = read(new File(dir, caseName.endsWith(".json") ? caseName : caseName + ".json"));
		JSONObject query = fx.getJSONArray("queries").getJSONObject(index);
		String attr = query.getString("attr");
		JSONArray order = fx.getJSONObject("states").getJSONArray("order");
		List<String> before = new ArrayList<String>();
		for (int k = 0; k < order.length() && !order.getString(k).equals(attr); k++) {
			before.add(order.getString(k));
		}
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(theory, theoryName);
		if (query.has("evidence")) {
			Findings.load(mebn, fx, new ArrayList<String>());
			JSONArray ev = query.getJSONArray("evidence");
			for (int e = 0; e < ev.length(); e++) {
				JSONObject o = ev.getJSONObject(e);
				Findings.observe(mebn, o.getString("attr"), o.getString("entity"), o.getInt("state"));
			}
		} else {
			Findings.load(mebn, fx, before);
		}
		RoundTrip.Result r = RoundTrip.query(mebn, exporter, attr, query.getString("entity"));
		JSONArray expected = query.getJSONArray("expected");
		double worst = 0;
		for (int i = 0; i < expected.length(); i++) {
			worst = Math.max(worst, Math.abs(expected.getDouble(i) - r.marginals[i]));
		}
		return new JSONObject().put("key", theoryName + ":" + caseName.replace(".json", "") + ":" + index).put("kind", kind(query)).put("attr", attr)
				.put("entity", query.getString("entity")).put("difference", worst).put("seconds", (System.currentTimeMillis() - start) / 1000.0)
				.put("largest_clique_cells", r.largestCliqueCells).put("total_clique_cells", r.totalCliqueCells);
	}

	/** The kind of a query as H9Test reports it: a hidden-cause query is split by whether it has any other evidence. */
	static String kind(JSONObject query) {
		String kind = query.optString("kind", "all_causes");
		if (kind.equals("hidden_cause")) {
			return query.getJSONArray("evidence").length() == 0 ? "hidden_cause, no other evidence" : "hidden_cause, with evidence";
		}
		return kind;
	}

	public static void main(String[] args) throws Exception {
		if (args.length != 4) {
			System.err.println("usage: H9Query H9DIR THEORY CASE INDEX");
			System.exit(2);
		}
		JSONObject out = run(new File(args[0]), args[1], args[2], Integer.parseInt(args[3]));
		System.out.println("H9Q " + out);
		System.exit(0);
	}
}
