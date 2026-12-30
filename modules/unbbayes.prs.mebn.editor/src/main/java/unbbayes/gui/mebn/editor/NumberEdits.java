package unbbayes.gui.mebn.editor;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import unbbayes.actions.CaseLines;
import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.NumberFindings;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Parser;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree;
import unbbayes.prs.mebn.compiler.lpd.LpdRename;
import unbbayes.prs.mebn.compiler.lpd.LpdTree;
import unbbayes.prs.mebn.entity.BooleanStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;

/**
 * What the editor does with a resident node that is a number (#4151): its limits, its unit, its steps and the distribution that it starts
 * with. It has no window. The <code>question…</code> methods say what a change takes away, and give null when nobody has to be asked. The
 * changes themselves never ask, and each can be one step of <i>Undo</i>.
 */
final class NumberEdits {

	/** Each step is a state in Core's lists, so far more would only make them slow. A file can have more. Core's panel has the same limit. */
	static final int MOST_STEPS = 1000;

	/** A question names this many states, tables or observations, and counts the others. */
	private static final int NAMED = 5;

	/** What a new number is, as in Core. */
	private static final NodeNumber NEW = new NodeNumber(NumericType.real(0, 100));

	private final ModelController commands;
	private final Words words;
	/**
	 * The very texts that were written here as a starting distribution. A text that the user applies is another object, even with the same
	 * words, so that its numbers stay when the limits change. Undo gives the node back the same object.
	 */
	private final Set<String> starting = Collections.newSetFromMap(new IdentityHashMap<String, Boolean>());

	NumberEdits(ModelController commands, Words words) {
		this.commands = commands;
		this.words = words;
	}

	// ---- in words ----

	/** @return the values of a number: "-50 to 150 °C", "0 °C or more", "100 °C or less" or "any value, in °C" */
	static String rangeOf(NumericType type, Words words) {
		boolean open = Double.isInfinite(type.getLow()), above = Double.isInfinite(type.getHigh());
		if (open && above) {
			return type.getUnit() == null ? words.get("numberAny") : words.get("numberAnyIn", type.getUnit());
		}
		return open ? words.get("numberOrLess", withUnit(type.getHigh(), type, words))
				: above ? words.get("numberOrMore", withUnit(type.getLow(), type, words))
				: words.get("numberRange", words.decimal(type.getLow()), withUnit(type.getHigh(), type, words));
	}

	static String withUnit(double value, NumericType type, Words words) {
		return words.decimal(value) + (type.getUnit() == null ? "" : " " + type.getUnit());
	}

	/** @return the name of the shape that every case has, "Normal" or "Uniform"; null if they differ or have another one */
	static String shapeOf(ResidentNode node, Words words) {
		Lpd2Tree.Script script = scriptOf(node);
		Set<String> found = new TreeSet<String>();
		if (script != null) {
			visit(script, each -> {
				if (each instanceof Lpd2Tree.Bins) {
					found.add("bins");
				} else if (each instanceof Lpd2Tree.Value) {
					LpdTree.Expression shape = ((Lpd2Tree.Value) each).expression;
					while (shape instanceof Lpd2Tree.Application && ((Lpd2Tree.Application) shape).name.equals("truncate")
							&& !((Lpd2Tree.Application) shape).args.isEmpty()) { // a part of the shape inside it
						shape = ((Lpd2Tree.Application) shape).args.get(0).value;
					}
					found.add(shape instanceof Lpd2Tree.Application ? ((Lpd2Tree.Application) shape).name : "");
				}
			});
		}
		return found.size() != 1 ? null : found.contains("normal") ? words.get("shapeNormal")
				: found.contains("uniform") ? words.get("shapeUniform") : null;
	}

	// ---- the distribution that it starts with ----

	/**
	 * @return normal around the middle for numbers with decimals, cut at the limits because the language refuses values outside them; uniform
	 *         for whole numbers; null if a limit is missing, because then there is no middle
	 */
	static String startingDistribution(NumericType type) {
		double low = type.getLow(), high = type.getHigh();
		if (Double.isInfinite(low) || Double.isInfinite(high)) {
			return null;
		}
		String ends = ", " + text(low) + ", " + text(high) + ")";
		return Lpd2Parser.MARKER + " " + (type.isWhole() ? "uniform(" + ends.substring(2)
				: "truncate(normal(" + text(low / 2 + high / 2) + ", " + text(high / 5 - low / 5) + ")" + ends);
	}

	/** @return a number as the language writes it; 0.1 + 0.2 is 0.3 for a user */
	private static String text(double value) {
		BigDecimal tidy = new BigDecimal(value).round(new MathContext(12, RoundingMode.HALF_EVEN));
		return tidy.signum() == 0 ? "0" : tidy.stripTrailingZeros().toPlainString();
	}

	/** @return whether the node still has the distribution that it started with, which follows the limits */
	boolean hasStartingDistribution(ResidentNode node) {
		return starting.contains(node.getTableFunction());
	}

	private void write(ResidentNode node, String distribution) {
		starting.add(distribution);
		node.setTableFunction(distribution);
	}

	// ---- what the model's scripts say about a number ----

	/** @return the tree of the node's script in LPD 2; null for another language, no script, or one with an error */
	private static Lpd2Tree.Script scriptOf(ResidentNode node) {
		String text = node.getTableFunction();
		return text == null || !Lpd2Parser.isLpd2(text) ? null : Lpd2Parser.parse(text).getScript();
	}

	/** @return whether the distribution gives each step its share, so that their number can't change */
	static boolean hasShares(ResidentNode node) {
		boolean[] found = {false};
		Lpd2Tree.Script script = scriptOf(node);
		if (script != null) {
			visit(script, each -> found[0] |= each instanceof Lpd2Tree.Bins);
		}
		return found[0];
	}

	/** @return why the node can't have only whole numbers, in words; null if it can. Its own normal gives numbers with decimals */
	String whyNotWhole(ResidentNode node) {
		if (node.getNumber() == null || node.getNumber().getType().isWhole()) {
			return null;
		}
		NumericType type = node.getNumber().getType();
		if (!(Math.ceil(type.getLow()) < Math.floor(type.getHigh()))) {
			return words.get("wholeNone");
		}
		if (hasStartingDistribution(node) && startingDistribution(type) != null) {
			return null; // the starting numbers become uniform
		}
		boolean[] found = {false};
		Lpd2Tree.Script script = scriptOf(node);
		if (script != null) {
			visit(script, each -> found[0] |= each instanceof Lpd2Tree.Application && ((Lpd2Tree.Application) each).name.equals("normal"));
		}
		return found[0] ? words.get("wholeNormal") : null;
	}

	/** @return the values at which a step must end because the table of another node compares this number with them, each with those nodes */
	Map<Double, List<ResidentNode>> endsForTables(ResidentNode node) {
		Map<Double, List<ResidentNode>> found = new TreeMap<Double, List<ResidentNode>>();
		NumericType type = node.getNumber().getType();
		for (ResidentNode table : childrenOf(node)) {
			Lpd2Tree.Script script = scriptOf(table);
			if (script == null) {
				continue;
			}
			Map<String, LpdTree.Expression> lets = new HashMap<String, LpdTree.Expression>();
			visit(script, each -> {
				if (each instanceof Lpd2Tree.Let) {
					lets.put(((Lpd2Tree.Let) each).name, ((Lpd2Tree.Let) each).value);
				}
			});
			visit(script, each -> {
				if (each instanceof Lpd2Tree.Compare) {
					Lpd2Tree.Compare compare = (Lpd2Tree.Compare) each;
					double value = reads(compare.left, node, lets, 0) ? valueOf(compare.right, lets, 0)
							: reads(compare.right, node, lets, 0) ? valueOf(compare.left, lets, 0) : Double.NaN;
					if (value > type.getLow() && value < type.getHigh()) { // not for NaN
						List<ResidentNode> nodes = found.computeIfAbsent(value + 0.0, any -> new ArrayList<ResidentNode>());
						if (!nodes.contains(table)) {
							nodes.add(table);
						}
					}
				}
			});
		}
		return found;
	}

	/** Names that a script gives to each other in a circle end here. */
	private static final int DEEPEST = 20;

	/** @return whether an expression is this number, or the lowest or highest of several of them. A sum or an average has no step of its own */
	private static boolean reads(LpdTree.Expression side, ResidentNode node, Map<String, LpdTree.Expression> lets, int depth) {
		if (side instanceof Lpd2Tree.Application) {
			return LpdRename.inTables(((Lpd2Tree.Application) side).name).equals(LpdRename.inTables(node.getName()));
		}
		if (side instanceof Lpd2Tree.Aggregated) {
			Lpd2Tree.Aggregated some = (Lpd2Tree.Aggregated) side;
			return (some.kind == Lpd2Tree.Aggregate.MIN || some.kind == Lpd2Tree.Aggregate.MAX) && some.set.head instanceof LpdTree.Expression
					&& reads((LpdTree.Expression) some.set.head, node, lets, depth);
		}
		return side instanceof LpdTree.NameValue && depth < DEEPEST && lets.containsKey(((LpdTree.NameValue) side).name)
				&& reads(lets.get(((LpdTree.NameValue) side).name), node, lets, depth + 1);
	}

	private static double valueOf(LpdTree.Expression side, Map<String, LpdTree.Expression> lets, int depth) {
		if (side instanceof LpdTree.NumberLiteral) {
			return Double.parseDouble(((LpdTree.NumberLiteral) side).text);
		}
		if (side instanceof LpdTree.Negate) {
			return -valueOf(((LpdTree.Negate) side).operand, lets, depth);
		}
		return side instanceof LpdTree.NameValue && depth < DEEPEST && lets.containsKey(((LpdTree.NameValue) side).name)
				? valueOf(lets.get(((LpdTree.NameValue) side).name), lets, depth + 1) : Double.NaN;
	}

	/** Goes through a tree. Its nodes keep what is in them in public fields, so a new kind of node needs nothing here. */
	private static void visit(LpdTree.Node node, Consumer<LpdTree.Node> seen) {
		seen.accept(node);
		for (Field field : node.getClass().getFields()) {
			if (Modifier.isStatic(field.getModifiers())) {
				continue;
			}
			try {
				Object value = field.get(node);
				for (Object each : value instanceof Collection ? (Collection<?>) value : Collections.singleton(value)) {
					if (each instanceof LpdTree.Node) {
						visit((LpdTree.Node) each, seen);
					}
				}
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e); // the field is public
			}
		}
	}

	private List<ResidentNode> childrenOf(ResidentNode node) {
		List<ResidentNode> found = new ArrayList<ResidentNode>();
		for (MFrag mfrag : commands.getModel().getDomainMFragList()) {
			for (ResidentNode child : mfrag.getResidentNodeList()) {
				if (NodeEdits.isChild(child, node)) {
					found.add(child);
				}
			}
		}
		return found;
	}

	// ---- the changes ----

	/** Makes a node with states a number that can answer a question at once: 0 to 100 in 32 steps, and normal. */
	void makeNumber(ResidentNode node) {
		commands.makeNumber(node, NEW);
		write(node, startingDistribution(NEW.getType()));
	}

	/** Gives a number other limits, another unit or other steps. The observations that it can't have go away. */
	void change(ResidentNode node, NodeNumber number) {
		boolean follows = hasStartingDistribution(node);
		boolean sameValues = node.getNumber() != null && number.getType().withUnit(null).equals(node.getNumber().getType().withUnit(null));
		commands.makeNumber(node, number);
		if (follows && !sameValues) {
			String distribution = startingDistribution(number.getType());
			if (distribution != null) {
				write(node, distribution);
			} else { // from now on these numbers are the user's
				node.setTableFunction(new String(node.getTableFunction()));
			}
		}
	}

	/** @return the node's number with another type. An end of a step that the type can't have is left out */
	static NodeNumber with(ResidentNode node, NumericType type) {
		NodeNumber now = node.getNumber() == null ? NEW : node.getNumber();
		return new NodeNumber(type, now.getWantedBins(), now.getOwnEdges().stream().filter(end -> canEndAt(type, end)).collect(Collectors.toList()));
	}

	static boolean canEndAt(NumericType type, double value) {
		return type.contains(value) && value > type.getLow() && value < type.getHigh();
	}

	/**
	 * @param low  negative infinity for no limit
	 * @param high infinity for no limit
	 * @return the type; null if no number can be both
	 */
	static NumericType typeOf(boolean whole, double low, double high, String unit) {
		try {
			return (whole ? NumericType.whole(low, high) : NumericType.real(low, high)).withUnit(unit);
		} catch (NumericModelException e) {
			return null;
		}
	}

	/** @return what is wrong with a number that was typed, in words; null if nothing is */
	String problemOf(String typed, boolean whole) {
		CaseLines.Problem problem = CaseLines.problemOf(typed, whole, words.getLocale());
		if (problem == null) {
			return null;
		}
		switch (problem) {
		case NOT_WHOLE:
			return words.get("typeWhole");
		case TWO_WAYS:
			return words.get("typeWithoutThousands");
		default:
			return words.get("typeNumber");
		}
	}

	double read(String typed) {
		return CaseLines.read(typed, words.getLocale());
	}

	// ---- the questions ----

	/** @return the question before a node with states becomes a number; null for a node that nobody has filled in */
	Ask questionBeforeNumber(ResidentNode node) {
		List<String> lines = new ArrayList<String>();
		ObjectEntity type = NodeEdits.entityTypeOf(node);
		List<Entity> states = node.getPossibleValueList().stream().filter(state -> !isAbsurd(state)).collect(Collectors.toList());
		if (type != null) {
			lines.add(words.get("goesEntities", type.getName()));
		} else if (!states.isEmpty()) {
			String names = some(states.stream().map(Entity::getName).collect(Collectors.toList()));
			lines.add(states.size() == 1 ? words.get("goesState", names) : words.get("goesStates", states.size(), names));
		}
		int cases = NodeEdits.casesOf(node);
		if (cases != 0) {
			lines.add(cases < 0 ? words.get("goesTable") : words.count("goesTableCases", cases));
		}
		addObservations(lines, node.getRandomVariableFindingList());
		addUses(lines, node, "lookTablesStates");
		if (type == null && lines.size() == 1 && NodeEdits.valuesOf(node) == NodeEdits.Values.TRUE_FALSE) {
			return null; // what every new node has
		}
		return ask(words.get("numberQuestion", node.getName()), lines, words.get("numberMake"), words.get("numberKeepStates"));
	}

	/** @return the question before a number gets states; null for a number as it was made, which nothing uses */
	Ask questionBeforeStates(ResidentNode node) {
		List<String> lines = new ArrayList<String>();
		if (!(NEW.equals(node.getNumber()) && hasStartingDistribution(node))) {
			lines.add(words.get("goesLimits"));
		}
		addObservations(lines, node.getRandomVariableFindingList());
		addUses(lines, node, "lookTablesNumber");
		return ask(words.get("statesQuestion", node.getName()), lines, words.get("statesMake"), words.get("statesKeepNumber"));
	}

	/** @return the question before a number gets this type; null if it can have all its observations then */
	Ask questionBeforeChanging(ResidentNode node, NumericType type) {
		List<RandomVariableFinding> gone = NumberFindings.thatDoNotFit(node, new NodeNumber(type));
		if (gone.isEmpty()) {
			return null;
		}
		boolean below = false, above = false, decimals = false;
		for (RandomVariableFinding one : gone) {
			if (one.getState() instanceof unbbayes.prs.mebn.entity.NumberEntity) {
				double value = ((unbbayes.prs.mebn.entity.NumberEntity) one.getState()).getValue();
				below |= value < type.getLow();
				above |= value > type.getHigh();
				decimals |= value >= type.getLow() && value <= type.getHigh();
			}
		}
		List<String> lines = new ArrayList<String>();
		if (below) {
			lines.add(words.get("noValueBelow", node.getName(), withUnit(type.getLow(), type, words)));
		}
		if (above) {
			lines.add(words.get("noValueAbove", node.getName(), withUnit(type.getHigh(), type, words)));
		}
		if (decimals) {
			lines.add(words.get("noDecimals", node.getName()));
		}
		addObservations(lines, gone);
		return ask(words.get("limitsQuestion", node.getName()), lines, words.get("limitsChange"), words.get("limitsKeep"));
	}

	/** The state <i>absurd</i> is the engine's; the editor doesn't show it as one that the user has. */
	private static boolean isAbsurd(Entity state) {
		return state instanceof BooleanStateEntity && state.getName().equalsIgnoreCase("absurd");
	}

	private Ask ask(String title, List<String> lines, String goOn, String keep) {
		return lines.isEmpty() ? null : new Ask(title + "\n" + String.join("\n", lines) + "\n" + words.get("undoBringsBack"), goOn, keep);
	}

	private void addObservations(List<String> lines, List<RandomVariableFinding> gone) {
		if (gone.isEmpty()) {
			return;
		}
		String names = some(gone.stream().map(this::say).collect(Collectors.toList()));
		lines.add(gone.size() == 1 ? words.get("goesObservation", names) : words.get("goesObservations", gone.size(), names));
	}

	/** @return an observation as "Reading(S1) = 28.4 °C", with spaces that keep it on one line */
	private String say(RandomVariableFinding observation) {
		String about = Evidence.about(observation), value = Evidence.isUncertain(observation) ? words.get("uncertain") : observation.getState().toString();
		if (observation.getState() instanceof unbbayes.prs.mebn.entity.NumberEntity && observation.getNode().getNumber() != null) {
			value = withUnit(((unbbayes.prs.mebn.entity.NumberEntity) observation.getState()).getValue(), observation.getNode().getNumber().getType(), words);
		}
		return (observation.getNode().getName() + (about.isEmpty() ? "" : "(" + about + ")") + " = " + value).replace(' ', '\u00a0');
	}

	private void addUses(List<String> lines, ResidentNode node, String tables) {
		Matcher name = Pattern.compile("(?<!\\w)" + Pattern.quote(LpdRename.inTables(node.getName())) + "(?!\\w)").matcher("");
		List<String> using = childrenOf(node).stream().filter(child -> child != node && child.getTableFunction() != null
				&& name.reset(child.getTableFunction()).find()).map(ResidentNode::getName).collect(Collectors.toList());
		if (!using.isEmpty()) {
			lines.add(words.get(tables, some(using)));
		}
		List<String> conditions = new ArrayList<String>();
		for (MFrag mfrag : commands.getModel().getDomainMFragList()) {
			for (ContextNode context : mfrag.getContextNodeList()) {
				if (NodeEdits.names(context, node)) {
					conditions.add(Part.label(context, words));
				}
			}
		}
		if (!conditions.isEmpty()) {
			lines.add(words.get("lookConditions", some(conditions)));
		}
	}

	private String some(List<String> names) {
		return names.size() <= NAMED ? String.join(", ", names)
				: words.get("someAndMore", String.join(", ", names.subList(0, NAMED)), names.size() - NAMED);
	}
}
