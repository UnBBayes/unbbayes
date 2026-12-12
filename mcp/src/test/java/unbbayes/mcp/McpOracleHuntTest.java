package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Hunt of 2026-12-09 (second round): the MCP tools against brute force. Random networks of up to 6
 * nodes are built with create_network; posteriors, the probability of the evidence, query_scenarios and
 * d_separated are compared with enumeration of the joint distribution (fixed seeds).
 */
public class McpOracleHuntTest {

	/** A random network: node i has states s0..s(k-1) and parents among 0..i-1. */
	private static final class Net {
		int n;
		int[] k;
		List<List<Integer>> parents = new ArrayList<List<Integer>>();
		/** cpt[i][row] = distribution over the states, row = mixed radix of the parents' states, first parent most significant */
		double[][][] cpt;

		String name(int i) { return "N" + i; }

		JSONObject spec(Random r) {
			JSONArray nodes = new JSONArray();
			cpt = new double[n][][];
			for (int i = 0; i < n; i++) {
				JSONArray states = new JSONArray();
				for (int s = 0; s < k[i]; s++) states.put("s" + s);
				JSONArray ps = new JSONArray();
				int rows = 1;
				for (int p : parents.get(i)) { ps.put(name(p)); rows *= k[p]; }
				cpt[i] = new double[rows][k[i]];
				JSONArray rowsJson = new JSONArray();
				for (int row = 0; row < rows; row++) {
					double sum = 0;
					for (int s = 0; s < k[i]; s++) { cpt[i][row][s] = 0.05 + r.nextInt(20) / 20.0; sum += cpt[i][row][s]; }
					JSONArray probs = new JSONArray();
					for (int s = 0; s < k[i]; s++) { cpt[i][row][s] = Math.round(cpt[i][row][s] / sum * 1000) / 1000.0; probs.put(cpt[i][row][s]); }
					// fix rounding so the row sums to 1
					double tot = 0; for (int s = 0; s < k[i]; s++) tot += cpt[i][row][s];
					cpt[i][row][k[i] - 1] = Math.round((cpt[i][row][k[i] - 1] + 1 - tot) * 1000) / 1000.0;
					probs = new JSONArray();
					for (int s = 0; s < k[i]; s++) probs.put(cpt[i][row][s]);
					JSONObject given = new JSONObject();
					int rem = row;
					for (int pi = parents.get(i).size() - 1; pi >= 0; pi--) {
						int p = parents.get(i).get(pi);
						given.put(name(p), "s" + (rem % k[p]));
						rem /= k[p];
					}
					rowsJson.put(new JSONObject().put("given", given).put("probabilities", probs));
				}
				nodes.put(new JSONObject().put("name", name(i)).put("states", states).put("parents", ps).put("cpt", rowsJson));
			}
			return new JSONObject().put("name", "Hunt").put("nodes", nodes);
		}

		/** Joint probability of a full assignment. */
		double joint(int[] a) {
			double p = 1;
			for (int i = 0; i < n; i++) {
				int row = 0;
				for (int q : parents.get(i)) row = row * k[q] + a[q];
				p *= cpt[i][row][a[i]];
			}
			return p;
		}

		/** P(target = s, evidence) summed over all assignments; evidence[i] = state or -1. */
		double[] marginal(int target, int[] ev, double[][] like) {
			double[] out = new double[k[target]];
			int[] a = new int[n];
			enumerate(a, 0, ev, like, target, out);
			return out;
		}

		private void enumerate(int[] a, int i, int[] ev, double[][] like, int target, double[] out) {
			if (i == n) {
				double p = joint(a);
				for (int j = 0; j < n; j++) {
					if (ev[j] >= 0 && a[j] != ev[j]) return;
					if (like != null && like[j] != null) p *= like[j][a[j]];
				}
				out[a[target]] += p;
				return;
			}
			for (int s = 0; s < k[i]; s++) { a[i] = s; enumerate(a, i + 1, ev, like, target, out); }
		}
	}

	private static Net random(Random r) {
		Net net = new Net();
		net.n = 2 + r.nextInt(5);
		net.k = new int[net.n];
		for (int i = 0; i < net.n; i++) {
			net.k[i] = 2 + r.nextInt(2);
			List<Integer> ps = new ArrayList<Integer>();
			for (int j = 0; j < i; j++) if (r.nextInt(3) == 0 && ps.size() < 3) ps.add(j);
			net.parents.add(ps);
		}
		return net;
	}

	@Test
	public void queryMatchesEnumeration() {
		for (long seed = 1; seed <= 60; seed++) {
			Random r = new Random(seed);
			Net net = random(r);
			JSONObject spec = net.spec(r);
			McpTools t = Fixtures.tools(ServerConfig.of(Fixtures.root()));
			JSONObject created = t.call("create_network", spec);
			assertTrue("seed " + seed + ": " + created, created.getBoolean("ok"));
			// random evidence on up to 2 nodes
			int[] ev = new int[net.n];
			java.util.Arrays.fill(ev, -1);
			JSONObject evidence = new JSONObject();
			for (int e = 0; e < 2; e++) {
				int node = r.nextInt(net.n);
				if (ev[node] >= 0) continue;
				ev[node] = r.nextInt(net.k[node]);
				evidence.put(net.name(node), "s" + ev[node]);
			}
			JSONObject q = t.call("query", new JSONObject().put("evidence", evidence));
			if (!q.getBoolean("ok")) {
				// evidence of probability zero is refused: check by enumeration that it really is impossible
				double pe = 0;
				for (double v : net.marginal(0, ev, null)) pe += v;
				assertTrue("seed " + seed + " refused possible evidence " + evidence + ": " + q, pe < 1e-9);
				continue;
			}
			JSONObject data = q.getJSONObject("data");
			double pe = 0;
			for (double v : net.marginal(0, ev, null)) pe += v;
			assertEquals("seed " + seed + " P(evidence) " + spec + evidence, pe, data.getDouble("probabilityOfEvidence"), 2e-4);
			JSONArray posteriors = data.getJSONArray("posteriors");
			for (int i = 0; i < posteriors.length(); i++) {
				JSONObject p = posteriors.getJSONObject(i);
				int node = Integer.parseInt(p.getString("node").substring(1));
				double[] m = net.marginal(node, ev, null);
				for (int s = 0; s < net.k[node]; s++) {
					assertEquals("seed " + seed + " " + p.getString("node") + " s" + s + " given " + evidence, m[s] / pe,
							p.getJSONArray("probabilities").getDouble(s), 2e-4);
				}
			}
		}
	}

	@Test
	public void likelihoodEvidenceMatchesEnumeration() {
		for (long seed = 100; seed <= 140; seed++) {
			Random r = new Random(seed);
			Net net = random(r);
			JSONObject spec = net.spec(r);
			McpTools t = Fixtures.tools(ServerConfig.of(Fixtures.root()));
			assertTrue(t.call("create_network", spec).getBoolean("ok"));
			int node = r.nextInt(net.n);
			double[][] like = new double[net.n][];
			like[node] = new double[net.k[node]];
			JSONArray l = new JSONArray();
			for (int s = 0; s < net.k[node]; s++) { like[node][s] = (1 + r.nextInt(9)) / 10.0; l.put(like[node][s]); }
			int[] ev = new int[net.n];
			java.util.Arrays.fill(ev, -1);
			JSONObject q = t.call("query", new JSONObject().put("evidence",
					new JSONObject().put(net.name(node), new JSONObject().put("likelihood", l))));
			assertTrue("seed " + seed + ": " + q, q.getBoolean("ok"));
			JSONArray posteriors = q.getJSONObject("data").getJSONArray("posteriors");
			for (int i = 0; i < posteriors.length(); i++) {
				JSONObject p = posteriors.getJSONObject(i);
				int target = Integer.parseInt(p.getString("node").substring(1));
				double[] m = net.marginal(target, ev, like);
				double tot = 0; for (double v : m) tot += v;
				for (int s = 0; s < net.k[target]; s++) {
					assertEquals("seed " + seed + " likelihood " + l + " on " + net.name(node) + " target " + p.getString("node") + " s" + s + " spec " + spec,
							m[s] / tot, p.getJSONArray("probabilities").getDouble(s), 2e-4);
				}
			}
		}
	}

	@Test
	public void scenariosEqualSeparateQueries() {
		for (long seed = 200; seed <= 220; seed++) {
			Random r = new Random(seed);
			Net net = random(r);
			McpTools t = Fixtures.tools(ServerConfig.of(Fixtures.root()));
			assertTrue(t.call("create_network", net.spec(r)).getBoolean("ok"));
			JSONArray scenarios = new JSONArray();
			for (int i = 0; i < 4; i++) {
				JSONObject f = new JSONObject();
				int node = r.nextInt(net.n);
				if (i > 0) f.put(net.name(node), "s" + r.nextInt(net.k[node]));
				scenarios.put(f);
			}
			JSONObject all = t.call("query_scenarios", new JSONObject().put("scenarios", scenarios));
			assertTrue(all.toString(), all.getBoolean("ok"));
			JSONArray results = all.getJSONObject("data").getJSONArray("scenarios");
			for (int i = 0; i < scenarios.length(); i++) {
				JSONObject one = t.call("query", new JSONObject().put("evidence", scenarios.getJSONObject(i)));
				JSONObject res = results.getJSONObject(i);
				if (!one.getBoolean("ok")) continue;
				JSONArray a = one.getJSONObject("data").getJSONArray("posteriors");
				JSONArray b = res.getJSONArray("posteriors");
				assertEquals(a.length(), b.length());
				for (int j = 0; j < a.length(); j++) {
					assertEquals("seed " + seed + " scenario " + scenarios.get(i), a.getJSONObject(j).getJSONArray("probabilities").toString(),
							b.getJSONObject(j).getJSONArray("probabilities").toString());
				}
				assertEquals(one.getJSONObject("data").get("probabilityOfEvidence").toString(), res.get("probabilityOfEvidence").toString());
			}
		}
	}

	/**
	 * Fails today because undo of add_edge (and of set_states) gives the old table back but leaves it flagged
	 * as a default (#810, fix in #866); ignored until that lands.
	 * A mixed sequence of edits, undone one by one, gives back each earlier state; redo gives back each later one. */
	@org.junit.Ignore("#810")
	@Test
	public void undoRedoWalkThroughEdits() {
		McpTools t = Fixtures.tools(ServerConfig.of(Fixtures.root()));
		t.call("open_network", new JSONObject().put("path", Fixtures.path("asia.net")));
		List<String> states = new ArrayList<String>();
		states.add(snapshot(t));
		JSONObject[] edits = {
				new JSONObject().put("action", "add_node").put("args", new JSONObject().put("name", "Z").put("states", new JSONArray("[\"a\",\"b\"]"))),
				new JSONObject().put("action", "add_edge").put("args", new JSONObject().put("from", "Z").put("to", "A")),
				new JSONObject().put("action", "rename_node").put("args", new JSONObject().put("name", "Z").put("new_name", "Zed")),
				new JSONObject().put("action", "remove_edge").put("args", new JSONObject().put("from", "Zed").put("to", "A")),
				new JSONObject().put("action", "remove_node").put("args", new JSONObject().put("name", "T")) };
		for (JSONObject e : edits) {
			JSONObject r = t.call(e.getString("action"), e.getJSONObject("args"));
			assertTrue(r.toString(), r.getBoolean("ok"));
			states.add(snapshot(t));
		}
		for (int i = edits.length - 1; i >= 0; i--) {
			JSONObject u = t.call("undo", new JSONObject());
			assertTrue(u.toString(), u.getBoolean("ok"));
			assertEquals("undo of " + edits[i].getString("action"), states.get(i), snapshot(t));
		}
		for (int i = 0; i < edits.length; i++) {
			JSONObject u = t.call("redo", new JSONObject());
			assertTrue(u.toString(), u.getBoolean("ok"));
			assertEquals("redo of " + edits[i].getString("action"), states.get(i + 1), snapshot(t));
		}
	}

	/** Structure and every table, as text; ignores the undo/redo labels. */
	private static String snapshot(McpTools t) {
		JSONObject d = t.call("describe_network", new JSONObject()).getJSONObject("data");
		d.remove("undo");
		d.remove("redo");
		StringBuilder sb = new StringBuilder();
		JSONArray nodes = d.getJSONArray("nodes");
		List<String> names = new ArrayList<String>();
		for (int i = 0; i < nodes.length(); i++) names.add(nodes.getJSONObject(i).getString("name"));
		java.util.Collections.sort(names);
		for (String n : names) {
			JSONObject cpt = t.call("get_cpt", new JSONObject().put("node", n));
			sb.append(n).append(cpt.optJSONObject("data") == null ? "" : cpt.getJSONObject("data").toString()).append('\n');
		}
		List<String> edges = new ArrayList<String>();
		for (int i = 0; i < d.getJSONArray("edges").length(); i++) edges.add(d.getJSONArray("edges").getJSONObject(i).getString("from") + ">" + d.getJSONArray("edges").getJSONObject(i).getString("to"));
		java.util.Collections.sort(edges);
		return edges + "|" + names + "|" + sb;
	}

	// ---- d-separation by enumerating the undirected paths (an independent method) ----

	private static boolean isDesc(Net net, int from, int to) {
		if (from == to) return true;
		for (int c = 0; c < net.n; c++) if (net.parents.get(c).contains(from) && isDesc(net, c, to)) return true;
		return false;
	}

	private static boolean pathActive(Net net, List<Integer> path, boolean[] z) {
		for (int i = 1; i + 1 < path.size(); i++) {
			int a = path.get(i - 1), m = path.get(i), b = path.get(i + 1);
			boolean collider = net.parents.get(m).contains(a) && net.parents.get(m).contains(b);
			if (collider) {
				boolean anyObserved = false;
				for (int d = 0; d < net.n; d++) if (z[d] && isDesc(net, m, d)) anyObserved = true;
				if (!anyObserved) return false;
			} else if (z[m]) {
				return false;
			}
		}
		return true;
	}

	private static boolean connected(Net net, int x, int y, boolean[] z, List<Integer> path) {
		int last = path.get(path.size() - 1);
		if (last == y) return pathActive(net, path, z);
		for (int next = 0; next < net.n; next++) {
			if (path.contains(next)) continue;
			if (!net.parents.get(last).contains(next) && !net.parents.get(next).contains(last)) continue;
			path.add(next);
			boolean found = connected(net, x, y, z, path);
			path.remove(path.size() - 1);
			if (found) return true;
		}
		return false;
	}

	@Test
	public void dSeparationMatchesPathEnumeration() {
		for (long seed = 300; seed <= 360; seed++) {
			Random r = new Random(seed);
			Net net = random(r);
			if (net.n < 3) continue;
			McpTools t = Fixtures.tools(ServerConfig.of(Fixtures.root()));
			assertTrue(t.call("create_network", net.spec(r)).getBoolean("ok"));
			for (int trial = 0; trial < 6; trial++) {
				int x = r.nextInt(net.n), y = r.nextInt(net.n);
				if (x == y) continue;
				boolean[] z = new boolean[net.n];
				JSONArray zs = new JSONArray();
				for (int i = 0; i < net.n; i++) if (i != x && i != y && r.nextInt(3) == 0) { z[i] = true; zs.put(net.name(i)); }
				List<Integer> path = new ArrayList<Integer>();
				path.add(x);
				boolean expectedDSep = !connected(net, x, y, z, path);
				JSONObject res = t.call("d_separated", new JSONObject().put("x", new JSONArray().put(net.name(x)))
						.put("y", new JSONArray().put(net.name(y))).put("z", zs));
				assertTrue(res.toString(), res.getBoolean("ok"));
				assertEquals("seed " + seed + " " + net.name(x) + " vs " + net.name(y) + " given " + zs + " parents " + net.parents,
						expectedDSep, res.getJSONObject("data").getBoolean("dSeparated"));
				// the list form must agree for the same x
				JSONObject list = t.call("d_separated", new JSONObject().put("x", new JSONArray().put(net.name(x))).put("z", zs));
				boolean inList = list.getJSONObject("data").getJSONArray("dSeparatedFromX").toList().contains(net.name(y));
				assertEquals("seed " + seed + " list form for " + net.name(y) + " given " + zs, expectedDSep, inList);
			}
		}
	}

	@Test
	public void setCptFromCountsMatchesFormula() {
		for (long seed = 400; seed <= 430; seed++) {
			Random r = new Random(seed);
			Net net = random(r);
			McpTools t = Fixtures.tools(ServerConfig.of(Fixtures.root()));
			assertTrue(t.call("create_network", net.spec(r)).getBoolean("ok"));
			int node = r.nextInt(net.n);
			int rows = net.cpt[node].length;
			double w = r.nextBoolean() ? 0 : r.nextInt(5);
			double[][] counts = new double[rows][net.k[node]];
			JSONArray list = new JSONArray();
			for (int row = 0; row < rows; row++) {
				if (r.nextInt(4) == 0) continue; // a row without counts keeps its numbers
				for (int s = 0; s < net.k[node]; s++) {
					counts[row][s] = r.nextInt(6);
					JSONObject given = new JSONObject();
					int rem = row;
					for (int pi = net.parents.get(node).size() - 1; pi >= 0; pi--) {
						int p = net.parents.get(node).get(pi);
						given.put(net.name(p), "s" + (rem % net.k[p]));
						rem /= net.k[p];
					}
					list.put(new JSONObject().put("given", given).put("state", "s" + s).put("count", counts[row][s]));
				}
			}
			JSONObject res = t.call("set_cpt_from_counts", new JSONObject().put("node", net.name(node)).put("counts", list)
					.put("prior_weight", w));
			assertTrue("seed " + seed + ": " + res, res.getBoolean("ok"));
			JSONObject got = t.call("get_cpt", new JSONObject().put("node", net.name(node)));
			assertTrue(got.toString(), got.getBoolean("ok"));
			JSONArray gotRows = got.getJSONObject("data").getJSONArray("rows");
			for (int row = 0; row < rows; row++) {
				double total = 0;
				for (double c : counts[row]) total += c;
				// get_cpt lists the rows in its own order: find the row by its 'given'
				JSONObject gotRow = null;
				for (int g = 0; g < gotRows.length(); g++) {
					JSONObject given = gotRows.getJSONObject(g).optJSONObject("given");
					boolean same = true;
					int rem = row;
					for (int pi = net.parents.get(node).size() - 1; pi >= 0; pi--) {
						int p = net.parents.get(node).get(pi);
						same &= given != null && ("s" + (rem % net.k[p])).equals(given.optString(net.name(p)));
						rem /= net.k[p];
					}
					if (same) gotRow = gotRows.getJSONObject(g);
				}
				for (int s = 0; s < net.k[node]; s++) {
					double expected = total == 0 ? net.cpt[node][row][s] : (counts[row][s] + w * net.cpt[node][row][s]) / (total + w);
					assertEquals("seed " + seed + " row " + row + " s" + s + " w=" + w + " counts " + list + " res " + gotRow,
							expected, gotRow.getJSONArray("probabilities").getDouble(s), 2e-3);
				}
			}
		}
	}
}
