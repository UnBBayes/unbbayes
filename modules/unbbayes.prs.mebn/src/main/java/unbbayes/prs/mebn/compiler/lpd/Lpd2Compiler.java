package unbbayes.prs.mebn.compiler.lpd;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;

import org.apache.commons.math3.special.Erf;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Checker.Missing;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Model.Parent;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Model.ValueType;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregate;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregated;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Application;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Argument;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Arm;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Block;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Case;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Compare;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Comparison;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Entry;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Holds;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Let;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.ParentCount;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Quantified;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Row;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Truth;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Value;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Variable;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic.Code;
import unbbayes.prs.mebn.compiler.lpd.LpdTableWarning.Kind;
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
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.exception.ScriptException;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBNNode;
import unbbayes.prs.mebn.ssbn.exception.QueryCancelledException;

/**
 * Fills the table of a node in a network from an LPD 2 script (#2594), as {@code docs/design/lpd2.md} describes it.
 *
 * <p>The parents of the node are the same in every column of its table, and only their states change. So the script is first made
 * ground, once: each set becomes the list of its instances and each parent becomes its place among the node's parents. Then each column
 * only looks up states.</p>
 *
 * <p>A part that needs a parent which isn't in the network is an error only when a column gets there, so it becomes a part that raises
 * the error.</p>
 */
public final class Lpd2Compiler {

	/** One column of the table: a state for each parent. */
	private final class Column {
		/** its number, from 0 */
		int number;
		/** for each parent, which of its states */
		final int[] states = new int[parents.size()];
	}

	private interface Num {
		double at(Column column);
	}

	/** Gives a state or an entity. */
	private interface Name {
		String at(Column column);
	}

	private interface Test {
		boolean at(Column column);
	}

	/** Puts the probability of each state of the node in an array. */
	private interface Distribution {
		void fill(Column column, double[] out);
	}

	/** Leaves the evaluation; the message is for the user. */
	private static final class Stop extends RuntimeException {
		private static final long serialVersionUID = 1L;

		Stop(String message) {
			super(message);
		}
	}

	/** What the names mean in one place: a String is the entity of a variable; a {@link Num} or a {@link Name} is a definition. */
	private static final class Scope {
		final Scope outer;
		final Map<String, Object> items = new HashMap<String, Object>();

		Scope(Scope outer) {
			this.outer = outer;
		}

		Object find(String name) {
			Object item = items.get(name);
			return item != null || outer == null ? item : outer.find(name);
		}
	}

	/** A parent in the network. */
	private static final class GroundParent {
		final String name;
		final ResidentNode resident;
		final String[] states;
		/** the ways in which the MFrag names its arguments; more than one if it is the parent through several input nodes */
		final List<List<OVInstance>> namings;

		GroundParent(String name, ResidentNode resident, String[] states, List<List<OVInstance>> namings) {
			this.name = name;
			this.resident = resident;
			this.states = states;
			this.namings = namings;
		}
	}

	/** how many columns are filled before the stop signal is asked again */
	private static final int COLUMNS_BETWEEN_CHECKS = 1024;

	/** a condition that no column fulfils, because one of its sets has nothing */
	private static final Test NEVER = column -> false;

	private final String source;
	private final Lpd2Checker.Result script;
	private final Lpd2Model model;
	private final SSBNNode node;
	private final String[] states;
	/** the entities of the model by their names, whatever the case: the engine takes st1 and ST1 as one entity (LiteralEntityInstance) */
	private final Map<String, String> spellings = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
	private final Set<String> knownEntities = new HashSet<String>();
	private final List<GroundParent> parents = new ArrayList<GroundParent>();
	private final Set<LpdTableWarning> warnings = new LinkedHashSet<LpdTableWarning>();

	private Lpd2Compiler(String source, Lpd2Checker.Result script, SSBNNode node) {
		this.source = source;
		this.script = script;
		this.node = node;
		this.model = Lpd2Model.of(node.getResident());
		for (ValueType type : model.entityTypes.values()) {
			for (String entity : type.values) {
				knownEntities.add(entity);
				spellings.putIfAbsent(entity, entity);
			}
		}
		this.states = names(node.getActualValues());
		for (SSBNNode parent : node.getParents()) {
			String name = LpdRename.inTables(parent.getResident().getName());
			parents.add(new GroundParent(name, parent.getResident(), names(parent.getActualValues()), namings(parent, name)));
		}
	}

	/**
	 * @param script the script, with its {@code lpd2} marker
	 * @param node   the node that has it
	 * @return what {@link Lpd2Checker} finds, with an error for each part of the language that can't be compiled yet
	 */
	public static Lpd2Checker.Result check(String script, ResidentNode node) {
		Lpd2Checker.Result found = Lpd2Checker.check(script, node);
		if (found.notBuilt.isEmpty()) {
			return found;
		}
		List<LpdDiagnostic> errors = new ArrayList<LpdDiagnostic>(found.getErrors());
		for (Map.Entry<Node, String> each : found.notBuilt.entrySet()) {
			int start = each.getKey().start;
			errors.add(LpdDiagnostic.at(script, Code.NOT_BUILT_YET, start, start + each.getValue().length(), "NotBuiltYet", each.getValue()));
		}
		return new Lpd2Checker.Result(found.getTree(), errors, found.getWarnings());
	}

	/**
	 * Fills the table of a node.
	 *
	 * @param source    the script
	 * @param script    what {@link #check} gave for it, without errors
	 * @param node      the node of the network, with its parents
	 * @param table     its table
	 * @param cancelled says whether to stop; null for never
	 * @return what the user should know about the table; empty if there is nothing
	 * @throws MEBNException           if the script gives no table in this network, with a message for the user
	 * @throws QueryCancelledException if it stopped
	 */
	public static List<LpdTableWarning> fill(String source, Lpd2Checker.Result script, SSBNNode node, PotentialTable table, BooleanSupplier cancelled)
			throws MEBNException {
		Lpd2Compiler compiler = new Lpd2Compiler(source, script, node);
		try {
			compiler.missingEntities();
			compiler.fill(table, cancelled);
		} catch (Stop e) {
			throw new ScriptException(e.getMessage());
		}
		return new ArrayList<LpdTableWarning>(compiler.warnings);
	}

	// ---- the network

	private String[] names(Collection<Entity> values) {
		List<String> out = new ArrayList<String>();
		for (Entity value : values) {
			out.add(value instanceof ObjectEntityInstance ? spelled(value.getName()) : value.getName());
		}
		return out.toArray(new String[0]);
	}

	private List<List<OVInstance>> namings(SSBNNode parent, String name) {
		MFrag mfrag = node.getResident().getMFrag();
		Set<List<OVInstance>> all = new LinkedHashSet<List<OVInstance>>(parent.getAllArgumentsForMFrag(mfrag));
		if (parent.getArgumentsForMFrag(mfrag) != null) {
			all.add(parent.getArgumentsForMFrag(mfrag));
		}
		if (all.isEmpty()) {
			all.add(parent.getArgumentsAsList());
		}
		// a node of the same MFrag also has the names of its own arguments, which are not always those that it has as a parent
		List<List<OVInstance>> declared = new ArrayList<List<OVInstance>>();
		for (List<OVInstance> naming : all) {
			for (Parent each : model.parents) {
				if (each.name.equals(name) && each.arguments.equals(variablesOf(naming)) && !declared.contains(naming)) {
					declared.add(naming);
				}
			}
		}
		return declared.isEmpty() ? new ArrayList<List<OVInstance>>(all) : declared;
	}

	private static List<String> variablesOf(List<OVInstance> arguments) {
		List<String> out = new ArrayList<String>();
		for (OVInstance argument : arguments) {
			out.add(argument.getOv().getName());
		}
		return out;
	}

	private String entity(OVInstance argument) {
		return spelled(argument.getEntity().getInstanceName());
	}

	/** @return the entity's name as the model has it; a knowledge base may have it in another case */
	private String spelled(String entity) {
		return knownEntities.contains(entity) ? entity : spellings.getOrDefault(entity, entity);
	}

	/** @return the node with its entities, as in {@code Danger(ST1, T0)} */
	private String label() {
		List<String> entities = new ArrayList<String>();
		for (OVInstance argument : node.getArguments()) {
			entities.add(entity(argument));
		}
		return model.name + "(" + String.join(", ", entities) + ")";
	}

	/** Warns of the entities that a condition names and the model doesn't have; one that a row names stops the question. */
	private void missingEntities() {
		for (Missing each : script.missing) {
			if (each.comparedWith == null) {
				throw new Stop(message("StoppedByEntity", model.name, line(each.at), each.entity, each.type));
			}
		}
		Set<String> inQuestion = script.missing.isEmpty() ? Collections.<String>emptySet() : entitiesOfTheNetwork();
		for (Missing each : script.missing) {
			if (!inQuestion.contains(each.entity)) {
				warn(Kind.BuiltWithoutEntity, Collections.<String>emptySet(), each.at, each.entity, each.type, text(each.comparedWith));
			}
		}
	}

	/** @return the entities of the arguments of all nodes that are connected with this one; those of the question are among them */
	private Set<String> entitiesOfTheNetwork() {
		Set<String> out = new HashSet<String>();
		Set<SSBNNode> seen = Collections.newSetFromMap(new IdentityHashMap<SSBNNode, Boolean>());
		List<SSBNNode> open = new ArrayList<SSBNNode>(Collections.singleton(node));
		while (!open.isEmpty()) {
			SSBNNode next = open.remove(open.size() - 1);
			if (seen.add(next)) {
				for (OVInstance argument : next.getArguments()) {
					out.add(entity(argument));
				}
				open.addAll(next.getParents());
				open.addAll(next.getChildren());
			}
		}
		return out;
	}

	// ---- messages

	private static String message(String key, String... arguments) {
		return MessageFormat.format(LpdDiagnostic.text(key), (Object[]) arguments);
	}

	private void warn(Kind kind, Collection<String> entities, Node at, String... texts) {
		List<String> place = new ArrayList<String>(Arrays.asList(texts));
		place.add(0, line(at));
		warnings.add(new LpdTableWarning(kind, model.name, label(), entities, place.toArray(new String[0])));
	}

	private String line(Node at) {
		int line = 1;
		for (int i = 0; i < at.start; i++) {
			line += source.charAt(i) == '\n' ? 1 : 0;
		}
		return String.valueOf(line);
	}

	private String text(Node at) {
		return source.substring(at.start, at.end);
	}

	/** @return the error that a number of the script gives in this network */
	private Stop wrong(Node at, String key, String... arguments) {
		return new Stop(LpdDiagnostic.inTable(label(), LpdDiagnostic.at(source, Code.OUT_OF_RANGE, at.start, at.end, key, arguments).getMessage()));
	}

	// ---- the table

	private void fill(PotentialTable table, BooleanSupplier cancelled) {
		Scope scope = new Scope(null);
		List<OrdinaryVariable> own = node.getResident().getOrdinaryVariableList();
		List<OVInstance> arguments = node.getArgumentsAsList();
		for (int i = 0; i < own.size() && i < arguments.size(); i++) {
			scope.items.put(own.get(i).getName(), entity(arguments.get(i))); // by place: as a parent, the node has other names for them
		}
		Block body = script.getScript().body;
		Distribution otherwise = block(body, scope, true);
		List<Integer> contexts = contextParents();
		Distribution main = node.isUsingDefaultCPT() || contexts == null ? otherwise : block(body, scope, false);

		int size = node.getProbNode().getStatesSize();
		double[] values = new double[states.length];
		Column column = new Column();
		for (int start = 0; start < table.tableSize(); start += size) {
			if (cancelled != null && column.number % COLUMNS_BETWEEN_CHECKS == 0 && cancelled.getAsBoolean()) {
				throw new QueryCancelledException();
			}
			boolean holds = true;
			for (int i = 0; contexts != null && i < contexts.size(); i++) {
				holds &= "true".equals(stateOf(contexts.get(i), column));
			}
			Arrays.fill(values, 0);
			(holds ? main : otherwise).fill(column, values);
			for (int i = 0; i < size && i < values.length; i++) {
				table.setValue(start + i, (float) values[i]);
			}
			column.number++;
			for (int i = 0; i < parents.size() && ++column.states[i] == parents.get(i).states.length; i++) {
				column.states[i] = 0; // the first parent changes fastest
			}
		}
	}

	private String stateOf(int parent, Column column) {
		return parents.get(parent).states[column.states[parent]];
	}

	/**
	 * A context node that is uncertain is a parent of the node: where it isn't true, the node has its default distribution.
	 *
	 * @return the places of these parents; null if one isn't in the network, and then the default distribution is always used
	 */
	private List<Integer> contextParents() {
		List<Integer> out = new ArrayList<Integer>();
		if (node.getPredicateContextNodeParents() == null) {
			return out;
		}
		for (ResidentNodePointer context : node.getPredicateContextNodeParents()) {
			List<String> variables = new ArrayList<String>();
			for (OrdinaryVariable variable : context.getOrdinaryVariableList()) {
				variables.add(variable.getName());
			}
			List<Integer> named = new ArrayList<Integer>();
			List<Integer> others = new ArrayList<Integer>();
			for (int i = 0; i < parents.size(); i++) {
				if (parents.get(i).resident == context.getResidentNode()) {
					boolean same = false;
					for (List<OVInstance> naming : parents.get(i).namings) {
						same |= variablesOf(naming).equals(variables);
					}
					(same ? named : others).add(i);
				}
			}
			if (named.isEmpty() && others.isEmpty()) {
				return null;
			}
			out.addAll(named.isEmpty() ? others : named);
		}
		return out;
	}

	// ---- distributions

	/** @param last whether only the last {@code else} is wanted, which is the node's default distribution */
	private Distribution block(Block block, Scope outer, boolean last) {
		Scope scope = new Scope(outer);
		for (Let let : block.lets) {
			scope.items.put(let.name, once(expression(let.value, scope)));
		}
		Body body = block.distribution;
		if (body instanceof Row) {
			return row((Row) body, scope);
		}
		if (body instanceof Value) {
			int state = state(body, ((NameValue) ((Value) body).expression).name);
			return (column, out) -> out[state] = 1;
		}
		Case cases = (Case) body;
		if (last) {
			return block(cases.otherwise, scope, true);
		}
		Test[] guards = new Test[cases.arms.size()];
		Distribution[] bodies = new Distribution[guards.length];
		for (int i = 0; i < guards.length; i++) {
			Arm arm = cases.arms.get(i);
			guards[i] = guard(arm.guard, scope);
			bodies[i] = block(arm.body, scope, false);
		}
		Distribution otherwise = block(cases.otherwise, scope, false);
		return (column, out) -> {
			for (int i = 0; i < guards.length; i++) {
				if (guards[i].at(column)) {
					bodies[i].fill(column, out);
					return;
				}
			}
			otherwise.fill(column, out);
		};
	}

	/** @return which state of the node it is; the checker knows all but an entity that the network has no state for */
	private int state(Node at, String name) {
		int state = Arrays.asList(states).indexOf(name);
		if (state < 0) {
			throw new Stop(message("StoppedByEntity", model.name, line(at), name, String.valueOf(model.type.entity)));
		}
		return state;
	}

	private Distribution row(Row row, Scope scope) {
		List<Entry> entries = new ArrayList<Entry>();
		for (Entry entry : row.entries) {
			if (!entry.isRest()) {
				entries.add(entry);
			}
		}
		int count = entries.size();
		boolean hasRest = count < row.entries.size();
		int[] places = new int[count];
		Num[] values = new Num[count];
		List<Integer> left = new ArrayList<Integer>();
		for (int i = 0; i < states.length; i++) {
			left.add(i);
		}
		for (int i = 0; i < count; i++) {
			places[i] = state(entries.get(i), entries.get(i).state);
			values[i] = (Num) expression(entries.get(i).value, scope);
			left.remove(Integer.valueOf(places[i]));
		}
		return (column, out) -> {
			double sum = 0;
			for (int i = 0; i < count; i++) {
				double value = values[i].at(column);
				Expression at = entries.get(i).value;
				if (!(value >= 0) || !row.normalized && value > 1 + Lpd2Checker.TOLERANCE) {
					throw wrong(at, row.normalized ? "Negative" : "NotAProbability", Lpd2Checker.number(value));
				}
				out[places[i]] = value;
				sum += value;
			}
			boolean rest = hasRest && !left.isEmpty();
			if (row.normalized && sum == 0 && !rest) {
				throw wrong(row, "NothingToNormalize");
			}
			if (!row.normalized && sum > 1 + Lpd2Checker.TOLERANCE) {
				throw wrong(row, "WrongSum", Lpd2Checker.number(sum));
			}
			if (!row.normalized && !rest && sum < 1 - Lpd2Checker.TOLERANCE) {
				throw wrong(row, "SumTooSmall", Lpd2Checker.number(sum));
			}
			if (rest && sum < 1) {
				for (int place : left) {
					out[place] = (1 - sum) / left.size();
				}
				sum = 1;
			}
			for (int i = 0; row.normalized && i < out.length; i++) {
				out[i] /= sum;
			}
		};
	}

	// ---- expressions: each gives a Num or a Name

	/** @return the same expression, worked out once for each column */
	private static Object once(Object value) {
		int[] done = { -1 };
		if (value instanceof Num) {
			double[] last = { 0 };
			return (Num) column -> {
				if (done[0] != column.number) {
					last[0] = ((Num) value).at(column);
					done[0] = column.number;
				}
				return last[0];
			};
		}
		return value; // a state is only looked up
	}

	private Object expression(Expression e, Scope scope) {
		if (e instanceof NumberLiteral) {
			double number = Double.parseDouble(((NumberLiteral) e).text);
			return (Num) column -> number;
		}
		if (e instanceof NameValue) {
			String name = ((NameValue) e).name;
			Object item = script.literals.contains(e) ? name : scope.find(name);
			return item instanceof String ? (Name) column -> (String) item : item;
		}
		if (e instanceof ParentCount) {
			return (Num) column -> parents.size();
		}
		if (e instanceof Negate) {
			Num operand = (Num) expression(((Negate) e).operand, scope);
			return (Num) column -> -operand.at(column);
		}
		if (e instanceof Binary) {
			return binary((Binary) e, (Num) expression(((Binary) e).left, scope), (Num) expression(((Binary) e).right, scope));
		}
		if (e instanceof Aggregated) {
			Test[] members = heads(e, ((Aggregated) e).set, scope, Aggregate.COUNT);
			return (Num) column -> {
				int count = 0;
				for (Test member : members) {
					count += member.at(column) ? 1 : 0;
				}
				return count;
			};
		}
		Application a = (Application) e;
		if (script.parents.containsKey(a)) {
			int parent = find(a, scope);
			if (parent >= 0) {
				return (Name) column -> stateOf(parent, column);
			}
			return (Name) column -> {
				throw new Stop(message("StoppedByParent", label(), line(a), text(a)));
			};
		}
		Num[] arguments = new Num[a.args.size()];
		for (int i = 0; i < arguments.length; i++) {
			arguments[i] = (Num) expression(a.args.get(i).value, scope);
		}
		return (Num) column -> finite(a, function(a.name, arguments, column));
	}

	private Num binary(Binary e, Num left, Num right) {
		switch (e.operator) {
		case '+':
			return column -> left.at(column) + right.at(column);
		case '-':
			return column -> left.at(column) - right.at(column);
		case '*':
			return column -> left.at(column) * right.at(column);
		default:
			return column -> finite(e, left.at(column) / right.at(column));
		}
	}

	private static double function(String name, Num[] arguments, Column column) {
		double x = arguments[0].at(column);
		switch (name) {
		case "min":
		case "max":
			for (int i = 1; i < arguments.length; i++) {
				double next = arguments[i].at(column);
				x = name.equals("min") ? Math.min(x, next) : Math.max(x, next);
			}
			return x;
		case "abs":
			return Math.abs(x);
		case "exp":
			return Math.exp(x);
		case "log":
			return Math.log(x);
		case "sqrt":
			return Math.sqrt(x);
		case "logistic":
			return 1 / (1 + Math.exp(-x));
		case "probit":
			return 0.5 * Erf.erfc(-x / Math.sqrt(2)); // the probability of a value below x in a standard normal
		default:
			throw new IllegalStateException(name); // the checker knows no others
		}
	}

	private double finite(Node at, double value) {
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			throw wrong(at, "NoValueHere", text(at));
		}
		return value;
	}

	// ---- conditions

	/** A condition outside a set: it doesn't hold if a parent that it names isn't in the network, whatever the rest of it says. */
	private Test guard(Condition c, Scope scope) {
		List<Application> named = new ArrayList<Application>();
		parentsIn(c, named);
		boolean there = true;
		for (Application a : named) {
			if (find(a, scope) < 0) {
				warn(Kind.BuiltWithoutParent, Collections.<String>emptySet(), a, text(a));
				there = false;
			}
		}
		return there ? condition(c, scope) : column -> false;
	}

	private Test condition(Condition c, Scope scope) {
		if (c instanceof Or || c instanceof And) {
			boolean or = c instanceof Or;
			List<Condition> operands = or ? ((Or) c).operands : ((And) c).operands;
			Test[] tests = new Test[operands.size()];
			Set<LpdTableWarning> before = new HashSet<LpdTableWarning>(warnings);
			for (int i = 0; i < tests.length; i++) {
				tests[i] = condition(operands.get(i), scope);
			}
			if (!or && Arrays.asList(tests).contains(NEVER)) { // as in "any { x } and all { x : C }", which says what to do with nothing
				warnings.removeIf(each -> each.getKind() == Kind.AllOverNothing && !before.contains(each));
				return NEVER;
			}
			return column -> {
				for (Test test : tests) {
					if (test.at(column) == or) {
						return or;
					}
				}
				return !or;
			};
		}
		if (c instanceof Not) {
			Test operand = condition(((Not) c).operand, scope);
			return column -> !operand.at(column);
		}
		if (c instanceof Truth) {
			boolean value = ((Truth) c).value;
			return column -> value;
		}
		if (c instanceof Holds) {
			Name parent = (Name) expression(((Holds) c).parent, scope);
			return column -> "true".equals(parent.at(column));
		}
		if (c instanceof Quantified) {
			boolean any = ((Quantified) c).kind == Aggregate.ANY;
			Test[] members = heads(c, ((Quantified) c).set, scope, ((Quantified) c).kind);
			if (members.length == 0) {
				if (any) {
					return NEVER;
				}
				warn(Kind.AllOverNothing, Collections.<String>emptySet(), c, text(c));
			}
			return column -> {
				for (Test member : members) {
					if (member.at(column) == any) {
						return any;
					}
				}
				return !any;
			};
		}
		Compare compare = (Compare) c;
		Object left = expression(compare.left, scope);
		Object right = expression(compare.right, scope);
		if (left instanceof Num) {
			return numbers((Num) left, compare.op, (Num) right);
		}
		boolean equal = compare.op == Comparison.EQUAL;
		return column -> ((Name) left).at(column).equals(((Name) right).at(column)) == equal;
	}

	private static Test numbers(Num left, Comparison op, Num right) {
		switch (op) {
		case EQUAL:
			return column -> left.at(column) == right.at(column);
		case NOT_EQUAL:
			return column -> left.at(column) != right.at(column);
		case LESS:
			return column -> left.at(column) < right.at(column);
		case AT_MOST:
			return column -> left.at(column) <= right.at(column);
		case GREATER:
			return column -> left.at(column) > right.at(column);
		default:
			return column -> left.at(column) >= right.at(column);
		}
	}

	// ---- parents and sets

	/** Finds the parents that a part of the script names, without those that are only named in a set inside it. */
	private void parentsIn(Node at, List<Application> out) {
		if (at instanceof Or || at instanceof And) {
			for (Condition operand : at instanceof Or ? ((Or) at).operands : ((And) at).operands) {
				parentsIn(operand, out);
			}
		} else if (at instanceof Not) {
			parentsIn(((Not) at).operand, out);
		} else if (at instanceof Compare) {
			parentsIn(((Compare) at).left, out);
			parentsIn(((Compare) at).right, out);
		} else if (at instanceof Holds) {
			parentsIn(((Holds) at).parent, out);
		} else if (at instanceof Negate) {
			parentsIn(((Negate) at).operand, out);
		} else if (at instanceof Binary) {
			parentsIn(((Binary) at).left, out);
			parentsIn(((Binary) at).right, out);
		} else if (at instanceof Application && script.parents.containsKey(at)) {
			out.add((Application) at);
		} else if (at instanceof Application) {
			for (Argument argument : ((Application) at).args) {
				parentsIn(argument.value, out);
			}
		}
	}

	/** @return the parent's place, or -1 if it isn't in the network */
	private int find(Application a, Scope scope) {
		List<Map<String, String>> found = new ArrayList<Map<String, String>>();
		return match(a, scope, Collections.<String>emptySet(), Collections.<String, String>emptyMap(), found);
	}

	/**
	 * Looks for the parents that a parent as written can be.
	 *
	 * @param free  the variables of the set around it, which may have no entity yet
	 * @param known the entities that they have so far
	 * @param found gets {@code known} with the entities of each parent found
	 * @return the place of the last one, or -1 if there is none
	 */
	private int match(Application a, Scope scope, Set<String> free, Map<String, String> known, Collection<Map<String, String>> found) {
		int place = -1;
		List<String> written = Lpd2Checker.namesOf(a);
		for (int i = 0; i < parents.size(); i++) {
			if (!parents.get(i).name.equals(a.name)) {
				continue;
			}
			for (List<OVInstance> naming : parents.get(i).namings) {
				if (naming.size() != written.size() || !isOneOf(script.parents.get(a), a.name, variablesOf(naming))) {
					continue;
				}
				Map<String, String> entities = new LinkedHashMap<String, String>(known);
				boolean fits = true;
				for (int j = 0; j < written.size(); j++) {
					String name = written.get(j);
					String entity = entity(naming.get(j));
					Object has = free.contains(name) ? entities.get(name) : scope.find(name);
					fits &= has == null || has.equals(entity);
					if (has == null) {
						entities.put(name, entity);
					}
				}
				if (fits) {
					place = i;
					found.add(entities);
				}
			}
		}
		return place;
	}

	/** @return whether the network names the arguments as one of the wanted parents does; also true for names that no parent of the model has */
	private boolean isOneOf(List<Parent> wanted, String name, List<String> variables) {
		for (Parent each : wanted) {
			if (each.arguments.equals(variables)) {
				return true;
			}
		}
		for (Parent each : model.parents) {
			if (each.name.equals(name) && each.arguments.equals(variables)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * @param at   the whole aggregate, for the warnings
	 * @param kind {@link Aggregate#ALL} makes a member that the {@code where} leaves out count as one for which the condition holds
	 * @return for each member of the set, whether its condition holds
	 */
	private Test[] heads(Node at, Lpd2Tree.Set set, Scope outer, Aggregate kind) {
		List<Scope> members = members(at, set, outer);
		Test[] out = new Test[members.size()];
		for (int i = 0; i < out.length; i++) {
			Test head = set.head == null ? column -> true : condition((Condition) set.head, members.get(i));
			Test where = set.where == null ? null : condition(set.where, members.get(i));
			out[i] = where == null ? head
					: kind == Aggregate.ALL ? column -> !where.at(column) || head.at(column) : column -> where.at(column) && head.at(column);
		}
		return out;
	}

	/** @return a scope for each instance of the set: those for which every parent that the set names is in the network */
	private List<Scope> members(Node at, Lpd2Tree.Set set, Scope outer) {
		Map<String, Variable> variables = new LinkedHashMap<String, Variable>();
		for (Variable variable : set.variables) {
			variables.put(variable.name, variable);
		}
		List<Application> named = new ArrayList<Application>();
		if (set.where != null) {
			parentsIn(set.where, named);
		}
		if (set.head != null) {
			parentsIn(set.head, named);
		}
		Set<String> free = variables.keySet();
		Set<Map<String, String>> members = new LinkedHashSet<Map<String, String>>();
		members.add(Collections.<String, String>emptyMap());
		Set<String> withoutParent = new LinkedHashSet<String>(free);
		for (Application a : named) {
			Set<Map<String, String>> next = new LinkedHashSet<Map<String, String>>();
			for (Map<String, String> member : members) {
				match(a, outer, free, member, next);
			}
			members = next;
			withoutParent.removeAll(Lpd2Checker.namesOf(a));
		}
		members = withEntitiesOf(withoutParent, variables, members);
		members.removeIf(member -> !isInTypes(member, variables));
		leftOut(at, named, outer, variables, members);

		List<Scope> out = new ArrayList<Scope>();
		for (Map<String, String> member : members) {
			Scope scope = new Scope(outer);
			scope.items.putAll(member);
			out.add(scope);
		}
		return out;
	}

	/**
	 * Gives entities to the variables that no parent in the set has: those of the instances that have some parent. If a parent of the
	 * model has all of them, the instances are its own; if not, each variable has the entities of its own parents.
	 */
	private Set<Map<String, String>> withEntitiesOf(Set<String> names, Map<String, Variable> variables, Set<Map<String, String>> members) {
		if (names.isEmpty()) {
			return members;
		}
		Set<Map<String, String>> together = new LinkedHashSet<Map<String, String>>();
		boolean oneHasAll = false;
		for (Parent each : model.parents) {
			oneHasAll |= each.arguments.containsAll(names);
		}
		for (GroundParent parent : parents) {
			for (List<OVInstance> naming : parent.namings) {
				if (variablesOf(naming).containsAll(names)) {
					Map<String, String> entities = new LinkedHashMap<String, String>();
					for (OVInstance argument : naming) {
						if (names.contains(argument.getOv().getName())) {
							entities.put(argument.getOv().getName(), entity(argument));
						}
					}
					together.add(entities);
				}
			}
		}
		if (!oneHasAll) {
			together.clear();
			together.add(Collections.<String, String>emptyMap());
			for (String name : names) {
				Set<Map<String, String>> next = new LinkedHashSet<Map<String, String>>();
				for (Map<String, String> before : together) {
					for (String entity : entitiesOf(variables.get(name))) {
						Map<String, String> entities = new LinkedHashMap<String, String>(before);
						entities.put(name, entity);
						next.add(entities);
					}
				}
				together = next;
			}
		}
		Set<Map<String, String>> out = new LinkedHashSet<Map<String, String>>();
		for (Map<String, String> member : members) {
			for (Map<String, String> entities : together) {
				Map<String, String> both = new LinkedHashMap<String, String>(member);
				both.putAll(entities);
				out.add(both);
			}
		}
		return out;
	}

	/** @return the entities that have some parent as this variable or, if the MFrag has no such variable, as one of its type */
	private Set<String> entitiesOf(Variable variable) {
		ValueType type = model.entityTypes.get(variable.type);
		Set<String> out = new LinkedHashSet<String>();
		for (GroundParent parent : parents) {
			for (List<OVInstance> naming : parent.namings) {
				for (OVInstance argument : naming) {
					String name = argument.getOv().getName();
					if (model.variables.containsKey(variable.name) ? name.equals(variable.name) : isIn(type, name, entity(argument))) {
						out.add(entity(argument));
					}
				}
			}
		}
		return out;
	}

	/** @param variable the MFrag's variable that has the entity */
	private boolean isIn(ValueType type, String variable, String entity) {
		return type == null || type.values.contains(entity) || type.includes(model.variables.get(variable));
	}

	private boolean isInTypes(Map<String, String> member, Map<String, Variable> variables) {
		for (Map.Entry<String, String> each : member.entrySet()) {
			String type = variables.get(each.getKey()).type;
			if (type != null && !isIn(model.entityTypes.get(type), each.getKey(), each.getValue())) {
				return false;
			}
		}
		return true;
	}

	/** Warns of the instances that have one of the parents that the set names, but not all. */
	private void leftOut(Node at, List<Application> named, Scope outer, Map<String, Variable> variables,
			Set<Map<String, String>> members) {
		Map<String, Set<String>> out = new LinkedHashMap<String, Set<String>>();
		for (Application a : named) {
			Set<Map<String, String>> some = new LinkedHashSet<Map<String, String>>();
			match(a, outer, variables.keySet(), Collections.<String, String>emptyMap(), some);
			for (Map<String, String> each : some) {
				boolean isThere = each.isEmpty() || !isInTypes(each, variables);
				for (Map<String, String> member : members) {
					isThere |= member.entrySet().containsAll(each.entrySet());
				}
				for (int i = 0; !isThere && i < named.size(); i++) {
					if (match(named.get(i), outer, variables.keySet(), each, new ArrayList<Map<String, String>>()) < 0) {
						String entities = String.join(", ", each.values());
						out.computeIfAbsent(text(named.get(i)), key -> new LinkedHashSet<String>()).add(each.size() == 1 ? entities : "(" + entities + ")");
						isThere = true; // one reason is enough
					}
				}
			}
		}
		for (Map.Entry<String, Set<String>> each : out.entrySet()) {
			warn(Kind.LeftOut, each.getValue(), at, text(at), each.getKey());
		}
	}
}
