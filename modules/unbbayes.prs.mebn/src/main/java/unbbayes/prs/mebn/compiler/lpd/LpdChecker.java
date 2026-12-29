package unbbayes.prs.mebn.compiler.lpd;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.TreeSet;

import unbbayes.io.mebn.SaverPrOwlIO;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MultiEntityNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic.Code;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.And;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Arm;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Binary;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Body;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Call;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Case;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Compare;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Condition;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Entry;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Expression;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Let;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Name;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NameValue;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Negate;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Not;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Or;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Row;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.TextLiteral;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/**
 * Looks up the names of an LPD script in its node's model (#2602) and lists all the errors, each with its place. It reads the
 * {@link LpdTree} and changes neither the tree nor the model.
 *
 * <p>It follows the lookups of {@link unbbayes.prs.mebn.compiler.Compiler}, which a test compares it with. In a condition, the names of
 * parents, variables and states are case-sensitive, and an error says so by naming the one that differs only in case. In an entry, a
 * state's name is not case-sensitive, and any other name is a variable of the script. A variable is known from its entry on, and inside
 * the {@code if}s nested after it.</p>
 *
 * <p>Three kinds of script that the compiler accepts are errors here:</p>
 * <ul>
 * <li>a name without a value in a {@code MIN} or {@code MAX} after an argument such as {@code CARDINALITY}, which fails later, when the
 * table is filled;</li>
 * <li>text in a {@code MIN} or {@code MAX} that only a variable gets, which can't give a number;</li>
 * <li>a name without a value as an argument of a plug-in's function: the function gets a null and can't tell which name it was.</li>
 * </ul>
 *
 * <p>{@link #warnings(String, ResidentNode)} finds what the compiler accepts but the author probably did not mean.</p>
 *
 * <p>It does not check values: that probabilities are not negative and add up to 1 depends on the evaluation.</p>
 */
public final class LpdChecker {

	/** how many names a message lists at most */
	private static final int LISTED = 10;

	/** The variables of the script that a place can use. The value says whether the variable holds text. */
	private static final class Scope {
		final Scope outer;
		final Map<String, Boolean> variables = new HashMap<String, Boolean>();
		/** the entry that gave each variable its value */
		final Map<String, Entry> entries = new HashMap<String, Entry>();
		/** the states given a probability so far, as written */
		final Set<String> states = new LinkedHashSet<String>();

		Scope(Scope outer) {
			this.outer = outer;
		}

		Boolean variable(String name) {
			Boolean text = variables.get(name);
			return text != null || outer == null ? text : outer.variable(name);
		}

		/** @return the entry of a variable that {@link #variable(String)} finds */
		Entry entry(String name) {
			return entries.containsKey(name) || outer == null ? entries.get(name) : outer.entry(name);
		}

		String similar(String name) {
			String found = ignoringCase(variables.keySet(), name);
			return found != null || outer == null ? found : outer.similar(name);
		}
	}

	private final String source;
	private final ResidentNode node;
	private final Collection<String> functions;
	private final MultiEntityBayesianNetwork mebn;
	private final List<LpdDiagnostic> errors = new ArrayList<LpdDiagnostic>();
	private final List<LpdDiagnostic> warnings = new ArrayList<LpdDiagnostic>();
	/** the errors that say that a number needs the new language */
	private final List<LpdDiagnostic> numbers = new ArrayList<LpdDiagnostic>();
	/** the variables that nothing has used so far */
	private final Set<Entry> unused = new LinkedHashSet<Entry>();
	/** the names after {@code any} or {@code all} that already have a warning: one place each is enough */
	private final Set<String> unknown = new LinkedHashSet<String>();
	/** the {@code any} or {@code all} of the condition that is being checked */
	private LpdTree.Quantified guard;
	/** the parents that already have a warning, each with the names after its {@code any} or {@code all} */
	private final Set<String> unmatched = new LinkedHashSet<String>();

	private LpdChecker(String source, ResidentNode node, Collection<String> functions) {
		this.source = source;
		this.functions = functions;
		this.node = node;
		this.mebn = node.getMFrag().getMultiEntityBayesianNetwork();
	}

	/**
	 * @param script    the script; null is the same as an empty one
	 * @param node      the node that has it, in its MFrag and model
	 * @param functions the names of the plug-ins' functions, in any case; those of the language itself are known
	 * @return the parser's errors or, if the script parses, those of its names; in the order of the text, and empty if there are none
	 */
	public static List<LpdDiagnostic> check(String script, ResidentNode node, Collection<String> functions) {
		LpdParser.Result parsed = LpdParser.parse(script);
		if (parsed.getScript() == null || parsed.getScript().body == null) {
			List<LpdDiagnostic> numbers = numbers(script, node);
			return numbers.isEmpty() ? parsed.getErrors() : numbers;
		}
		LpdChecker checker = new LpdChecker(script, node, functions);
		if (isNumber(node)) {
			checker.numbers(parsed.getScript().body, node.getName());
			return checker.numbers;
		}
		checker.body(parsed.getScript().body, null);
		return checker.errors;
	}

	/**
	 * This language has no name for a number, only for states (#2595). The compiler asks this before it reads a script, because the names that it
	 * can't find are false for it, without a message.
	 *
	 * @param script a script, also one that doesn't parse, such as {@code normal(30, 4)} or {@code if any st have ( Heat = 30 )}
	 * @param node   the node that has it, in its MFrag and model
	 * @return an error if the node is a number, or for each number that the script reads; the first one if it doesn't parse; else empty
	 */
	public static List<LpdDiagnostic> numbers(String script, ResidentNode node) {
		Set<String> names = new LinkedHashSet<String>();
		for (ResidentNode parent : node.getResidentNodeFatherList()) {
			if (parent != null && isNumber(parent)) {
				names.add(parent.getName());
			}
		}
		for (InputNode parent : node.getParentInputNodesList()) {
			ResidentNodePointer pointer = parent == null ? null : parent.getResidentNodePointer();
			if (pointer != null && pointer.getResidentNode() != null && isNumber(pointer.getResidentNode())) {
				names.add(pointer.getResidentNode().getName());
			}
		}
		if (script == null || names.isEmpty() && !isNumber(node)) {
			return Collections.emptyList();
		}
		LpdTree.Script tree = LpdParser.parse(script).getScript();
		if (tree == null || tree.body == null) {
			return numbersInText(script, node, names);
		}
		LpdChecker checker = new LpdChecker(script, node, Collections.<String>emptySet());
		if (isNumber(node)) {
			checker.numbers(tree.body, node.getName());
		} else {
			checker.body(tree.body, null);
		}
		return checker.numbers;
	}

	/** The same for a script without a tree: the text is all there is. A script with nothing in it is only missing. */
	private static List<LpdDiagnostic> numbersInText(String script, ResidentNode node, Set<String> names) {
		String name = isNumber(node) ? node.getName() : null;
		int start = script.length() - script.replaceAll("^\\s+", "").length(), end = script.length();
		if (start == end) {
			return Collections.emptyList();
		}
		if (name == null) {
			start = end;
			for (String each : names) {
				Matcher used = Pattern.compile("(?<![\\p{L}\\p{N}_])" + Pattern.quote(each) + "\\s*=").matcher(script);
				if (used.find() && used.start() < start) {
					name = each;
					start = used.start();
					end = start + each.length();
				}
			}
		}
		return name == null ? Collections.<LpdDiagnostic>emptyList()
				: Collections.singletonList(LpdDiagnostic.at(script, Code.NOT_BUILT_YET, start, end, "NumberNeedsLpd2", withoutPrefix(name)));
	}

	private static boolean isNumber(ResidentNode node) {
		return node.getNumber() != null || node.isNumberWithoutType();
	}

	private void numbers(LpdTree.Node at, String name) {
		numbers.add(LpdDiagnostic.at(source, Code.NOT_BUILT_YET, at.start, at.end, "NumberNeedsLpd2", withoutPrefix(name)));
	}

	/** @return whether the name is a parent that stands for a number, which has an error then */
	private boolean isNumber(Name name) {
		for (MultiEntityNode parent : parents(name.name)) {
			ResidentNode resident = parent instanceof InputNode ? ((InputNode) parent).getResidentNodePointer().getResidentNode() : (ResidentNode) parent;
			if (isNumber(resident)) {
				numbers(name, name.name);
				errors.add(numbers.get(numbers.size() - 1));
				return true;
			}
		}
		return false;
	}

	/**
	 * What the compiler accepts although it is probably a mistake: a variable that nothing uses, because {@code [ Hgih = .2 ]} gives a
	 * variable a value when the state {@code High} is misspelt, and the row's probabilities are then not the ones the author meant; a name
	 * after {@code any} or {@code all} that is not a variable of the MFrag; and a parent in the condition that has none of the variables
	 * after its {@code any} or {@code all}.
	 *
	 * @param script a script that the compiler accepts
	 * @param node   the node that has it, in its MFrag and model
	 * @return the warnings, in the order of the text; empty if there are none, or if the script doesn't parse
	 */
	public static List<LpdDiagnostic> warnings(String script, ResidentNode node) {
		LpdParser.Result parsed = LpdParser.parse(script);
		if (parsed.getScript() == null || parsed.getScript().body == null) {
			return Collections.emptyList();
		}
		LpdChecker checker = new LpdChecker(script, node, Collections.<String>emptySet());
		checker.body(parsed.getScript().body, null);
		for (Entry entry : checker.unused) {
			checker.warn(Code.UNUSED_VARIABLE, entry.start, entry.start + entry.name.length(), "UnusedVariable", entry.name, node.getName(),
					listed(checker.values(node.getName())));
		}
		Collections.sort(checker.warnings, new Comparator<LpdDiagnostic>() {
			@Override
			public int compare(LpdDiagnostic a, LpdDiagnostic b) {
				return Integer.compare(a.getStart(), b.getStart());
			}
		});
		return checker.warnings;
	}

	private void warn(Code code, int start, int end, String pattern, String... args) {
		warnings.add(LpdDiagnostic.at(source, code, start, end, pattern, args));
	}

	private void error(Code code, LpdTree.Node at, String pattern, String... args) {
		errors.add(LpdDiagnostic.at(source, code, at.start, at.end, pattern, args));
	}

	// ---- blocks

	private void body(Body body, Scope outer) {
		if (body instanceof Case) {
			Case c = (Case) body;
			for (Arm arm : c.arms) {
				varset(arm.guard);
				guard = arm.guard; // before the body: a nested "if" has a guard of its own
				condition(arm.guard.head);
				body(arm.body, outer);
			}
			body(c.otherwise, outer);
			return;
		}
		Scope scope = new Scope(outer);
		if (body instanceof Row) {
			entries(((Row) body).entries, scope, false);
			return;
		}
		Let let = (Let) body;
		// the compiler looks for states before an "if" only when a comma stands between them, so scripts without it must stay valid
		Entry last = let.entries.get(let.entries.size() - 1);
		entries(let.entries, scope, source.substring(last.end, let.body.start).indexOf(',') >= 0);
		body(let.body, scope);
	}

	/**
	 * Looks up the names after {@code any} or {@code all}. The tree has no place for each, so it is found in the text. A parent without
	 * arguments matches any name, so the names matter only when the condition reads a parent that has arguments.
	 */
	private void varset(LpdTree.Quantified guard) {
		if (!readsArguments(guard.head)) {
			return;
		}
		int from = guard.start + guard.kind.name().length();
		for (String name : guard.varset) {
			int start = source.indexOf(name, from);
			from = start + name.length();
			if (node.getMFrag().getOrdinaryVariableByName(name) == null && unknown.add(name)) {
				warn(Code.UNKNOWN_VARIABLE, start, from, "UnknownVariable", name, variables());
			}
		}
	}

	/** @return whether the condition reads a parent that has arguments */
	private boolean readsArguments(Condition c) {
		if (c instanceof Or || c instanceof And) {
			for (Condition operand : c instanceof Or ? ((Or) c).operands : ((And) c).operands) {
				if (readsArguments(operand)) {
					return true;
				}
			}
			return false;
		}
		if (c instanceof Not) {
			return readsArguments(((Not) c).operand);
		}
		return hasArguments(((Compare) c).left.name) || hasArguments(((Compare) c).right.name);
	}

	private boolean hasArguments(String parentName) {
		for (MultiEntityNode parent : parents(parentName)) {
			if (!parent.getOrdinaryVariablesInArgument().isEmpty()) {
				return true;
			}
		}
		return false;
	}

	private void entries(List<Entry> entries, Scope scope, boolean onlyVariables) {
		for (Entry entry : entries) {
			boolean state = node.getPossibleValueIndex(entry.name) >= 0;
			if (state && onlyVariables) {
				error(Code.STATE_BEFORE_IF, entry, "StateBeforeIf", entry.name);
			}
			if (state) {
				number(entry.value, scope);
				scope.states.add(entry.name);
			} else {
				scope.variables.put(entry.name, value(entry.value, scope));
				scope.entries.put(entry.name, entry);
				unused.add(entry);
			}
		}
	}

	// ---- expressions

	/** Checks an expression that must give a number. */
	private void number(Expression e, Scope scope) {
		if (value(e, scope)) {
			error(Code.NOT_A_NUMBER, e, "NotANumber", source.substring(e.start, e.end));
		}
	}

	/** Checks an expression. @return whether it gives text; false when a plug-in's function decides, or after an error */
	private boolean value(Expression e, Scope scope) {
		if (e instanceof TextLiteral) {
			return true;
		}
		if (e instanceof NameValue) {
			String name = ((NameValue) e).name;
			Boolean text = scope.variable(name);
			if (text != null) {
				unused.remove(scope.entry(name));
			}
			if (text == null && ignoringCase(scope.states, name) == null) {
				String similar = scope.similar(name);
				error(Code.UNDECLARED_VALUE, e, "UndeclaredValue", name, similar == null ? "" : didYouMean(similar));
			}
			return text != null && text;
		}
		if (e instanceof Negate) {
			number(((Negate) e).operand, scope);
		} else if (e instanceof Binary) {
			number(((Binary) e).left, scope);
			number(((Binary) e).right, scope);
		} else if (e instanceof Call) {
			call((Call) e, scope);
		}
		return false;
	}

	private void call(Call call, Scope scope) {
		boolean comparison = call.name.equalsIgnoreCase("MIN") || call.name.equalsIgnoreCase("MAX");
		if (!comparison && !call.name.equalsIgnoreCase("UNIFORM") && ignoringCase(functions, call.name) == null) {
			error(Code.UNKNOWN_FUNCTION, call, "UnknownFunction", call.name);
		}
		for (Expression arg : call.args) {
			if (comparison) {
				number(arg, scope);
			} else {
				value(arg, scope);
			}
		}
	}

	// ---- conditions

	private void condition(Condition c) {
		if (c instanceof Or) {
			for (Condition operand : ((Or) c).operands) {
				condition(operand);
			}
		} else if (c instanceof And) {
			for (Condition operand : ((And) c).operands) {
				condition(operand);
			}
		} else if (c instanceof Not) {
			condition(((Not) c).operand);
		} else {
			compare((Compare) c);
		}
	}

	private void compare(Compare c) {
		if (isNumber(c.left) || isNumber(c.right)) {
			return;
		}
		if (!isConditionant(c.left.name)) {
			error(Code.UNKNOWN_PARENT, c.left, "UnknownParent", c.left.name, node.getName(), hint(c.left.name, conditionants()));
			return; // what the right side can be depends on the left one
		}
		arguments(c.left);
		matched(c.left);
		Collection<String> values = values(c.left.name);
		if (values.contains(c.right.name)) {
			if (c.right.args != null) {
				error(Code.WRONG_ARGUMENTS, c.right, "NoArguments", c.right.name);
			}
		} else if (isConditionant(c.right.name)) {
			arguments(c.right);
			matched(c.right);
		} else {
			Set<String> candidates = new LinkedHashSet<String>(values);
			candidates.addAll(conditionants());
			String hint = hint(c.right.name, candidates);
			if (hint.isEmpty() && !values.isEmpty()) {
				hint = MessageFormat.format(LpdDiagnostic.text("ValuesAre"), listed(values));
			}
			error(Code.UNKNOWN_STATE, c.right, "UnknownState", c.right.name, c.left.name, hint);
		}
	}

	/**
	 * Warns about a parent that has arguments, but none of the variables after its {@code any} or {@code all}. For the
	 * compiler, a comparison with such a parent is always false. For a nested {@code if} it looks only at the variables of that
	 * {@code if}, not at those of the ones around it.
	 */
	private void matched(Name name) {
		for (String each : guard.varset) {
			if (node.getMFrag().getOrdinaryVariableByName(each) == null) {
				return; // it has a warning of its own, and is probably the missing variable, misspelt
			}
		}
		Set<String> missing = new LinkedHashSet<String>();
		for (MultiEntityNode parent : parents(name.name)) {
			List<String> variables = new ArrayList<String>();
			for (OrdinaryVariable variable : parent.getOrdinaryVariablesInArgument()) {
				if (variable != null) {
					variables.add(variable.getName());
				}
			}
			if (name.args != null && !name.args.containsAll(variables)) {
				continue; // the arguments written say that another parent with this name is meant
			}
			if (variables.isEmpty() || !Collections.disjoint(variables, guard.varset)) {
				return;
			}
			missing.addAll(variables);
		}
		if (missing.isEmpty() && node.getMFrag().getOrdinaryVariableByName(name.name) != null && !guard.varset.contains(name.name)) {
			missing.add(name.name); // a variable of the MFrag in a condition is matched like a parent that has it as its argument
		}
		if (!missing.isEmpty() && unmatched.add(name + " " + guard.varset)) {
			String pattern = missing.size() == 1 ? "UnmatchedParent" : "UnmatchedParentOneOf";
			warn(Code.UNMATCHED_PARENT, name.start, name.end, pattern, name.toString(), listed(missing),
					guard.kind == LpdTree.Kind.ANY ? "any" : "all");
		}
	}

	/** Checks that the arguments written, if any, are those of a parent with this name. */
	private void arguments(Name name) {
		if (name.args == null) {
			return;
		}
		Set<String> written = new LinkedHashSet<String>();
		for (MultiEntityNode parent : parents(name.name)) {
			List<OrdinaryVariable> variables = parent.getOrdinaryVariablesInArgument();
			List<String> names = new ArrayList<String>();
			for (OrdinaryVariable variable : variables) {
				names.add(variable == null ? "?" : variable.getName());
			}
			if (names.equals(name.args)) {
				return;
			}
			written.add(name.name + "(" + String.join(",", names) + ")");
		}
		if (written.isEmpty()) {
			error(Code.WRONG_ARGUMENTS, name, "NoArguments", name.name);
		} else {
			error(Code.WRONG_ARGUMENTS, name, "WrongArguments", name.toString(), listed(written));
		}
	}

	// ---- the model

	/** @return the parents with this name, both the residents of this MFrag and the inputs from others */
	private List<MultiEntityNode> parents(String name) {
		List<MultiEntityNode> out = new ArrayList<MultiEntityNode>();
		for (ResidentNode parent : node.getResidentNodeFatherList()) {
			if (parent != null && sameNode(parent.getName(), name)) {
				out.add(parent);
			}
		}
		for (InputNode parent : node.getParentInputNodesList()) {
			ResidentNodePointer pointer = parent == null ? null : parent.getResidentNodePointer();
			if (pointer != null && pointer.getResidentNode() != null && sameNode(pointer.getResidentNode().getName(), name)) {
				out.add(parent);
			}
		}
		return out;
	}

	/** @return whether a condition can be on this name: a parent, a node of a context, or an ordinary variable of the MFrag */
	private boolean isConditionant(String name) {
		Node found = mebn.getNode(name);
		if (found != null) {
			if (node.getParents().contains(found)) {
				return true;
			}
			for (String parent : nodesOfTheMFrag()) {
				if (sameNode(parent, found.getName())) {
					return true;
				}
			}
		}
		return node.getMFrag().getOrdinaryVariableByName(name) != null;
	}

	/** @return the names of the nodes that the inputs of this node and the simple contexts of its MFrag stand for */
	private List<String> nodesOfTheMFrag() {
		List<String> out = new ArrayList<String>();
		for (Node parent : node.getParents()) {
			if (parent instanceof InputNode) {
				Object of = ((InputNode) parent).getInputInstanceOf();
				if (of instanceof INode) {
					out.add(((INode) of).getName());
				} else if (of instanceof BuiltInRV) {
					out.add(((BuiltInRV) of).getName());
				}
			}
		}
		for (ContextNode context : node.getMFrag().getContextNodeList()) {
			if (context.getFormulaTree() != null && EnumSubType.NODE.equals(context.getFormulaTree().getSubTypeNode())
					&& context.getFormulaTree().getNodeVariable() instanceof ResidentNodePointer) {
				ResidentNode of = ((ResidentNodePointer) context.getFormulaTree().getNodeVariable()).getResidentNode();
				if (of != null) {
					out.add(of.getName());
				}
			}
		}
		return out;
	}

	/** @return every name that a condition of this node can be on, for the hints */
	private Set<String> conditionants() {
		Set<String> out = new LinkedHashSet<String>();
		for (ResidentNode parent : node.getResidentNodeFatherList()) {
			out.add(parent.getName());
		}
		out.addAll(nodesOfTheMFrag());
		for (OrdinaryVariable variable : node.getMFrag().getOrdinaryVariableList()) {
			out.add(variable.getName());
		}
		return out;
	}

	/** @return the ordinary variables of the MFrag, for a message */
	private String variables() {
		List<String> out = new ArrayList<String>();
		for (OrdinaryVariable variable : node.getMFrag().getOrdinaryVariableList()) {
			out.add(variable.getName());
		}
		return listed(out);
	}

	/** @return whether a condition of this node's table that has the conditionant on its left reads the name on its right as a value */
	static boolean isValue(ResidentNode node, String conditionant, String name) {
		return new LpdChecker("", node, new ArrayList<String>()).values(conditionant).contains(name);
	}

	/** @return the states of a node, or the entities of a variable's type */
	private Collection<String> values(String conditionant) {
		Set<String> out = new LinkedHashSet<String>();
		Node found = mebn.getNode(conditionant);
		if (found instanceof IResidentNode) {
			for (Entity value : ((IResidentNode) found).getPossibleValueListIncludingEntityInstances()) {
				out.add(value.getName());
			}
			return out;
		}
		OrdinaryVariable variable = node.getMFrag().getOrdinaryVariableByName(conditionant);
		ObjectEntity type = variable == null || variable.getValueType() == null ? null
				: mebn.getObjectEntityContainer().getObjectEntityByType(variable.getValueType());
		if (type != null) {
			out = new TreeSet<String>(); // the entities have no order of their own, and a message lists them
			for (ObjectEntityInstance instance : type.getInstanceList()) {
				out.add(instance.getInstanceName());
			}
		}
		return out;
	}

	/** Compares node names as the compiler does: without the MFrag's prefix, and ignoring case. */
	private static boolean sameNode(String a, String b) {
		return withoutPrefix(a).equalsIgnoreCase(withoutPrefix(b));
	}

	private static String withoutPrefix(String name) {
		String trimmed = name == null ? "" : name.trim();
		int at = trimmed.lastIndexOf(SaverPrOwlIO.SCOPE_SEPARATOR);
		return at < 0 ? trimmed : trimmed.substring(at + SaverPrOwlIO.SCOPE_SEPARATOR.length());
	}

	// ---- hints

	private static String ignoringCase(Collection<String> names, String name) {
		for (String candidate : names) {
			if (candidate.equalsIgnoreCase(name)) {
				return candidate;
			}
		}
		return null;
	}

	private static String hint(String name, Collection<String> candidates) {
		String similar = ignoringCase(candidates, name);
		return similar == null ? "" : didYouMean(similar);
	}

	private static String didYouMean(String name) {
		return MessageFormat.format(LpdDiagnostic.text("DidYouMean"), name);
	}

	private static String listed(Collection<String> names) {
		List<String> first = new ArrayList<String>(names);
		return first.size() <= LISTED ? String.join(", ", first) : String.join(", ", first.subList(0, LISTED)) + ", …";
	}
}
