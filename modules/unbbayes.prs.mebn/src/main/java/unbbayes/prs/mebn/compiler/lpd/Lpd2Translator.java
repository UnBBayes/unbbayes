package unbbayes.prs.mebn.compiler.lpd;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Model.Parent;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Model.ValueType;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregate;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregated;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Application;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Argument;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Block;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Holds;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.ParentCount;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Truth;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Variable;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic.Code;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.And;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Binary;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Body;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Call;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Cardinality;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Compare;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Condition;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Expression;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Name;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NameValue;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Negate;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Node;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Not;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NumberLiteral;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Or;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Quantified;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.TextLiteral;

/**
 * Writes a script of the old language in LPD 2 (#3164), as {@code docs/design/lpd2.md} says in "Translating old scripts". It changes
 * nothing in the model: the caller gets a text.
 *
 * <p>The translation keeps what the old compiler does, also where it may surprise: a parent counts for an {@code if any st} if
 * <b>any one</b> of its variables is {@code st}, and a parent written without arguments can be each of the parents with its name. One
 * thing can differ. If no instance of a parent is in the network, the old compiler takes only that comparison as false, and LPD 2 the
 * whole condition; {@link Result#getWarnings()} names each condition where that matters. {@link LpdTranslation} compares the tables.</p>
 */
public final class Lpd2Translator {

	/** A script in LPD 2, or the reason why there is none. */
	public static final class Result {
		private final String script;
		private final LpdDiagnostic reason;
		private final List<LpdDiagnostic> warnings;

		Result(String script, LpdDiagnostic reason, List<LpdDiagnostic> warnings) {
			this.script = script;
			this.reason = reason;
			this.warnings = Collections.unmodifiableList(warnings);
		}

		/** @return the script in LPD 2, or null if there is a reason */
		public String getScript() {
			return script;
		}

		/** @return why the script can't be translated, with its place in the old script; null if it is */
		public LpdDiagnostic getReason() {
			return reason;
		}

		/** @return what the user should look at, with its place in the old script; empty if there is nothing */
		public List<LpdDiagnostic> getWarnings() {
			return warnings;
		}
	}

	/** Leaves the translation; the reason is for the user. */
	private static final class Refused extends Exception {
		private static final long serialVersionUID = 1L;
		private final transient LpdDiagnostic reason;

		Refused(LpdDiagnostic reason) {
			super(reason.getMessage(), null, false, false);
			this.reason = reason;
		}
	}

	/** One way to read a name of a condition: a parent with these arguments, or a variable. */
	private static final class Meaning {
		/** null for a variable */
		final Parent parent;
		final List<String> arguments;

		Meaning(Parent parent, List<String> arguments) {
			this.parent = parent;
			this.arguments = arguments;
		}

		@Override
		public String toString() {
			return parent == null ? arguments.get(0) : parent.toString();
		}
	}

	/** The condition of an {@code if} with one meaning for each name. */
	private static final class Reading {
		final Condition condition;
		/** the variables that the old compiler goes through; without the node's own, which have one entity */
		final List<String> variables;
		final Map<Name, Meaning> meanings;

		Reading(Condition condition, List<String> variables, Map<Name, Meaning> meanings) {
			this.condition = condition;
			this.variables = variables;
			this.meanings = meanings;
		}
	}

	/** An {@code if} or an {@code else} with what it defines. */
	private static final class Place {
		final Place outer;
		/** null for an {@code else} */
		final Quantified guard;
		final List<Reading> readings;
		/** the count of the condition's matches, once something needs it */
		Expression count;
		/** the definitions that LPD 2 gets here; the count is the first */
		final List<Lpd2Tree.Let> lets = new ArrayList<Lpd2Tree.Let>();
		/** the variables of the old script, with the names that they have in LPD 2 */
		final Map<String, String> variables = new LinkedHashMap<String, String>();
		/** the states that have a value here, in the order written */
		final Map<String, Expression> states = new LinkedHashMap<String, Expression>();

		Place(Place outer, Quantified guard, List<Reading> readings) {
			this.outer = outer;
			this.guard = guard;
			this.readings = readings;
		}
	}

	/** more ways to read one condition would give a script that nobody can read */
	private static final int MOST_READINGS = 64;
	private static final Set<String> FUNCTIONS = new HashSet<String>(Arrays.asList("min", "max", "abs", "exp", "log", "sqrt", "logistic",
			"probit", "bernoulli", "categorical", "normal", "uniform", "truncate", "softmax"));

	private final String source;
	private final ResidentNode node;
	private final Lpd2Model model;
	private final List<LpdDiagnostic> warnings = new ArrayList<LpdDiagnostic>();
	/** the names that have the warning that they stand for several parents: once is enough */
	private final Set<String> several = new HashSet<String>();
	/** the names that a definition can't have */
	private final Set<String> reserved = new HashSet<String>(FUNCTIONS);
	/** the definitions, to work out what is known of a sum */
	private final Map<String, Expression> values = new LinkedHashMap<String, Expression>();

	private Lpd2Translator(String source, ResidentNode node) {
		this.source = source;
		this.node = node;
		this.model = Lpd2Model.of(node);
		reserved.addAll(model.variables.keySet());
		reserved.addAll(model.type.values);
		for (Parent parent : model.parents) {
			reserved.add(parent.name);
		}
	}

	/**
	 * @param script a script of the old language
	 * @param node   the node that has it, in its MFrag and model
	 * @return the script in LPD 2 or a reason, and the warnings
	 */
	public static Result translate(String script, ResidentNode node) {
		Lpd2Translator translator = new Lpd2Translator(script == null ? "" : script, node);
		try {
			String translated = translator.script();
			translator.warnings.addAll(LpdChecker.warnings(script, node));
			Collections.sort(translator.warnings, new Comparator<LpdDiagnostic>() {
				@Override
				public int compare(LpdDiagnostic a, LpdDiagnostic b) {
					return Integer.compare(a.getStart(), b.getStart());
				}
			});
			return new Result(translated, null, translator.warnings);
		} catch (Refused e) {
			return new Result(null, e.reason, Collections.<LpdDiagnostic>emptyList());
		}
	}

	private String script() throws Refused {
		if (Lpd2Parser.isLpd2(source)) {
			throw refused(0, 0, "TranslateAlreadyLpd2");
		}
		if (source.trim().isEmpty()) {
			throw refused(0, 0, "TranslateEmpty");
		}
		LpdParser.Result parsed = LpdParser.parse(source);
		if (parsed.getScript() == null) {
			throw new Refused(parsed.getErrors().get(0));
		}
		pluginFunction(parsed.getScript().body);
		List<LpdDiagnostic> errors = LpdChecker.check(source, node, Collections.<String>emptySet());
		if (!errors.isEmpty()) {
			throw new Refused(errors.get(0));
		}
		try {
			((Compiler) Compiler.getInstance(node)).parse(source);
		} catch (Exception e) {
			throw refused(0, 0, "TranslateDoesNotCompile", String.valueOf(e.getMessage()));
		}
		Block body = body(parsed.getScript().body, new Place(null, null, null));
		String text;
		try {
			text = Lpd2Formatter.format(new Lpd2Tree.Script(0, 0, body));
		} catch (IllegalArgumentException e) { // a name that LPD 2 can't write
			throw refused(0, 0, "TranslateNotLpd2", e.getMessage());
		}
		errors = Lpd2Compiler.check(text, node).getErrors();
		if (!errors.isEmpty()) {
			throw refused(0, 0, "TranslateNotLpd2", errors.get(0).getMessage() + "\n\n" + text); // the message's line is one of this text
		}
		return text;
	}

	private Refused refused(int start, int end, String pattern, String... args) {
		return new Refused(LpdDiagnostic.at(source, Code.NOT_TRANSLATED, start, end, pattern, args));
	}

	private void warn(Code code, Node at, String pattern, String... args) {
		warnings.add(LpdDiagnostic.at(source, code, at.start, at.end, pattern, args));
	}

	/** A plug-in's function has no counterpart; found first, because the checker doesn't know the plug-ins' names. */
	private void pluginFunction(Body body) throws Refused {
		if (body instanceof LpdTree.Case) {
			for (LpdTree.Arm arm : ((LpdTree.Case) body).arms) {
				pluginFunction(arm.body);
			}
			pluginFunction(((LpdTree.Case) body).otherwise);
			return;
		}
		boolean isLet = body instanceof LpdTree.Let;
		for (LpdTree.Entry entry : isLet ? ((LpdTree.Let) body).entries : ((LpdTree.Row) body).entries) {
			pluginFunction(entry.value);
		}
		if (isLet) {
			pluginFunction(((LpdTree.Let) body).body);
		}
	}

	private void pluginFunction(Expression e) throws Refused {
		if (e instanceof Negate) {
			pluginFunction(((Negate) e).operand);
		} else if (e instanceof Binary) {
			pluginFunction(((Binary) e).left);
			pluginFunction(((Binary) e).right);
		} else if (e instanceof Call) {
			Call call = (Call) e;
			if (!Arrays.asList("min", "max", "uniform").contains(call.name.toLowerCase(Locale.ROOT))) {
				throw refused(call.start, call.end, "TranslateFunction", call.name);
			}
			for (Expression argument : call.args) {
				pluginFunction(argument);
			}
		}
	}

	// ---- distributions

	/** @param place where the body is, without definitions so far */
	private Block body(Body body, Place place) throws Refused {
		Body distribution;
		if (body instanceof LpdTree.Row) {
			entries(((LpdTree.Row) body).entries, place);
			distribution = row((LpdTree.Row) body, place);
		} else if (body instanceof LpdTree.Let) {
			entries(((LpdTree.Let) body).entries, place);
			distribution = cases(((LpdTree.Let) body).body, place);
		} else {
			distribution = cases((LpdTree.Case) body, place);
		}
		return new Block(0, 0, place.lets, distribution);
	}

	private Lpd2Tree.Case cases(LpdTree.Case cases, Place outer) throws Refused {
		List<Lpd2Tree.Arm> arms = new ArrayList<Lpd2Tree.Arm>();
		for (LpdTree.Arm arm : cases.arms) {
			List<Reading> readings = readings(arm.guard);
			Condition guard = guard(arm.guard, readings);
			arms.add(new Lpd2Tree.Arm(0, 0, guard, body(arm.body, new Place(outer, arm.guard, readings))));
		}
		return new Lpd2Tree.Case(0, 0, arms, body(cases.otherwise, new Place(outer, null, null)));
	}

	/** Defines the variables of a pair of brackets, and keeps the values of its states. */
	private void entries(List<LpdTree.Entry> entries, Place place) throws Refused {
		for (LpdTree.Entry entry : entries) {
			Expression value = expression(entry.value, place);
			String state = state(entry.name);
			if (state == null) {
				String name = define(entry.name, value, place);
				place.variables.put(entry.name, name); // from here on; what came before has the earlier value
			} else if (place.states.put(state, value) != null) {
				throw refused(entry.start, entry.end, "TranslateStateTwice", state);
			}
		}
	}

	/** @return the state of the node with this name, whatever the case, as the old compiler finds it; or null */
	private String state(String name) {
		for (String state : model.type.values) {
			if (state.equalsIgnoreCase(name)) {
				return state;
			}
		}
		return null;
	}

	private String define(String wanted, Expression value, Place place) {
		String name = unused(wanted, place);
		place.lets.add(new Lpd2Tree.Let(0, 0, name, value));
		values.put(name, value);
		return name;
	}

	/** @return the name, or the name with a number if it means something else in this place */
	private String unused(String wanted, Place place) {
		Set<String> taken = new HashSet<String>(reserved);
		for (Place each = place; each != null; each = each.outer) {
			for (Lpd2Tree.Let let : each.lets) {
				taken.add(let.name);
			}
		}
		String name = wanted;
		for (int i = 2; taken.contains(name); i++) {
			name = wanted + i;
		}
		return name;
	}

	private Body row(LpdTree.Row row, Place place) throws Refused {
		Map<String, Expression> declared = place.states;
		if (declared.size() == 1 && isNumber(form(declared.values().iterator().next()), 1)) {
			return new Lpd2Tree.Value(0, 0, new NameValue(0, 0, declared.keySet().iterator().next()));
		}
		Map<String, Double> sum = new TreeMap<String, Double>();
		boolean onlyUniform = true;
		for (LpdTree.Entry entry : row.entries) {
			onlyUniform &= state(entry.name) == null || isUniform(entry.value);
		}
		if (onlyUniform) { // also when the number of states changes with the knowledge base
			return new Lpd2Tree.Row(0, 0, false, Collections.singletonList(new Lpd2Tree.Entry(0, 0, null, null)));
		}
		for (LpdTree.Entry entry : row.entries) {
			if (model.type.entity != null && hasUniform(entry.value)) {
				throw refused(entry.start, entry.end, "TranslateUniform");
			}
		}
		List<Lpd2Tree.Entry> entries = new ArrayList<Lpd2Tree.Entry>();
		for (Map.Entry<String, Expression> each : declared.entrySet()) {
			entries.add(new Lpd2Tree.Entry(0, 0, each.getKey(), each.getValue()));
			add(sum, form(each.getValue()), 1);
		}
		boolean one = isNumber(sum, 1);
		boolean lessThanOne = isKnown(sum) && !one && number(sum) < 1;
		boolean rest = declared.size() < model.type.values.size() && !one && (!isKnown(sum) || lessThanOne);
		if (rest || model.type.entity != null && !one && (!isKnown(sum) || lessThanOne)) {
			entries.add(new Lpd2Tree.Entry(0, 0, null, null));
			rest = true;
		}
		return new Lpd2Tree.Row(0, 0, !one && !(rest && lessThanOne), entries);
	}

	private static boolean isUniform(Expression e) {
		return e instanceof Call && ((Call) e).name.equalsIgnoreCase("UNIFORM");
	}

	private static boolean hasUniform(Expression e) {
		if (e instanceof Negate) {
			return hasUniform(((Negate) e).operand);
		}
		if (e instanceof Binary) {
			return hasUniform(((Binary) e).left) || hasUniform(((Binary) e).right);
		}
		boolean found = isUniform(e);
		if (e instanceof Call) {
			for (Expression argument : ((Call) e).args) {
				found |= hasUniform(argument);
			}
		}
		return found;
	}

	// ---- what is known of a sum: each expression as a sum of numbers times the parts that aren't known; "" stands for 1

	private Map<String, Double> form(Expression e) {
		Map<String, Double> out = new TreeMap<String, Double>();
		if (e instanceof NumberLiteral) {
			out.put("", Double.valueOf(((NumberLiteral) e).text));
			return out;
		}
		if (e instanceof NameValue && values.containsKey(((NameValue) e).name)) {
			return form(values.get(((NameValue) e).name));
		}
		if (e instanceof Negate) {
			add(out, form(((Negate) e).operand), -1);
			return out;
		}
		if (e instanceof Binary) {
			char operator = ((Binary) e).operator;
			Map<String, Double> left = form(((Binary) e).left);
			Map<String, Double> right = form(((Binary) e).right);
			if (operator == '+' || operator == '-') {
				add(out, left, 1);
				add(out, right, operator == '+' ? 1 : -1);
				return out;
			}
			if (isKnown(right) && (operator == '*' || number(right) != 0)) {
				add(out, left, operator == '*' ? number(right) : 1 / number(right));
				return out;
			}
			if (isKnown(left) && operator == '*') {
				add(out, right, number(left));
				return out;
			}
		}
		out.put(Lpd2Formatter.format(e), 1.);
		return out;
	}

	private static void add(Map<String, Double> sum, Map<String, Double> form, double times) {
		for (Map.Entry<String, Double> each : form.entrySet()) {
			Double before = sum.get(each.getKey());
			double value = (before == null ? 0 : before) + times * each.getValue();
			if (Math.abs(value) < 1e-12) {
				sum.remove(each.getKey());
			} else {
				sum.put(each.getKey(), value);
			}
		}
	}

	private static boolean isKnown(Map<String, Double> form) {
		return form.isEmpty() || form.size() == 1 && form.containsKey("");
	}

	private static double number(Map<String, Double> known) {
		return known.isEmpty() ? 0 : known.get("");
	}

	private static boolean isNumber(Map<String, Double> form, double number) {
		return isKnown(form) && Math.abs(number(form) - number) <= Lpd2Checker.TOLERANCE;
	}

	// ---- expressions

	private Expression expression(Expression e, Place place) throws Refused {
		if (e instanceof NumberLiteral) {
			return e;
		}
		if (e instanceof TextLiteral) {
			throw refused(e.start, e.end, "TranslateText");
		}
		if (e instanceof Negate) {
			return new Negate(0, 0, expression(((Negate) e).operand, place));
		}
		if (e instanceof Binary) {
			Binary binary = (Binary) e;
			return new Binary(0, 0, binary.operator, expression(binary.left, place), expression(binary.right, place));
		}
		if (e instanceof Cardinality) {
			return cardinality((Cardinality) e, place);
		}
		if (e instanceof Call) {
			Call call = (Call) e;
			if (isUniform(call)) {
				return new Binary(0, 0, '/', number(1), number(Math.max(1, model.type.values.size())));
			}
			List<Argument> arguments = new ArrayList<Argument>();
			for (Expression argument : call.args) {
				arguments.add(new Argument(0, 0, null, expression(argument, place)));
			}
			return new Application(0, 0, call.name.toLowerCase(Locale.ROOT), arguments);
		}
		return new NameValue(0, 0, named(((NameValue) e).name, place));
	}

	private static NumberLiteral number(int n) {
		return new NumberLiteral(0, 0, String.valueOf(n));
	}

	/** @return the definition for a name of the old script: a variable or, if there is none, another state's value */
	private String named(String name, Place place) {
		for (Place each = place; each != null; each = each.outer) {
			if (each.variables.containsKey(name)) {
				return each.variables.get(name);
			}
		}
		String state = state(name); // the checker has found the name, so it is a state with a value
		Expression value = place.states.get(state);
		if (value instanceof NameValue) {
			return ((NameValue) value).name;
		}
		String defined = define("p_" + state, value, place);
		place.states.put(state, new NameValue(0, 0, defined));
		return defined;
	}

	/** The matches of the nearest {@code if} around it with these variables, or 0 if there is none. */
	private Expression cardinality(Cardinality e, Place place) throws Refused {
		if (e.varset.isEmpty()) {
			return new ParentCount(0, 0);
		}
		for (Place each = place; each != null; each = each.outer) {
			if (each.guard != null && String.join(".", each.guard.varset).equalsIgnoreCase(String.join(".", e.varset))) {
				if (each.count == null) {
					each.count = count(each, place);
				}
				return each.count;
			}
		}
		return number(0);
	}

	private Expression count(Place place, Place user) throws Refused {
		if (place.readings.size() == 1 && place.readings.get(0).variables.isEmpty()) {
			return number(1); // the condition is about one instance, and it holds here
		}
		Expression sum = null;
		for (Reading reading : place.readings) {
			Expression count = new Aggregated(0, 0, Aggregate.COUNT, set(reading, place.guard));
			sum = sum == null ? count : new Binary(0, 0, '+', sum, count);
		}
		if (sum == null) {
			return number(0);
		}
		String name = unused("n", user);
		place.lets.add(0, new Lpd2Tree.Let(0, 0, name, sum));
		values.remove(name); // not known
		return new NameValue(0, 0, name);
	}

	// ---- conditions

	/**
	 * Finds what each name of a condition can be, and combines them.
	 *
	 * @return an empty list if the condition never holds
	 */
	private List<Reading> readings(Quantified guard) throws Refused {
		List<Name> names = new ArrayList<Name>();
		names(guard.head, names);
		List<Map<Name, Meaning>> combined = new ArrayList<Map<Name, Meaning>>();
		combined.add(new IdentityHashMap<Name, Meaning>());
		for (Name name : names) {
			List<Meaning> meanings = meanings(name, guard.varset);
			if (meanings == null) {
				continue; // its comparison is false, and the rest decides
			}
			if (meanings.size() > 1 && several.add(name + texts(meanings).toString())) {
				warn(Code.SEVERAL_PARENTS, name, "TranslateSeveralParents", name.toString(), Lpd2Checker.listed(texts(meanings)));
			}
			List<Map<Name, Meaning>> next = new ArrayList<Map<Name, Meaning>>();
			for (Map<Name, Meaning> before : combined) {
				for (Meaning meaning : meanings) {
					Map<Name, Meaning> both = new IdentityHashMap<Name, Meaning>(before);
					both.put(name, meaning);
					next.add(both);
				}
			}
			if (next.size() > MOST_READINGS) {
				throw refused(guard.start, guard.end, "TranslateTooManyReadings");
			}
			combined = next;
		}
		List<Reading> out = new ArrayList<Reading>();
		boolean changes = false;
		for (Map<Name, Meaning> meanings : combined) {
			Set<String> variables = new LinkedHashSet<String>();
			for (Name name : names) { // in the order of the text
				if (meanings.containsKey(name)) {
					variables.addAll(meanings.get(name).arguments);
				}
			}
			variables.removeAll(model.arguments.keySet());
			out.add(new Reading(guard.head, new ArrayList<String>(variables), meanings));
			changes |= canChange(guard.head, meanings);
		}
		if (changes) {
			Set<String> parents = new LinkedHashSet<String>();
			for (Map<Name, Meaning> meanings : combined) {
				parents.addAll(parents(guard.head, meanings));
			}
			warn(Code.CAN_CHANGE, guard, "TranslateCanChange", Lpd2Checker.listed(parents));
		}
		return out;
	}

	private static List<String> texts(List<Meaning> meanings) {
		List<String> out = new ArrayList<String>();
		for (Meaning meaning : meanings) {
			out.add(meaning.toString());
		}
		return out;
	}

	/** Collects the names of parents and variables; a value on the right of a comparison is none. */
	private void names(Condition c, List<Name> out) {
		if (c instanceof Not) {
			names(((Not) c).operand, out);
		} else if (c instanceof Compare) {
			out.add(((Compare) c).left);
			if (!isValue((Compare) c)) {
				out.add(((Compare) c).right);
			}
		} else {
			for (Condition operand : operands(c)) {
				names(operand, out);
			}
		}
	}

	private static List<Condition> operands(Condition c) {
		return c instanceof And ? ((And) c).operands : ((Or) c).operands;
	}

	private boolean isValue(Compare c) {
		return LpdChecker.isValue(node, c.left.name, c.right.name);
	}

	/**
	 * @return what the name can be under an {@code if} with these variables: a parent counts if any one of its variables is among them, or
	 *         if it has none; null if no parent of this name does, which makes only the comparison false; an empty list if one does, but
	 *         not with the arguments written, which makes the whole condition false
	 */
	private List<Meaning> meanings(Name name, List<String> varset) {
		List<String> own = new ArrayList<String>();
		for (OrdinaryVariable variable : node.getOrdinaryVariableList()) {
			own.add(variable.getName());
		}
		List<Parent> named = new ArrayList<Parent>();
		for (Parent parent : model.parents) {
			boolean itself = parent.name.equals(model.name) && parent.arguments.equals(own); // the network has no such parent
			if (!itself && parent.name.equalsIgnoreCase(Lpd2Model.withoutPrefix(name.name))) {
				named.add(parent);
			}
		}
		List<Meaning> out = new ArrayList<Meaning>();
		if (named.isEmpty() && model.variables.containsKey(name.name)) {
			if (varset.contains(name.name)) {
				out.add(new Meaning(null, Collections.singletonList(name.name)));
			}
			return out;
		}
		boolean matches = false;
		Set<List<String>> seen = new HashSet<List<String>>();
		for (Parent parent : named) {
			if (parent.arguments.isEmpty() || !Collections.disjoint(parent.arguments, varset)) {
				matches = true;
				if ((name.args == null || name.args.containsAll(parent.arguments)) && seen.add(parent.arguments)) {
					out.add(new Meaning(parent, parent.arguments));
				}
			}
		}
		return matches ? out : null;
	}

	/**
	 * Whether the condition can give another answer in LPD 2 if no instance of a parent is in the network: only with a negation, or with
	 * an "or" between different parents. A negated name that matches no parent counts too: a node without parents always had the last
	 * "else".
	 */
	private boolean canChange(Condition c, Map<Name, Meaning> meanings) {
		if (c instanceof Not) {
			List<Name> names = new ArrayList<Name>();
			names(c, names);
			for (Name name : names) {
				Meaning meaning = meanings.get(name);
				if (meaning == null || meaning.parent != null) {
					return true;
				}
			}
			return false;
		}
		if (c instanceof Compare) {
			return false;
		}
		boolean changes = false;
		for (Condition operand : operands(c)) {
			changes |= canChange(operand, meanings) || c instanceof Or && !parents(operand, meanings).equals(parents(c, meanings));
		}
		return changes;
	}

	private Set<String> parents(Condition c, Map<Name, Meaning> meanings) {
		List<Name> names = new ArrayList<Name>();
		names(c, names);
		Set<String> out = new LinkedHashSet<String>();
		for (Name name : names) {
			Meaning meaning = meanings.get(name);
			if (meaning == null || meaning.parent != null) {
				out.add(meaning == null ? name.toString() : meaning.toString());
			}
		}
		return out;
	}

	/** {@code all} over nothing is false in the old language, so "any" stands before it: it holds if there is something and all of it does. */
	private Condition guard(Quantified guard, List<Reading> readings) throws Refused {
		if (readings.size() == 1 && readings.get(0).variables.isEmpty()) {
			return condition(readings.get(0), Collections.<String, String>emptyMap());
		}
		List<Condition> any = new ArrayList<Condition>();
		List<Condition> all = new ArrayList<Condition>();
		for (Reading reading : readings) {
			any.add(new Lpd2Tree.Quantified(0, 0, Aggregate.ANY, set(reading, guard)));
			if (guard.kind == LpdTree.Kind.ALL) {
				all.add(new Lpd2Tree.Quantified(0, 0, Aggregate.ALL, set(reading, guard)));
			}
		}
		if (any.isEmpty()) {
			return new Truth(0, 0, false);
		}
		Condition some = any.size() == 1 ? any.get(0) : new Or(0, 0, any);
		if (all.isEmpty()) {
			return some;
		}
		all.add(0, some);
		return new And(0, 0, all);
	}

	/** @return the instances of a reading; one without variables gets a variable that can only be the node's own entity */
	private Lpd2Tree.Set set(Reading reading, Quantified guard) throws Refused {
		List<Variable> variables = new ArrayList<Variable>();
		for (String name : reading.variables) {
			variables.add(new Variable(0, 0, name, null));
		}
		if (!variables.isEmpty()) {
			return new Lpd2Tree.Set(0, 0, variables, null, condition(reading, Collections.<String, String>emptyMap()));
		}
		for (Meaning meaning : reading.meanings.values()) {
			for (String own : meaning.arguments) {
				ValueType type = model.variables.get(own);
				if (type != null) {
					String name = "x";
					for (int i = 2; reserved.contains(name); i++) {
						name = "x" + i;
					}
					variables.add(new Variable(0, 0, name, type.entity));
					Condition where = new Lpd2Tree.Compare(0, 0, new NameValue(0, 0, name), Lpd2Tree.Comparison.EQUAL, new NameValue(0, 0, own));
					return new Lpd2Tree.Set(0, 0, variables, where, condition(reading, Collections.singletonMap(own, name)));
				}
			}
		}
		throw refused(guard.start, guard.end, "TranslateTooManyReadings");
	}

	private Condition condition(Reading reading, Map<String, String> renamed) {
		return condition(reading.condition, reading, renamed);
	}

	private Condition condition(Condition c, Reading reading, Map<String, String> renamed) {
		if (c instanceof Not) {
			return new Not(0, 0, condition(((Not) c).operand, reading, renamed));
		}
		if (c instanceof And || c instanceof Or) {
			List<Condition> operands = new ArrayList<Condition>();
			for (Condition operand : operands(c)) {
				operands.add(condition(operand, reading, renamed));
			}
			return c instanceof And ? new And(0, 0, operands) : new Or(0, 0, operands);
		}
		Compare compare = (Compare) c;
		Meaning left = reading.meanings.get(compare.left);
		if (left == null) {
			return new Truth(0, 0, false);
		}
		if (isValue(compare)) {
			if (compare.right.name.equals("true") && left.parent != null && left.parent.type.isBoolean()) {
				return new Holds(0, 0, (Application) operand(left, renamed));
			}
			return new Lpd2Tree.Compare(0, 0, operand(left, renamed), Lpd2Tree.Comparison.EQUAL, new NameValue(0, 0, compare.right.name));
		}
		Meaning right = reading.meanings.get(compare.right);
		return right == null ? new Truth(0, 0, false)
				: new Lpd2Tree.Compare(0, 0, operand(left, renamed), Lpd2Tree.Comparison.EQUAL, operand(right, renamed));
	}

	private static Expression operand(Meaning meaning, Map<String, String> renamed) {
		List<Argument> arguments = new ArrayList<Argument>();
		for (String argument : meaning.arguments) {
			String name = renamed.containsKey(argument) ? renamed.get(argument) : argument;
			if (meaning.parent == null) {
				return new NameValue(0, 0, name);
			}
			arguments.add(new Argument(0, 0, null, new NameValue(0, 0, name)));
		}
		return new Application(0, 0, meaning.parent.name, arguments);
	}
}
