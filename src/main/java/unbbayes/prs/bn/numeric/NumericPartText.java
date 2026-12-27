package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.BinEdges.Origin;

/**
 * A node's {@link NumericPart} as the texts that a file holds, and back. The file also has the node's states and its table, as for
 * any other node, so a program that doesn't know these texts reads an ordinary node.
 * <p>
 * <b>Not yet public API:</b> only the readers and writers of the core use it. A program saves and opens files with those.
 */
public final class NumericPartText {

	/** The distribution, as {@link NumericParser} reads it. Every node with a numeric part has it. */
	public static final String DISTRIBUTION = "UnBBayes_Distribution";
	/** The type, as {@link NumericType#parse(String)} reads it. Only a number has it and the ones below. */
	public static final String TYPE = "UnBBayes_Number_Type";
	/** The unit, if there is one. */
	public static final String UNIT = "UnBBayes_Number_Unit";
	/** How many bins to fill up to. */
	public static final String WANTED_BINS = "UnBBayes_Number_Bins";
	/** The edges the user asked for, separated by spaces; left out if there are none. */
	public static final String USER_EDGES = "UnBBayes_Number_Own_Edges";
	/** All edges of the present bins, separated by spaces. The ones that weren't filled in say why they are there: {@code 80:threshold}. */
	public static final String EDGES = "UnBBayes_Number_Edges";

	private static final List<String> KEYS = Arrays.asList(DISTRIBUTION, TYPE, UNIT, WANTED_BINS, USER_EDGES, EDGES);

	/** The largest difference between a cell in a file and the calculated one that rounding on another computer explains. */
	private static final double SAME_CELL = 1e-6;
	/** The same for an edge, as a part of the smaller bin beside it. */
	private static final double SAME_EDGE = 1e-6;

	/** Something that a file says about a node and that wasn't taken over as it stands. */
	public static final class Problem {

		/** What was done about it. */
		public enum Kind {
			/** the texts couldn't be read: the node is an ordinary one, with the states and the table of the file */
			LEFT_OUT,
			/** the states or the table weren't what the distribution gives, so they were calculated again */
			CALCULATED_AGAIN,
			/** the tables can't be calculated: they, and the distributions, are as the file has them */
			NOT_CALCULATED
		}

		private final Kind kind;
		private final String node;
		private final String reason;

		private Problem(Kind kind, String node, String reason) {
			this.kind = kind;
			this.node = node;
			this.reason = reason;
		}

		public Kind getKind() {
			return kind;
		}

		/** @return the node's name, or null if it is about the network */
		public String getNode() {
			return node;
		}

		/** @return why, in English; empty for {@link Kind#CALCULATED_AGAIN} */
		public String getReason() {
			return reason;
		}
	}

	private NumericPartText() {
	}

	/** @return whether a file's attribute of this name belongs to a numeric part */
	public static boolean isKey(String name) {
		return KEYS.contains(name);
	}

	/** @return the texts by their keys, in the order in which a file has them; empty for a node without a numeric part */
	public static Map<String, String> of(Node node) {
		Map<String, String> texts = new LinkedHashMap<String, String>();
		NumericPart part = node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getNumericPart() : null;
		if (part == null) {
			return texts;
		}
		texts.put(DISTRIBUTION, part.getDistribution().toString());
		if (part.isNumeric()) {
			texts.put(TYPE, part.getType().toString());
			if (part.getType().getUnit() != null) {
				texts.put(UNIT, part.getType().getUnit());
			}
			texts.put(WANTED_BINS, Integer.toString(part.getWantedBins()));
			if (!part.getUserEdges().isEmpty()) {
				StringBuilder edges = new StringBuilder();
				part.getUserEdges().forEach(edge -> edges.append(edges.length() == 0 ? "" : " ").append(Numbers.text(edge)));
				texts.put(USER_EDGES, edges.toString());
			}
			if (part.hasEdgesForWantedBins()) {
				texts.put(EDGES, text(part.getEdges()));
			}
		}
		return texts;
	}

	private static String text(BinEdges edges) {
		StringBuilder text = new StringBuilder();
		for (int i = 0; i <= edges.getBinCount(); i++) {
			Origin origin = edges.getOrigin(i);
			text.append(i == 0 ? "" : " ").append(Numbers.text(edges.getEdge(i)));
			if (origin == Origin.THRESHOLD || origin == Origin.USER) {
				text.append(':').append(origin.name().toLowerCase(Locale.ROOT));
			}
		}
		return text.toString();
	}

	/**
	 * Gives the nodes of a network that was just read their numeric parts. Then it calculates the tables, to see whether the file's
	 * are the ones that the distributions give. If they are, the file's own numbers stay, so that saving again writes the same file.
	 * @param texts of each node that had some; a node that isn't in the network is skipped
	 * @return what wasn't taken over as the file has it; empty if all was
	 */
	public static List<Problem> restore(Network network, Map<? extends Node, Map<String, String>> texts) {
		List<Problem> problems = new ArrayList<Problem>();
		Map<Node, NumericType> types = new IdentityHashMap<Node, NumericType>();
		List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
		for (Node node : network.getNodes()) {
			Map<String, String> text = texts.get(node);
			if (text == null) {
				continue;
			}
			try {
				if (!(node instanceof ProbabilisticNode)) {
					throw new NumericModelException("only a chance node can have a distribution.");
				}
				if (text.containsKey(TYPE)) {
					types.put(node, NumericType.parse(text.get(TYPE)).withUnit(text.get(UNIT)));
				}
				nodes.add((ProbabilisticNode) node);
			} catch (NumericModelException e) {
				problems.add(new Problem(Problem.Kind.LEFT_OUT, node.getName(), e.getMessage()));
			}
		}
		// a child of a number that can't be read can't be read either, so go on until nothing more falls out
		Map<ProbabilisticNode, NumericPart> parts = new IdentityHashMap<ProbabilisticNode, NumericPart>();
		boolean again = true;
		while (again) {
			again = false;
			parts.clear();
			for (ProbabilisticNode node : new ArrayList<ProbabilisticNode>(nodes)) {
				try {
					parts.put(node, read(node, texts.get(node), types));
				} catch (NumericModelException e) {
					problems.add(new Problem(Problem.Kind.LEFT_OUT, node.getName(), e.getMessage()));
					nodes.remove(node);
					again |= types.remove(node) != null;
				}
			}
		}
		if (!parts.isEmpty()) {
			parts.forEach(ProbabilisticNode::setNumericPart);
			compare(network, problems);
		}
		return problems;
	}

	private static NumericPart read(ProbabilisticNode node, Map<String, String> text, Map<Node, NumericType> types) {
		Map<String, NumericType> numbers = new HashMap<String, NumericType>();
		Map<String, List<String>> others = new HashMap<String, List<String>>();
		for (Node parent : node.getParents()) {
			if (types.containsKey(parent)) {
				numbers.put(parent.getName(), types.get(parent));
			} else {
				others.put(parent.getName(), NumericTables.states(parent));
			}
		}
		ParentTypes parents = ParentTypes.of(numbers, others);
		String distribution = text.get(DISTRIBUTION);
		if (distribution == null) {
			throw new NumericModelException(DISTRIBUTION + " is missing.");
		}
		NumericType type = types.get(node);
		if (type == null) {
			return NumericPart.discrete(NumericParser.discrete(distribution, NumericTables.states(node), parents));
		}
		NumericPart part = NumericPart.numeric(type, NumericParser.numeric(distribution, type, parents),
				numbers(text.getOrDefault(USER_EDGES, "")), wantedBins(text.get(WANTED_BINS)));
		if (!text.containsKey(EDGES)) {
			return part;
		}
		BinEdges edges = edges(type, text.get(EDGES));
		if (edges.getBinCount() != node.getStatesSize()) {
			throw new NumericModelException("it has " + node.getStatesSize() + " states, but " + edges.getBinCount() + " bins.");
		}
		return part.withEdges(edges);
	}

	private static int wantedBins(String text) {
		try {
			return text == null ? NumericPart.DEFAULT_BINS : Integer.parseInt(text.trim());
		} catch (NumberFormatException e) {
			throw new NumericModelException(text + " isn't a number of bins.");
		}
	}

	private static List<Double> numbers(String text) {
		List<Double> numbers = new ArrayList<Double>();
		for (String word : words(text)) {
			numbers.add(number(word));
		}
		return numbers;
	}

	private static Collection<String> words(String text) {
		return text.trim().isEmpty() ? Collections.<String>emptyList() : Arrays.asList(text.trim().split("\\s+"));
	}

	private static double number(String word) {
		if (word.equals("inf") || word.equals("-inf")) {
			return word.equals("inf") ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY;
		}
		try {
			return Double.parseDouble(word);
		} catch (NumberFormatException e) {
			throw new NumericModelException(word + " isn't a number.");
		}
	}

	private static BinEdges edges(NumericType type, String text) {
		List<Double> thresholds = new ArrayList<Double>();
		List<Double> user = new ArrayList<Double>();
		List<Double> automatic = new ArrayList<Double>();
		List<String> words = new ArrayList<String>(words(text));
		for (int i = 1; i < words.size() - 1; i++) { // the first and the last one are the ends of the type's range
			String[] word = words.get(i).split(":", 2);
			String origin = word.length == 1 ? "" : word[1];
			List<Double> group = origin.isEmpty() ? automatic : origin.equals("threshold") ? thresholds
					: origin.equals("user") ? user : null;
			if (group == null) {
				throw new NumericModelException(words.get(i) + " isn't an edge.");
			}
			group.add(number(word[0]));
		}
		BinEdges edges = BinEdges.of(type, thresholds, user, automatic);
		boolean fits = edges.getBinCount() == words.size() - 1;
		for (int i = 0; fits && i < words.size(); i++) { // not if there is another order or another end, or one of them twice
			fits = number(words.get(i).split(":", 2)[0]) == edges.getEdge(i);
		}
		if (!fits) {
			throw new NumericModelException("The edges " + text + " don't fit " + type + ".");
		}
		return edges;
	}

	/** Calculates the tables, and puts the file's own back if they are the same but for the rounding. */
	private static void compare(Network network, List<Problem> problems) {
		Map<ProbabilisticNode, NumericPart> parts = new IdentityHashMap<ProbabilisticNode, NumericPart>();
		Map<ProbabilisticNode, List<String>> states = new IdentityHashMap<ProbabilisticNode, List<String>>();
		Map<ProbabilisticNode, float[]> cells = new IdentityHashMap<ProbabilisticNode, float[]>();
		List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
		for (Node node : network.getNodes()) {
			if (node instanceof ProbabilisticNode && ((ProbabilisticNode) node).getNumericPart() != null) {
				ProbabilisticNode calculated = (ProbabilisticNode) node;
				nodes.add(calculated);
				parts.put(calculated, calculated.getNumericPart());
				states.put(calculated, NumericTables.states(node));
				cells.put(calculated, cells(calculated));
			}
		}
		try {
			NumericTables.compute(network);
		} catch (NumericModelException e) {
			problems.add(new Problem(Problem.Kind.NOT_CALCULATED, null, e.getMessage())); // the message names the node
			return;
		}
		List<Problem> changed = new ArrayList<Problem>();
		for (ProbabilisticNode node : nodes) {
			if (!isSame(parts.get(node), states.get(node), cells.get(node), node)) {
				changed.add(new Problem(Problem.Kind.CALCULATED_AGAIN, node.getName(), ""));
			}
		}
		if (changed.isEmpty()) {
			for (ProbabilisticNode node : nodes) {
				node.setNumericPart(parts.get(node));
				NumericTables.write(node, states.get(node), cells.get(node));
			}
		}
		problems.addAll(changed);
	}

	private static float[] cells(ProbabilisticNode node) {
		PotentialTable table = node.getProbabilityFunction();
		return Arrays.copyOf(table.getValues(), table.tableSize());
	}

	private static boolean isSame(NumericPart part, List<String> states, float[] cells, ProbabilisticNode now) {
		if (part.isNumeric()) {
			BinEdges edges = part.getEdges();
			BinEdges chosen = now.getNumericPart().getEdges();
			if (edges == null || edges.getBinCount() != chosen.getBinCount()) {
				return false;
			}
			for (int i = 0; i <= edges.getBinCount(); i++) {
				if (edges.getOrigin(i) != chosen.getOrigin(i) || !isSameEdge(edges, chosen, i)
						|| i < states.size() && !states.get(i).equals(NumericTables.stateName(edges, i))) {
					return false;
				}
			}
		}
		float[] calculated = cells(now);
		if (cells.length != calculated.length) {
			return false;
		}
		for (int i = 0; i < cells.length; i++) {
			if (!(Math.abs(cells[i] - calculated[i]) <= SAME_CELL)) { // also if the file has NaN
				return false;
			}
		}
		return true;
	}

	private static boolean isSameEdge(BinEdges edges, BinEdges chosen, int i) {
		double edge = edges.getEdge(i);
		if (edge == chosen.getEdge(i)) {
			return true;
		}
		double below = i == 0 ? Double.POSITIVE_INFINITY : edge - edges.getEdge(i - 1);
		double above = i == edges.getBinCount() ? Double.POSITIVE_INFINITY : edges.getEdge(i + 1) - edge;
		double width = Math.min(below, above);
		// with an open bin on both sides there is no width to compare with
		return Math.abs(edge - chosen.getEdge(i)) <= SAME_EDGE * (Double.isInfinite(width) ? Math.abs(edge) : width);
	}
}
