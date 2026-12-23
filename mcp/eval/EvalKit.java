import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.io.NetIO;
import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Ground truth and learning for the MCP evaluation (issue #730, {@code mcp/eval/README.md}).
 * Every number the evaluation scores against comes from UnBBayes through this class: exact
 * posteriors (junction tree), samples drawn from a network, networks learned from data (the
 * Learning plug-in's K2), CPTs fitted to a given structure, and structural distance.
 * <br/><br/>
 * Run in source-file mode, with the server's libraries and the Learning plug-in on the class path
 * ({@code run.sh} builds the command):
 * <pre>
 * java -cp "mcp/target/lib/*:unbbayes.learning.jar" mcp/eval/EvalKit.java describe asia.net
 * </pre>
 * Commands (all write JSON or files; nothing goes to stdout but the result):
 * <ul>
 * <li>{@code describe NET}: nodes, states, parents and every CPT row, by name</li>
 * <li>{@code sample NET N SEED OUT.tsv}: N cases by forward sampling, tab-separated with a header</li>
 * <li>{@code build SPEC.json OUT.net}: writes a network from {name, nodes: [{name, states, parents,
 * cpt: [{given, p}]}]} (the shape {@code describe} returns); the R1 generators use it (#2561)</li>
 * <li>{@code treewidth NET}: {treewidth, cliques, max_clique_states} from UnBBayes's own triangulation
 * and junction tree (largest clique size minus one: an upper bound on the true treewidth)</li>
 * <li>{@code query NET QUERIES.json}: exact posteriors of [{target, evidence}] (null if P(e)=0)</li>
 * <li>{@code learn DATA.tsv STATES_NET OUT.net [K2|HC]}: K2 with MDL in the column order of the
 * file, or hill climbing with BDeu, then parameter learning; STATES_NET fixes the states</li>
 * <li>{@code fit STRUCT.net DATA.tsv OUT.net ALPHA}: keeps STRUCT's arcs and refits every CPT
 * from the data, with ALPHA pseudo-cases spread as STRUCT's own CPT (a Dirichlet prior; the
 * hybrid arm: the model's structure and numbers as a prior, the data on top)</li>
 * <li>{@code compare TRUE.net OTHER.net}: structural Hamming distance and edge precision/recall</li>
 * </ul>
 */
public class EvalKit {

	public static void main(String[] args) throws Exception {
		// the core prints debug lines on stdout: keep stdout for the result
		java.io.PrintStream out = System.out;
		System.setOut(System.err);
		Object result;
		switch (args[0]) {
		case "describe":
			result = describe(load(args[1]), args.length > 2 && "exact".equals(args[2]));
			break;
		case "build":
			result = build(new JSONObject(Files.readString(new File(args[1]).toPath())), new File(args[2]));
			break;
		case "treewidth":
			result = treewidth(load(args[1]));
			break;
		case "sample":
			result = sample(load(args[1]), Integer.parseInt(args[2]), Long.parseLong(args[3]), new File(args[4]));
			break;
		case "query":
			result = query(args[1], new JSONArray(Files.readString(new File(args[2]).toPath())));
			break;
		case "learn":
			result = learn(new File(args[1]), load(args[2]), new File(args[3]), args.length > 4 ? args[4] : "K2");
			break;
		case "fit":
			result = fit(load(args[1]), new File(args[2]), new File(args[3]), Double.parseDouble(args[4]));
			break;
		case "compare":
			result = compare(load(args[1]), load(args[2]));
			break;
		default:
			throw new IllegalArgumentException("unknown command " + args[0]);
		}
		out.println(result);
	}

	/** Builds and saves the network a spec describes; CPT rows not in the spec stay uniform. */
	static JSONObject build(JSONObject spec, File out) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork(spec.optString("name", "net"));
		JSONArray nodes = spec.getJSONArray("nodes");
		int i = 0;
		for (int k = 0; k < nodes.length(); k++) {
			JSONObject n = nodes.getJSONObject(k);
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(n.getString("name"));
			node.setDescription(n.optString("description", n.getString("name")));
			JSONArray states = n.getJSONArray("states");
			for (int s = 0; s < states.length(); s++) {
				node.appendState(states.getString(s));
			}
			node.getProbabilityFunction().addVariable(node);
			node.setPosition(100 + 300 * (i % 10), 80 + 254 * (i / 10));
			i++;
			net.addNode(node);
		}
		for (int k = 0; k < nodes.length(); k++) {
			JSONObject n = nodes.getJSONObject(k);
			JSONArray parents = n.getJSONArray("parents");
			for (int j = 0; j < parents.length(); j++) {
				net.addEdge(new Edge(net.getNode(parents.getString(j)), net.getNode(n.getString("name"))));
			}
		}
		for (int k = 0; k < nodes.length(); k++) {
			JSONObject n = nodes.getJSONObject(k);
			ProbabilisticNode node = (ProbabilisticNode) net.getNode(n.getString("name"));
			PotentialTable table = node.getProbabilityFunction();
			JSONArray rows = n.getJSONArray("cpt");
			for (int r = 0; r < rows.length(); r++) {
				JSONObject given = rows.getJSONObject(r).getJSONObject("given");
				JSONArray p = rows.getJSONObject(r).getJSONArray("p");
				int[] coord = new int[table.getVariablesSize()];
				for (int v = 1; v < coord.length; v++) {
					ProbabilisticNode parent = (ProbabilisticNode) table.getVariableAt(v);
					coord[v] = stateIndex(parent, given.getString(parent.getName()));
				}
				for (int s = 0; s < p.length(); s++) {
					coord[0] = s;
					table.setValue(coord, (float) p.getDouble(s));
				}
			}
		}
		new NetIO().save(out, net);
		return new JSONObject().put("file", out.getPath()).put("nodes", nodes.length());
	}

	/** The width UnBBayes's junction tree gives: the largest clique's size minus one. */
	static JSONObject treewidth(ProbabilisticNetwork net) {
		new JunctionTreeAlgorithm(net).run();
		int widest = 0;
		double cells = 0;
		for (unbbayes.prs.bn.Clique clique : net.getJunctionTree().getCliques()) {
			widest = Math.max(widest, clique.getNodesList().size());
			cells = Math.max(cells, clique.getProbabilityFunction().tableSize());
		}
		return new JSONObject().put("treewidth", widest - 1).put("cliques", net.getJunctionTree().getCliques().size())
				.put("max_clique_states", cells);
	}

	static ProbabilisticNetwork load(String path) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(path));
	}

	/** @return the parents of a node in the order of its CPT's variables (index 1 onwards) */
	static List<ProbabilisticNode> parents(ProbabilisticNode node) {
		PotentialTable table = node.getProbabilityFunction();
		List<ProbabilisticNode> ret = new ArrayList<ProbabilisticNode>();
		for (int i = 1; i < table.getVariablesSize(); i++) {
			ret.add((ProbabilisticNode) table.getVariableAt(i));
		}
		return ret;
	}

	/** P(node | parents = parentStates), one value per state of the node. */
	static double[] row(ProbabilisticNode node, Map<INode, Integer> parentStates) {
		PotentialTable table = node.getProbabilityFunction();
		int[] coord = new int[table.getVariablesSize()];
		for (int i = 1; i < coord.length; i++) {
			coord[i] = parentStates.get(table.getVariableAt(i));
		}
		double[] ret = new double[node.getStatesSize()];
		for (int s = 0; s < ret.length; s++) {
			coord[0] = s;
			ret[s] = table.getValue(table.getLinearCoord(coord));
		}
		return ret;
	}

	/** Every combination of parent states, the first parent changing slowest. */
	static List<Map<INode, Integer>> configurations(List<ProbabilisticNode> parents) {
		List<Map<INode, Integer>> ret = new ArrayList<Map<INode, Integer>>();
		ret.add(new HashMap<INode, Integer>());
		for (ProbabilisticNode parent : parents) {
			List<Map<INode, Integer>> next = new ArrayList<Map<INode, Integer>>();
			for (Map<INode, Integer> config : ret) {
				for (int s = 0; s < parent.getStatesSize(); s++) {
					Map<INode, Integer> extended = new HashMap<INode, Integer>(config);
					extended.put(parent, s);
					next.add(extended);
				}
			}
			ret = next;
		}
		return ret;
	}

	static JSONObject describe(ProbabilisticNetwork net) {
		return describe(net, false);
	}

	/** @param exact keep every CPT value as stored (a float), instead of rounding to 6 decimals */
	static JSONObject describe(ProbabilisticNetwork net, boolean exact) {
		JSONArray nodes = new JSONArray();
		for (Node n : net.getNodes()) {
			ProbabilisticNode node = (ProbabilisticNode) n;
			JSONArray states = new JSONArray();
			for (int s = 0; s < node.getStatesSize(); s++) {
				states.put(node.getStateAt(s));
			}
			List<ProbabilisticNode> parents = parents(node);
			JSONArray parentNames = new JSONArray();
			for (ProbabilisticNode parent : parents) {
				parentNames.put(parent.getName());
			}
			JSONArray rows = new JSONArray();
			for (Map<INode, Integer> config : configurations(parents)) {
				JSONObject given = new JSONObject();
				for (ProbabilisticNode parent : parents) {
					given.put(parent.getName(), parent.getStateAt(config.get(parent)));
				}
				JSONArray p = new JSONArray();
				for (double v : row(node, config)) {
					p.put(exact ? v : Math.round(v * 1e6) / 1e6);
				}
				rows.put(new JSONObject().put("given", given).put("p", p));
			}
			nodes.put(new JSONObject().put("name", node.getName()).put("description", node.getDescription())
					.put("states", states).put("parents", parentNames).put("cpt", rows));
		}
		return new JSONObject().put("name", net.getName()).put("nodes", nodes);
	}

	/** Nodes with every parent before its children. */
	static List<ProbabilisticNode> topological(ProbabilisticNetwork net) {
		List<ProbabilisticNode> ret = new ArrayList<ProbabilisticNode>();
		Set<INode> placed = new HashSet<INode>();
		while (ret.size() < net.getNodeCount()) {
			boolean progress = false;
			for (Node n : net.getNodes()) {
				ProbabilisticNode node = (ProbabilisticNode) n;
				if (!placed.contains(node) && placed.containsAll(parents(node))) {
					ret.add(node);
					placed.add(node);
					progress = true;
				}
			}
			if (!progress) {
				throw new IllegalStateException("the network has a cycle");
			}
		}
		return ret;
	}

	static JSONObject sample(ProbabilisticNetwork net, int n, long seed, File out) throws Exception {
		List<ProbabilisticNode> order = topological(net);
		Random random = new Random(seed);
		try (PrintWriter writer = new PrintWriter(out, StandardCharsets.UTF_8)) {
			// the file's columns follow the network's own node order, not the sampling order
			List<String> header = new ArrayList<String>();
			for (Node node : net.getNodes()) {
				header.add(node.getName());
			}
			writer.println(String.join("\t", header));
			for (int c = 0; c < n; c++) {
				Map<INode, Integer> states = new HashMap<INode, Integer>();
				for (ProbabilisticNode node : order) {
					double[] p = row(node, states);
					double u = random.nextDouble();
					int s = 0;
					double cumulative = p[0];
					while (u > cumulative && s < p.length - 1) {
						cumulative += p[++s];
					}
					states.put(node, s);
				}
				List<String> line = new ArrayList<String>();
				for (Node node : net.getNodes()) {
					line.add(((ProbabilisticNode) node).getStateAt(states.get(node)));
				}
				writer.println(String.join("\t", line));
			}
		}
		return new JSONObject().put("cases", n).put("file", out.getPath());
	}

	static JSONArray query(String netPath, JSONArray queries) throws Exception {
		JSONArray ret = new JSONArray();
		for (int q = 0; q < queries.length(); q++) {
			JSONObject query = queries.getJSONObject(q);
			// a fresh copy per query, so no evidence is left over
			ProbabilisticNetwork net = load(netPath);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			JSONObject evidence = query.optJSONObject("evidence");
			try {
				if (evidence != null) {
					for (String name : evidence.keySet()) {
						ProbabilisticNode node = (ProbabilisticNode) net.getNode(name);
						node.addFinding(stateIndex(node, evidence.getString(name)));
					}
					algorithm.propagate();
				}
				ProbabilisticNode target = (ProbabilisticNode) net.getNode(query.getString("target"));
				JSONArray p = new JSONArray();
				for (int s = 0; s < target.getStatesSize(); s++) {
					p.put(target.getMarginalAt(s));
				}
				ret.put(new JSONObject().put("states", statesOf(target)).put("p", p));
			} catch (Exception e) {
				// evidence of probability zero in this network
				ret.put(JSONObject.NULL);
			}
		}
		return ret;
	}

	static JSONArray statesOf(ProbabilisticNode node) {
		JSONArray ret = new JSONArray();
		for (int s = 0; s < node.getStatesSize(); s++) {
			ret.put(node.getStateAt(s));
		}
		return ret;
	}

	static int stateIndex(ProbabilisticNode node, String state) {
		for (int s = 0; s < node.getStatesSize(); s++) {
			if (node.getStateAt(s).equalsIgnoreCase(state)) {
				return s;
			}
		}
		throw new IllegalArgumentException(node.getName() + " has no state " + state);
	}

	/**
	 * @param algorithm "K2" (MDL, in the column order of the file: the Learning plug-in's default) or
	 * "HC" (hill climbing with add, delete and reverse moves and the BDeu score, equivalent sample
	 * size 10; no order needed; #377)
	 */
	static JSONObject learn(File data, ProbabilisticNetwork statesNet, File out, String algorithm) throws Exception {
		TextModeConstructionController reader = new TextModeConstructionController(data, statesNet);
		TextModeLearningToolkit learner = new TextModeLearningToolkit(null, reader.getVariablesList());
		learner.setData(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
				reader.getCaseNumber(), reader.isCompacted());
		learner.setParadigmAlgorithmMetricParam("HC".equalsIgnoreCase(algorithm)
				? new String[] { "Scoring", "HillClimbing", "BDEU:10", "" }
				: new String[] { "Scoring", "K2", "MDL", "" });
		learner.buildNet(true);
		learner.runParameterLearning(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
				reader.getCaseNumber());
		ProbabilisticNetwork net = learner.getLearnedNet();
		net.setName("learned");
		new NetIO().save(out, net);
		return new JSONObject().put("edges", net.getEdges().size()).put("file", out.getPath());
	}

	/** Reads a tab-separated file with a header into rows of state names by column name. */
	static List<Map<String, String>> readData(File data) throws Exception {
		List<String> lines = Files.readAllLines(data.toPath(), StandardCharsets.UTF_8);
		String[] header = lines.get(0).trim().split("\\s+");
		List<Map<String, String>> ret = new ArrayList<Map<String, String>>();
		for (int i = 1; i < lines.size(); i++) {
			if (lines.get(i).isBlank()) {
				continue;
			}
			String[] cells = lines.get(i).trim().split("\\s+");
			Map<String, String> row = new LinkedHashMap<String, String>();
			for (int c = 0; c < header.length; c++) {
				row.put(header[c], cells[c]);
			}
			ret.add(row);
		}
		return ret;
	}

	static JSONObject fit(ProbabilisticNetwork net, File data, File out, double alpha) throws Exception {
		List<Map<String, String>> rows = readData(data);
		for (Node n : net.getNodes()) {
			ProbabilisticNode node = (ProbabilisticNode) n;
			List<ProbabilisticNode> parents = parents(node);
			PotentialTable table = node.getProbabilityFunction();
			for (Map<INode, Integer> config : configurations(parents)) {
				double[] prior = row(node, config);
				double[] counts = new double[node.getStatesSize()];
				for (Map<String, String> r : rows) {
					boolean matches = true;
					for (ProbabilisticNode parent : parents) {
						if (stateIndex(parent, r.get(parent.getName())) != config.get(parent)) {
							matches = false;
							break;
						}
					}
					if (matches) {
						counts[stateIndex(node, r.get(node.getName()))]++;
					}
				}
				double total = 0;
				for (int s = 0; s < counts.length; s++) {
					counts[s] += alpha * prior[s] + 1e-6; // the tiny constant keeps unseen rows defined
					total += counts[s];
				}
				int[] coord = new int[table.getVariablesSize()];
				for (int i = 1; i < coord.length; i++) {
					coord[i] = config.get(table.getVariableAt(i));
				}
				for (int s = 0; s < counts.length; s++) {
					coord[0] = s;
					table.setValue(coord, (float) (counts[s] / total));
				}
			}
		}
		new NetIO().save(out, net);
		return new JSONObject().put("cases", rows.size()).put("alpha", alpha).put("file", out.getPath());
	}

	static Set<String> edges(ProbabilisticNetwork net) {
		Set<String> ret = new HashSet<String>();
		for (Edge edge : net.getEdges()) {
			ret.add(edge.getOriginNode().getName().toLowerCase(Locale.ROOT) + "->"
					+ edge.getDestinationNode().getName().toLowerCase(Locale.ROOT));
		}
		return ret;
	}

	static String reverse(String edge) {
		String[] parts = edge.split("->");
		return parts[1] + "->" + parts[0];
	}

	/**
	 * Structural Hamming distance (missing + extra + reversed arcs, each counted once) and
	 * precision/recall of the arcs (directed) and of the adjacencies (skeleton).
	 */
	static JSONObject compare(ProbabilisticNetwork truth, ProbabilisticNetwork other) {
		Set<String> t = edges(truth);
		Set<String> o = edges(other);
		int directedHits = 0, skeletonHits = 0, reversed = 0, missing = 0;
		JSONArray missingEdges = new JSONArray(), extraEdges = new JSONArray(), reversedEdges = new JSONArray();
		for (String e : new java.util.TreeSet<String>(t)) {
			if (o.contains(e)) {
				directedHits++;
				skeletonHits++;
			} else if (o.contains(reverse(e))) {
				reversed++;
				skeletonHits++;
				reversedEdges.put(e);
			} else {
				missing++;
				missingEdges.put(e);
			}
		}
		int extra = 0;
		for (String e : new java.util.TreeSet<String>(o)) {
			if (!t.contains(e) && !t.contains(reverse(e))) {
				extra++;
				extraEdges.put(e);
			}
		}
		return new JSONObject().put("trueEdges", t.size()).put("otherEdges", o.size())
				.put("shd", missing + extra + reversed).put("missing", missing).put("extra", extra)
				.put("reversed", reversed).put("missingEdges", missingEdges).put("extraEdges", extraEdges)
				.put("reversedEdges", reversedEdges)
				.put("precision", o.isEmpty() ? 0 : (double) directedHits / o.size())
				.put("recall", t.isEmpty() ? 0 : (double) directedHits / t.size())
				.put("skeletonPrecision", o.isEmpty() ? 0 : (double) skeletonHits / o.size())
				.put("skeletonRecall", t.isEmpty() ? 0 : (double) skeletonHits / t.size());
	}
}
