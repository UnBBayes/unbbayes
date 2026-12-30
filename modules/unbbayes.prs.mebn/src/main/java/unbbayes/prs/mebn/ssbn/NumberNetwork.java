package unbbayes.prs.mebn.ssbn;

import unbbayes.prs.Graph;
import unbbayes.io.BaseIO;
import java.io.IOException;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.AnswerPrecision;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.PotentialTable;
import java.util.TreeSet;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericSummary;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentReference;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.bn.numeric.TableTooLargeException;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Numbers;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Parser;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.exception.ScriptException;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;
import unbbayes.util.ResourceController;

/**
 * The numbers in the network of a question (#2595), as {@code docs/research/design/mebn-numeric-nodes.md} describes them. While the tables are made,
 * {@link #make} gives each node that stands for a number, or uses one, its parents in the network and its distribution. Then {@link #calculate} has the
 * core choose the steps, calculate the tables and take in the observed numbers. The core does that on a network of its own, which becomes the network
 * of the question.
 */
public final class NumberNetwork {

	/** between the name of a number and the number of a helper node; {@link #helper} takes the next number if a node of the model has that name */
	private static final String HELPER = "__limits";

	/**
	 * A number of steps is advised only if the node's table gets no larger than this. A table within the limit can still make a junction tree that
	 * doesn't fit in memory, as the steps of the numbers above join it (#4839). With 1 GB, the ServerRoom example was answered with room to spare up
	 * to here and not at 16 times this; a better estimate is #4840.
	 */
	static final long MAX_ADVISED_CELLS = 1 << 17;
	/** e^-40 is still well inside what a float holds */
	private static final double LEAST_LOG_PRODUCT = -40;
	private static final Pattern BINS = Pattern.compile("\\bbins\\b");

	private final SSBN ssbn;
	/** the largest table that MEBN fills; 0 or less for no limit */
	private final long maxTableCells;
	private final BooleanSupplier cancelled;
	/** More observed numbers than this are only counted. */
	private static final int MOST_NAMES = 5;

	/** by the node in the network */
	private final Map<Node, SSBNNode> nodes = new IdentityHashMap<Node, SSBNNode>();
	private final Map<Node, Lpd2Numbers> scripts = new IdentityHashMap<Node, Lpd2Numbers>();
	/** a helper node says in which range a number is; by the number and the ranges, so that several nodes can use it */
	private final Map<String, ProbabilisticNode> helpers = new LinkedHashMap<String, ProbabilisticNode>();
	/** the number that each helper is about */
	private final Map<Node, SSBNNode> numberOfHelper = new IdentityHashMap<Node, SSBNNode>();
	private final Map<Node, BinEdges> rangesOfHelper = new IdentityHashMap<Node, BinEdges>();

	private NumericEvidence evidence;
	/** the network that the core calculated from, and the numbers that were observed in it, for {@link #getOwnTables()} */
	private ProbabilisticNetwork calculated;
	private Map<ProbabilisticNode, NumericFinding> observedValues;
	private final Set<Node> observed = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
	/** the observed numbers whose value is in another node's table; no arc shows that */
	private final Set<Node> usedValues = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
	/** the node that the tables were made for, by the node of the question's network */
	private final Map<Node, ProbabilisticNode> originals = new IdentityHashMap<Node, ProbabilisticNode>();

	/** @param maxTableCells the largest table that MEBN fills; 0 or less for no limit */
	public NumberNetwork(SSBN ssbn, long maxTableCells) {
		this.ssbn = ssbn;
		this.maxTableCells = maxTableCells;
		this.cancelled = ssbn.getCancelled();
	}

	/** @return whether a node of the network stands for a number */
	public static boolean isNeededBy(SSBN ssbn) {
		for (SimpleSSBNNode node : ssbn.getSimpleSsbnNodeList()) {
			if (node.getResidentNode().getNumber() != null) {
				return true;
			}
		}
		return false;
	}

	/** @return whether the node or a parent stands for a number */
	static boolean usesNumbers(SimpleSSBNNode node) {
		if (node.getResidentNode().getNumber() != null) {
			return true;
		}
		for (SimpleSSBNNode parent : node.getParents()) {
			if (parent.getResidentNode().getNumber() != null) {
				return true;
			}
		}
		return false;
	}

	public static String text(String key, Object... arguments) {
		return MessageFormat.format(ResourceController.newInstance().getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName())
				.getString(key), arguments);
	}

	private static boolean isNumber(SSBNNode node) {
		return node.getResident().getNumber() != null;
	}

	// ---- the nodes

	/**
	 * Makes one node, if it stands for a number or has a parent that does. Its parents must have their names in its MFrag.
	 * @return false if the node is an ordinary one, whose table is made in the usual way
	 */
	public boolean make(SSBNNode node) throws MEBNException, SSBNNodeGeneralException {
		nodes.put(node.getProbNode(), node);
		List<SSBNNode> numbers = new ArrayList<SSBNNode>();
		for (SSBNNode parent : node.getParents()) {
			nodes.put(parent.getProbNode(), parent);
			if (isNumber(parent)) {
				numbers.add(parent);
			}
		}
		if (!isNumber(node) && numbers.isEmpty()) {
			return false;
		}
		if (node.isWithoutInfluence()) {
			setPart(node, around(((NumberEntity) node.getValue()).getValue(), node.getResident().getNumber().getType()));
			return true;
		}
		String script = node.getTableFunction();
		boolean empty = script == null || script.trim().isEmpty();
		if (!isNumber(node) && (empty || !Lpd2Parser.isLpd2(script))) {
			node.getParents().removeAll(numbers); // a table in the old language can't read a number, and the checker refuses one that tries
			return false;
		}
		if (empty) {
			NumericType type = node.getResident().getNumber().getType();
			if (Double.isInfinite(type.getLow()) || Double.isInfinite(type.getHigh())) {
				throw new ScriptException(text("NumberWithoutTable", Lpd2Numbers.label(node)));
			}
			setPart(node, "uniform(" + type.getLow() + ", " + type.getHigh() + ")");
			return true;
		}
		for (SSBNNode parent : node.getParents()) {
			if (parent.getResident() == node.getResident() && parent.getResident().isToLimitQuantityOfParentsInstances()) {
				throw new ScriptException(MessageFormat.format(ResourceController.newInstance().getBundle(
						unbbayes.prs.mebn.compiler.resources.Resources.class.getName()).getString("NotWithLimitedParents"), node.getResident().getName()));
			}
		}
		make(node, Lpd2Numbers.of(node));
		return true;
	}

	/** @return a distribution of this type in which the value is possible */
	private static String around(double value, NumericType type) {
		return type.isWhole() ? "uniform(" + value + ", " + (value < type.getHigh() ? value + 1 : value) + ")"
				: "truncate(normal(" + value + ", 1), " + end(type.getLow()) + ", " + end(type.getHigh()) + ")";
	}

	private static String end(double limit) {
		return Double.isInfinite(limit) ? limit < 0 ? "-inf" : "inf" : String.valueOf(limit);
	}

	private void make(SSBNNode node, Lpd2Numbers script) throws MEBNException {
		scripts.put(node.getProbNode(), script);
		checkSize(node, script);
		for (SSBNNode number : script.getValued()) {
			connect(number.getProbNode(), node.getProbNode());
		}
		for (Map.Entry<SSBNNode, BinEdges> each : script.getRanges().entrySet()) {
			ProbabilisticNode helper = helper(each.getKey(), each.getValue());
			connect(helper, node.getProbNode());
			script.setHelper(each.getKey(), helper);
		}
		if (script.isForCore()) {
			setPart(node, script.write());
		} else {
			script.fill(node.getProbNode().getProbabilityFunction(), cancelled);
		}
		for (SSBNNode number : script.getObserved()) {
			usedValues.add(number.getProbNode());
		}
		node.setTableWarnings(script.getWarnings());
	}

	private void connect(ProbabilisticNode parent, ProbabilisticNode child) {
		try {
			ssbn.getProbabilisticNetwork().addEdge(new Edge(parent, child));
		} catch (InvalidParentException e) {
			throw new IllegalStateException(e); // both are chance nodes
		}
	}

	private ProbabilisticNode helper(SSBNNode number, BinEdges ranges) throws MEBNException {
		StringBuilder script = new StringBuilder("case { ");
		String name = number.getProbNode().getName();
		int last = ranges.getBinCount() - 1;
		for (int i = 0; i < last; i++) {
			script.append('`').append(name).append("` < ").append(ranges.getEdge(i + 1)).append(" -> r").append(i).append("; ");
		}
		script.append("else -> r").append(last).append(" }");
		String key = script.toString();
		ProbabilisticNode helper = helpers.get(key);
		if (helper == null) {
			helper = new ProbabilisticNode();
			int count = helpers.size() + 1; // only signs that a .net file can have in a name, so that a saved network opens again
			while (ssbn.getProbabilisticNetwork().getNode(name + HELPER + count) != null) {
				count++;
			}
			helper.setName(name + HELPER + count);
			for (int i = 0; i <= last; i++) {
				helper.appendState("r" + i);
			}
			helper.getProbabilityFunction().addVariable(helper);
			ssbn.getProbabilisticNetwork().addNode(helper);
			connect(number.getProbNode(), helper);
			setPart(helper, null, key, name);
			helpers.put(key, helper);
			numberOfHelper.put(helper, number);
			rangesOfHelper.put(helper, ranges);
		}
		return helper;
	}

	private void setPart(SSBNNode node, String distribution) throws MEBNException {
		setPart(node.getProbNode(), node.getResident().getNumber(), distribution, Lpd2Numbers.label(node));
	}

	private void setPart(ProbabilisticNode node, NodeNumber number, String distribution, String label) throws MEBNException {
		Map<String, NumericType> types = new HashMap<String, NumericType>();
		Map<String, List<String>> states = new HashMap<String, List<String>>();
		for (INode parent : node.getParentNodes()) {
			SSBNNode ofModel = nodes.get(parent);
			if (ofModel != null && isNumber(ofModel)) {
				types.put(parent.getName(), ofModel.getResident().getNumber().getType());
			} else {
				states.put(parent.getName(), statesOf(parent));
			}
		}
		ParentTypes parents = ParentTypes.of(types, states);
		try {
			node.setNumericPart(number == null ? NumericPart.discrete(NumericParser.discrete(distribution, statesOf(node), parents))
					: NumericPart.numeric(number.getType(), NumericParser.numeric(distribution, number.getType(), parents), edges(number, distribution),
							number.getWantedBins()));
		} catch (NumericModelException e) {
			throw refused(node, label, e);
		}
	}

	/**
	 * A whole number with few values gets a step for each. The core's automatic steps join values that are improbable (#4175), and then a formula
	 * such as {@code uniform(0, X(e) + 1)} would be refused for a step that no single value stands for. A distribution with {@code bins} says itself
	 * where a step may start.
	 */
	private static List<Double> edges(NodeNumber number, String distribution) {
		NumericType type = number.getType();
		if (!type.isWhole() || !(type.getHigh() - type.getLow() + 1 <= number.getWantedBins()) || BINS.matcher(distribution.replaceAll("`[^`]*`", "")).find()) {
			return number.getOwnEdges();
		}
		List<Double> edges = new ArrayList<Double>();
		for (double value = type.getLow() + 1; value <= type.getHigh(); value++) {
			edges.add(value);
		}
		return edges;
	}

	private static List<String> statesOf(INode node) {
		List<String> out = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			out.add(node.getStateAt(i));
		}
		return out;
	}

	// ---- the size of the tables

	/** Counts the cells before the network gets the arcs, because each arc makes the table. The core counts again when it knows the steps. */
	private void checkSize(SSBNNode node, Lpd2Numbers script) throws SSBNTableTooLargeException {
		double cells = node.getProbNode().getProbabilityFunction().tableSize(); // with the parents that aren't numbers, and an unknown link
		if (isNumber(node)) {
			cells *= steps(node.getResident().getNumber());
		}
		for (SSBNNode number : script.getValued()) {
			cells *= steps(number.getResident().getNumber());
		}
		for (BinEdges ranges : script.getRanges().values()) {
			cells *= ranges.getBinCount();
		}
		double limit = script.isForCore() ? NumericTables.getMaxCells() : maxTableCells;
		if (limit > 0 && cells > limit) {
			throw tooLarge(node, script, cells, (long) limit);
		}
	}

	private static double steps(NodeNumber number) {
		NumericType type = number.getType();
		return type.isWhole() ? Math.min(number.getWantedBins(), type.getHigh() - type.getLow() + 1) : number.getWantedBins();
	}

	/**
	 * Refuses a node whose table would be too large with only its parents that aren't numbers, because their arcs make it before {@link #make} counts.
	 * @param budget the largest table that MEBN fills; 0 or less for no limit
	 */
	static void checkSize(SimpleSSBNNode node, long budget) throws SSBNTableTooLargeException {
		boolean number = node.getResidentNode().getNumber() != null;
		long core = NumericTables.getMaxCells();
		// which program calculates a node with states isn't known yet, so it may have the larger limit here
		long limit = number ? core : budget <= 0 ? Long.MAX_VALUE : Math.max(core, budget);
		double steps = number ? steps(node.getResidentNode().getNumber()) : 1;
		long cells = (long) (SSBNTableBudget.cells(node) * steps); // stops at the largest long
		if (cells > limit) {
			String name = node.getShortName();
			String property = limit == core ? NumericTables.MAX_CELLS_PROPERTY : SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY;
			boolean advise = number && steps <= limit && steps > 32 && cells / steps * 32 <= Math.min(limit, MAX_ADVISED_CELLS)
					&& node.getResidentNode().getNumber().getOwnEdges().size() < 32;
			String message = steps > limit ? text("TooManySteps", name, whole(steps), whole(limit), property, node.getResidentNode().getName())
					: text("NumberTableTooLarge", name, whole(cells), whole(limit), property)
							+ (advise ? " " + text("GiveFewerSteps", node.getResidentNode().getName(), "32") : "");
			SSBNTableTooLargeException tooLarge = new SSBNTableTooLargeException(message, name, node.getParents().size(), cells, limit);
			if (advise) {
				tooLarge.setFewerSteps(node.getResidentNode(), 32);
			}
			throw tooLarge;
		}
	}

	private static String whole(double number) {
		return String.format(Locale.getDefault(), "%,.0f", number);
	}

	private SSBNTableTooLargeException tooLarge(SSBNNode node, Lpd2Numbers script, double cells, long limit) {
		String label = Lpd2Numbers.label(node);
		String property = script.isForCore() ? NumericTables.MAX_CELLS_PROPERTY : SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY;
		List<SSBNNode> numbers = script.getValued();
		String message;
		if (node.getLinkCases() != null) {
			java.util.Set<String> links = new java.util.LinkedHashSet<String>();
			for (LinkCase each : node.getLinkCases()) {
				for (SSBNNode link : each.getLinks().keySet()) {
					links.add(Lpd2Numbers.label(link));
				}
			}
			message = text("LinkTableTooLarge", label, String.join(", ", links), whole(cells), whole(limit), property);
		} else if (!numbers.isEmpty()) {
			message = text("ValuesTableTooLarge", label, String.valueOf(numbers.size()), labels(numbers), whole(cells), whole(limit), property)
					+ fewerSteps(node, numbers, cells, limit);
		} else if (!script.getRanges().isEmpty()) {
			double others = node.getProbNode().getProbabilityFunction().tableSize(); // the arcs of the numbers aren't there yet
			message = text("RangesTableTooLarge", label, String.valueOf(script.getRanges().size()), whole(cells), whole(limit), property) + " "
					+ text(others > cells / others ? "ObserveOtherParents" : "ObserveSomeNumbers");
		} else {
			message = text("NumberTableTooLarge", label, whole(cells), whole(limit), property) + fewerSteps(node, numbers, cells, limit);
		}
		SSBNTableTooLargeException tooLarge = new SSBNTableTooLargeException(message, label, node.getProbNode().getParentNodes().size(),
				cells >= Long.MAX_VALUE ? Long.MAX_VALUE : (long) cells, limit);
		List<SSBNNode> unobserved = !numbers.isEmpty() || !isNumber(node) ? numbers : Collections.singletonList(node);
		if (!unobserved.isEmpty() && node.getLinkCases() == null) {
			SSBNNode first = unobserved.get(0);
			List<String> names = new ArrayList<String>();
			unobserved.forEach(each -> names.add(Lpd2Numbers.label(each)));
			List<String> entities = new ArrayList<String>();
			first.getArguments().forEach(each -> entities.add(each.getEntity().getInstanceName()));
			tooLarge.setUnobserved(names, first.getResident(), entities);
		}
		int steps = enoughSteps(node, numbers, cells, limit);
		if (steps > 0) {
			tooLarge.setFewerSteps((numbers.isEmpty() ? node : numbers.get(0)).getResident(), steps);
		}
		return tooLarge;
	}

	private static String labels(List<SSBNNode> nodes) {
		List<String> out = new ArrayList<String>();
		for (SSBNNode each : nodes) {
			out.add(Lpd2Numbers.label(each));
		}
		return String.join(", ", out);
	}

	/** @return a sentence with a number of steps that is enough; empty if none is, or if the numbers are of different nodes of the model */
	private static String fewerSteps(SSBNNode node, List<SSBNNode> numbers, double cells, long limit) {
		int steps = enoughSteps(node, numbers, cells, limit);
		return steps == 0 ? "" : " " + text("GiveFewerSteps", (numbers.isEmpty() ? node : numbers.get(0)).getResident().getName(), String.valueOf(steps));
	}

	/** @return a number of steps that is enough; 0 if none is, or if the numbers are of different nodes of the model */
	private static int enoughSteps(SSBNNode node, List<SSBNNode> numbers, double cells, long limit) {
		if (numbers.isEmpty() && !isNumber(node)) {
			return 0;
		}
		ResidentNode resident = (numbers.isEmpty() ? node : numbers.get(0)).getResident();
		for (SSBNNode each : numbers) {
			if (each.getResident() != resident) {
				return 0;
			}
		}
		int own = node.getResident() == resident ? 1 : 0;
		double now = steps(resident.getNumber());
		// a number keeps the ends of steps that its author asked for, so it can't have fewer steps than those make
		int ends = resident.getNumber().getOwnEdges().size();
		for (int steps = 16; steps >= 4 && steps > ends; steps /= 2) {
			// the edges that the comparisons need can add a few steps, so this leaves some room
			if (steps < now && cells * Math.pow(steps / now, numbers.size() + own) <= Math.min(limit / 2.0, MAX_ADVISED_CELLS)) {
				return steps;
			}
		}
		return 0;
	}

	// ---- the calculation

	/**
	 * Has the core calculate the tables, with the numbers that were observed, and gives the question the network that it calculates on. Call it when all
	 * nodes are made.
	 */
	public void calculate() throws MEBNException {
		ProbabilisticNetwork network = ssbn.getProbabilisticNetwork();
		Map<ProbabilisticNode, NumericFinding> findings = new LinkedHashMap<ProbabilisticNode, NumericFinding>();
		for (SimpleSSBNNode finding : ssbn.getFindingList()) {
			if (finding.getProbNode() == null) {
				continue; // not in this network
			}
			if (finding.getState() instanceof SoftEvidenceEntity) {
				String node = finding.getResidentNode().getName();
				List<String> about = new ArrayList<String>();
				for (ILiteralEntityInstance entity : finding.getEntityArray()) {
					about.add(entity.getInstanceName());
				}
				throw new UncertainFindingWithNumberException(text("UncertainFindingWithNumbers", node), node, about);
			}
			if (finding.getResidentNode().getNumber() != null) {
				findings.put(finding.getProbNode(), NumericFinding.value(((NumberEntity) finding.getState()).getValue()));
			}
		}
		try {
			NumericTables.compute(network);
			evidence = NumericEvidence.of(network, findings);
			observed.addAll(findings.keySet());
			calculated = network;
			observedValues = findings;
		} catch (TableTooLargeException e) {
			Node node = network.getNode(e.getNodeName());
			if (scripts.get(node) == null) {
				throw new SSBNTableTooLargeException(inWordsOfModel(e.getMessage()), e.getNodeName(), node.getParents().size(), (long) Math.min(e.getCells(), Long.MAX_VALUE),
						e.getLimit());
			}
			throw tooLarge(nodes.get(node), scripts.get(node), e.getCells(), e.getLimit());
		} catch (NumericModelException e) {
			for (Node node : nodes.keySet()) {
				if (e.getMessage().startsWith(node.getName() + ": ")) {
					throw refused(node, Lpd2Numbers.label(nodes.get(node)), e);
				}
			}
			throw new ScriptException(inWordsOfModel(e.getMessage()));
		} catch (ImpossibleEvidenceException e) {
			throw new ImpossibleEvidenceException(inWordsOfModel(e.getMessage()), e.isTooImprobable());
		}
		useCopy(network);
	}

	private ScriptException refused(Node node, String label, NumericModelException e) {
		String reason = e.getMessage();
		if (reason.startsWith(node.getName() + ": ")) {
			reason = reason.substring(node.getName().length() + 2);
		}
		String message = text("NumberRefused", label, inWordsOfModel(reason));
		return new ScriptException(scripts.get(node) == null ? message : scripts.get(node).withFindings(message));
	}

	/** @return the message with the names of the nodes in the network, such as {@code Room__R1}, as the model has them: {@code Room(R1)} */
	private String inWordsOfModel(String message) {
		Map<String, String> labels = new TreeMap<String, String>(Comparator.comparing(String::length).reversed().thenComparing(Comparator.naturalOrder()));
		nodes.forEach((node, ofModel) -> labels.put(node.getName(), Lpd2Numbers.label(ofModel)));
		numberOfHelper.forEach((node, number) -> labels.put(node.getName(), Lpd2Numbers.label(number)));
		for (Map.Entry<String, String> each : labels.entrySet()) { // the longest first, because a name can begin with another one
			message = message.replace(each.getKey(), each.getValue());
		}
		return message;
	}

	/** From now on, the network of the question is the one that the core calculates on. */
	private void useCopy(ProbabilisticNetwork network) {
		ProbabilisticNetwork copy = evidence.getNetwork();
		for (Node node : network.getNodes()) {
			Node twin = evidence.copyOf(node);
			twin.setDescription(node.getDescription());
			twin.setPosition(node.getPosition().getX(), node.getPosition().getY());
			if (node instanceof ProbabilisticNode) {
				originals.put(twin, (ProbabilisticNode) node);
			}
		}
		for (SSBNNode node : ssbn.getSsbnNodeList()) {
			node.setNodeInNetwork((ProbabilisticNode) evidence.copyOf(node.getProbNode()), copy);
		}
		Set<SimpleSSBNNode> simple = Collections.newSetFromMap(new IdentityHashMap<SimpleSSBNNode, Boolean>());
		simple.addAll(ssbn.getSimpleSsbnNodeList());
		simple.addAll(ssbn.getFindingList());
		for (Query query : ssbn.getQueryList()) {
			simple.add(query.getSSBNNode());
		}
		for (SimpleSSBNNode node : simple) {
			if (node.getProbNode() != null && evidence.copyOf(node.getProbNode()) != null) {
				node.setProbNode((ProbabilisticNode) evidence.copyOf(node.getProbNode()));
			}
		}
		for (Node node : copy.getNodes()) {
			if (node instanceof ProbabilisticNode && isObserved(node)) {
				((ProbabilisticNode) node).setValuesUsed(usedParents(node).keySet().toArray(new String[0]));
			}
		}
		Set<Node> hidden = new LinkedHashSet<Node>();
		for (Node helper : ssbn.getHelperNodes()) {
			hidden.add(evidence.copyOf(helper));
		}
		for (Node helper : helpers.values()) {
			hidden.add(evidence.copyOf(helper));
		}
		ssbn.setHelperNodes(hidden);
		ssbn.setNetwork(copy);
	}

	/** Enters the observed numbers in the compiled network. */
	void enter() {
		evidence.enter();
	}

	/** To call after the propagation. @throws unbbayes.prs.bn.ImpossibleEvidenceException if there is no answer with these findings */
	void check(JunctionTreeAlgorithm algorithm) {
		evidence.check(algorithm);
	}

	// ---- the answer

	/** @return whether the value of a number in this network was observed */
	public boolean hasObservedNumber() {
		return !observed.isEmpty();
	}

	/** @return the nodes of {@link SSBN#getNetwork()} that stand for observed numbers, with the type of each */
	public Map<ProbabilisticNode, NumericType> getObservedNumbers() {
		Map<ProbabilisticNode, NumericType> out = new LinkedHashMap<ProbabilisticNode, NumericType>();
		for (Node node : ssbn.getNetwork().getNodes()) {
			if (isObserved(node)) {
				out.put((ProbabilisticNode) node, nodes.get(originals.get(node)).getResident().getNumber().getType());
			}
		}
		return out;
	}

	/**
	 * @return the nodes of {@link SSBN#getNetwork()} that stand for an observed number whose value another node was calculated at, so that the network
	 *         is right only with it entered
	 */
	public Set<Node> getUsedInTables() {
		Set<Node> out = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		for (ProbabilisticNode node : observedValues.keySet()) {
			if (usedValues.contains(node) || !node.getChildNodes().isEmpty()) {
				out.add(evidence.copyOf(node));
			}
		}
		return out;
	}

	/**
	 * The core adds up what the numbers observed below the same parents say, and puts it in the table of one of them. So the network of the question is
	 * right only with all of them entered. For saving it, this has the core calculate the tables again with one number of each such group at a time,
	 * which gives each node the table that says only what its own number says (#4212).
	 *
	 * @return for the nodes of {@link SSBN#getNetwork()} that stand for an observed number, their tables for the file. A node isn't there if the numbers
	 *         of its group disagree so much that a float can't hold what they say together
	 */
	public Map<ProbabilisticNode, float[]> getOwnTables() {
		Map<Set<String>, List<ProbabilisticNode>> groups = new LinkedHashMap<Set<String>, List<ProbabilisticNode>>();
		for (ProbabilisticNode node : observedValues.keySet()) {
			Set<String> parents = new TreeSet<String>();
			for (INode parent : node.getParentNodes()) {
				parents.add(parent.getName());
			}
			groups.computeIfAbsent(parents, each -> new ArrayList<ProbabilisticNode>()).add(node);
		}
		int largest = groups.values().stream().mapToInt(List::size).max().orElse(0);
		Map<ProbabilisticNode, float[]> tables = new IdentityHashMap<ProbabilisticNode, float[]>();
		for (int i = 0; i < largest; i++) {
			Map<ProbabilisticNode, NumericFinding> some = new LinkedHashMap<ProbabilisticNode, NumericFinding>(observedValues);
			List<ProbabilisticNode> kept = new ArrayList<ProbabilisticNode>();
			for (List<ProbabilisticNode> group : groups.values()) {
				for (int j = 0; j < group.size(); j++) {
					if (j != i) {
						some.remove(group.get(j));
					} else {
						kept.add(group.get(j));
					}
				}
			}
			NumericEvidence again = NumericEvidence.of(calculated, some);
			for (ProbabilisticNode node : kept) {
				PotentialTable table = ((ProbabilisticNode) again.copyOf(node)).getProbabilityFunction();
				float[] cells = new float[table.tableSize()];
				for (int cell = 0; cell < cells.length; cell++) {
					cells[cell] = table.getValue(cell);
				}
				tables.put((ProbabilisticNode) evidence.copyOf(node), cells);
			}
		}
		for (List<ProbabilisticNode> group : groups.values()) {
			if (group.size() > 1 && tooFarApart(group, tables)) {
				group.forEach(node -> tables.remove(evidence.copyOf(node)));
			}
		}
		return tables;
	}

	/** @return whether the product of these nodes' tables is so small in every row that a float can't be trusted with it */
	private boolean tooFarApart(List<ProbabilisticNode> group, Map<ProbabilisticNode, float[]> tables) {
		Map<String, Double> rows = new HashMap<String, Double>();
		for (ProbabilisticNode node : group) {
			ProbabilisticNode twin = (ProbabilisticNode) evidence.copyOf(node);
			PotentialTable table = twin.getProbabilityFunction();
			float[] cells = tables.get(twin);
			for (int cell = 0; cell < cells.length; cell++) {
				int[] states = table.getMultidimensionalCoord(cell);
				if (states[0] != 0) {
					continue; // the other state: any other value
				}
				Map<String, Integer> row = new TreeMap<String, Integer>();
				for (int variable = 1; variable < states.length; variable++) {
					row.put(table.getVariableAt(variable).getName(), states[variable]);
				}
				rows.merge(row.toString(), Math.log(cells[cell]), Double::sum);
			}
		}
		return rows.values().stream().mapToDouble(Double::doubleValue).max().orElse(0) < LEAST_LOG_PRODUCT;
	}

	/** @param node a node of {@link SSBN#getNetwork()}; for a helper node, the answer is about its number. Null if it isn't of the model */
	public SSBNNode getNodeOfModel(Node node) {
		Node original = originals.get(node);
		return numberOfHelper.containsKey(original) ? numberOfHelper.get(original) : nodes.get(original);
	}

	/** @param node a node of {@link SSBN#getNetwork()} that is of the model; @return such as <i>Temperature(s2)</i> */
	public String getNameInModel(Node node) {
		return Lpd2Numbers.label(getNodeOfModel(node));
	}

	/** @return the number that a helper node of {@link SSBN#getNetwork()} is about */
	public Node getNumberOf(Node helper) {
		return numberOfHelper.get(originals.get(helper)).getProbNode();
	}

	/** @return the helper nodes of {@link SSBN#getNetwork()} that say in which range a number is, with the ranges */
	public Map<Node, BinEdges> getHelperRanges() {
		Map<Node, BinEdges> out = new LinkedHashMap<Node, BinEdges>();
		for (Node node : ssbn.getNetwork().getNodes()) {
			BinEdges ranges = rangesOfHelper.get(originals.get(node));
			if (ranges != null) {
				out.put(node, ranges);
			}
		}
		return out;
	}

	/** @return whether this node of {@link SSBN#getNetwork()} stands for a number that was observed; it has only two states then */
	public boolean isObserved(Node node) {
		return observed.contains(originals.get(node));
	}

	/** @return whether this node of {@link SSBN#getNetwork()} stands for a number */
	public boolean isNumber(Node node) {
		ProbabilisticNode original = originals.get(node);
		return original != null && original.getNumericPart() != null && original.getNumericPart().isNumeric();
	}

	/**
	 * @param node a node of {@link SSBN#getNetwork()}
	 * @return the probabilities of its states; of an observed number, those of all its steps
	 */
	public double[] getBeliefs(Node node) {
		return evidence.beliefs(originals.get(node));
	}

	/**
	 * @param node a node of {@link SSBN#getNetwork()}
	 * @return its states; of an observed number, all its steps
	 */
	public List<String> getStates(Node node) {
		return statesOf(originals.get(node));
	}

	/** @return what is believed about a number, also inside its steps; only for a node for which {@link #isNumber(Node)} is true */
	public NumericSummary getSummary(Node node) {
		return evidence.summary(originals.get(node));
	}

	/**
	 * Saves the network of the question. One table of it can hold what several observed numbers say, and the tables of the others nothing, so for the
	 * file each of these nodes gets a table of its own (#4212). Where that can't make the file right, the file is right only with the number entered:
	 * those nodes say so in the file, if the format keeps the explanation of a node.
	 * @return what to tell the user, or null if the file is right with any of its observed numbers
	 */
	public String save(BaseIO io, File file, Graph network) throws IOException {
		Map<ProbabilisticNode, float[]> used = new IdentityHashMap<ProbabilisticNode, float[]>();
		List<ProbabilisticNode> needed = new ArrayList<ProbabilisticNode>();
		List<String> names = new ArrayList<String>();
		Map<ProbabilisticNode, String> texts = new IdentityHashMap<ProbabilisticNode, String>();
		Map<ProbabilisticNode, Integer> types = new IdentityHashMap<ProbabilisticNode, Integer>();
		try {
			Map<ProbabilisticNode, float[]> tables = getOwnTables();
			Set<Node> inTables = getUsedInTables();
			for (ProbabilisticNode node : getObservedNumbers().keySet()) {
				float[] own = tables.get(node);
				if (own == null || inTables.contains(node)) {
					needed.add(node);
					names.add(node.getDescription() + " = " + node.getStateAt(0));
				}
				if (own != null) {
					PotentialTable table = node.getProbabilityFunction();
					used.put(node, new float[table.tableSize()]);
					for (int i = 0; i < own.length; i++) {
						used.get(node)[i] = table.getValue(i);
						table.setValue(i, own[i]);
					}
				}
			}
			if (needed.isEmpty()) {
				io.save(file, network);
				return null;
			}
			Collections.sort(names);
			String all = String.join(", ", names.subList(0, Math.min(MOST_NAMES, names.size())));
			if (names.size() > MOST_NAMES) {
				all = text("AndMore", all, names.size() - MOST_NAMES);
			}
			for (ProbabilisticNode node : needed) {
				texts.put(node, node.getExplanationDescription());
				types.put(node, node.getInformationType());
				node.setExplanationDescription(text("SavedWithObservedNumbers", all, " "));
				node.setInformationType(Node.EXPLANATION_TYPE); // a .net file keeps the text of such nodes only
			}
			io.save(file, network);
			return text("SavedWithObservedNumbers", all, "\n");
		} finally {
			texts.forEach(ProbabilisticNode::setExplanationDescription);
			types.forEach(ProbabilisticNode::setInformationType);
			used.forEach((node, cells) -> {
				for (int i = 0; i < cells.length; i++) {
					node.getProbabilityFunction().setValue(i, cells[i]);
				}
			});
		}
	}

	/**
	 * An observed number has only two states in {@link SSBN#getNetwork()}, and a table. But its formula may use the value of other numbers, and then the
	 * answers about them are only close.
	 * @return for a node with states, a formula that uses the same values, so that the core can find that out. It says nothing about the node's
	 *         probabilities. Null if the number uses no value of another number that isn't observed
	 * @deprecated the node of an observed number says it itself now: {@link ProbabilisticNode#getValuesUsed()}
	 */
	@Deprecated
	public NumericPart getUsedValues(Node observedNumber) {
		Map<String, NumericType> types = usedParents(observedNumber);
		if (types.isEmpty()) {
			return null;
		}
		String sum = types.keySet().stream().map(name -> "`" + name + "`").collect(Collectors.joining(" + "));
		return NumericPart.discrete(NumericParser.discrete("bernoulli(" + sum + ")", Arrays.asList("true", "false"),
				ParentTypes.of(types, Collections.<String, List<String>>emptyMap())));
	}

	/** @return the numbers above an observed number whose value its table uses and doesn't know, by name, with their types */
	private Map<String, NumericType> usedParents(Node observedNumber) {
		Map<String, NumericType> types = new LinkedHashMap<String, NumericType>();
		NumericPart part = originals.get(observedNumber).getNumericPart();
		if (part == null) {
			return types;
		}
		for (ParentReference named : part.getDistribution().getParents()) {
			for (INode parent : observedNumber.getParentNodes()) { // numbers that are only compared aren't there: they have a helper
				if (parent.getName().equals(named.getName()) && isNumber((Node) parent) && !isObserved((Node) parent)) {
					types.put(parent.getName(), originals.get(parent).getNumericPart().getType());
				}
			}
		}
		return types;
	}

	/** @return whether the probabilities of this node are exact */
	public AnswerPrecision getPrecision(Node node) {
		return evidence.precision(originals.get(node));
	}

	/** @return whether the number has {@code bins}, so that nothing is known inside one */
	public boolean hasBins(Node node) {
		return isNumber(node) && !getSummary(node).isKnownInside();
	}

	/** @return why the probabilities aren't exact, with the names of the model; null if they are */
	public String getReason(AnswerPrecision precision) {
		if (precision.isExact()) {
			return null;
		}
		if (precision.getChild() == null || precision.getParent() == null) {
			return precision.toString();
		}
		return text("UsesTheValue", nameOf(precision.getChild()), nameOf(precision.getParent()));
	}

	private String nameOf(Node node) {
		SSBNNode ofModel = numberOfHelper.containsKey(node) ? numberOfHelper.get(node) : nodes.get(node);
		return ofModel == null ? node.getName() : Lpd2Numbers.label(ofModel);
	}
}
