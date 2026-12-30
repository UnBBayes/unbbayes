package unbbayes.gui.mebn.editor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import unbbayes.controller.mebn.ModelController;
import unbbayes.gui.mebn.FormulaQuestion;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Checker;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Parser;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree;
import unbbayes.prs.mebn.compiler.lpd.LpdParser;
import unbbayes.prs.mebn.compiler.lpd.LpdRename;
import unbbayes.prs.mebn.compiler.lpd.LpdTree;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.entity.exception.CategoricalStateDoesNotExistException;
import unbbayes.prs.mebn.exception.ArgumentNodeAlreadySetException;
import unbbayes.prs.mebn.exception.DuplicatedNameException;
import unbbayes.prs.mebn.exception.OVDontIsOfTypeExpected;
import unbbayes.prs.mebn.exception.OVariableAlreadyExistsInArgumentList;
import unbbayes.prs.mebn.exception.ReservedWordException;

/**
 * What the inspector changes in a node (#2878): the arguments and states of a resident node, what an input node copies, and the
 * type of a variable. It has no window. Before something is lost, a <code>question…</code> method says what, in words; it gives
 * null when there is nothing to ask. The changes themselves never ask.
 */
final class NodeEdits {

	/** What kind of values a resident node has. */
	enum Values {
		LIST(IResidentNode.CATEGORY_RV_STATES), TRUE_FALSE(IResidentNode.BOOLEAN_RV_STATES), ENTITIES(IResidentNode.OBJECT_ENTITY),
		/** The model says this with {@link ResidentNode#getNumber()}. */
		NUMBER(-1);

		private final int inModel;

		Values(int inModel) {
			this.inModel = inModel;
		}
	}

	private final ModelController commands;
	private final Entities entities;
	private final Words words;
	private final Conditions conditions;
	private final NumberEdits numbers;

	NodeEdits(ModelController commands, Entities entities, Words words) {
		this.commands = commands;
		this.entities = entities;
		this.words = words;
		conditions = new Conditions(commands, entities, words);
		numbers = new NumberEdits(commands, words);
	}

	/** @return what changes a node that is a number */
	NumberEdits getNumbers() {
		return numbers;
	}

	/** @return what reads and writes the conditions of context nodes */
	Conditions getConditions() {
		return conditions;
	}

	// ---- the arguments of a resident node ----

	/**
	 * @return the variables of the node's MFrag that can become its arguments, by name. The model takes no variable that equals an
	 *         argument, and in old files an argument can be another MFrag's variable with the same name and type
	 */
	List<OrdinaryVariable> variablesLeft(ResidentNode node) {
		List<OrdinaryVariable> left = new ArrayList<OrdinaryVariable>(node.getMFrag().getOrdinaryVariableList());
		left.removeAll(node.getOrdinaryVariableList());
		left.sort((one, other) -> Entities.BY_NAME.compare(one.getName(), other.getName()));
		return left;
	}

	private static boolean hasArgument(ResidentNode node, OrdinaryVariable variable) {
		return node.getOrdinaryVariableList().stream().anyMatch(one -> one == variable);
	}

	/** @return how many input nodes and formulas use a node, in every MFrag */
	int usesOf(ResidentNode node) {
		Set<Node> users = identitySet();
		for (MFrag mfrag : commands.getModel().getDomainMFragList()) {
			for (InputNode input : mfrag.getInputNodeList()) {
				if (input.getInputInstanceOf() == node) {
					users.add(input);
				}
			}
			for (ContextNode context : mfrag.getContextNodeList()) {
				if (names(context, node)) {
					users.add(context);
				}
			}
		}
		return users.size();
	}

	static boolean names(ContextNode context, ResidentNode node) {
		return context.getFormulaTree() != null && context.getFormulaTree().getNamedNodes().stream().anyMatch(one -> one == node);
	}

	/** An observation names an entity for each argument, so with another number of them it would mean nothing. */
	String questionBeforeAdding(ResidentNode node, OrdinaryVariable argument) {
		return withObservations(words.get("argumentAddQuestion", argument.getName(), node.getName()), null, observationsOf(node));
	}

	/** @throws IllegalArgumentException if the node has the argument, or one that equals it */
	void addArgument(ResidentNode node, OrdinaryVariable argument) {
		if (node.getOrdinaryVariableList().contains(argument)) {
			throw new IllegalArgumentException(argument + " is an argument of " + node);
		}
		try {
			node.addArgument(argument, true);
		} catch (ArgumentNodeAlreadySetException | OVariableAlreadyExistsInArgumentList e) {
			throw new IllegalArgumentException(e);
		}
		forget(node, observationsOf(node));
	}

	String questionBeforeRemoving(ResidentNode node, OrdinaryVariable argument) {
		return withObservations(words.get("argumentRemoveQuestion", argument.getName(), node.getName()),
				FormulaQuestion.aboutArgument(node, argument), observationsOf(node));
	}

	/** The variable stays in the MFrag. */
	void removeArgument(ResidentNode node, OrdinaryVariable argument) {
		node.removeArgument(argument);
		forget(node, observationsOf(node));
	}

	// ---- the states of a resident node ----

	static boolean isNumber(ResidentNode node) {
		return node.getNumber() != null || node.isNumberWithoutType();
	}

	/** @return the values of a number, such as "-50 to 150 \u00b0C"; null if the node isn't one */
	static String numberOf(ResidentNode node, Words words) {
		if (node.getNumber() == null) {
			return node.isNumberWithoutType() ? words.get("numberWithoutType") : null;
		}
		return NumberEdits.rangeOf(node.getNumber().getType(), words);
	}

	static Values valuesOf(ResidentNode node) {
		if (isNumber(node)) {
			return Values.NUMBER;
		}
		for (Values one : Values.values()) {
			if (one.inModel == node.getTypeOfStates()) {
				return one;
			}
		}
		return Values.LIST;
	}

	/** @return the type whose entities are the node's values; null if it has other values, or no type yet */
	static ObjectEntity entityTypeOf(ResidentNode node) {
		for (StateLink link : node.getPossibleValueLinkList()) {
			if (link.getState() instanceof ObjectEntity) {
				return (ObjectEntity) link.getState();
			}
		}
		return null;
	}

	/** @return every type but the root, those below another one after it */
	List<ObjectEntity> types() {
		List<ObjectEntity> found = new ArrayList<ObjectEntity>();
		addTypesUnder(null, found);
		return found;
	}

	private void addTypesUnder(ObjectEntity parent, List<ObjectEntity> found) {
		for (ObjectEntity type : entities.typesUnder(parent)) {
			if (found.stream().noneMatch(one -> one == type)) { // a type can be below two others
				found.add(type);
				addTypesUnder(type, found);
			}
		}
	}

	/** @return the states that other nodes have and this one doesn't, by name */
	List<CategoricalStateEntity> statesElsewhere(ResidentNode node) {
		Set<CategoricalStateEntity> found = identitySet();
		for (MFrag mfrag : commands.getModel().getDomainMFragList()) {
			for (ResidentNode other : mfrag.getResidentNodeList()) {
				for (StateLink link : other.getPossibleValueLinkList()) {
					if (link.getState() instanceof CategoricalStateEntity && !node.hasPossibleValue(link.getState())
							&& valuesOf(other) == Values.LIST) {
						found.add((CategoricalStateEntity) link.getState());
					}
				}
			}
		}
		List<CategoricalStateEntity> sorted = new ArrayList<CategoricalStateEntity>(found);
		sorted.sort((one, other) -> Entities.BY_NAME.compare(one.getName(), other.getName()));
		return sorted;
	}

	/**
	 * Adds a state to a node that has a list of them. A state of another node with the name is used again: it is the same state.
	 *
	 * @return why the name can't be used, in words; null if the state was added
	 */
	String addState(ResidentNode node, String name) {
		String problem = Names.problem(name, words);
		if (problem != null) {
			return problem;
		}
		if (node.existsPossibleValueByName(name)) {
			return words.get("stateThere", node.getName(), name);
		}
		if (commands.existsPossibleValue(name)) {
			try {
				addState(node, commands.getModel().getCategoricalStatesEntityContainer().getCategoricalState(name));
				return null;
			} catch (CategoricalStateDoesNotExistException e) {
				throw new IllegalStateException(name, e); // it was just found
			}
		}
		try {
			commands.addPossibleValue(node, name);
			return null;
		} catch (DuplicatedNameException e) {
			return words.get("nameTaken", name);
		} catch (ReservedWordException e) {
			return words.get("nameReserved", name);
		}
	}

	void addState(ResidentNode node, CategoricalStateEntity state) {
		commands.addPossibleValue(node, state);
	}

	String questionBeforeRemoving(ResidentNode node, StateLink state) {
		return questionAbout(words.get("stateRemoveQuestion", state.getState().getName(), node.getName()), node,
				Collections.singleton(state.getState()));
	}

	/** Takes a state off the node, with the observations that have it as their value. The tables stay as they are. */
	void removeState(ResidentNode node, StateLink state) {
		List<RandomVariableFinding> gone = observationsWith(node, Collections.singleton(state.getState()));
		node.getPossibleValueLinkList().removeIf(one -> one == state);
		state.getState().removeNodeFromListIsPossibleValueOf(node);
		forget(node, gone);
	}

	/** @return the question before the node gets other values; also when only a list that the user wrote is lost */
	String questionBeforeChanging(ResidentNode node) {
		List<Entity> states = node.getPossibleValueList();
		String title = words.get("valuesQuestion", node.getName());
		String question = questionAbout(title, node, states);
		return question == null && valuesOf(node) == Values.LIST && !states.isEmpty() ? title : question;
	}

	/**
	 * Gives the node another kind of values, or the entities of another type. The states it had go, with their observations. A number loses
	 * its limits and its distribution, and a node that becomes a number its table, because none of them can be used any more.
	 *
	 * @param type for {@link Values#ENTITIES} the type; else ignored
	 */
	void setValues(ResidentNode node, Values kind, ObjectEntity type) {
		if (kind == Values.NUMBER) {
			numbers.makeNumber(node);
			return;
		}
		if (isNumber(node)) {
			commands.makeNodeWithStates(node);
			node.setTableFunction("");
		}
		List<StateLink> before = new ArrayList<StateLink>(node.getPossibleValueLinkList());
		forget(node, observationsWith(node, node.getPossibleValueList()));
		node.removeAllPossibleValues();
		for (StateLink link : before) {
			link.getState().removeNodeFromListIsPossibleValueOf(node);
		}
		node.setTypeOfStates(kind.inModel);
		if (kind == Values.TRUE_FALSE) {
			commands.addBooleanAsPossibleValue(node);
		} else if (kind == Values.ENTITIES) {
			commands.addPossibleValue(node, type);
		}
	}

	private String questionAbout(String title, ResidentNode node, Collection<? extends Entity> states) {
		List<String> uses = new ArrayList<String>();
		for (ResidentNode table : tablesWith(node, states)) {
			uses.add(words.get("stateInTable", table.getName(), table.getMFrag().getName()));
		}
		for (MFrag mfrag : commands.getModel().getDomainMFragList()) {
			for (ContextNode context : mfrag.getContextNodeList()) {
				if (names(context, node) && Entities.names(context.getFormulaTree(), states)) {
					uses.add(words.get("stateInCondition", Part.label(context, words), mfrag.getName()));
				}
			}
		}
		int most = 8; // a dialog with more would be too high
		if (uses.size() > most) {
			int more = uses.size() - most + 1;
			uses = new ArrayList<String>(uses.subList(0, most - 1));
			uses.add(words.get("andMore", more));
		}
		return withObservations(title, uses.isEmpty() ? null : String.join("\n", uses) + "\n" + words.get("stateRepair"),
				observationsWith(node, states));
	}

	/** @return the title with what is lost below it, or null when nothing is */
	private String withObservations(String title, String uses, List<RandomVariableFinding> gone) {
		if (uses == null && gone.isEmpty()) {
			return null;
		}
		return title + (uses == null ? "" : "\n" + uses) + (gone.isEmpty() ? "" : "\n" + words.count("observationsGo", gone.size()));
	}

	/** @return the nodes whose tables name one of the states as a state of the node: its own table, and those of its children */
	List<ResidentNode> tablesWith(ResidentNode node, Collection<? extends Entity> states) {
		List<ResidentNode> found = new ArrayList<ResidentNode>();
		for (MFrag mfrag : commands.getModel().getDomainMFragList()) {
			for (ResidentNode table : mfrag.getResidentNodeList()) {
				boolean child = isChild(table, node);
				if ((table == node || child) && states.stream().anyMatch(state -> uses(table, node, child, state.getName()))) {
					found.add(table);
				}
			}
		}
		return found;
	}

	/** @return whether a node depends on another one, in its own MFrag or through an input node */
	static boolean isChild(ResidentNode child, ResidentNode node) {
		return child.getResidentNodeFatherList().stream().anyMatch(one -> one == node)
				|| child.getParentInputNodesList().stream().anyMatch(one -> one.getInputInstanceOf() == node);
	}

	private static boolean uses(ResidentNode table, ResidentNode node, boolean child, String state) {
		String text = table.getTableFunction();
		if (text == null || !Pattern.compile("(?<!\\w)" + Pattern.quote(state) + "(?!\\w)", Pattern.CASE_INSENSITIVE).matcher(text)
				.find()) {
			return false;
		}
		if (Lpd2Parser.isLpd2(text)) {
			Lpd2Checker.Result found = Lpd2Checker.check(text, table);
			return table == node && found.names(null, state) || child && found.names(LpdRename.inTables(node.getName()), state);
		}
		LpdTree.Script script = LpdParser.parse(text).getScript();
		// nobody can say what a table with an error means, but it has the word
		return script == null || script.body != null && uses(script.body, table == node, child ? LpdRename.inTables(node.getName()) : null, state);
	}

	/**
	 * @param own    whether it is the node's own table, whose rows give each state its probability
	 * @param parent the node's name, when the table can compare it with a state; else null
	 */
	private static boolean uses(LpdTree.Body body, boolean own, String parent, String state) {
		if (body instanceof LpdTree.Row) {
			return own && ((LpdTree.Row) body).entries.stream().anyMatch(entry -> entry.name.equalsIgnoreCase(state));
		}
		if (body instanceof LpdTree.Let) {
			return uses(((LpdTree.Let) body).body, own, parent, state);
		}
		LpdTree.Case branches = (LpdTree.Case) body;
		for (LpdTree.Arm arm : branches.arms) {
			if (parent != null && compares(arm.guard.head, parent, state) || uses(arm.body, own, parent, state)) {
				return true;
			}
		}
		return uses(branches.otherwise, own, parent, state);
	}

	private static boolean compares(LpdTree.Condition condition, String parent, String state) {
		if (condition instanceof LpdTree.Or) {
			return ((LpdTree.Or) condition).operands.stream().anyMatch(one -> compares(one, parent, state));
		}
		if (condition instanceof LpdTree.And) {
			return ((LpdTree.And) condition).operands.stream().anyMatch(one -> compares(one, parent, state));
		}
		if (condition instanceof LpdTree.Not) {
			return compares(((LpdTree.Not) condition).operand, parent, state);
		}
		LpdTree.Compare compare = (LpdTree.Compare) condition;
		return compare.left.name.equals(parent) && compare.right.name.equalsIgnoreCase(state);
	}

	/** @return how many cases a node's script has: each row of probabilities is one. 0 without a script; -1 if it has an error */
	static int casesOf(ResidentNode node) {
		String text = node.getTableFunction();
		if (text == null || text.trim().isEmpty()) {
			return 0;
		}
		if (Lpd2Parser.isLpd2(text)) {
			Lpd2Tree.Script found = Lpd2Parser.parse(text).getScript();
			return found == null ? -1 : cases(found.body);
		}
		LpdTree.Script script = LpdParser.parse(text).getScript();
		return script == null ? -1 : script.body == null ? 0 : cases(script.body);
	}

	private static int cases(Lpd2Tree.Block block) {
		if (!(block.distribution instanceof Lpd2Tree.Case)) {
			return 1;
		}
		Lpd2Tree.Case branches = (Lpd2Tree.Case) block.distribution;
		int found = cases(branches.otherwise);
		for (Lpd2Tree.Arm arm : branches.arms) {
			found += cases(arm.body);
		}
		return found;
	}

	private static int cases(LpdTree.Body body) {
		if (body instanceof LpdTree.Let) {
			return cases(((LpdTree.Let) body).body);
		}
		if (!(body instanceof LpdTree.Case)) {
			return 1;
		}
		LpdTree.Case branches = (LpdTree.Case) body;
		int found = cases(branches.otherwise);
		for (LpdTree.Arm arm : branches.arms) {
			found += cases(arm.body);
		}
		return found;
	}

	// ---- the aliases of a resident node ----

	/** @return the nodes that are an alias of this one, by name */
	static List<ResidentNode> aliasesOf(ResidentNode node) {
		List<ResidentNode> found = new ArrayList<ResidentNode>();
		for (IResidentNode alias : node.getAllEquivalentNodes()) {
			found.add(alias.asResidentNode());
		}
		found.sort((one, other) -> Entities.BY_NAME.compare(one.getName(), other.getName()));
		return found;
	}

	/** @return the nodes that can become an alias: with as many arguments, because the engine leaves the others out */
	List<ResidentNode> aliasesFor(ResidentNode node) {
		List<ResidentNode> found = residents();
		found.removeIf(one -> one == node || node.hasEquivalentNode(one)
				|| one.getOrdinaryVariableList().size() != node.getOrdinaryVariableList().size());
		return found;
	}

	// ---- the observations ----

	private static List<RandomVariableFinding> observationsOf(ResidentNode node) {
		return new ArrayList<RandomVariableFinding>(node.getRandomVariableFindingList());
	}

	/** Uncertain evidence has a number for each state, so it goes with any of them; and the entities of a type go with the type. */
	private static List<RandomVariableFinding> observationsWith(ResidentNode node, Collection<? extends Entity> states) {
		return observationsOf(node).stream()
				.filter(one -> !states.isEmpty() && (Evidence.isUncertain(one) || valuesOf(node) == Values.ENTITIES
						|| states.stream().anyMatch(state -> state.getName().equals(one.getState().getName()))))
				.collect(Collectors.toList());
	}

	/** Two equal observations can be different objects, so each is found by identity. */
	private static void forget(ResidentNode node, List<RandomVariableFinding> gone) {
		node.getRandomVariableFindingList().removeIf(one -> gone.stream().anyMatch(other -> other == one));
	}

	// ---- an input node ----

	/** @return every resident node of the model, by name */
	List<ResidentNode> residents() {
		List<ResidentNode> found = new ArrayList<ResidentNode>();
		for (MFrag mfrag : commands.getModel().getDomainMFragList()) {
			found.addAll(mfrag.getResidentNodeList());
		}
		found.sort((one, other) -> Entities.BY_NAME.compare(one.getName(), other.getName()));
		return found;
	}

	/**
	 * Makes an input node a copy of another node. Each argument gets a variable when only one of the MFrag fits; the others stay
	 * empty, for the user to choose.
	 */
	void setCopied(InputNode input, ResidentNode node) {
		if (input.getInputInstanceOf() == node) {
			return;
		}
		ResidentNodePointer before = input.getResidentNodePointer();
		if (before != null) {
			for (int i = 0; i < before.getNumberArguments(); i++) {
				before.removeOrdinaryVariable(i); // or a variable would still know the old arguments
			}
			before.delete();
		}
		try {
			input.setInputInstanceOf(node);
		} catch (OVDontIsOfTypeExpected | ArgumentNodeAlreadySetException e) {
			throw new IllegalStateException(e); // the arguments are empty
		}
		for (int i = 0; i < node.getOrdinaryVariableList().size(); i++) {
			List<OrdinaryVariable> fitting = variablesFor(input, i);
			if (fitting.size() == 1) {
				setArgument(input, i, fitting.get(0));
			}
		}
	}

	/** @return the variables of the input node's MFrag that fit one of its arguments: those of its type, or of a type below it */
	List<OrdinaryVariable> variablesFor(InputNode input, int index) {
		Type wanted = ((ResidentNode) input.getInputInstanceOf()).getOrdinaryVariableList().get(index).getValueType();
		List<OrdinaryVariable> found = new ArrayList<OrdinaryVariable>();
		for (OrdinaryVariable variable : input.getMFrag().getOrdinaryVariableList()) {
			if (entities.isWithin(variable.getValueType(), wanted)) {
				found.add(variable);
			}
		}
		found.sort((one, other) -> Entities.BY_NAME.compare(one.getName(), other.getName()));
		return found;
	}

	/** Puts a variable in an argument of an input node. */
	void setArgument(InputNode input, int index, OrdinaryVariable variable) {
		ResidentNodePointer pointer = input.getResidentNodePointer();
		OrdinaryVariable before = pointer.getArgument(index);
		if (before == variable) {
			return;
		}
		List<OrdinaryVariable> all = pointer.getOrdinaryVariableList();
		pointer.removeOrdinaryVariable(index);
		try {
			pointer.addOrdinaryVariable(variable, index);
			// the variable knows its arguments once each, so one that is still in another place must be told again
			for (int i = 0; i < all.size(); i++) {
				if (i != index && all.get(i) == before && before != null) {
					pointer.removeOrdinaryVariable(i);
					pointer.addOrdinaryVariable(before, i);
				}
			}
		} catch (OVDontIsOfTypeExpected e) {
			throw new IllegalArgumentException(e);
		}
		input.updateLabel();
	}

	// ---- a variable ----

	/** @return the question before a variable gets another type: the observations of the nodes that have it as an argument go */
	String questionBeforeChanging(OrdinaryVariable variable) {
		int gone = 0;
		Set<String> nodes = new LinkedHashSet<String>();
		for (ResidentNode node : nodesWith(variable)) {
			gone += node.getRandomVariableFindingList().size();
			if (!node.getRandomVariableFindingList().isEmpty()) {
				nodes.add(node.getName());
			}
		}
		return gone == 0 ? null
				: words.get("typeQuestion", variable.getName(), String.join(", ", nodes)) + "\n" + words.count("observationsGo", gone);
	}

	void setType(OrdinaryVariable variable, ObjectEntity type) {
		commands.setOrdinaryVariableType(variable, type.getType());
		for (ResidentNode node : nodesWith(variable)) {
			forget(node, observationsOf(node)); // they name entities of the other type
		}
	}

	private List<ResidentNode> nodesWith(OrdinaryVariable variable) {
		return residents().stream().filter(node -> hasArgument(node, variable)).collect(Collectors.toList());
	}

	/** @return the nodes that can become a parent of a resident node: those of its MFrag that an arc can come from */
	List<Node> parentsFor(ResidentNode node) {
		MFrag mfrag = node.getMFrag();
		List<Node> found = new ArrayList<Node>();
		found.addAll(mfrag.getResidentNodeList());
		found.addAll(mfrag.getInputNodeList());
		// an input node that copies nothing yet has no states, so a table couldn't use it
		found.removeIf(one -> Arcs.problem(one, node, mfrag, words) != null
				|| one instanceof InputNode && ((InputNode) one).getInputInstanceOf() == null);
		found.sort((one, other) -> Entities.BY_NAME.compare(Part.label(one, words), Part.label(other, words)));
		return found;
	}

	private static <T> Set<T> identitySet() {
		return Collections.newSetFromMap(new IdentityHashMap<T, Boolean>());
	}
}
