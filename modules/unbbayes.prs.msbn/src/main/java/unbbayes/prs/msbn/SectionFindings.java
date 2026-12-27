package unbbayes.prs.msbn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import unbbayes.gui.msbn.resources.Resources;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.ResourceController;

/**
 * Calculates every section of a compiled {@link SingleAgentMSBN} from the findings that are entered now, in all sections (#4269,
 * #3093). It always starts from the tables of the compilation, so an answer never depends on the order of the findings, on the
 * section that is open, or on a finding that was taken back.
 */
class SectionFindings {

	private final SingleAgentMSBN msbn;

	/** The state found for each node that several sections share, as in the last calculation; without a finding it isn't there. */
	private final Map<String, StateFinding> known = new HashMap<String, StateFinding>();

	private boolean isCalculating;

	/** The state of a node, or that it isn't this state. */
	private static class StateFinding {
		private final int state;
		private final boolean isNegative;

		private StateFinding(TreeVariable node) {
			this.state = node.getEvidence();
			this.isNegative = node.isNegativeFinding();
		}

		/** @return null if the node has no finding, or one that isn't a state */
		private static StateFinding of(TreeVariable node) {
			return node.hasEvidence() && !node.hasLikelihood() && node.getVectorFinding() == null ? new StateFinding(node) : null;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof StateFinding && ((StateFinding) other).state == state && ((StateFinding) other).isNegative == isNegative;
		}

		@Override
		public int hashCode() {
			return isNegative ? ~state : state;
		}
	}

	SectionFindings(SingleAgentMSBN msbn) {
		this.msbn = msbn;
	}

	/** @return true while the sections are calculated one by one, so that they don't start it again */
	boolean isCalculating() {
		return isCalculating;
	}

	/** To call after the compilation: remembers the probabilities without findings. */
	void compiled() {
		for (SubNetwork section : sections()) {
			for (TreeVariable node : variables(section)) {
				node.copyMarginal();
			}
		}
	}

	/**
	 * Calculates every section.
	 * @param from the section in which something was entered or taken back: it decides about the nodes that it shares
	 * @throws ImpossibleEvidenceException if there is no answer. The findings stay, and every section has its probabilities without them
	 */
	void calculate(SubNetwork from) throws Exception {
		isCalculating = true;
		try {
			enterLikelihoods(from);
			agree(from);
			for (SubNetwork section : sections()) {
				section.calculateAlone();
			}
			for (Linkage link : msbn.links) {
				link.resetTables();
			}
			msbn.initBeliefs();
			for (SubNetwork section : sections()) {
				section.updateMarginais();
			}
			if (!hasAnswer()) {
				showWithoutFindings();
				throw new ImpossibleEvidenceException(ResourceController.newInstance().getBundle(Resources.class.getName())
						.getString("impossibleFindings"), true);
			}
		} finally {
			isCalculating = false;
		}
	}

	/** Takes back the findings of all sections. */
	void clear() throws Exception {
		for (SubNetwork section : sections()) {
			new JunctionTreeAlgorithm(section).clearVirtualNodes();
			for (TreeVariable node : variables(section)) {
				node.resetEvidence();
			}
		}
		known.clear();
		calculate(sections().get(0));
	}

	/**
	 * Moves the likelihoods on shared nodes to the section that opens. There they can be seen, replaced and taken back, as in the
	 * section where they were entered. One with a condition stays if this section doesn't have all of its nodes together.
	 */
	void moveLikelihoods(SubNetwork to) throws Exception {
		for (SubNetwork section : sections()) {
			if (section == to) {
				continue;
			}
			for (ProbabilisticNode added : likelihoodNodes(section)) {
				List<INode> there = new ArrayList<INode>();
				for (INode parent : added.getParentNodes()) {
					there.add(to.getNode(parent.getName()));
				}
				if (there.contains(null) || to.getJunctionTree().getCliquesContainingAllNodes(there, 1).isEmpty()) {
					continue;
				}
				PotentialTable table = added.getProbabilityFunction();
				float[] weights = new float[table.tableSize() / 2];
				for (int i = 0; i < weights.length; i++) {
					weights[i] = table.getValue(2 * i); // the finding is the first of its two states
				}
				new JunctionTreeAlgorithm(section).removeVirtualNodes(added);
				enterLikelihood(to, (TreeVariable) there.get(0), weights, there.subList(1, there.size()));
			}
		}
	}

	private static void enterLikelihood(SubNetwork section, TreeVariable node, float[] weights, List<INode> conditions) throws Exception {
		StateFinding state = StateFinding.of(node);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(section);
		algorithm.removeVirtualNodes(node);
		List<INode> nodes = new ArrayList<INode>(Collections.singletonList(node));
		nodes.addAll(conditions);
		node.addLikeliHood(weights, new ArrayList<INode>(conditions));
		algorithm.addVirtualNode(section, nodes);
		if (state != null) {
			node.addFinding(state.state, state.isNegative);
		}
	}

	/**
	 * Gives each likelihood that waits in a node a node of its own, as {@link JunctionTreeAlgorithm#propagate()} does. For a program
	 * that calls {@link SubNetwork#updateEvidences()}. A new likelihood takes the place of the one that another section has.
	 */
	private void enterLikelihoods(SubNetwork from) throws Exception {
		for (SubNetwork section : sections()) {
			for (TreeVariable node : variables(section)) {
				if (node.hasLikelihood()) {
					enterLikelihood(section, node, node.getLikelihood().clone(), new ArrayList<INode>(node.getLikelihoodParents()));
				}
			}
		}
		for (ProbabilisticNode added : likelihoodNodes(from)) {
			for (SubNetwork section : sections()) {
				if (section != from) {
					new JunctionTreeAlgorithm(section).removeVirtualNodes(section.getNode(added.getParentNodes().get(0).getName()));
				}
			}
		}
	}

	/** A state found for a shared node is entered, changed or taken back in all of its sections. */
	private void agree(SubNetwork from) {
		for (Map.Entry<String, List<TreeVariable>> shared : copies(from).entrySet()) {
			if (shared.getValue().size() < 2) {
				continue;
			}
			StateFinding before = known.get(shared.getKey());
			StateFinding now = before;
			for (TreeVariable copy : shared.getValue()) { // the first is the one of the section that decides
				StateFinding there = StateFinding.of(copy);
				if (!Objects.equals(there, before)) {
					now = there;
					break;
				}
			}
			for (TreeVariable copy : shared.getValue()) {
				if (now != null) {
					copy.addFinding(now.state, now.isNegative);
				} else if (StateFinding.of(copy) != null) {
					copy.resetEvidence();
				}
			}
			if (now == null) {
				known.remove(shared.getKey());
			} else {
				known.put(shared.getKey(), now);
			}
		}
	}

	/** @return the nodes of each name, without those that were added for a likelihood; the ones in {@code first} come first */
	private Map<String, List<TreeVariable>> copies(SubNetwork first) {
		List<SubNetwork> order = new ArrayList<SubNetwork>(sections());
		order.remove(first);
		order.add(0, first);
		Map<String, List<TreeVariable>> ret = new LinkedHashMap<String, List<TreeVariable>>();
		for (SubNetwork section : order) {
			for (TreeVariable node : variables(section)) {
				if (!section.isEvidenceNode(node)) {
					ret.computeIfAbsent(node.getName(), name -> new ArrayList<TreeVariable>()).add(node);
				}
			}
		}
		return ret;
	}

	private boolean hasAnswer() {
		for (SubNetwork section : sections()) {
			for (TreeVariable node : variables(section)) {
				double sum = 0;
				for (int i = 0; i < node.getStatesSize(); i++) {
					sum += node.getMarginalAt(i);
				}
				if (!(sum > 0.5)) { // also NaN
					return false;
				}
			}
		}
		return true;
	}

	private void showWithoutFindings() {
		for (SubNetwork section : sections()) {
			for (TreeVariable node : variables(section)) {
				StateFinding finding = StateFinding.of(node);
				if (finding != null) {
					node.addFinding(finding.state, finding.isNegative); // as after a calculation in one network (#2923)
				} else {
					node.restoreMarginal();
				}
			}
		}
	}

	private static List<ProbabilisticNode> likelihoodNodes(SubNetwork section) {
		List<ProbabilisticNode> ret = new ArrayList<ProbabilisticNode>();
		for (Node node : section.getNodes()) {
			if (section.isEvidenceNode(node)) {
				ret.add((ProbabilisticNode) node);
			}
		}
		return ret;
	}

	private static List<TreeVariable> variables(SubNetwork section) {
		List<TreeVariable> ret = new ArrayList<TreeVariable>();
		for (Node node : section.getNodes()) {
			ret.add((TreeVariable) node); // a section has no other nodes: see AbstractMSBN.compile
		}
		return ret;
	}

	private List<SubNetwork> sections() {
		return msbn.nets;
	}
}
