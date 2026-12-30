package unbbayes.gui.mebn.editor;

import java.math.BigDecimal;
import java.math.MathContext;
import java.text.NumberFormat;
import unbbayes.prs.bn.SoftEvidenceFit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import unbbayes.prs.mebn.ssbn.NumberNetwork;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.AnswerPrecision;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.gui.NumberTexts;
import unbbayes.controller.SENController;
import unbbayes.actions.NumberAnswer;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.ssbn.FindingsCheck;
import unbbayes.prs.mebn.ssbn.NewProbabilities;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNNode;
import unbbayes.prs.mebn.ssbn.SSBNWarning;
import unbbayes.prs.mebn.ssbn.SimpleSSBNNode;
import unbbayes.prs.mebn.ssbn.exception.ImpossibleNumbersException;

/**
 * The network that answers a question, for the <i>Beliefs</i> view (#2881): the names of its nodes as people read them, which nodes to show, what was
 * observed, and the "what if" that the user tries on it.
 * <p>
 * What the user adds is entered in this network only. It reaches neither the model nor the knowledge base. Each change enters the observations of the
 * knowledge base and then all of the user's again, so taking them back gives the first numbers exactly, whatever the order.
 * <p>
 * A node that a counting chain added (#2593) is no node of the model. It isn't listed, and a parent behind it counts as a parent of its child.
 * <p>
 * Use it on the interface thread.
 */
final class Answer {

	/** How much of the network the view shows. */
	enum Scope {
		/** The answer and its parents. */
		PARENTS,
		/** Everything the answer depends on: its parents, their parents and so on. */
		DEPENDS,
		/** All nodes, also those that are there because they were observed. */
		ALL
	}

	/** The state that a table gives when its condition should never hold. It is hidden while it is impossible. */
	private static final String ABSURD = "absurd";

	/** <i>Node(first,second)</i>, as the engine describes a node. */
	private static final Pattern DESCRIPTION = Pattern.compile("([^(]+)\\((.*)\\)");

	private final SSBN ssbn;
	private final ProbabilisticNetwork network;
	private final Node asked;
	/** Without the nodes of counting chains, by name. */
	private final List<Node> nodes = new ArrayList<Node>();
	private final Map<Node, String> names = new IdentityHashMap<Node, String>();
	private final Map<Node, ResidentNode> residents = new IdentityHashMap<Node, ResidentNode>();
	private final Map<Node, List<String>> arguments = new IdentityHashMap<Node, List<String>>();
	private final Map<Node, List<Node>> parents = new IdentityHashMap<Node, List<Node>>();
	/** The observed state, or null for an uncertain observation; in the order of {@link #nodes}. */
	private final Map<Node, String> known = new LinkedHashMap<Node, String>();
	private final Map<Node, Integer> added = new LinkedHashMap<Node, Integer>();
	private final Map<Node, float[]> first = new IdentityHashMap<Node, float[]>();
	private final int arcs;
	/** What Core shows of the numbers; null for a network without a number. */
	private final SENController numbers;
	/** The observed numbers, with what was observed of each. */
	private final Map<Node, NumericFinding> observedNumbers = new IdentityHashMap<Node, NumericFinding>();

	private Answer(SSBN ssbn, ProbabilisticNetwork network, Node asked, Query query, MultiEntityBayesianNetwork model) {
		this.ssbn = ssbn;
		this.network = network;
		this.asked = asked;
		nameNodes(query, model);
		this.numbers = calculateNumbers();
		Map<Node, List<Node>> ofModel = numbers == null ? Collections.<Node, List<Node>>emptyMap() : arcsOfModel();
		int arcs = 0;
		for (Node node : network.getNodes()) {
			if (names.containsKey(node)) {
				nodes.add(node);
				List<Node> found = ofModel.containsKey(node) ? ofModel.get(node) : parentsBehindHelpers(node);
				parents.put(node, found);
				arcs += found.size();
				first.put(node, beliefs(node));
			}
		}
		this.arcs = arcs;
		nodes.sort(Comparator.comparing(names::get, Entities.BY_NAME));
		for (List<Node> each : parents.values()) {
			each.sort(Comparator.comparing(names::get, Entities.BY_NAME));
		}
		findObservations();
	}

	/**
	 * @param query what was asked
	 * @param model the model, which says how the user spelled each entity
	 * @return the answer; null if this view can't show it, such as a network with decisions, which has a window of its own
	 */
	static Answer of(SSBN ssbn, Query query, MultiEntityBayesianNetwork model) {
		if (!(ssbn.getNetwork() instanceof ProbabilisticNetwork)) {
			return null;
		}
		ProbabilisticNetwork network = (ProbabilisticNetwork) ssbn.getNetwork();
		for (Node node : network.getNodes()) {
			if (!(node instanceof ProbabilisticNode)) {
				return null;
			}
		}
		Node asked = findAsked(ssbn, network, query);
		return asked == null ? null : new Answer(ssbn, network, asked, query, model);
	}

	private static Node findAsked(SSBN ssbn, ProbabilisticNetwork network, Query query) {
		SimpleSSBNNode found = query.getSSBNNode();
		if (found != null && found.getProbNode() != null) {
			return inNetwork(network, found.getProbNode());
		}
		// an algorithm of a plug-in may not say which one it is
		String name = query.getResidentNode().getName() + "(" + entitiesOf(query.getArguments(), ",") + ")";
		for (Node node : network.getNodes()) {
			if (name.equalsIgnoreCase(node.getDescription())) {
				return node;
			}
		}
		return null;
	}

	/** @return the network's own node, which can be another object with the same name; null if it has none */
	private static Node inNetwork(ProbabilisticNetwork network, Node node) {
		return network.getNode(node.getName());
	}

	private static String entitiesOf(Collection<OVInstance> arguments, String separator) {
		List<String> entities = new ArrayList<String>();
		for (OVInstance argument : arguments) {
			entities.add(argument.getEntity().getInstanceName());
		}
		return String.join(separator, entities);
	}

	/** Names every node but the ones of counting chains and of uncertain evidence. */
	private void nameNodes(Query query, MultiEntityBayesianNetwork model) {
		// a knowledge base may give an entity back in lower case
		Map<String, String> spelled = new HashMap<String, String>();
		for (ObjectEntityInstance entity : model.getObjectEntityContainer().getListEntityInstances()) {
			spelled.put(entity.getName().toLowerCase(Locale.ROOT), entity.getName());
		}
		for (OVInstance argument : query.getArguments()) { // also one that isn't in the knowledge base
			String entity = argument.getEntity().getInstanceName();
			spelled.putIfAbsent(entity.toLowerCase(Locale.ROOT), entity);
		}
		Map<Node, SSBNNode> built = new IdentityHashMap<Node, SSBNNode>();
		for (SSBNNode node : ssbn.getSsbnNodeList()) { // empty with some algorithms
			if (node.getProbNode() != null) {
				built.put(inNetwork(network, node.getProbNode()), node);
			}
		}
		Set<Node> helpers = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		helpers.addAll(ssbn.getHelperNodes());
		for (Node node : network.getNodes()) {
			if (helpers.contains(node)) {
				continue;
			}
			SSBNNode from = built.get(node);
			ResidentNode resident = from == null ? null : from.getResident();
			List<String> entities = new ArrayList<String>();
			Matcher description = DESCRIPTION.matcher(String.valueOf(node.getDescription()));
			if (resident != null) {
				for (OVInstance argument : from.getArguments()) {
					entities.add(argument.getEntity().getInstanceName());
				}
			} else if (description.matches()) {
				resident = model.getDomainResidentNode(description.group(1));
				Collections.addAll(entities, description.group(2).isEmpty() ? new String[0] : description.group(2).split(","));
			}
			if (resident == null) {
				names.put(node, node.getName()); // a condition that the evidence doesn't settle is a node too
				continue;
			}
			entities.replaceAll(entity -> spelled.getOrDefault(entity.toLowerCase(Locale.ROOT), entity));
			names.put(node, resident.getName() + "(" + String.join(", ", entities) + ")");
			arguments.put(node, entities);
			residents.put(node, resident);
		}
	}

	/**
	 * A network with numbers gets a controller of Core's, which knows their curves, averages and which answers are close and not exact. Its
	 * compilation starts the network afresh, so the findings are entered again.
	 */
	private SENController calculateNumbers() {
		if (ssbn.getNumbers() == null || !(ssbn.getAlgorithm() instanceof JunctionTreeAlgorithm)) {
			return null;
		}
		for (Node node : network.getNodes()) {
			if (ssbn.getNumbers().isObserved(node)) {
				observedNumbers.put(node, NumericFinding.value(Double.parseDouble(node.getStateAt(0))));
			}
		}
		SENController controller = new SENController(network, null);
		controller.setInferenceAlgorithm(ssbn.getAlgorithm());
		try {
			controller.runCompilation();
			// afterwards, because the scripts of other nodes have the old names
			for (Map.Entry<Node, NumericFinding> each : observedNumbers.entrySet()) {
				each.getKey().setStateAt(NumberTexts.observed(each.getValue(), ssbn.getNumbers().getObservedNumbers().get(each.getKey())), 0);
			}
			ssbn.reinitializeSSBN();
			for (Node node : network.getNodes()) { // Core's panel names a node by its label, in the sentence why a number is close
				if (names.containsKey(node)) {
					node.setLabel(names.get(node));
				}
			}
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException(e); // the same calculation has just worked
		}
		controller.showFindings(true);
		return controller;
	}

	/**
	 * The engine takes away the arc from an observed number to its child, because the value is in the child's table already, and adds nodes that only
	 * compare. The nodes of the question still know their parents of the model.
	 */
	private Map<Node, List<Node>> arcsOfModel() {
		Map<Node, List<Node>> found = new IdentityHashMap<Node, List<Node>>();
		for (SSBNNode node : ssbn.getSsbnNodeList()) {
			Node child = node.getProbNode() == null ? null : inNetwork(network, node.getProbNode());
			if (child == null || !names.containsKey(child)) {
				continue;
			}
			List<Node> parents = new ArrayList<Node>();
			for (SSBNNode parent : node.getParents()) {
				Node each = parent.getProbNode() == null ? null : inNetwork(network, parent.getProbNode());
				if (each != null && names.containsKey(each) && !parents.contains(each)) {
					parents.add(each);
				}
			}
			for (Node each : parentsBehindHelpers(child)) { // such as the nodes of conditions, which the evidence doesn't settle
				if (!parents.contains(each)) {
					parents.add(each);
				}
			}
			found.put(child, parents);
		}
		return found;
	}

	private List<Node> parentsBehindHelpers(Node child) {
		Set<Node> seen = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		List<Node> found = new ArrayList<Node>();
		Deque<INode> open = new ArrayDeque<INode>(child.getParentNodes());
		while (!open.isEmpty()) {
			Node node = (Node) open.pop();
			if (!seen.add(node)) {
				continue;
			}
			if (names.containsKey(node)) {
				found.add(node);
			} else {
				open.addAll(node.getParentNodes());
			}
		}
		return found;
	}

	private void findObservations() {
		Map<Node, String> found = new IdentityHashMap<Node, String>();
		for (Node node : nodes) {
			ProbabilisticNode probabilistic = (ProbabilisticNode) node;
			if (probabilistic.hasEvidence()) {
				found.put(node, probabilistic.hasLikelihood() ? null : node.getStateAt(probabilistic.getEvidence()));
			}
		}
		for (SimpleSSBNNode finding : ssbn.getFindingList()) { // uncertain evidence leaves no mark on the node itself
			Node node = finding.getProbNode() == null ? null : inNetwork(network, finding.getProbNode());
			if (node != null && names.containsKey(node) && finding.getState() instanceof SoftEvidenceEntity) {
				found.put(node, null);
			}
		}
		for (Node node : nodes) {
			if (found.containsKey(node)) {
				known.put(node, found.get(node));
			}
		}
	}

	/** @return the controller of the numbers, for the panel about one; null for a network without a number */
	SENController getNumbers() {
		return numbers;
	}

	/** @return whether the node is a number with an observed value, which there is nothing to calculate about */
	boolean isObservedNumber(Node node) {
		return observedNumbers.containsKey(node);
	}

	/** @return whether the node is a number that nobody observed, so that it has a curve and an average in the place of states */
	boolean isNumber(Node node) {
		return numbers != null && !observedNumbers.containsKey(node) && ssbn.getNumbers().isNumber(node);
	}

	/** @return what Core knows of a number; null for another node, and while it is calculated */
	NumberAnswer numberOf(Node node) {
		return isNumber(node) ? numbers.getAnswer().getNumber(node) : null;
	}

	/** @return whether the node's probabilities, or its average, are close and not exact */
	boolean isApproximate(Node node) {
		return numbers != null && !observedNumbers.containsKey(node) && numbers.getAnswer().isApproximate(node);
	}

	/** @return why the probabilities of a node with states are close and not exact; null if they are exact */
	String whyClose(Node node) {
		if (!isApproximate(node) || isNumber(node)) {
			return null;
		}
		AnswerPrecision precision = numbers.getAnswer().getPrecision(node);
		return precision.isExact() ? null
				: NumberNetwork.text("CloseNotExact", nameOf(precision.getChild()), nameOf(precision.getParent()), precision.getParent().getStatesSize());
	}

	/** @return the number whose <i>Accuracy</i> says how close the answer about a node is; null if it is exact, or no page says it */
	ResidentNode accuracyNode(Node node) {
		if (!isApproximate(node)) {
			return null;
		}
		AnswerPrecision precision = numbers.getAnswer().getPrecision(node);
		Node used = !precision.isExact() && precision.getParent() != null ? precision.getParent() : isNumber(node) ? node : null;
		ResidentNode resident = used == null ? null : residentOf(used);
		return resident == null || resident.getNumber() == null ? null : resident;
	}

	/** @return whether nearly all of the answer about a number is in one step, so that it can be far off */
	boolean isInOneStep(Node node) {
		if (numbers == null || !isNumber(node) || numbers.getAnswer().getObserved(node) != null) {
			return false;
		}
		unbbayes.actions.NumberAnswer number = numbers.getAnswer().getNumber(node);
		return number != null && number.getWideStep() != null;
	}

	/** @return the network, for saving it and for its window */
	ProbabilisticNetwork getNetwork() {
		return network;
	}

	/** @return what was built, with its log and its algorithm */
	SSBN getSSBN() {
		return ssbn;
	}

	/** @return the node that the question is about */
	Node getAsked() {
		return asked;
	}

	/** @return all nodes, by name: ST2 comes before ST10 */
	List<Node> getNodes() {
		return Collections.unmodifiableList(nodes);
	}

	/** @return how many arcs there are between {@link #getNodes()} */
	int getArcs() {
		return arcs;
	}

	/** @return the warnings of the build; empty for none */
	List<SSBNWarning> getWarnings() {
		return ssbn.getWarningList() == null ? Collections.<SSBNWarning>emptyList() : ssbn.getWarningList();
	}

	/** @return the nodes that aren't on the probabilities that the user gave them, with what the user tries here; the largest difference first */
	List<NewProbabilities> getMissed() {
		List<NewProbabilities> missed = new ArrayList<NewProbabilities>();
		for (NewProbabilities numbers : ssbn.getMissedNumbers()) {
			if (names.containsKey((Node) numbers.getNode())) {
				missed.add(numbers);
			}
		}
		return missed;
	}

	/** @return the name on the screen, such as <i>HarmPotential(ST3, T0)</i>, with each entity as the user entered it */
	String nameOf(Node node) {
		return names.get(node);
	}

	/** @return the names of the entities that the node is about, in the order of its arguments; empty for a condition */
	List<String> entitiesOf(Node node) {
		return arguments.containsKey(node) ? Collections.unmodifiableList(arguments.get(node)) : Collections.<String>emptyList();
	}

	/** @return the node of the model that this one comes from; null for a condition that became a node */
	ResidentNode residentOf(Node node) {
		return residents.get(node);
	}

	/** @return what the node depends on, by name */
	List<Node> parentsOf(Node node) {
		return Collections.unmodifiableList(parents.get(node));
	}

	/** @return the nodes to show, by identity */
	Set<Node> shown(Scope scope) {
		Set<Node> shown = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		if (scope == Scope.ALL) {
			shown.addAll(nodes);
			return shown;
		}
		Deque<Node> open = new ArrayDeque<Node>();
		open.add(asked);
		while (!open.isEmpty()) {
			Node node = open.pop();
			if (shown.add(node) && (scope == Scope.DEPENDS || node == asked)) {
				open.addAll(parents.get(node));
			}
		}
		return shown;
	}

	/** @return the nodes that the knowledge base observed, by name */
	List<Node> getKnown() {
		return new ArrayList<Node>(known.keySet());
	}

	/** @return whether the knowledge base observed the node, so that a click can't change it */
	boolean isKnown(Node node) {
		return known.containsKey(node);
	}

	/** @return the nodes that the user observed here, in the order they were added */
	List<Node> getAdded() {
		return new ArrayList<Node>(added.keySet());
	}

	/** @return the state that the user observed here of each node, by the node's name, in the order they were added */
	Map<String, String> addedByName() {
		Map<String, String> states = new LinkedHashMap<String, String>();
		for (Map.Entry<Node, Integer> one : added.entrySet()) {
			states.put(nameOf(one.getKey()), one.getKey().getStateAt(one.getValue()));
		}
		return states;
	}

	/** @return the state that was observed, here or in the knowledge base; null for none, and for an uncertain observation */
	String observedState(Node node) {
		Integer state = added.get(node);
		return state == null ? known.get(node) : node.getStateAt(state);
	}

	/** @return the states to show, in the node's own order: all but an <i>absurd</i> one that is impossible */
	List<Integer> statesOf(Node node) {
		List<Integer> states = new ArrayList<Integer>();
		if (observedNumbers.containsKey(node)) {
			states.add(0); // the other state stands for every other value
			return states;
		}
		if (isNumber(node)) {
			return states;
		}
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (!isAbsurd(node, i) || beliefIn(node, i) != 0) {
				states.add(i);
			}
		}
		return states;
	}

	/** @return whether the state says that the model contradicts itself or its evidence */
	static boolean isAbsurd(Node node, int state) {
		return ABSURD.equalsIgnoreCase(node.getStateAt(state));
	}

	float beliefIn(Node node, int state) {
		return ((ProbabilisticNode) node).getMarginalAt(state);
	}

	/** @return the probability before the user added anything */
	float beliefBefore(Node node, int state) {
		return first.get(node)[state];
	}

	private float[] beliefs(Node node) {
		float[] beliefs = new float[node.getStatesSize()];
		for (int i = 0; i < beliefs.length; i++) {
			beliefs[i] = beliefIn(node, i);
		}
		return beliefs;
	}

	/** @return the most likely state, the first of several */
	int mostLikely(Node node) {
		int best = 0;
		for (int i = 1; i < node.getStatesSize(); i++) {
			if (beliefIn(node, i) > beliefIn(node, best)) {
				best = i;
			}
		}
		return best;
	}

	/**
	 * Observes a state, or takes it back if it is observed already. An observation that can't be true together with the others, or is too improbable
	 * to calculate, isn't added, and the numbers stay as they were.
	 *
	 * @return what the check said; {@link FindingsCheck.Outcome#ANSWERED} if it was done, or if the knowledge base observed the node, which changes nothing
	 */
	FindingsCheck.Outcome observe(Node node, int state) {
		if (isKnown(node)) {
			return FindingsCheck.Outcome.ANSWERED;
		}
		Map<Node, Integer> before = new LinkedHashMap<Node, Integer>(added);
		if (Integer.valueOf(state).equals(added.get(node))) {
			added.remove(node);
		} else {
			added.put(node, state);
		}
		FindingsCheck.Outcome outcome;
		try {
			outcome = calculate();
		} catch (RuntimeException e) {
			putBack(before);
			throw e;
		}
		if (outcome != FindingsCheck.Outcome.ANSWERED) {
			putBack(before);
		}
		return outcome;
	}

	private void putBack(Map<Node, Integer> before) {
		added.clear();
		added.putAll(before);
		calculate();
	}

	/** Takes back what the user observed about a node. */
	void takeBack(Node node) {
		if (added.remove(node) != null) {
			calculate();
		}
	}

	/** Takes back all that the user added. */
	void clearAdded() {
		if (!added.isEmpty()) {
			added.clear();
			calculate();
		}
	}

	/**
	 * @param log the natural logarithm of the probability, which says how small one is that is too small for a float
	 * @return a probability as a percentage with three digits, such as 0.042% or 5.42E-10%
	 */
	static String percentText(float probability, double log, Locale locale) {
		double percent = probability * 100.0;
		MathContext three = new MathContext(3);
		if (percent >= 0.001 || percent == 0 && Double.isInfinite(log)) {
			NumberFormat plain = NumberFormat.getInstance(locale);
			plain.setMaximumFractionDigits(6); // three digits of 0.001 end at the fifth
			return plain.format(new BigDecimal(percent).round(three)) + "%";
		}
		double log10 = probability < Float.MIN_NORMAL ? log / Math.log(10) + 2 : Math.log10(percent);
		long exponent = (long) Math.floor(log10);
		double mantissa = Math.pow(10, log10 - exponent);
		if (mantissa >= 9.995) { // would be written as 10.00
			mantissa = 1;
			exponent++;
		}
		return String.format(locale, "%.2fE%d%%", mantissa, exponent);
	}

	/**
	 * @return what the log says of the probability of the evidence as it is now: the percentage, or why there is none; null if the algorithm has no
	 *         such number, the new probabilities only just fit together, or all the observed numbers are whole
	 */
	String evidenceLine(Words words, Locale locale) {
		if (!(ssbn.getAlgorithm() instanceof JunctionTreeAlgorithm)) {
			return null;
		}
		String real = null; // of the observed real numbers, the first by name: the order of the network changes from one question to the next
		for (Node node : observedNumbers.keySet()) {
			ResidentNode resident = residentOf(node);
			if ((resident == null || resident.getNumber() == null || !resident.getNumber().getType().isWhole())
					&& (real == null || nameOf(node).compareTo(real) < 0)) {
				real = nameOf(node);
			}
		}
		if (!observedNumbers.isEmpty()) {
			// Core makes the largest entry of an observed number's table 1, so the engine's number is not the probability. When all of them
			// are whole there is one, but not from here: the log says nothing
			return real == null ? null : words.get("logNoEvidenceProbability", real);
		}
		JunctionTreeAlgorithm algorithm = (JunctionTreeAlgorithm) ssbn.getAlgorithm();
		SoftEvidenceFit fit = algorithm.getSoftEvidenceFit();
		if (fit != null && !fit.isExact()) {
			return null;
		}
		float probability = fit != null ? fit.getProbabilityOfEvidence() : algorithm.getNet().PET();
		double log = fit != null ? fit.getLogProbabilityOfEvidence() : algorithm.getNet().getJunctionTree().getLogN();
		return words.get("logEvidence", percentText(probability, log, locale));
	}

	private FindingsCheck.Outcome calculate() {
		try {
			ssbn.getAlgorithm().reset();
			Map<ProbabilisticNode, Integer> more = new LinkedHashMap<ProbabilisticNode, Integer>();
			for (Map.Entry<Node, Integer> each : added.entrySet()) {
				more.put((ProbabilisticNode) each.getKey(), each.getValue());
			}
			ssbn.addFindings(more); // together with the ones of the knowledge base, so that a node still ends on the user's numbers
			ssbn.getAlgorithm().propagate();
			if (numbers != null) {
				numbers.showFindings(true);
			}
			return FindingsCheck.check(ssbn.getAlgorithm(), network, null);
		} catch (RuntimeException e) {
			throw e;
		} catch (ImpossibleNumbersException e) {
			return FindingsCheck.Outcome.IMPOSSIBLE; // with what the user tries, a state that got a number can't be true
		} catch (Exception e) { // an observation that the network was built with is no state any more: can't happen
			throw new IllegalStateException(e);
		}
	}
}
