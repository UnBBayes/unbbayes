package unbbayes.mcp;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import unbbayes.io.BaseIO;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.DneIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.LoadWarning;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.dseparation.impl.MSeparationUtility;

/**
 * The query facade of #138: holds open networks, applies evidence and returns plain values.
 * It is Swing-free and knows nothing about MCP or JSON, so that a REST server could use it too.
 * <br/><br/>
 * Only the junction tree algorithm is used (picking an algorithm by name needs stage 3a of #54).
 * Nothing is written to disk; evidence lives in memory only, for the duration of one query.
 */
public class NetworkFacade {

	/** Name of the inference algorithm, returned with every result. */
	public static final String ALGORITHM = "JunctionTreeAlgorithm";

	/** A non-fatal problem found while loading (see {@link LoadWarning}, #118/#122). */
	public record Warning(String code, String node, int line, String message) {}

	/** Result of {@link NetworkFacade#open(String)}. */
	public record OpenedNetwork(String id, String path, String format, String name, int nodeCount,
			int edgeCount, long cliqueTableEntries, String sha256, List<Warning> warnings, boolean alreadyOpen) {}

	/** A node of a network, for {@link NetworkFacade#listNodes(String)}. */
	public record NodeInfo(String name, String type, List<String> states, List<String> parents,
			List<String> children, String description) {}

	/** One finding of a query. */
	public record Finding(Kind kind, String state, double[] likelihood) {
		public enum Kind {
			/** the node is in this state */
			STATE,
			/** the node is not in this state */
			NOT_STATE,
			/** likelihood (virtual) evidence: one non-negative number per state */
			LIKELIHOOD
		}

		public static Finding state(String state) {
			return new Finding(Kind.STATE, state, null);
		}

		public static Finding notState(String state) {
			return new Finding(Kind.NOT_STATE, state, null);
		}

		public static Finding likelihood(double... values) {
			return new Finding(Kind.LIKELIHOOD, null, values.clone());
		}
	}

	/** Result of {@link NetworkFacade#query(String, Map, List)}. */
	public record QueryResult(String id, String sha256, String algorithm, Map<String, Finding> evidence,
			double probabilityOfEvidence, Map<String, Map<String, Double>> posteriors) {}

	/** The expected utilities of one decision node, for {@link NetworkFacade#expectedUtilities(String, Map)}. */
	public record DecisionInfo(String name, Map<String, Double> expectedUtilities, String best, boolean fixedByEvidence) {}

	/** Result of {@link NetworkFacade#expectedUtilities(String, Map)}. */
	public record ExpectedUtilityResult(String id, String sha256, String algorithm, Map<String, Finding> evidence,
			List<DecisionInfo> decisions) {}

	/** Result of {@link NetworkFacade#dSeparated(String, List, List, List)}. */
	public record DSeparationResult(String id, List<String> x, List<String> y, List<String> z, Boolean dSeparated,
			List<String> dSeparatedFromX) {}

	/** One row of a table: a configuration of the parents and one value per state of the node. */
	public record CptRow(Map<String, String> parents, List<Double> values) {}

	/**
	 * Result of {@link NetworkFacade#getCpt(String, String)}. For a chance node the values of a row are
	 * P(node = state | parents), one per state; for a utility node a row holds one value, the utility.
	 */
	public record CptInfo(String id, String sha256, String node, String type, List<String> states,
			List<String> parents, Map<String, List<String>> parentStates, List<CptRow> rows) {}

	/** An open, compiled network. Accessed by one worker thread at a time. */
	private static final class OpenNetwork {
		final String id;
		final Path path;
		final String format;
		final String sha256;
		final ProbabilisticNetwork net;
		final JunctionTreeAlgorithm algorithm;
		final List<Warning> warnings;
		final long cliqueEntries;
		/**
		 * The nodes of the file. Likelihood evidence adds virtual nodes to the network while a
		 * query runs; they are never listed or returned.
		 */
		final List<Node> nodes;

		OpenNetwork(String id, Path path, String format, String sha256, ProbabilisticNetwork net,
				JunctionTreeAlgorithm algorithm, List<Warning> warnings, long cliqueEntries) {
			this.nodes = Collections.unmodifiableList(new ArrayList<Node>(net.getNodes()));
			this.id = id;
			this.path = path;
			this.format = format;
			this.sha256 = sha256;
			this.net = net;
			this.algorithm = algorithm;
			this.warnings = warnings;
			this.cliqueEntries = cliqueEntries;
		}
	}

	private final ServerConfig config;
	private final PathGuard guard;
	private final AtomicInteger nextId = new AtomicInteger(1);
	/** Open networks, least recently used first. Touched by the caller's thread only. */
	private final LinkedHashMap<String, OpenNetwork> networks = new LinkedHashMap<String, OpenNetwork>(16, 0.75f, true);
	private final ExecutorService worker = newWorker();
	/** A call that timed out and may still be running on the worker thread, or null. */
	private Future<?> abandoned;

	/** Test hook: runs in the worker thread before each load or query (to simulate slow work). */
	volatile Runnable beforeWork;

	public NetworkFacade(ServerConfig config) {
		this.config = config;
		this.guard = new PathGuard(config.getRoots());
	}

	public ServerConfig getConfig() {
		return config;
	}

	// ------------------------------------------------------------------------------------------
	// open_network

	/**
	 * Loads and compiles a network inside the allowed folders. Opening the same unchanged file again
	 * returns the id it already has.
	 */
	public synchronized OpenedNetwork open(String requestedPath) throws ToolException {
		Path path = guard.check(requestedPath);
		String format = formatOf(path);
		long size;
		try {
			size = Files.size(path);
		} catch (IOException e) {
			throw new ToolException(ToolException.FILE_NOT_FOUND, "cannot read " + requestedPath + ": " + e.getMessage());
		}
		if (size > config.getMaxFileBytes()) {
			throw new ToolException(ToolException.TOO_LARGE, "the file has " + size
					+ " bytes; the limit is " + config.getMaxFileBytes() + " (--max-file-mb)");
		}
		String sha256 = sha256(path);
		for (OpenNetwork open : networks.values()) {
			if (open.path.equals(path) && open.sha256.equals(sha256)) {
				networks.get(open.id); // most recently used
				return describe(open, true);
			}
		}

		String id = "net-" + nextId.getAndIncrement();
		OpenNetwork opened = runLimited("open_network", () -> load(id, path, format, sha256));
		networks.put(id, opened);
		while (networks.size() > config.getMaxNetworks()) {
			String eldest = networks.keySet().iterator().next();
			networks.remove(eldest);
			System.err.println("unbbayes-mcp: closed " + eldest + " (more than " + config.getMaxNetworks() + " networks open)");
		}
		return describe(opened, false);
	}

	private OpenNetwork load(String id, Path path, String format, String sha256) throws ToolException {
		// one reader per load: getLoadWarnings() belongs to the last load of an instance
		FileExtensionIODelegator io = FileExtensionIODelegator.newInstance();
		io.getDelegators().add(new CountCompatibleNetIO());
		io.getDelegators().add(new DneIO());
		io.getDelegators().add(new XMLBIFIO());
		Graph graph;
		try {
			graph = io.load(path.toFile());
		} catch (Exception e) {
			throw new ToolException(ToolException.LOAD_FAILED, "could not load " + path.getFileName() + ": " + describe(e), e);
		}
		if (!(graph instanceof ProbabilisticNetwork)) {
			throw new ToolException(ToolException.UNSUPPORTED_FORMAT, "not a Bayesian network or influence diagram: "
					+ (graph == null ? "nothing was read" : graph.getClass().getSimpleName()));
		}
		ProbabilisticNetwork net = (ProbabilisticNetwork) graph;
		if (net.getNodeCount() > config.getMaxNodes()) {
			throw new ToolException(ToolException.TOO_LARGE, "the network has " + net.getNodeCount()
					+ " nodes; the limit is " + config.getMaxNodes() + " (--max-nodes)");
		}
		List<Warning> warnings = new ArrayList<Warning>();
		for (LoadWarning warning : loadWarnings(io)) {
			warnings.add(new Warning(warning.getCode(), warning.getNodeName(), warning.getLine(),
					warning.getMessage(Locale.ENGLISH)));
		}
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		try {
			algorithm.run();
		} catch (RuntimeException e) {
			throw new ToolException(ToolException.COMPILE_FAILED, "could not compile " + path.getFileName() + ": " + describe(e), e);
		}
		long entries = 0;
		if (net.getJunctionTree() != null) {
			for (Clique clique : net.getJunctionTree().getCliques()) {
				entries += clique.getProbabilityFunction().tableSize();
			}
		}
		if (entries > config.getMaxCliqueEntries()) {
			throw new ToolException(ToolException.TOO_LARGE, "the junction tree has " + entries
					+ " clique table entries; the limit is " + config.getMaxCliqueEntries() + " (--max-clique-entries)");
		}
		try {
			algorithm.reset();
		} catch (RuntimeException e) {
			throw new ToolException(ToolException.COMPILE_FAILED, "could not initialise " + path.getFileName() + ": " + describe(e), e);
		}
		return new OpenNetwork(id, path, format, sha256, net, algorithm, Collections.unmodifiableList(warnings), entries);
	}

	private static List<LoadWarning> loadWarnings(BaseIO io) {
		List<LoadWarning> ret = io.getLoadWarnings();
		return ret == null ? Collections.<LoadWarning>emptyList() : ret;
	}

	private static OpenedNetwork describe(OpenNetwork open, boolean alreadyOpen) {
		return new OpenedNetwork(open.id, open.path.toString(), open.format, open.net.getName(),
				open.net.getNodeCount(), open.net.getEdges().size(), open.cliqueEntries, open.sha256,
				open.warnings, alreadyOpen);
	}

	static String formatOf(Path path) throws ToolException {
		String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
		if (name.endsWith(".net")) {
			return "net";
		}
		if (name.endsWith(".dne")) {
			return "dne";
		}
		if (name.endsWith(".xml")) {
			return "xmlbif";
		}
		throw new ToolException(ToolException.UNSUPPORTED_FORMAT,
				"unsupported file type: " + path.getFileName() + " (supported: .net, .dne, .xml)");
	}

	private static String sha256(Path path) throws ToolException {
		try (InputStream in = new DigestInputStream(Files.newInputStream(path), MessageDigest.getInstance("SHA-256"))) {
			byte[] buffer = new byte[8192];
			while (in.read(buffer) >= 0) {
				// digest
			}
			StringBuilder hex = new StringBuilder();
			for (byte b : ((DigestInputStream) in).getMessageDigest().digest()) {
				hex.append(String.format("%02x", b));
			}
			return hex.toString();
		} catch (IOException e) {
			throw new ToolException(ToolException.FILE_NOT_FOUND, "cannot read " + path.getFileName() + ": " + e.getMessage());
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	// ------------------------------------------------------------------------------------------
	// list_nodes

	public synchronized List<NodeInfo> listNodes(String id) throws ToolException {
		OpenNetwork open = get(id);
		List<NodeInfo> ret = new ArrayList<NodeInfo>();
		for (Node node : open.nodes) {
			List<String> states = new ArrayList<String>();
			if (!(node instanceof UtilityNode)) {
				for (int i = 0; i < node.getStatesSize(); i++) {
					states.add(node.getStateAt(i));
				}
			}
			ret.add(new NodeInfo(node.getName(), typeOf(node), states, names(open, node.getParentNodes()),
					names(open, node.getChildNodes()), node.getDescription()));
		}
		return ret;
	}

	static String typeOf(Node node) {
		if (node instanceof DecisionNode) {
			return "decision";
		}
		if (node instanceof UtilityNode) {
			return "utility";
		}
		return "chance";
	}

	private static List<String> names(OpenNetwork open, List<INode> nodes) {
		List<String> ret = new ArrayList<String>();
		if (nodes != null) {
			for (INode node : nodes) {
				if (open.nodes.contains(node)) {
					ret.add(node.getName());
				}
			}
		}
		return ret;
	}

	// ------------------------------------------------------------------------------------------
	// query

	/**
	 * Stateless query: resets the network, applies the evidence, propagates, reads the posteriors
	 * and resets again.
	 * @param evidence node name to finding; may be empty
	 * @param targets chance nodes to return; empty for every chance node
	 */
	public synchronized QueryResult query(String id, Map<String, Finding> evidence, List<String> targets)
			throws ToolException {
		OpenNetwork open = get(id);
		Map<String, Finding> findings = evidence == null ? Collections.<String, Finding>emptyMap() : evidence;
		// validate everything before touching the network
		List<Runnable> apply = new ArrayList<Runnable>();
		for (Map.Entry<String, Finding> entry : findings.entrySet()) {
			apply.add(prepare(open, entry.getKey(), entry.getValue()));
		}
		List<TreeVariable> nodes = new ArrayList<TreeVariable>();
		if (targets == null || targets.isEmpty()) {
			for (Node node : open.nodes) {
				if (node instanceof TreeVariable && "chance".equals(typeOf(node))) {
					nodes.add((TreeVariable) node);
				}
			}
		} else {
			for (String name : targets) {
				Node node = node(open, name);
				if (!"chance".equals(typeOf(node)) || !(node instanceof TreeVariable)) {
					throw new ToolException(ToolException.UNSUPPORTED_NODE, name + " is a " + typeOf(node)
							+ " node; query returns posteriors of chance nodes only (expected utilities are a later tool)");
				}
				nodes.add((TreeVariable) node);
			}
		}
		return withEvidence(open, "query", apply, () -> {
			double pEvidence = decimal(open.net.PET());
			if (!findings.isEmpty() && !(pEvidence > 0)) {
				throw impossible(null);
			}
			Map<String, Map<String, Double>> posteriors = new LinkedHashMap<String, Map<String, Double>>();
			for (TreeVariable node : nodes) {
				Map<String, Double> states = new LinkedHashMap<String, Double>();
				for (int i = 0; i < node.getStatesSize(); i++) {
					float value = node.getMarginalAt(i);
					if (Float.isNaN(value)) {
						throw impossible(null);
					}
					states.put(node.getStateAt(i), decimal(value));
				}
				posteriors.put(node.getName(), states);
			}
			return new QueryResult(open.id, open.sha256, ALGORITHM, findings, pEvidence, posteriors);
		});
	}

	/**
	 * Resets the network, applies the findings, propagates, reads the result and resets again,
	 * all on the worker thread within the time limit.
	 */
	private <T> T withEvidence(OpenNetwork open, String what, List<Runnable> apply, Work<T> read) throws ToolException {
		return runOn(open, what, () -> {
			try {
				open.algorithm.reset();
				for (Runnable finding : apply) {
					finding.run();
				}
				try {
					open.algorithm.propagate();
				} catch (RuntimeException e) {
					throw impossible(e);
				}
				return read.call();
			} finally {
				try {
					// the default listener of the JTA keeps the virtual nodes of likelihood evidence
					// (the GUI clears them when it goes back to edit mode): remove them
					open.algorithm.clearVirtualNodes();
					open.algorithm.reset();
				} catch (RuntimeException e) {
					System.err.println("unbbayes-mcp: could not reset " + open.id + ": " + e);
				}
			}
		});
	}

	/**
	 * {@link #runLimited(String, Work)} on one open network. If the work times out it may still be
	 * using the network on the abandoned thread, so the network is closed.
	 */
	private <T> T runOn(OpenNetwork open, String what, Work<T> work) throws ToolException {
		try {
			return runLimited(what, work);
		} catch (ToolException e) {
			if (ToolException.TIMEOUT.equals(e.getCode())) {
				networks.remove(open.id);
			}
			throw e;
		}
	}

	// ------------------------------------------------------------------------------------------
	// expected_utilities

	/**
	 * Stateless expected utilities of an influence diagram: resets, applies the evidence, propagates
	 * and reads the marginals that the junction tree algorithm computes for each {@link DecisionNode},
	 * which are the expected utilities the GUI shows next to its states. Evidence on a decision node
	 * fixes that decision; the GUI then shows 0 for its other states, and so does this result.
	 * @param evidence node name to finding (chance nodes, or a state of a decision node); may be empty
	 */
	public synchronized ExpectedUtilityResult expectedUtilities(String id, Map<String, Finding> evidence)
			throws ToolException {
		OpenNetwork open = get(id);
		List<DecisionNode> decisions = new ArrayList<DecisionNode>();
		for (Node node : open.nodes) {
			if (node instanceof DecisionNode) {
				decisions.add((DecisionNode) node);
			}
		}
		if (decisions.isEmpty()) {
			throw new ToolException(ToolException.NOT_AN_INFLUENCE_DIAGRAM, id
					+ " has no decision node: expected utilities need an influence diagram (use query for posteriors)");
		}
		Map<String, Finding> findings = evidence == null ? Collections.<String, Finding>emptyMap() : evidence;
		List<Runnable> apply = new ArrayList<Runnable>();
		for (Map.Entry<String, Finding> entry : findings.entrySet()) {
			Node node = node(open, entry.getKey());
			if (node instanceof DecisionNode && (entry.getValue() == null || entry.getValue().kind() != Finding.Kind.STATE)) {
				throw new ToolException(ToolException.INVALID_EVIDENCE, "a decision (" + entry.getKey()
						+ ") can only be fixed to one of its states " + states(node));
			}
			apply.add(prepare(open, entry.getKey(), entry.getValue()));
		}
		return withEvidence(open, "expected_utilities", apply, () -> {
			// PET() is not P(evidence) in an influence diagram (it is 0 for possible findings), so
			// impossible evidence is recognised by chance nodes whose marginals are all 0
			for (Node node : open.nodes) {
				if (node instanceof TreeVariable && "chance".equals(typeOf(node))) {
					float sum = 0;
					for (int i = 0; i < node.getStatesSize(); i++) {
						sum += ((TreeVariable) node).getMarginalAt(i);
					}
					if (!(sum > 0)) {
						throw impossible(null);
					}
				}
			}
			List<DecisionInfo> ret = new ArrayList<DecisionInfo>();
			for (DecisionNode decision : decisions) {
				Map<String, Double> utilities = new LinkedHashMap<String, Double>();
				String best = null;
				float bestValue = Float.NEGATIVE_INFINITY;
				for (int i = 0; i < decision.getStatesSize(); i++) {
					float value = decision.getMarginalAt(i);
					if (Float.isNaN(value) || Float.isInfinite(value)) {
						throw impossible(null);
					}
					utilities.put(decision.getStateAt(i), decimal(value));
					if (value > bestValue) {
						bestValue = value;
						best = decision.getStateAt(i);
					}
				}
				Finding fixed = findings.get(decision.getName());
				if (fixed != null) {
					best = fixed.state();
				}
				ret.add(new DecisionInfo(decision.getName(), utilities, best, fixed != null));
			}
			return new ExpectedUtilityResult(open.id, open.sha256, ALGORITHM, findings, ret);
		});
	}

	// ------------------------------------------------------------------------------------------
	// d_separated

	/**
	 * Whether X and Y are d-separated given Z, and every node d-separated from X given Z, from the
	 * structure of the network (no inference). Both use
	 * {@link MSeparationUtility#isDSeparated(Set, Set, Set, Set)}, which tests the moral graph of the
	 * ancestors of X, Y and Z. The set is computed one node at a time:
	 * {@link MSeparationUtility#getAllDSeparatedNodes(Set, Set, Set)} moralises the ancestors of every
	 * node it is given, which marries the parents of unobserved colliders and misses nodes (on asia.net
	 * it returns no node d-separated from A without evidence, although S, L and B are).
	 * @param y may be empty: then only the set is computed
	 */
	public synchronized DSeparationResult dSeparated(String id, List<String> x, List<String> y, List<String> z)
			throws ToolException {
		OpenNetwork open = get(id);
		if (x == null || x.isEmpty()) {
			throw new ToolException(ToolException.INVALID_ARGUMENTS, "X needs at least one node");
		}
		Set<INode> from = nodeSet(open, x);
		Set<INode> to = nodeSet(open, y);
		Set<INode> given = nodeSet(open, z);
		overlap("X", from, "Z", given);
		overlap("Y", to, "Z", given);
		overlap("X", from, "Y", to);
		Set<INode> all = new HashSet<INode>(open.nodes);
		return runOn(open, "d_separated", () -> {
			MSeparationUtility separation = MSeparationUtility.newInstance();
			Boolean separated = to.isEmpty() ? null : separation.isDSeparated(all, from, to, given);
			List<String> separatedFromX = new ArrayList<String>();
			for (Node node : open.nodes) {
				if (!from.contains(node) && !given.contains(node)
						&& separation.isDSeparated(all, from, Collections.<INode>singleton(node), given)) {
					separatedFromX.add(node.getName());
				}
			}
			return new DSeparationResult(open.id, namesOf(open, from), namesOf(open, to), namesOf(open, given),
					separated, separatedFromX);
		});
	}

	private static Set<INode> nodeSet(OpenNetwork open, List<String> names) throws ToolException {
		Set<INode> ret = new HashSet<INode>();
		if (names != null) {
			for (String name : names) {
				ret.add(node(open, name));
			}
		}
		return ret;
	}

	private static void overlap(String nameA, Set<INode> a, String nameB, Set<INode> b) throws ToolException {
		for (INode node : a) {
			if (b.contains(node)) {
				throw new ToolException(ToolException.INVALID_ARGUMENTS, node.getName() + " is in both " + nameA
						+ " and " + nameB + "; X, Y and Z must not share nodes");
			}
		}
	}

	/** The names of the nodes, in the order of the network. */
	private static List<String> namesOf(OpenNetwork open, Set<INode> nodes) {
		List<String> ret = new ArrayList<String>();
		for (Node node : open.nodes) {
			if (nodes.contains(node)) {
				ret.add(node.getName());
			}
		}
		return ret;
	}

	// ------------------------------------------------------------------------------------------
	// get_cpt

	/**
	 * The table of a chance node (P(node | parents)) or of a utility node (utility per configuration
	 * of its parents), as the junction tree algorithm uses it. The parents are listed in the order of
	 * the file, and there is one row per configuration of the parents, the last parent varying fastest
	 * (as in .net and .dne files). Compiling renormalises rows whose float sum is not exactly 1, so a
	 * value can differ from the file in the last float digit (0.010000001 for 0.01).
	 */
	public synchronized CptInfo getCpt(String id, String name) throws ToolException {
		OpenNetwork open = get(id);
		Node node = node(open, name);
		PotentialTable table;
		if (node instanceof ProbabilisticNode) {
			table = ((ProbabilisticNode) node).getProbabilityFunction();
		} else if (node instanceof UtilityNode) {
			table = ((UtilityNode) node).getProbabilityFunction();
		} else {
			throw new ToolException(ToolException.UNSUPPORTED_NODE, name + " is a " + typeOf(node)
					+ " node and has no table (see expected_utilities for decisions)");
		}
		return runOn(open, "get_cpt", () -> {
			if (table == null || table.getVariablesSize() == 0 || table.getVariableAt(0) != node) {
				throw new ToolException(ToolException.INTERNAL, "the table of " + name + " is not in the expected form");
			}
			// The table holds the node first and its parents in the reverse of the file's order, with
			// the first variable varying fastest. Listed in reverse, the parents are in the file's order
			// and the rows in the table's (and the file's) order: the last listed parent varies fastest.
			int variables = table.getVariablesSize();
			List<String> parents = new ArrayList<String>();
			Map<String, List<String>> parentStates = new LinkedHashMap<String, List<String>>();
			for (int v = variables - 1; v >= 1; v--) {
				INode parent = table.getVariableAt(v);
				parents.add(parent.getName());
				parentStates.put(parent.getName(), states((Node) parent));
			}
			int ownStates = table.getVariableAt(0).getStatesSize();
			List<CptRow> rows = new ArrayList<CptRow>();
			int[] coord = new int[variables];
			while (true) {
				Map<String, String> configuration = new LinkedHashMap<String, String>();
				for (int v = variables - 1; v >= 1; v--) {
					configuration.put(table.getVariableAt(v).getName(), table.getVariableAt(v).getStateAt(coord[v]));
				}
				List<Double> values = new ArrayList<Double>();
				for (int i = 0; i < ownStates; i++) {
					coord[0] = i;
					values.add(decimal(table.getValue(coord)));
				}
				coord[0] = 0;
				rows.add(new CptRow(configuration, values));
				// next configuration: table variable 1 (the last listed parent) fastest
				int v = 1;
				while (v < variables && ++coord[v] >= table.getVariableAt(v).getStatesSize()) {
					coord[v] = 0;
					v++;
				}
				if (v >= variables) {
					break;
				}
			}
			List<String> states = node instanceof UtilityNode ? Collections.<String>emptyList() : states(node);
			return new CptInfo(open.id, open.sha256, node.getName(), typeOf(node), states, parents, parentStates, rows);
		});
	}

	// ------------------------------------------------------------------------------------------
	// network:// resources

	/** The ids of the open networks, oldest first, without changing which one was used last. */
	public synchronized List<String> openIds() {
		return new ArrayList<String>(networks.keySet());
	}

	/** What {@link #open(String)} returned for an open network. */
	public synchronized OpenedNetwork describe(String id) throws ToolException {
		return describe(get(id), true);
	}

	private static ToolException impossible(Throwable cause) {
		return new ToolException(ToolException.IMPOSSIBLE_EVIDENCE,
				"the evidence has probability 0 in this network (the findings contradict each other or the tables)"
						+ (cause == null ? "" : ": " + describe(cause)), cause);
	}

	/** Checks one finding and returns the action that applies it. */
	private static Runnable prepare(OpenNetwork open, String name, Finding finding) throws ToolException {
		Node node = node(open, name);
		if (!(node instanceof TreeVariable) || node instanceof UtilityNode) {
			throw new ToolException(ToolException.UNSUPPORTED_NODE, name + " is a " + typeOf(node) + " node and cannot take evidence");
		}
		TreeVariable variable = (TreeVariable) node;
		if (finding == null) {
			throw new ToolException(ToolException.INVALID_EVIDENCE, "no finding for " + name);
		}
		switch (finding.kind()) {
		case STATE:
		case NOT_STATE: {
			int index = stateIndex(node, finding.state());
			boolean negative = finding.kind() == Finding.Kind.NOT_STATE;
			return () -> variable.addFinding(index, negative);
		}
		case LIKELIHOOD: {
			double[] values = finding.likelihood();
			if (values == null || values.length != node.getStatesSize()) {
				throw new ToolException(ToolException.INVALID_EVIDENCE, "the likelihood of " + name + " needs "
						+ node.getStatesSize() + " numbers, one per state " + states(node));
			}
			float[] likelihood = new float[values.length];
			boolean positive = false;
			for (int i = 0; i < values.length; i++) {
				if (!(values[i] >= 0) || Double.isInfinite(values[i])) {
					throw new ToolException(ToolException.INVALID_EVIDENCE, "the likelihood of " + name
							+ " must hold finite numbers >= 0");
				}
				likelihood[i] = (float) values[i];
				positive |= values[i] > 0;
			}
			if (!positive) {
				throw new ToolException(ToolException.INVALID_EVIDENCE, "the likelihood of " + name + " is all zeros");
			}
			return () -> variable.addLikeliHood(likelihood);
		}
		default:
			throw new ToolException(ToolException.INVALID_EVIDENCE, "unknown finding for " + name);
		}
	}

	private static Node node(OpenNetwork open, String name) throws ToolException {
		Node node = name == null ? null : open.net.getNode(name);
		if (node == null || !open.nodes.contains(node)) {
			throw new ToolException(ToolException.UNKNOWN_NODE, "no node named " + name + " (see list_nodes)");
		}
		return node;
	}

	private static int stateIndex(Node node, String state) throws ToolException {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(state)) {
				return i;
			}
		}
		throw new ToolException(ToolException.UNKNOWN_STATE, node.getName() + " has no state " + state
				+ "; its states are " + states(node));
	}

	private static List<String> states(Node node) {
		List<String> ret = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			ret.add(node.getStateAt(i));
		}
		return ret;
	}

	/** The float as written in decimal (0.05f becomes 0.05, not 0.05000000074505806). */
	static double decimal(float value) {
		return Double.parseDouble(Float.toString(value));
	}

	private OpenNetwork get(String id) throws ToolException {
		OpenNetwork open = id == null ? null : networks.get(id);
		if (open == null) {
			throw new ToolException(ToolException.UNKNOWN_NETWORK, "no open network with id " + id
					+ " (it may have been closed to stay within --max-networks; open it again)");
		}
		return open;
	}

	// ------------------------------------------------------------------------------------------
	// time limit

	interface Work<T> {
		T call() throws ToolException;
	}

	/**
	 * Runs the work on the worker thread and waits at most --timeout-seconds. The core has no cancel
	 * flag yet (stage 2 of #54), so a call that times out is interrupted but may go on running. The
	 * core is not safe for two inferences at once (it has static state), so until that call ends,
	 * every new call fails at once with a "busy" timeout instead of running next to it.
	 */
	private <T> T runLimited(String what, Work<T> work) throws ToolException {
		if (isBusy()) {
			throw new ToolException(ToolException.TIMEOUT, "a call that timed out earlier is still running;"
					+ " try again later");
		}
		abandoned = null;
		Callable<T> task = () -> {
			Runnable hook = beforeWork;
			if (hook != null) {
				hook.run();
			}
			return work.call();
		};
		Future<T> future = worker.submit(task);
		try {
			return future.get(config.getTimeoutMillis(), TimeUnit.MILLISECONDS);
		} catch (TimeoutException e) {
			future.cancel(true);
			abandoned = future;
			throw new ToolException(ToolException.TIMEOUT, what + " took longer than "
					+ config.getTimeoutMillis() + " ms (--timeout-seconds) and was abandoned");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new ToolException(ToolException.INTERNAL, what + " was interrupted");
		} catch (ExecutionException e) {
			Throwable cause = e.getCause();
			if (cause instanceof ToolException) {
				throw (ToolException) cause;
			}
			if (cause instanceof OutOfMemoryError) {
				throw new ToolException(ToolException.TOO_LARGE, what + " ran out of memory", cause);
			}
			throw new ToolException(ToolException.INTERNAL, what + " failed: " + describe(cause), cause);
		}
	}

	/**
	 * @return whether a call that timed out is still running. A cancelled Future reports "done" at
	 * once, so the worker is asked with an empty task.
	 */
	synchronized boolean isBusy() {
		if (abandoned == null) {
			return false;
		}
		Future<?> probe = worker.submit(() -> {});
		try {
			probe.get(10, TimeUnit.MILLISECONDS);
			abandoned = null;
			return false;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (TimeoutException | ExecutionException e) {
			// still running
		}
		probe.cancel(false);
		return true;
	}

	private static ExecutorService newWorker() {
		return Executors.newSingleThreadExecutor(runnable -> {
			Thread thread = new Thread(runnable, "unbbayes-mcp-worker");
			thread.setDaemon(true);
			return thread;
		});
	}

	private static String describe(Throwable e) {
		Throwable cause = e;
		while (cause.getCause() != null && cause.getCause() != cause
				&& (cause.getMessage() == null || cause.getMessage().equals(cause.getCause().toString()))) {
			cause = cause.getCause();
		}
		return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
	}
}
