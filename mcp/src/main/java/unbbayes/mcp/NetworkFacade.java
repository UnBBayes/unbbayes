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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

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
		try {
			return runLimited("query", () -> {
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
		} catch (ToolException e) {
			if (ToolException.TIMEOUT.equals(e.getCode())) {
				// the propagation may still be running on the abandoned thread: drop the network
				networks.remove(open.id);
			}
			throw e;
		}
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
