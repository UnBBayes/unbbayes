package unbbayes.prs.mebn.compiler.lpd;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import unbbayes.prs.bn.numeric.NumericModelException.Reason;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Model.Parent;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Model.ValueType;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregate;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregated;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Application;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Argument;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Arm;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Bin;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Bins;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Block;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Case;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Cause;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Compare;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Comparison;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Entry;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Holds;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Let;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.ListLiteral;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Noisy;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Quantified;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Row;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Script;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Value;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Variable;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic.Code;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.And;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Binary;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Body;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Condition;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Expression;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NameValue;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Negate;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Node;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Not;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NumberLiteral;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Or;

/**
 * Checks an LPD 2 script against its node (#3163): names, types, distributions and the numbers that are known before a network is built.
 * It lists every error, each with its place, and changes neither the tree nor the model. The rules are those of
 * {@code docs/design/lpd2.md}, "The rules behind the syntax".
 *
 * <p>How it reads a name:</p>
 * <ul>
 * <li>{@code name(…)} is a parent, or else a function or a named distribution. A parent that has a function's name wins, with a
 * warning.</li>
 * <li>A name compared with a parent is first a state of that parent.</li>
 * <li>Any other name is a {@code let} or a variable. Outside a set, only the node's own arguments are variables: the others can stand for
 * several entities.</li>
 * <li>Names are case-sensitive. An error names the one that differs only in case.</li>
 * </ul>
 *
 * <p>A number that depends on a parent is not checked here, because it is only known when a network is built.</p>
 */
public final class Lpd2Checker {

	/** What {@link Lpd2Checker} found. */
	public static final class Result {
		private final Script script;
		private final List<LpdDiagnostic> errors;
		private final List<LpdDiagnostic> warnings;
		/** the names that are a value of what they are compared with, and not a let or a variable */
		final Set<Node> literals = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		/** for each parent as written, the ways in which the model writes the parents that it can be */
		final Map<Node, List<Parent>> parents = new IdentityHashMap<Node, List<Parent>>();
		/** the entities that the model doesn't have now, in the order of the check */
		final List<Missing> missing = new ArrayList<Missing>();
		/** the parts of the language that no version compiles yet, by where they are */
		final Map<Node, String> notBuilt = new LinkedHashMap<Node, String>();
		/** where the script names a variable: in a set, as an argument or as a value */
		final Map<Integer, String> variablePlaces = new TreeMap<Integer, String>();
		/** where the script names a parent */
		final Map<Integer, String> parentPlaces = new TreeMap<Integer, String>();
		/** the names of the definitions */
		final Set<String> lets = new LinkedHashSet<String>();
		/** the values that the script names, each with the parent it is compared with: "" for the node itself, null if that isn't clear */
		private final List<String[]> namedValues = new ArrayList<String[]>();

		Result(Script script, List<LpdDiagnostic> errors, List<LpdDiagnostic> warnings) {
			this.script = script;
			this.errors = sorted(errors);
			this.warnings = sorted(warnings);
		}

		/** @return the tree, or null if there are errors */
		public Script getScript() {
			return errors.isEmpty() ? script : null;
		}

		/** @return the tree, also if the checker has errors; null if the script doesn't parse */
		Script getTree() {
			return script;
		}

		/**
		 * @param parent the name of a parent, without its MFrag's prefix; null for the node that has the script
		 * @param value  a state or an entity
		 * @return whether the script gives the node this value, or compares the parent with it; also true if the script doesn't parse,
		 *         because then nobody can say
		 */
		public boolean names(String parent, String value) {
			boolean found = script == null;
			for (String[] each : namedValues) {
				found |= each[1].equals(value) && (each[0] == null ? parent != null : each[0].equals(parent == null ? "" : parent));
			}
			return found;
		}

		/** @return the parser's errors or, if the script parses, the checker's; in the order of the text */
		public List<LpdDiagnostic> getErrors() {
			return errors;
		}

		/** @return what is allowed but probably not meant; in the order of the text, and empty if the script doesn't parse */
		public List<LpdDiagnostic> getWarnings() {
			return warnings;
		}

		private static List<LpdDiagnostic> sorted(List<LpdDiagnostic> list) {
			List<LpdDiagnostic> out = new ArrayList<LpdDiagnostic>(list);
			Collections.sort(out, new Comparator<LpdDiagnostic>() {
				@Override
				public int compare(LpdDiagnostic a, LpdDiagnostic b) {
					return Integer.compare(a.getStart(), b.getStart());
				}
			});
			return Collections.unmodifiableList(out);
		}
	}

	/** An entity that the script names and the model doesn't have now. */
	static final class Missing {
		/** the name in a comparison, the entry of a row, or the branch that is the entity itself */
		final Node at;
		final String entity;
		final String type;
		/** the other side of the comparison; null if the script gives the entity a probability */
		final Expression comparedWith;

		Missing(Node at, String entity, String type, Expression comparedWith) {
			this.at = at;
			this.entity = entity;
			this.type = type;
			this.comparedWith = comparedWith;
		}
	}

	/** A {@code let} or a variable. */
	private static final class Item {
		/** null after an error in its definition, so that its uses give no second error */
		final ValueType type;
		/** null for a variable */
		final Let let;
		/** the value of a let, if it is known */
		final Double constant;
		/** whether it is one of the node's own arguments, which have one value in the whole script */
		boolean own;

		Item(ValueType type, Let let, Double constant) {
			this.type = type;
			this.let = let;
			this.constant = constant;
		}
	}

	private static final class Scope {
		final Scope outer;
		final Map<String, Item> items = new LinkedHashMap<String, Item>();

		Scope(Scope outer) {
			this.outer = outer;
		}

		Item find(String name) {
			Item item = items.get(name);
			return item != null || outer == null ? item : outer.find(name);
		}

		/** @return the names of the variables, and of the lets if they are wanted too */
		Set<String> names(boolean lets) {
			Set<String> out = outer == null ? new LinkedHashSet<String>() : outer.names(lets);
			for (Map.Entry<String, Item> each : items.entrySet()) {
				if (lets || each.getValue().let == null) {
					out.add(each.getKey());
				} else {
					out.remove(each.getKey());
				}
			}
			return out;
		}
	}

	/** how many names a message lists at most */
	private static final int LISTED = 10;
	/** how far from 1 the numbers of a row may add up */
	static final double TOLERANCE = 1e-6 + 1e-12;
	private static final List<String> FUNCTIONS = Collections.unmodifiableList(
			Arrays.asList("min", "max", "abs", "exp", "log", "sqrt", "logistic", "probit"));
	/** the named distributions, with their arguments */
	static final Map<String, List<String>> FAMILIES = new HashMap<String, List<String>>();
	static {
		FAMILIES.put("bernoulli", Arrays.asList("p"));
		FAMILIES.put("categorical", Arrays.asList("p"));
		FAMILIES.put("normal", Arrays.asList("mean", "sd"));
		FAMILIES.put("uniform", Arrays.asList("low", "high"));
		FAMILIES.put("truncate", Arrays.asList("d", "low", "high"));
	}

	private final String source;
	private final Lpd2Model model;
	private final boolean determined;
	private final List<LpdDiagnostic> errors = new ArrayList<LpdDiagnostic>();
	private final List<LpdDiagnostic> warnings = new ArrayList<LpdDiagnostic>();
	private final Set<Let> unused = new LinkedHashSet<Let>();
	private final Set<Node> literals = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
	private final Map<Node, List<Parent>> parentsOf = new IdentityHashMap<Node, List<Parent>>();
	private final List<Missing> missing = new ArrayList<Missing>();
	private final Map<Node, String> notBuilt = new LinkedHashMap<Node, String>();
	private final Map<Integer, String> variablePlaces = new HashMap<Integer, String>();
	private final Map<Integer, String> parentPlaces = new HashMap<Integer, String>();
	private final Set<String> lets = new LinkedHashSet<String>();
	private final List<String[]> namedValues = new ArrayList<String[]>();
	/** whether the place is in a cause of a noisy distribution, where "for" declares variables */
	private boolean inCause;

	private Lpd2Checker(String source, Lpd2Model model, boolean determined) {
		this.source = source;
		this.model = model;
		this.determined = determined;
	}

	/**
	 * @param script the script, with its {@code lpd2} marker
	 * @param node   the node that has it, in its MFrag and model
	 * @return the errors and warnings, or the tree
	 */
	public static Result check(String script, ResidentNode node) {
		return check(script, Lpd2Model.of(node), false);
	}

	/**
	 * @param script     the script, with its {@code lpd2} marker
	 * @param model      the node that has it
	 * @param determined whether the script stands after {@code =}, which fixes the value, and not after {@code ~}, which gives a
	 *                   distribution
	 * @return the errors and warnings, or the tree
	 */
	public static Result check(String script, Lpd2Model model, boolean determined) {
		Lpd2Parser.Result parsed = Lpd2Parser.parse(script);
		if (parsed.getScript() == null) {
			return new Result(null, parsed.getErrors(), Collections.<LpdDiagnostic>emptyList());
		}
		Lpd2Checker checker = new Lpd2Checker(script, model, determined);
		Scope scope = new Scope(null);
		for (Map.Entry<String, ValueType> argument : model.arguments.entrySet()) {
			Item item = new Item(argument.getValue(), null, null);
			item.own = true;
			scope.items.put(argument.getKey(), item);
		}
		checker.block(parsed.getScript().body, scope);
		for (Let let : checker.unused) {
			checker.warn(Code.UNUSED_VARIABLE, let, "UnusedLet", let.name);
		}
		if (checker.errors.isEmpty()) {
			checker.askCore(parsed.getScript());
		}
		Result result = new Result(parsed.getScript(), checker.errors, checker.warnings);
		result.literals.addAll(checker.literals);
		result.parents.putAll(checker.parentsOf);
		result.missing.addAll(checker.missing);
		result.notBuilt.putAll(checker.notBuilt);
		result.variablePlaces.putAll(checker.variablePlaces);
		result.parentPlaces.putAll(checker.parentPlaces);
		result.lets.addAll(checker.lets);
		result.namedValues.addAll(checker.namedValues);
		return result;
	}

	/** A script that belongs to a number, or reads one, must be one that the core can calculate, whatever is observed later (#2595). */
	private void askCore(Script script) {
		for (Lpd2CoreCheck.Refusal refusal : Lpd2CoreCheck.check(script, model, parentsOf)) {
			String type = model.type.number == null ? "" : model.type.number.getType().toString();
			Reason reason = refusal.reason.getReason();
			String at = text(refusal.at);
			if (refusal.equal) {
				error(Code.WRONG_TYPE, refusal.at, "RealIsNeverEqual", refusal.number);
			} else if (reason == Reason.VALUE_IN_BINS && refusal.number != null) {
				error(Code.NOT_A_NUMBER, refusal.at, "ValueInBins", refusal.number);
			} else if (reason == Reason.LIMIT_IN_BIN && refusal.number != null) {
				Object edge = refusal.reason.getAbout().get(1);
				error(Code.OUT_OF_RANGE, refusal.at, "LimitInBin", refusal.number, number((Double) edge));
			} else if (reason == Reason.ONE_VALUE) {
				error(Code.NOT_A_DISTRIBUTION, refusal.at, "OneValue", at, model.name);
			} else if (reason == Reason.FAR_AWAY) {
				error(Code.OUT_OF_RANGE, refusal.at, "FarAway", at);
			} else if (reason == Reason.BINS_OUTSIDE) {
				error(Code.OUT_OF_RANGE, refusal.at, "BinsOutside", model.name, type);
			} else if (refusal.together) {
				error(Code.OUT_OF_RANGE, refusal.at, "BinsDiffer", model.name);
			} else if (refusal.needsReal) {
				error(Code.WRONG_TYPE, refusal.at, "NeedsReal", at, model.name, type);
			} else if (refusal.leavesRange && at.startsWith("normal")) {
				NumericType range = model.type.number.getType();
				error(Code.OUT_OF_RANGE, refusal.at, "NormalLeavesRange", at, type,
						"truncate(" + at + ", " + end(range.getLow()) + ", " + end(range.getHigh()) + ")");
			} else if (refusal.leavesRange) {
				error(Code.OUT_OF_RANGE, refusal.at, "LeavesRange", at, type);
			} else {
				error(Code.OUT_OF_RANGE, refusal.at, "CoreRefuses", refusal.message());
			}
		}
	}

	/** @return the functions that give a number, in the order in which an editor offers them */
	public static List<String> getFunctions() {
		return FUNCTIONS;
	}

	/** @return the names of the distributions, such as {@code normal} */
	public static Set<String> getDistributions() {
		return Collections.unmodifiableSet(FAMILIES.keySet());
	}

	/** @return whether it is {@code inf} or {@code -inf}, which only a limit of {@code truncate} can be */
	static boolean isOpen(Expression limit) {
		Expression name = limit instanceof Negate ? ((Negate) limit).operand : limit;
		return name instanceof NameValue && ((NameValue) name).name.equals("inf");
	}

	private static double open(Expression limit) {
		return limit instanceof Negate ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
	}

	private static String end(double limit) {
		return Double.isInfinite(limit) ? limit < 0 ? "-inf" : "inf" : number(limit);
	}

	// ---- messages

	private LpdDiagnostic error(Code code, Node at, String pattern, String... args) {
		return error(code, at.start, at.end, pattern, null, args);
	}

	/** @param fix what to write instead of the text from start to end, or null */
	private LpdDiagnostic error(Code code, int start, int end, String pattern, String fix, String... args) {
		LpdDiagnostic error = LpdDiagnostic.at(source, code, start, end, pattern, args).withFix(fix);
		errors.add(error);
		return error;
	}

	private void warn(Code code, Node at, String pattern, String... args) {
		warnings.add(LpdDiagnostic.at(source, code, at.start, at.end, pattern, args));
	}

	/** Reports a name that is none of the candidates, with the one that differs only in case as the fix. */
	private void unknown(Code code, Node at, String name, String pattern, Collection<String> candidates, String otherwise) {
		String similar = null;
		for (String candidate : candidates) {
			similar = similar == null && candidate.equalsIgnoreCase(name) ? candidate : similar;
		}
		String hint = similar == null ? otherwise : MessageFormat.format(LpdDiagnostic.text("DidYouMean"), similar);
		error(code, at.start, endOfName(at), pattern, similar == null ? null : Lpd2Formatter.value(similar), name, model.name, hint);
	}

	/**
	 * Reports a name that is not an entity of a type. The entity may come later, with the knowledge base, so it is a warning; a name that
	 * is something else in the model is an error.
	 *
	 * @param at           where to report it, which starts with the name
	 * @param comparedWith the other side of the comparison; null if the script gives the entity a probability
	 * @return whether it is only missing
	 */
	private boolean missing(Node at, String name, ValueType type, Expression comparedWith) {
		String other = model.whatIs(name);
		if (other != null) {
			error(Code.UNKNOWN_STATE, at.start, endOfName(at), "NotAnEntityOf", null, name, type.entity, other);
			return false;
		}
		String similar = null;
		for (String each : type.values) {
			similar = similar == null && each.equalsIgnoreCase(name) ? each : similar;
		}
		String hint = similar == null ? "" : MessageFormat.format(LpdDiagnostic.text("DidYouMean"), similar);
		String[] args = { name, type.entity, hint, comparedWith == null ? "" : text(comparedWith) };
		warnings.add(LpdDiagnostic.at(source, Code.MISSING_ENTITY, at.start, endOfName(at),
				comparedWith == null ? "MissingEntityInRow" : "MissingEntityInCondition", args)
				.withFix(similar == null ? null : Lpd2Formatter.value(similar)));
		missing.add(new Missing(at, name, type.entity, comparedWith));
		return true;
	}

	private String text(Node node) {
		return source.substring(node.start, node.end);
	}

	/** @return the end of the name that the node starts with */
	private int endOfName(Node node) {
		if (source.charAt(node.start) == '`') {
			return source.indexOf('`', node.start + 1) + 1;
		}
		int end = node.start;
		while (end < node.end && (Character.isLetterOrDigit(source.charAt(end)) || source.charAt(end) == '_')) {
			end++;
		}
		return end;
	}

	static String listed(Collection<String> names) {
		List<String> all = new ArrayList<String>(names);
		return all.size() <= LISTED ? String.join(", ", all) : String.join(", ", all.subList(0, LISTED)) + ", …";
	}

	private static String valuesAre(ValueType type) {
		return type.values.isEmpty() ? "" : MessageFormat.format(LpdDiagnostic.text("ValuesAre"), listed(type.values));
	}

	private static String describe(ValueType type) {
		if (type.isNumber()) {
			return LpdDiagnostic.text("ANumberType");
		}
		return type.entity != null ? MessageFormat.format(LpdDiagnostic.text("AnEntityType"), type.entity)
				: MessageFormat.format(LpdDiagnostic.text("AStateType"), listed(type.values));
	}

	// ---- distributions

	private void block(Block block, Scope outer) {
		Scope scope = new Scope(outer);
		for (Let let : block.lets) {
			Item item = new Item(type(let.value, scope), let, constant(let.value, scope));
			if (scope.items.containsKey(let.name)) {
				error(Code.DUPLICATE_NAME, let, "DuplicateLet", let.name);
			}
			scope.items.put(let.name, item);
			lets.add(let.name);
			unused.add(let);
		}
		distribution(block.distribution, scope);
	}

	private void distribution(Body body, Scope scope) {
		if (body instanceof Case) {
			for (Arm arm : ((Case) body).arms) {
				condition(arm.guard, scope);
				block(arm.body, scope);
			}
			block(((Case) body).otherwise, scope);
			return;
		}
		if (body instanceof Value) {
			value(((Value) body).expression, scope);
			return;
		}
		boolean numeric = body instanceof Bins;
		if (determined) {
			notDetermined(body);
		} else if (numeric != model.type.isNumber()) {
			notADistribution(body);
		}
		if (numeric != model.type.isNumber()) {
			return; // its states or bins can't be those of the node
		}
		if (body instanceof Row) {
			row((Row) body, scope);
		} else if (body instanceof Noisy) {
			noisy((Noisy) body, scope);
		} else {
			bins((Bins) body, scope);
		}
	}

	private void notDetermined(Node at) {
		error(Code.NOT_DETERMINED, at, model.type.isNumber() ? "NotDeterminedNumber" : "NotDetermined", model.name);
	}

	private void notADistribution(Node at) {
		if (model.type.isNumber()) {
			error(Code.NOT_A_DISTRIBUTION, at, "NotANumericDistribution", model.name);
		} else {
			error(Code.NOT_A_DISTRIBUTION, at, "NotADistribution", model.name, listed(model.type.values));
		}
	}

	/** Checks a distribution that is written as an expression: a state, a named distribution or a formula. */
	private void value(Expression e, Scope scope) {
		if (!model.type.isNumber() && e instanceof NameValue) {
			String name = ((NameValue) e).name;
			namedValues.add(new String[] { "", name });
			if (model.type.entity != null && !model.type.values.contains(name)) {
				missing(e, name, model.type, null);
			} else if (!model.type.values.contains(name)) {
				unknown(Code.UNKNOWN_STATE, e, name, "UnknownStateOf", model.type.values, valuesAre(model.type));
			}
			return;
		}
		if (e instanceof Application && parents(((Application) e).name).isEmpty() && FAMILIES.containsKey(((Application) e).name)) {
			Application family = (Application) e;
			boolean discrete = family.name.equals("bernoulli") || family.name.equals("categorical");
			if (determined) {
				notDetermined(e);
			} else if (discrete == model.type.isNumber() || family.name.equals("bernoulli") && !model.type.isBoolean()) {
				notADistribution(e);
			}
			family(family, scope);
			return;
		}
		int before = errors.size();
		ValueType type = type(e, scope);
		if (errors.size() > before) {
			return;
		}
		if (model.type.number != null && type != null && type.isNumber() && !determined) {
			error(Code.NOT_A_DISTRIBUTION, e, "OneValue", text(e), model.name); // the core would say so too, but it needs a value first
		} else if (!model.type.isNumber() || !determined) {
			notADistribution(e);
		} else if (type != null && !type.isNumber()) {
			error(Code.NOT_A_NUMBER, e, "ANumberIsNeeded", text(e), describe(type));
		}
	}

	private void family(Application family, Scope scope) {
		List<String> names = FAMILIES.get(family.name);
		Map<String, Expression> values = new HashMap<String, Expression>();
		boolean fits = family.args.size() == names.size();
		for (int i = 0; i < family.args.size(); i++) {
			Argument arg = family.args.get(i);
			String name = arg.name != null ? arg.name : i < names.size() ? names.get(i) : "";
			fits &= names.contains(name) && values.put(name, arg.value) == null;
		}
		if (!fits) {
			error(Code.WRONG_ARGUMENTS, family, "WrittenAs", family.name, family.name + "(" + String.join(", ", names) + ")");
			return;
		}
		if (family.name.equals("categorical")) {
			categorical(values.get("p"), scope);
			return;
		}
		Expression inner = values.remove("d");
		if (inner != null) {
			String name = inner instanceof Application ? ((Application) inner).name : "";
			if (parents(name).isEmpty() && Arrays.asList("normal", "uniform", "truncate").contains(name)) {
				family((Application) inner, scope);
			} else {
				error(Code.NOT_A_DISTRIBUTION, inner, "NotANumericDistribution", model.name);
			}
		}
		for (Map.Entry<String, Expression> value : values.entrySet()) {
			if (inner == null || !isOpen(value.getValue())) {
				number(value.getValue(), scope);
			}
		}
		if (family.name.equals("bernoulli")) {
			probability(values.get("p"), scope);
		}
		Double sd = constant(values.get("sd"), scope);
		if (sd != null && !(sd > 0)) {
			error(Code.OUT_OF_RANGE, values.get("sd"), "NotPositive", text(values.get("sd")));
		}
		Double low = inner != null && isOpen(values.get("low")) ? (Double) open(values.get("low")) : constant(values.get("low"), scope);
		Double high = inner != null && isOpen(values.get("high")) ? (Double) open(values.get("high")) : constant(values.get("high"), scope);
		if (low != null && high != null && !(low < high)) {
			error(Code.OUT_OF_RANGE, family, "WrongLimits", end(low), end(high));
		}
	}

	private void categorical(Expression p, Scope scope) {
		boolean softmax = p instanceof Application && ((Application) p).name.equals("softmax") && parents("softmax").isEmpty()
				&& ((Application) p).args.size() == 1 && ((Application) p).args.get(0).name == null;
		Expression list = softmax ? ((Application) p).args.get(0).value : p;
		if (!(list instanceof ListLiteral)) {
			error(Code.WRONG_ARGUMENTS, p, "WrittenAs", softmax ? "softmax" : "categorical", softmax ? "softmax([a, b])" : "categorical([p, q])");
			return;
		}
		List<Expression> items = ((ListLiteral) list).items;
		for (Expression item : items) {
			number(item, scope);
			if (!softmax) {
				probability(item, scope);
			}
		}
		if (!model.type.isNumber() && items.size() != model.type.values.size()) {
			error(Code.WRONG_ARGUMENTS, list, "WrongListSize", String.valueOf(items.size()), model.name,
					String.valueOf(model.type.values.size()), listed(model.type.values));
		} else if (!softmax) {
			sum(list, items, false, scope);
		}
	}

	private void row(Row row, Scope scope) {
		Set<String> states = new LinkedHashSet<String>();
		List<Expression> values = new ArrayList<Expression>();
		boolean rest = false;
		for (Entry entry : row.entries) {
			String name = entry.isRest() ? "rest" : entry.state;
			if (entry.isRest() ? rest : !states.add(name)) {
				error(Code.DUPLICATE_NAME, entry.start, endOfName(entry), "DuplicateState", null, name);
			}
			if (entry.isRest()) {
				rest = true;
				continue;
			}
			namedValues.add(new String[] { "", name });
			if (model.type.entity != null && !model.type.values.contains(name)) {
				missing(entry, name, model.type, null);
			} else if (!model.type.values.contains(name)) {
				unknown(Code.UNKNOWN_STATE, entry, name, "UnknownStateOf", model.type.values, valuesAre(model.type));
			}
			number(entry.value, scope);
			values.add(entry.value);
			if (row.normalized) {
				notNegative(entry.value, scope);
			} else {
				probability(entry.value, scope);
			}
		}
		if (!row.normalized) {
			// with no entity of the type yet, the rest is all those that come with the evidence
			boolean entitiesToCome = model.type.entity != null && model.type.values.isEmpty();
			sum(row, values, rest && (entitiesToCome || !states.containsAll(model.type.values)), scope);
		} else if (!rest && total(values, scope, true) != null && total(values, scope, true) == 0) {
			error(Code.WRONG_SUM, row, "NothingToNormalize");
		}
	}

	private void noisy(Noisy noisy, Scope scope) {
		notBuilt.put(noisy, noisy.max ? "noisy_max" : "noisy_or");
		if (!noisy.max && !model.type.isBoolean()) {
			error(Code.NOT_A_DISTRIBUTION, noisy, "NoisyOrNeedsBoolean", model.name);
		}
		effect(noisy.max, noisy.leak, scope);
		for (Cause cause : noisy.causes) {
			Scope inside = new Scope(scope);
			inCause = true;
			variables(cause.variables, inside);
			if (cause.where != null) {
				condition(cause.where, inside);
			}
			condition(cause.guard, inside);
			effect(noisy.max, cause.effect, inside);
			inCause = false;
		}
	}

	/** Checks what a cause or the leak does: a row for noisy_max, a probability for noisy_or. */
	private void effect(boolean max, Node effect, Scope scope) {
		if (effect instanceof Row != max) {
			error(Code.NOT_A_DISTRIBUTION, effect, max ? "EffectIsARow" : "EffectIsAProbability");
		} else if (max) {
			row((Row) effect, scope);
		} else {
			number((Expression) effect, scope);
			probability((Expression) effect, scope);
		}
	}

	private void bins(Bins bins, Scope scope) {
		List<Expression> values = new ArrayList<Expression>();
		Double end = null;
		for (Bin bin : bins.bins) {
			double low = limit(bin.low);
			double high = limit(bin.high);
			if (!(low < high) || end != null && end != low) {
				error(Code.OUT_OF_RANGE, bin, "WrongBin", bin.low + ".." + bin.high);
			}
			end = high;
			number(bin.probability, scope);
			probability(bin.probability, scope);
			values.add(bin.probability);
		}
		sum(bins, values, false, scope);
	}

	static double limit(String text) {
		return Double.parseDouble(text.replace("inf", "Infinity"));
	}

	// ---- numbers that are known now

	/** Checks that the values can add up to 1, or to 1 at most if there is a rest. A value that isn't known yet counts as 0 or more. */
	private void sum(Node at, List<Expression> values, boolean rest, Scope scope) {
		Double all = total(values, scope, true);
		double known = total(values, scope, false);
		if (known > 1 + TOLERANCE) {
			error(Code.WRONG_SUM, at, all == null ? "SumTooLarge" : "WrongSum", number(known));
		} else if (all != null && !rest && all < 1 - TOLERANCE) {
			error(Code.WRONG_SUM, at, at instanceof Row ? "SumTooSmall" : "WrongSum", number(all));
		}
	}

	/** @return the sum of the known values; null if all have to be known and one isn't, or is negative and has its own error */
	private Double total(List<Expression> values, Scope scope, boolean needAll) {
		double sum = 0;
		for (Expression value : values) {
			Double constant = constant(value, scope);
			if (constant != null && constant >= 0) {
				sum += constant;
			} else if (needAll) {
				return null;
			}
		}
		return sum;
	}

	private void probability(Expression e, Scope scope) {
		Double p = constant(e, scope);
		if (p != null && !(p >= 0 && p <= 1 + TOLERANCE)) {
			error(Code.OUT_OF_RANGE, e, "NotAProbability", number(p));
		}
	}

	private void notNegative(Expression e, Scope scope) {
		Double p = constant(e, scope);
		if (p != null && !(p >= 0)) {
			error(Code.OUT_OF_RANGE, e, "Negative", number(p));
		}
	}

	/** @return a number for a message, without the digits that only rounding gives */
	static String number(double d) {
		String text = String.valueOf((float) d);
		return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
	}

	/** @return the value, or null if it depends on a parent or has an error */
	private Double constant(Expression e, Scope scope) {
		if (e instanceof NumberLiteral) {
			return Double.valueOf(((NumberLiteral) e).text);
		}
		if (e instanceof NameValue) {
			Item item = scope.find(((NameValue) e).name);
			return item == null ? null : item.constant;
		}
		if (e instanceof Negate) {
			Double value = constant(((Negate) e).operand, scope);
			return value == null ? null : -value;
		}
		if (e instanceof Binary) {
			Double a = constant(((Binary) e).left, scope);
			Double b = constant(((Binary) e).right, scope);
			if (a == null || b == null) {
				return null;
			}
			switch (((Binary) e).operator) {
			case '+':
				return a + b;
			case '-':
				return a - b;
			case '*':
				return a * b;
			default:
				return b == 0 ? null : (Double) (a / b);
			}
		}
		return null; // a function of constants is rare, and is checked with the values
	}

	// ---- expressions

	/** Checks an expression that must give a number. */
	private void number(Expression e, Scope scope) {
		ValueType type = type(e, scope);
		if (type != null && !type.isNumber()) {
			error(Code.NOT_A_NUMBER, e, "ANumberIsNeeded", text(e), describe(type));
		}
	}

	/** Checks an expression. @return what it gives, or null after an error */
	private ValueType type(Expression e, Scope scope) {
		if (e instanceof NameValue) {
			String name = ((NameValue) e).name;
			Item item = use(name, scope);
			if (item == null) {
				unresolved(e, name, scope, true);
			}
			variable(e, name, item);
			return item == null ? null : item.type;
		}
		if (e instanceof Application) {
			return application((Application) e, scope);
		}
		if (e instanceof Aggregated) {
			return aggregated((Aggregated) e, scope);
		}
		if (e instanceof Negate) {
			number(((Negate) e).operand, scope);
		} else if (e instanceof Binary) {
			number(((Binary) e).left, scope);
			number(((Binary) e).right, scope);
			Double divisor = ((Binary) e).operator == '/' ? constant(((Binary) e).right, scope) : null;
			if (divisor != null && divisor == 0) {
				error(Code.OUT_OF_RANGE, e, "DivisionByZero");
			}
		}
		return ValueType.NUMBER;
	}

	/** Notes where a name is, if it is a variable. */
	private void variable(Node at, String name, Item item) {
		if (item != null && item.let == null) {
			variablePlaces.put(placeOf(at), name);
		}
	}

	/** @return where the name that the node starts with is in the text, without its back-quote */
	private int placeOf(Node at) {
		return source.charAt(at.start) == '`' ? at.start + 1 : at.start;
	}

	private Item use(String name, Scope scope) {
		Item item = scope.find(name);
		if (item != null && item.let != null) {
			unused.remove(item.let);
		}
		return item;
	}

	/** Reports a name that is neither a let nor a variable here, and says what it probably should be. */
	private void unresolved(Node at, String name, Scope scope, boolean number) {
		List<Parent> parents = parents(name);
		if (!parents.isEmpty()) {
			error(Code.WRONG_ARGUMENTS, at.start, at.end, "ParentNeedsArguments", parents.size() == 1 ? parents.get(0).toString() : null, name,
					forms(parents));
		} else if (model.variables.containsKey(name)) {
			unbound(at, name);
		} else if (number) {
			unknown(Code.UNDECLARED_VALUE, at, name, "UndeclaredName", scope.names(true), "");
		} else {
			Set<String> candidates = scope.names(true);
			for (Parent parent : model.parents) {
				candidates.add(parent.name);
			}
			unknown(Code.UNKNOWN_PARENT, at, name, "UnknownParent", candidates, "");
		}
	}

	private void unbound(Node at, String name) {
		error(Code.UNBOUND_VARIABLE, at, inCause ? "VariableOutsideFor" : "VariableOutsideSet", name);
	}

	private ValueType application(Application a, Scope scope) {
		if (!parents(a.name).isEmpty()) {
			if (FUNCTIONS.contains(a.name) || FAMILIES.containsKey(a.name) || a.name.equals("softmax")) {
				warn(Code.SHADOWED_FUNCTION, a, "ShadowedFunction", a.name);
			}
			return parent(a, scope);
		}
		if (!FUNCTIONS.contains(a.name)) {
			if (FAMILIES.containsKey(a.name)) {
				error(Code.DISTRIBUTION_IN_FORMULA, a, "DistributionAsNumber", a.name);
			} else if (a.name.equals("softmax")) {
				error(Code.WRONG_ARGUMENTS, a, "WrittenAs", a.name, "categorical(softmax([a, b]))");
			} else {
				unknownParentOrFunction(a);
			}
			return null;
		}
		boolean several = a.name.equals("min") || a.name.equals("max");
		if (several ? a.args.size() < 2 : a.args.size() != 1) {
			error(Code.WRONG_ARGUMENTS, a, "WrittenAs", a.name, a.name + (several ? "(a, b)" : "(a)"));
		}
		for (Argument arg : a.args) {
			number(arg.value, scope);
		}
		return ValueType.NUMBER;
	}

	private void unknownParentOrFunction(Application a) {
		Set<String> candidates = new LinkedHashSet<String>();
		for (Parent parent : model.parents) {
			candidates.add(parent.name);
		}
		candidates.addAll(FUNCTIONS);
		boolean names = true;
		for (Argument arg : a.args) {
			names &= arg.value instanceof NameValue;
		}
		unknown(names ? Code.UNKNOWN_PARENT : Code.UNKNOWN_FUNCTION, a, a.name, "UnknownParentOrFunction", candidates,
				model.parents.isEmpty() ? "" : MessageFormat.format(LpdDiagnostic.text("ParentsAre"), forms(model.parents)));
	}

	private ValueType aggregated(Aggregated a, Scope scope) {
		Scope inside = members(a.set, scope);
		if (a.kind == Aggregate.COUNT) {
			if (a.set.head != null) {
				condition((Condition) a.set.head, inside);
			}
			return ValueType.NUMBER;
		}
		if (a.kind == Aggregate.MODE) {
			notBuilt.put(a, a.kind.word());
		}
		if (a.set.head == null) {
			error(Code.NOT_A_NUMBER, a, "AggregateNeedsValue", a.kind.word());
			return a.kind == Aggregate.MODE ? null : ValueType.NUMBER;
		}
		if (a.kind == Aggregate.MODE) {
			return type((Expression) a.set.head, inside);
		}
		number((Expression) a.set.head, inside);
		return ValueType.NUMBER;
	}

	// ---- parents and sets

	private List<Parent> parents(String name) {
		List<Parent> out = new ArrayList<Parent>();
		for (Parent parent : model.parents) {
			if (parent.name.equals(name)) {
				out.add(parent);
			}
		}
		return out;
	}

	private static String forms(List<Parent> parents) {
		Set<String> out = new LinkedHashSet<String>();
		for (Parent parent : parents) {
			out.add(parent.toString());
		}
		return listed(out);
	}

	/** Checks the arguments of a parent. @return the parent's type; the parent exists */
	private ValueType parent(Application a, Scope scope) {
		List<Parent> parents = parents(a.name);
		List<Item> written = new ArrayList<Item>();
		parentPlaces.put(placeOf(a), a.name);
		boolean known = true;
		boolean names = true;
		for (Argument arg : a.args) {
			names &= arg.name == null && arg.value instanceof NameValue;
		}
		for (int i = 0; names && i < a.args.size(); i++) {
			String name = ((NameValue) a.args.get(i).value).name;
			Item item = use(name, scope);
			variable(a.args.get(i), name, item);
			if (item == null || item.let != null) {
				known = false;
				wrongInstance(a.args.get(i), name, item, parents, scope);
			}
			written.add(item);
		}
		if (names && !known) {
			return parents.get(0).type;
		}
		List<Parent> fitting = new ArrayList<Parent>();
		List<Parent> same = new ArrayList<Parent>(); // written as the model writes it
		for (Parent parent : parents) {
			if (names && fits(a, written, parent.arguments)) {
				fitting.add(parent);
				if (parent.arguments.equals(namesOf(a))) {
					same.add(parent);
				}
			}
		}
		if (!fitting.isEmpty()) {
			parentsOf.put(a, same.isEmpty() ? fitting : same);
			return (same.isEmpty() ? fitting : same).get(0).type;
		}
		error(Code.WRONG_ARGUMENTS, a.start, a.end, "WrongParentArguments", null, text(a), forms(parents));
		return parents.get(0).type;
	}

	/** @return the arguments of a parent, which are names */
	static List<String> namesOf(Application a) {
		List<String> names = new ArrayList<String>();
		for (Argument arg : a.args) {
			names.add(((NameValue) arg.value).name);
		}
		return names;
	}

	/**
	 * @return whether the arguments can be those of a parent in the network: each has the type that is declared, and where the parent has
	 *         one of the node's own arguments, no other own argument is written, because that is another instance
	 */
	private boolean fits(Application a, List<Item> written, List<String> declared) {
		if (written.size() != declared.size()) {
			return false;
		}
		for (int i = 0; i < written.size(); i++) {
			ValueType type = model.variables.get(declared.get(i));
			if (written.get(i).type != null && type != null && !written.get(i).type.canEqual(type)) {
				return false;
			}
			if (written.get(i).own && model.arguments.containsKey(declared.get(i))
					&& !declared.get(i).equals(((NameValue) a.args.get(i).value).name)) {
				return false;
			}
		}
		return true;
	}

	/** Reports an argument of a parent that is not a variable here: a wrong instance name. */
	private void wrongInstance(Argument at, String name, Item item, List<Parent> parents, Scope scope) {
		if (item != null) {
			error(Code.UNKNOWN_VARIABLE, at, "LetAsArgument", name);
			return;
		}
		if (model.variables.containsKey(name)) {
			unbound(at, name);
			return;
		}
		for (ValueType type : model.entityTypes.values()) {
			if (type.values.contains(name)) {
				error(Code.UNKNOWN_VARIABLE, at, "EntityAsArgument", name);
				return;
			}
		}
		unknown(Code.UNKNOWN_VARIABLE, at, name, "UnknownInstance", scope.names(false),
				MessageFormat.format(LpdDiagnostic.text("ParentIsWritten"), forms(parents)));
	}

	private Scope members(Lpd2Tree.Set set, Scope scope) {
		Scope inside = new Scope(scope);
		variables(set.variables, inside);
		if (set.where != null) {
			condition(set.where, inside);
		}
		return inside;
	}

	private void variables(List<Variable> variables, Scope inside) {
		for (Variable variable : variables) {
			ValueType type = model.variables.get(variable.name);
			variablePlaces.put(placeOf(variable), variable.name);
			if (variable.type != null) {
				type = model.entityTypes.get(variable.type);
				if (type == null) {
					unknownType(variable);
				}
			} else if (!model.variables.containsKey(variable.name)) {
				unknown(Code.UNKNOWN_VARIABLE, variable, variable.name, "UnknownSetVariable", model.variables.keySet(),
						model.variables.isEmpty() ? "" : MessageFormat.format(LpdDiagnostic.text("VariablesAre"), listed(model.variables.keySet())));
			} else if (!model.parents.isEmpty() && model.parents.stream().noneMatch(parent -> parent.arguments.contains(variable.name))) {
				warn(Code.EMPTY_SET, variable, "NoParentHasVariable", variable.name);
			}
			if (inside.items.put(variable.name, new Item(type, null, null)) != null) {
				error(Code.DUPLICATE_NAME, variable, "DuplicateVariable", variable.name);
			}
		}
	}

	private void unknownType(Variable variable) {
		String similar = null;
		for (String each : model.entityTypes.keySet()) {
			similar = each.equalsIgnoreCase(variable.type) ? each : similar;
		}
		String hint = similar != null ? MessageFormat.format(LpdDiagnostic.text("DidYouMean"), similar)
				: model.entityTypes.isEmpty() ? "" : MessageFormat.format(LpdDiagnostic.text("TypesAre"), listed(model.entityTypes.keySet()));
		int length = source.charAt(variable.end - 1) == '`' ? variable.type.length() + 2 : variable.type.length();
		error(Code.UNKNOWN_TYPE, variable.end - length, variable.end, "UnknownType", similar == null ? null : Lpd2Formatter.name(similar),
				variable.type, hint);
	}

	// ---- conditions

	private void condition(Condition c, Scope scope) {
		if (c instanceof Or) {
			for (Condition operand : ((Or) c).operands) {
				condition(operand, scope);
			}
		} else if (c instanceof And) {
			for (Condition operand : ((And) c).operands) {
				condition(operand, scope);
			}
		} else if (c instanceof Not) {
			condition(((Not) c).operand, scope);
		} else if (c instanceof Quantified) {
			Scope inside = members(((Quantified) c).set, scope);
			if (((Quantified) c).set.head != null) {
				condition((Condition) ((Quantified) c).set.head, inside);
			}
		} else if (c instanceof Compare) {
			compare((Compare) c, scope);
		} else if (c instanceof Holds) {
			Application parent = ((Holds) c).parent;
			if (parents(parent.name).isEmpty()) {
				unknownParentOrFunction(parent);
				return;
			}
			ValueType type = application(parent, scope);
			if (type != null && !type.isBoolean()) {
				error(Code.NOT_BOOLEAN, parent, "NotBoolean", text(parent), type.values.isEmpty() ? "…" : Lpd2Formatter.value(type.values.get(0)));
			}
		}
	}

	private void compare(Compare c, Scope scope) {
		boolean leftBare = c.left instanceof NameValue;
		boolean rightBare = c.right instanceof NameValue;
		ValueType left = leftBare ? null : type(c.left, scope);
		ValueType right = rightBare ? null : type(c.right, scope);
		if (!leftBare && left == null || !rightBare && right == null) {
			return; // it has an error, and what the other side can be depends on it
		}
		// a name compared with a parent is a state of that parent, whatever else has the same name
		if (leftBare && !isValue(right, c.left)) {
			Item item = use(((NameValue) c.left).name, scope);
			variable(c.left, ((NameValue) c.left).name, item);
			left = item == null ? null : item.type;
			if (item != null && left == null) {
				return;
			}
		} else if (leftBare) {
			left = right;
			literal(c.left, c.right);
		}
		if (rightBare && !isValue(leftBare ? null : left, c.right)) {
			Item item = use(((NameValue) c.right).name, scope);
			variable(c.right, ((NameValue) c.right).name, item);
			right = item == null ? null : item.type;
			if (item != null && right == null) {
				return;
			}
		} else if (rightBare) {
			right = left;
			literal(c.right, c.left);
		}
		if (left == null && right == null) {
			unresolved(c.left, ((NameValue) c.left).name, scope, false);
			return;
		}
		if (left == null) {
			left = literal((NameValue) c.left, right, c.right, scope);
		} else if (right == null) {
			right = literal((NameValue) c.right, left, c.left, scope);
		}
		if (left == null || right == null) {
			return;
		}
		if (!left.canEqual(right)) {
			differentTypes(c, left, right);
		} else if (!left.isNumber() && c.op != Comparison.EQUAL && c.op != Comparison.NOT_EQUAL) {
			error(Code.WRONG_TYPE, c, "OrderNeedsNumbers", c.op.symbol, describe(left));
		}
	}

	/** Notes a name that is a value of the other side. */
	private void literal(Expression name, Expression otherSide) {
		literals.add(name);
		namedValues.add(new String[] { otherSide instanceof Application ? ((Application) otherSide).name : null, ((NameValue) name).name });
	}

	private static boolean isValue(ValueType type, Expression name) {
		return type != null && type.values.contains(((NameValue) name).name);
	}

	/** Reads a name that is not a let or a variable as a value of the other side. @return the other side's type, or null after an error */
	private ValueType literal(NameValue name, ValueType other, Expression otherSide, Scope scope) {
		if (other.values.contains(name.name)) {
			literal(name, otherSide);
			return other;
		}
		if (other.isNumber() || !parents(name.name).isEmpty() || model.variables.containsKey(name.name)) {
			unresolved(name, name.name, scope, true);
		} else if (other.entity != null) {
			if (missing(name, name.name, other, otherSide)) {
				literal(name, otherSide);
				return other;
			}
		} else {
			String similar = null;
			for (String value : other.values) {
				similar = value.equalsIgnoreCase(name.name) ? value : similar;
			}
			error(Code.UNKNOWN_STATE, name.start, name.end, "UnknownValueOf", similar == null ? null : Lpd2Formatter.value(similar), name.name,
					text(otherSide), similar == null ? valuesAre(other) : MessageFormat.format(LpdDiagnostic.text("DidYouMean"), similar));
		}
		return null;
	}

	private void differentTypes(Compare c, ValueType left, ValueType right) {
		Expression number = left.isNumber() ? c.left : c.right;
		ValueType states = left.isNumber() ? right : left;
		if (number instanceof NumberLiteral && states.values.contains(text(number))) {
			String quoted = "`" + text(number) + "`";
			error(Code.WRONG_TYPE, number.start, number.end, "StateNeedsQuotes", quoted, text(number), quoted);
		} else {
			error(Code.WRONG_TYPE, c, "DifferentTypes", text(c.left), describe(left), text(c.right), describe(right));
		}
	}
}
