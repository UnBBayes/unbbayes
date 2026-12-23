package unbbayes.prs.bn;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Edge;

/**
 * Loads the cases of {@code src/test/resources/unbbayes/prs/bn/interval/cases} (issue #2587): a
 * network with ranges, a query, evidence and the answer of the Research lead's exact oracle
 * ({@code interval_oracle.py}). The oracle numbers rows by parent configuration with the
 * <em>first</em> parent varying slowest; a {@link PotentialTable} has the first parent fastest, so
 * every row is translated with {@link RowRanges#rowOf}.
 */
final class IntervalCases {

	/** One loaded case. */
	static final class Case {
		final String name;
		final JSONObject json;
		final ProbabilisticNetwork net;
		final ProbabilisticNode query;
		final int queryState;
		final Map<ProbabilisticNode, Integer> evidence;
		final RowRanges ranges;
		/** Oracle's exact interval of the query state. */
		final double[] exact;
		/** Oracle's outer interval of the query state. */
		final double[] outer;
		final long vertexCombinations;

		Case(String name, JSONObject json, ProbabilisticNetwork net, ProbabilisticNode query, int queryState,
				Map<ProbabilisticNode, Integer> evidence, RowRanges ranges) {
			this.name = name;
			this.json = json;
			this.net = net;
			this.query = query;
			this.queryState = queryState;
			this.evidence = evidence;
			this.ranges = ranges;
			JSONObject e = json.getJSONObject("expected");
			this.exact = new double[] { e.getJSONArray("exact").getDouble(0), e.getJSONArray("exact").getDouble(1) };
			this.outer = new double[] { e.getJSONArray("outer").getDouble(0), e.getJSONArray("outer").getDouble(1) };
			this.vertexCombinations = e.getLong("vertex_combinations");
		}

		@Override
		public String toString() {
			return name;
		}
	}

	private IntervalCases() {
	}

	/** @return the names of every case file, sorted */
	static List<String> names() {
		File dir = new File("src/test/resources/unbbayes/prs/bn/interval/cases");
		String[] files = dir.list();
		List<String> out = new ArrayList<String>();
		for (String f : files) {
			if (f.endsWith(".json")) {
				out.add(f.substring(0, f.length() - ".json".length()));
			}
		}
		Collections.sort(out);
		return out;
	}

	static Case load(String name) throws IOException {
		File file = new File("src/test/resources/unbbayes/prs/bn/interval/cases/" + name + ".json");
		return fromJson(name, new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)));
	}

	static Case fromJson(String name, JSONObject json) {
		return fromJson(name, json, null);
	}

	/**
	 * @param rowOverride if not null, replaces the numbers of the ranged rows: called with the
	 *                    node's JSON and the oracle row index, it returns the row to store, or null for
	 *                    the case's own row
	 */
	static Case fromJson(String name, JSONObject json, RowOverride rowOverride) {
		ProbabilisticNetwork net = new ProbabilisticNetwork(name);
		JSONArray nodes = json.getJSONArray("nodes");
		Map<String, ProbabilisticNode> byName = new HashMap<String, ProbabilisticNode>();
		for (int i = 0; i < nodes.length(); i++) {
			JSONObject n = nodes.getJSONObject(i);
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(n.getString("name"));
			JSONArray states = n.getJSONArray("states");
			for (int s = 0; s < states.length(); s++) {
				node.appendState(states.getString(s));
			}
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
			byName.put(node.getName(), node);
		}
		for (int i = 0; i < nodes.length(); i++) {
			JSONObject n = nodes.getJSONObject(i);
			JSONArray parents = n.getJSONArray("parents");
			for (int p = 0; p < parents.length(); p++) {
				try {
					net.addEdge(new Edge(byName.get(parents.getString(p)), byName.get(n.getString("name"))));
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			}
		}
		RowRanges.Builder ranges = RowRanges.builder();
		for (int i = 0; i < nodes.length(); i++) {
			JSONObject n = nodes.getJSONObject(i);
			ProbabilisticNode node = byName.get(n.getString("name"));
			JSONArray parents = n.getJSONArray("parents");
			int states = node.getStatesSize();
			int[] parentSizes = new int[parents.length()];
			for (int p = 0; p < parentSizes.length; p++) {
				parentSizes[p] = byName.get(parents.getString(p)).getStatesSize();
			}
			JSONArray rows = n.getJSONArray("rows");
			JSONObject rangeJson = n.optJSONObject("ranges");
			for (int r = 0; r < rows.length(); r++) {
				int tableRow = RowRanges.rowOf(node, decode(r, parentSizes));
				double[] row = new double[states];
				for (int s = 0; s < states; s++) {
					row[s] = rows.getJSONArray(r).getDouble(s);
				}
				if (rowOverride != null && rangeJson != null && rangeJson.has(Integer.toString(r))) {
					double[] other = rowOverride.row(n, r);
					if (other != null) {
						row = other;
					}
				}
				for (int s = 0; s < states; s++) {
					node.getProbabilityFunction().setValue(tableRow * states + s, (float) row[s]);
				}
				if (rangeJson != null && rangeJson.has(Integer.toString(r))) {
					JSONArray rg = rangeJson.getJSONArray(Integer.toString(r));
					if (rg.get(0) instanceof JSONArray) {
						double[] lo = new double[states];
						double[] hi = new double[states];
						for (int s = 0; s < states; s++) {
							lo[s] = rg.getJSONArray(s).getDouble(0);
							hi[s] = rg.getJSONArray(s).getDouble(1);
						}
						ranges.perState(node, tableRow, lo, hi);
					} else {
						ranges.firstState(node, tableRow, rg.getDouble(0), rg.getDouble(1));
					}
				}
			}
		}
		JSONObject q = json.getJSONObject("query");
		ProbabilisticNode query = byName.get(q.getString("node"));
		int queryState = stateIndex(query, q.getString("state"));
		Map<ProbabilisticNode, Integer> evidence = new LinkedHashMap<ProbabilisticNode, Integer>();
		JSONObject ev = json.optJSONObject("evidence");
		if (ev != null) {
			Iterator<?> it = ev.keys();
			while (it.hasNext()) {
				String k = (String) it.next();
				evidence.put(byName.get(k), stateIndex(byName.get(k), ev.getString(k)));
			}
		}
		return new Case(name, json, net, query, queryState, evidence, ranges.build());
	}

	/** Chooses the numbers of a ranged row for a variant of a case (end tables, vertices ...). */
	interface RowOverride {
		/** @return the row for the oracle row index of a node, or null to keep the case's own */
		double[] row(JSONObject node, int oracleRow);
	}

	/** Parent states of the oracle's row r: the first parent varies slowest. */
	private static int[] decode(int r, int[] sizes) {
		int[] st = new int[sizes.length];
		int rem = r;
		for (int i = sizes.length - 1; i >= 0; i--) {
			st[i] = rem % sizes[i];
			rem /= sizes[i];
		}
		return st;
	}

	private static int stateIndex(ProbabilisticNode node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(state)) {
				return i;
			}
		}
		throw new IllegalArgumentException(state + " is not a state of " + node.getName());
	}

	/** The ordinary posterior of every state of a node, by the junction tree on the network itself. */
	static double[] ordinary(ProbabilisticNetwork net, ProbabilisticNode query, Map<ProbabilisticNode, Integer> evidence) {
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
		jt.run();
		for (Map.Entry<ProbabilisticNode, Integer> e : evidence.entrySet()) {
			e.getKey().addFinding(e.getValue());
		}
		jt.propagate();
		double[] out = new double[query.getStatesSize()];
		for (int i = 0; i < out.length; i++) {
			out[i] = query.getMarginalAt(i);
		}
		return out;
	}

	/** @return a copy of an array's elements as a list, for messages */
	static String show(double[] a) {
		return Arrays.toString(a);
	}
}
