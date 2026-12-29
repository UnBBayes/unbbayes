package unbbayes.io;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * The evidence that a network file has beside its network, such as a Netica file that was saved with findings (#4119). A reader
 * gives it with {@link BaseIO#getEvidence()} and enters nothing, because compiling a network takes back all findings. A program
 * enters it after it has compiled the network:
 * <pre>
 * DneIO io = new DneIO();
 * ProbabilisticNetwork network = io.load(file);
 * JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(network);
 * algorithm.run();
 * io.getEvidence().enter(network);
 * algorithm.propagate();
 * </pre>
 * It doesn't change. It knows the nodes themselves, so a node can be renamed; if a node was deleted, or its states changed, its
 * evidence doesn't fit any more.
 */
public final class FileEvidence {

	private static final FileEvidence NONE = new FileEvidence(Collections.<Node, float[]>emptyMap());

	/** A node, which can get another name, and what the file says about it. A map can't have such nodes: their hash is the name's. */
	private static final class Entry {
		private final Node node;
		/** one weight for each state; a state that was observed is the only one that isn't 0 */
		private final float[] weights;
		/** the names of the states when the file was read */
		private final List<String> states;

		private Entry(Node node, float[] weights) {
			this.node = node;
			this.weights = weights.clone();
			this.states = statesOf(node);
		}
	}

	private final List<Entry> entries = new ArrayList<Entry>();

	/** @param weights one weight from 0 up for each state of each node, not all 0; if only one isn't 0, that state was observed */
	FileEvidence(Map<Node, float[]> weights) {
		weights.forEach((node, each) -> entries.add(new Entry(node, each)));
	}

	/** @return the evidence of a file that has none */
	public static FileEvidence none() {
		return NONE;
	}

	/** @return whether the file has no evidence that can be entered */
	public boolean isEmpty() {
		return entries.isEmpty();
	}

	/** @return the nodes with evidence, in the order of the file */
	public List<Node> getNodes() {
		return entries.stream().map(each -> each.node).collect(Collectors.toList());
	}

	/** @return the index of the state that was observed, or the option that was chosen; -1 if the node has likelihoods */
	public int getState(Node node) {
		int found = -1;
		float[] each = find(node).weights;
		for (int i = 0; i < each.length; i++) {
			if (each[i] > 0) {
				if (found >= 0) {
					return -1;
				}
				found = i;
			}
		}
		return found;
	}

	/** @return one likelihood for each state; for a state that was observed, 0 for all others */
	public float[] getLikelihoods(Node node) {
		return find(node).weights.clone();
	}

	/** @return whether the node is still in the network and has the states that it had in the file */
	public boolean fits(Node node, SingleEntityNetwork network) {
		return network.getNodes().stream().anyMatch(each -> each == node) && statesOf(node).equals(find(node).states);
	}

	/** Puts what the file says about this node into it. Its network has to be compiled, and the node has to fit. */
	public void enter(Node node) {
		if (getState(node) >= 0) {
			((TreeVariable) node).addFinding(getState(node));
		} else {
			((TreeVariable) node).addLikeliHood(getLikelihoods(node));
		}
	}

	/**
	 * Puts it into the nodes of a compiled network. Propagate after it; {@link JunctionTreeAlgorithm#checkEvidence} then tells whether
	 * it is possible.
	 * @return the nodes whose evidence doesn't fit any more; nothing was entered there
	 */
	public List<Node> enter(SingleEntityNetwork network) {
		List<Node> leftOut = new ArrayList<Node>();
		for (Node node : getNodes()) {
			if (fits(node, network)) {
				enter(node);
			} else {
				leftOut.add(node);
			}
		}
		return leftOut;
	}

	/**
	 * The warnings of a reader say that the evidence isn't entered, which is right for a program that only opens the file.
	 * @param warnings {@link BaseIO#getLoadWarnings()}
	 * @return the warnings for a caller that does enter it with the first calculation
	 */
	public static List<LoadWarning> whenEntered(List<LoadWarning> warnings) {
		List<LoadWarning> all = new ArrayList<LoadWarning>();
		for (LoadWarning each : warnings == null ? Collections.<LoadWarning>emptyList() : warnings) { // null from an old plug-in
			all.add(!LoadWarning.DNE_EVIDENCE_LEFT_OUT.equals(each.getCode()) ? each
					: LoadWarning.create(LoadWarning.DNE_EVIDENCE_ENTERED, each.getNodeName(), each.getLine(), each.getArguments()));
		}
		return all;
	}

	/** @return this evidence for the nodes of a copy of the network, by name (#2991); what doesn't fit any more is left out */
	public FileEvidence forCopy(SingleEntityNetwork original, SingleEntityNetwork copy) {
		Map<Node, float[]> there = new java.util.IdentityHashMap<Node, float[]>();
		List<Node> order = new ArrayList<Node>();
		for (Entry each : entries) {
			Node node = fits(each.node, original) ? copy.getNode(each.node.getName()) : null;
			if (node != null && statesOf(node).equals(each.states)) {
				order.add(node);
				there.put(node, each.weights);
			}
		}
		FileEvidence copied = new FileEvidence(Collections.<Node, float[]>emptyMap());
		order.forEach(node -> copied.entries.add(new Entry(node, there.get(node))));
		return copied;
	}

	private Entry find(Node node) {
		return entries.stream().filter(each -> each.node == node).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("no evidence for " + node));
	}

	private static List<String> statesOf(Node node) {
		String[] names = new String[node.getStatesSize()];
		Arrays.setAll(names, node::getStateAt);
		return Arrays.asList(names);
	}
}
