package unbbayes.gui.mebn.editor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import unbbayes.gui.mebn.editor.ScriptParts.Insertion;
import unbbayes.prs.INode;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Checker;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Formatter;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Model;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Model.Parent;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Model.ValueType;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Parser;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregate;

/**
 * What a script in LPD 2 can name, and the text that a click on <i>Insert</i> puts in it (#3805). {@link ScriptParts} is the same for
 * today's language. Only what <i>Check</i> accepts is offered, so <code>noisy_or</code> isn't here until it can be calculated (#3362).
 * It has no window.
 */
final class Lpd2Parts {

	/** Makes the text for a place in a script. */
	interface Maker {
		Insertion make(String script, int start, int end);
	}

	/** Something that <i>Insert</i> offers. */
	static final class Part {

		final String label;
		/** The key of a text that says what it does, or null. */
		final String hint;
		final Maker maker;

		private Part(String label, String hint, Maker maker) {
			this.label = label;
			this.hint = hint;
			this.maker = maker;
		}
	}

	private static final Pattern NAME = Pattern.compile("//.*|`([^`\n]+)`|[A-Za-z_][A-Za-z_0-9]*");
	private static final String INDENT = "  ";
	/** The state that UnBBayes adds to a node that is true or false. A new row gives it no probability. */
	private static final String ABSURD = "absurd";

	private final Lpd2Model model;
	/** As a script writes each, such as <code>HarmPotential(st, t)</code>, with its node in the MFrag. */
	private final Map<String, INode> parents = new LinkedHashMap<String, INode>();
	private final Map<String, ValueType> parentTypes = new LinkedHashMap<String, ValueType>();
	private final List<String> states;
	private final List<Part> conditions = new ArrayList<Part>();
	private final List<Part> functions = new ArrayList<Part>();
	private final List<Part> distributions = new ArrayList<Part>();
	/** The variables that only a set can go through: those of the parents that aren't the node's own arguments. */
	private final String open;
	/** A distribution that fits the node, for each arm of a new <code>case</code>. */
	private final String row;

	Lpd2Parts(ResidentNode node) {
		model = Lpd2Model.of(node);
		Map<String, INode> drawn = new LinkedHashMap<String, INode>();
		for (INode parent : node.getParentNodes()) {
			ResidentNode home = ScriptParts.homeOf(parent);
			if (home != null) {
				drawn.putIfAbsent(home.getName(), parent);
			}
		}
		Set<String> variables = new LinkedHashSet<String>();
		boolean numbers = false;
		for (Parent parent : model.parents) {
			for (Map.Entry<String, INode> each : drawn.entrySet()) {
				if (each.getKey().equals(parent.name) || each.getKey().endsWith("." + parent.name)) { // the MFrag's name may come first
					parents.putIfAbsent(parent.toString(), each.getValue());
				}
			}
			parentTypes.putIfAbsent(parent.name, parent.type);
			numbers |= parent.type.isNumber();
			for (String argument : parent.arguments) {
				if (!model.arguments.containsKey(argument)) {
					variables.add(Lpd2Formatter.name(argument));
				}
			}
		}
		open = String.join(", ", variables);
		states = statesOf(model.type);
		if (model.type.isNumber()) {
			addDistributions(node);
		} else if (model.type.entity != null || !model.type.values.isEmpty()) { // a node without states has no distribution yet
			String all = equalRow();
			distributions.add(new Part("{ \u2026 }", "insertRowHint", (script, start, end) -> ScriptParts.name(all, script, start, end)));
		}
		row = distributions.isEmpty() ? "" : distributions.get(0).maker.make("", 0, 0).text;
		if (!model.parents.isEmpty() && !row.isEmpty()) { // else there is nothing to ask about, or no answer to write
			conditions.add(new Part("case", "insertCaseHint", (script, start, end) -> newCase(script, start)));
			conditions.add(new Part("\u2026 -> \u2026", "insertArmHint", (script, start, end) -> line("", " -> " + row + ";", script, start, end)));
		}
		if (!open.isEmpty()) { // else a parent is written without a set
			conditions.add(set(Aggregate.ANY, "insertAnyHint"));
			conditions.add(set(Aggregate.ALL, "insertAllHint"));
			conditions.add(set(Aggregate.COUNT, "insertCountHint"));
		}
		functions.add(new Part("let", "insertLetHint", (script, start, end) -> line("let ", " = 0;", script, start, end)));
		if (numbers && !open.isEmpty()) {
			functions.add(set(Aggregate.SUM, "insertSumHint"));
			functions.add(set(Aggregate.MEAN, "insertMeanHint"));
		}
		for (String function : Lpd2Checker.getFunctions()) {
			boolean two = function.equals("min") || function.equals("max");
			functions.add(new Part(function, null, (script, start, end) -> around(function + "(", two ? ", )" : ")", script, start, end)));
		}
		functions.add(new Part("parent_count", "insertParentCountHint",
				(script, start, end) -> ScriptParts.name("parent_count", script, start, end)));
	}

	/**
	 * @return whether a table of this node that has no script yet starts in LPD 2. Not with a plug-in's compiler, which has a language of
	 *         its own, and not with the option that limits the number of parents, which needs today's language
	 */
	static boolean isFor(ResidentNode node) {
		return (node.getCompiler() == null || node.getCompiler().getClass() == Compiler.class) && !node.isToLimitQuantityOfParentsInstances();
	}

	/** @return whether there is nothing but the marker, which is the same as no script: every state is equally likely */
	static boolean isOnlyMarker(String script) {
		return script.trim().equals(Lpd2Parser.MARKER);
	}

	/** Only distributions that the checker accepts for this node's type and limits. */
	private void addDistributions(ResidentNode node) {
		NumericType type = model.type.number == null ? NumericType.REAL : model.type.number.getType();
		boolean below = Double.isInfinite(type.getLow()), above = Double.isInfinite(type.getHigh());
		double low = !below ? type.getLow() : above ? 0 : type.getHigh() - 1, high = !above ? type.getHigh() : low + 1;
		String from = number(low), to = number(high), normal = "normal(" + number((low + high) / 2) + ", " + number((high - low) / 4) + ")";
		Map<String, String> all = new LinkedHashMap<String, String>();
		all.put("uniform", "uniform(" + from + ", " + to + ")");
		all.put("normal", normal);
		all.put("truncate", "truncate(" + normal + ", " + (below ? "-inf" : from) + ", " + (above ? "inf" : to) + ")");
		all.put("bins", "bins { " + from + ".." + to + ": 1 }");
		Map<String, String> hints = new LinkedHashMap<String, String>();
		hints.put("uniform", "insertUniformHint");
		hints.put("normal", "insertNormalHint");
		hints.put("truncate", "insertTruncateHint");
		hints.put("bins", "insertBinsHint");
		for (Map.Entry<String, String> each : all.entrySet()) {
			if (Lpd2Checker.check(Lpd2Parser.MARKER + " " + each.getValue(), node).getErrors().isEmpty()) {
				distributions.add(new Part(each.getKey(), hints.get(each.getKey()), (script, start, end) -> ScriptParts.name(each.getValue(), script, start, end)));
			}
		}
	}

	/** @return a number as the language writes it, without an exponent */
	private static String number(double value) {
		return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
	}

	/** @return the states that can be offered; none for a number or for the entities of a type */
	private static List<String> statesOf(ValueType type) {
		List<String> names = new ArrayList<String>();
		if (type != null && type.entity == null) {
			for (String state : type.values) {
				names.add(Lpd2Formatter.value(state));
			}
		}
		return names;
	}

	/** @return every state with the same probability */
	private String equalRow() {
		List<String> all = new ArrayList<String>(states);
		if (model.type.isBoolean()) {
			all.remove(ABSURD);
		}
		if (all.isEmpty()) {
			return "{ rest }"; // the entities come with the evidence
		}
		StringBuilder text = new StringBuilder("{ ");
		for (int i = 0; i < all.size(); i++) {
			text.append(i == 0 ? "" : ", ").append(all.get(i)).append(": ").append(ScriptParts.share(all.size()));
		}
		return text.append(" }").toString();
	}

	private Part set(Aggregate kind, String hint) {
		return new Part(kind.word(), hint, (script, start, end) -> around(kind.word() + " { " + open + " : ", " }", script, start, end));
	}

	/** @return the text with the cursor between its two halves */
	private static Insertion around(String before, String after, String script, int start, int end) {
		Insertion word = ScriptParts.name(before + after, script, start, end);
		return new Insertion(word.text, word.text.indexOf(before) + before.length());
	}

	private Insertion newCase(String script, int start) {
		String indent = ScriptParts.indentAt(script, start);
		String gap = start > 0 && !Character.isWhitespace(script.charAt(start - 1)) ? " " : "";
		String head = gap + "case {\n" + indent + INDENT;
		return new Insertion(head + " -> " + row + ";\n" + indent + INDENT + "else -> " + row + "\n" + indent + "}", head.length());
	}

	/** @return a text that gets a line of its own */
	private static Insertion line(String before, String after, String script, int start, int end) {
		String indent = ScriptParts.indentAt(script, start);
		int from = script.lastIndexOf('\n', start - 1) + 1, to = script.indexOf('\n', end);
		boolean first = script.substring(from, start).trim().isEmpty(); // nothing else is before it in its line
		if (!first && script.substring(0, start).trim().endsWith("{")) {
			indent += INDENT;
		}
		String head = first ? before : "\n" + indent + before;
		boolean last = script.substring(end, to < 0 ? script.length() : to).trim().isEmpty();
		return new Insertion(head + after + (last ? "" : "\n" + indent), head.length());
	}

	/** @return the parents, as a script writes them */
	Set<String> getParents() {
		return parents.keySet();
	}

	/** @return the parents' names without arguments, for their colour */
	Set<String> getParentNames() {
		return parentTypes.keySet();
	}

	INode nodeOf(String parent) {
		return parents.get(parent);
	}

	/** @return the node's states, as a script writes them */
	List<String> getStates() {
		return states;
	}

	/** @return the node's states without back-quotes, for their colour */
	List<String> getStateNames() {
		return model.type.entity == null ? model.type.values : Collections.<String>emptyList();
	}

	List<Part> getConditions() {
		return conditions;
	}

	/** @return a row of the states, or the distributions of a number */
	List<Part> getDistributions() {
		return distributions;
	}

	List<Part> getFunctions() {
		return functions;
	}

	/** @return the names that get the colour of a function */
	static Set<String> getFunctionNames() {
		Set<String> names = new LinkedHashSet<String>(Lpd2Checker.getFunctions());
		names.addAll(Lpd2Checker.getDistributions());
		names.add("softmax");
		for (Aggregate each : Aggregate.values()) {
			names.add(each.word()); // "any" and "all" are keywords, which come first
		}
		return names;
	}

	/** @return the name of the last parent before a place in the line of the script, so that its states can be offered; null for none */
	String parentBefore(String script, int at) {
		String last = null;
		Matcher names = NAME.matcher(script.substring(script.lastIndexOf('\n', at - 1) + 1, at));
		while (names.find()) {
			String name = names.group(1) != null ? names.group(1) : names.group();
			last = parentTypes.containsKey(name) ? name : last;
		}
		return last;
	}

	List<String> statesOfParent(String parent) {
		return statesOf(parentTypes.get(parent));
	}

	/** @return what is offered, to see whether it changed */
	@Override
	public String toString() {
		StringBuilder text = new StringBuilder(Lpd2Parser.MARKER).append(parents.keySet()).append(states).append(open).append(row);
		for (List<Part> parts : java.util.Arrays.asList(conditions, distributions, functions)) {
			parts.forEach(part -> text.append(' ').append(part.label));
		}
		return text.toString();
	}
}
