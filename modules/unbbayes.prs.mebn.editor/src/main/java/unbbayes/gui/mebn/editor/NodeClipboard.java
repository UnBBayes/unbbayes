package unbbayes.gui.mebn.editor;

import java.awt.Color;
import java.awt.Point;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.extension.IPluginNode;
import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.exception.DuplicatedNameException;
import unbbayes.prs.mebn.exception.ReservedWordException;

/**
 * Nodes of an MFrag as they were when the user copied them (#2878). It keeps what the nodes say and not what they hold, because a
 * cut takes the arguments, the arcs and the references away from the nodes, and because a copy must share nothing with its
 * original that can be edited.
 * <p>
 * What a copy refers to: the copy of a node that was copied with it; else the node itself, if it is still there; else one with
 * the same name. A variable that the MFrag doesn't have is added. Findings aren't copied, also when the nodes are cut; the editor says how many went.
 */
final class NodeClipboard {

	private static final Pattern NUMBERED = Pattern.compile("(.+?)_\\d+");
	/** How far above a node a variable goes that the paste had to add. */
	private static final int ABOVE = 80;

	/** A node that a copied one names. */
	private static final class Ref {
		final Node node;
		final String name;
		final Type type;

		Ref(Node node) {
			this.node = node;
			name = node.getName();
			type = node instanceof OrdinaryVariable ? ((OrdinaryVariable) node).getValueType() : null;
		}

		static List<Ref> all(Iterable<? extends Node> nodes) {
			List<Ref> refs = new ArrayList<>();
			for (Node node : nodes) {
				refs.add(node == null ? null : new Ref(node));
			}
			return refs;
		}
	}

	/** A resident node with arguments, in a formula or behind an input node. */
	private static final class Use {
		final Ref resident;
		final List<Ref> arguments;

		Use(ResidentNodePointer pointer) {
			resident = new Ref(pointer.getResidentNode());
			arguments = Ref.all(pointer.getOrdinaryVariableList());
		}
	}

	private static final class Formula {
		final String name, mnemonic;
		final EnumType type;
		final EnumSubType subType;
		/** A {@link Ref}, a {@link Use}, or what the model has only one of, such as an entity or an operator. */
		final Object what;
		final List<Formula> parts = new ArrayList<>();

		Formula(NodeFormulaTree tree) {
			name = tree.getName();
			mnemonic = tree.getMnemonic();
			type = tree.getTypeNode();
			subType = tree.getSubTypeNode();
			Object variable = tree.getNodeVariable();
			what = variable instanceof ResidentNodePointer ? new Use((ResidentNodePointer) variable)
					: variable instanceof OrdinaryVariable ? new Ref((OrdinaryVariable) variable) : variable;
			for (NodeFormulaTree child : tree.getChildren()) {
				parts.add(new Formula(child));
			}
		}
	}

	private static final class Copy {
		final Ref original;
		final Part part;
		final Point centre;
		final String description, explanation;
		final Color colour;
		List<Ref> arguments;
		final List<StateLink> states = new ArrayList<>();
		int typeOfStates;
		NodeNumber number;
		boolean numberWithoutType;
		String table, tableSyntax;
		boolean limitParents;
		Use use;
		BuiltInRV builtIn;
		Formula formula;

		Copy(Node node, Point centre) {
			original = new Ref(node);
			part = Part.of(node);
			this.centre = centre;
			description = node.getDescription();
			explanation = node.getExplanationDescription();
			colour = NodeLook.ownColour(part, node);
			if (node instanceof ResidentNode) {
				ResidentNode resident = (ResidentNode) node;
				arguments = Ref.all(resident.getOrdinaryVariableList());
				states.addAll(copies(resident.getPossibleValueLinkList()));
				typeOfStates = resident.getTypeOfStates();
				number = resident.getNumber();
				numberWithoutType = resident.isNumberWithoutType();
				table = resident.getTableFunction();
				tableSyntax = resident.getTableFunctionSyntax();
				limitParents = resident.isToLimitQuantityOfParentsInstances();
			} else if (node instanceof InputNode) {
				InputNode input = (InputNode) node;
				use = input.getResidentNodePointer() == null ? null : new Use(input.getResidentNodePointer());
				builtIn = input.getInputInstanceOf() instanceof BuiltInRV ? (BuiltInRV) input.getInputInstanceOf() : null;
			} else if (node instanceof ContextNode && ((ContextNode) node).getFormulaTree() != null) {
				formula = new Formula(((ContextNode) node).getFormulaTree());
			}
		}
	}

	private final MultiEntityBayesianNetwork model;
	private final List<Copy> copies = new ArrayList<>();
	/** Origin and destination of each arc into a copied node. */
	private final List<Node[]> arcs = new ArrayList<>();

	/**
	 * @param nodes    nodes of the MFrag that {@link #canCopy} takes
	 * @param centreOf where the middle of each is on the canvas
	 */
	NodeClipboard(MFrag mfrag, List<Node> nodes, Function<Node, Point> centreOf) {
		model = mfrag.getMultiEntityBayesianNetwork();
		for (Node node : nodes) {
			copies.add(new Copy(node, centreOf.apply(node)));
		}
		for (Edge arc : mfrag.getEdges()) {
			if (nodes.stream().anyMatch(node -> node == arc.getDestinationNode())) {
				arcs.add(new Node[] {arc.getOriginNode(), arc.getDestinationNode()});
			}
		}
	}

	/** @return whether this editor knows all that the node holds; nobody but the plug-in does for a plug-in's node */
	static boolean canCopy(Node node) {
		Part part = Part.of(node);
		return !(node instanceof IPluginNode)
				&& (part == Part.RESIDENT || part == Part.INPUT || part == Part.CONTEXT || part == Part.VARIABLE);
	}

	boolean isFrom(MultiEntityBayesianNetwork other) {
		return model == other;
	}

	/** @return the parents that a paste into this MFrag leaves out: they were not copied, and it doesn't have them */
	List<Node> parentsMissingIn(MFrag mfrag) {
		List<Node> missing = new ArrayList<>();
		for (Node[] arc : arcs) {
			Node parent = arc[0];
			if (copies.stream().noneMatch(copy -> copy.original.node == parent) && mfrag.getNodes().stream().noneMatch(node -> node == parent)
					&& missing.stream().noneMatch(node -> node == parent)) {
				missing.add(parent);
			}
		}
		return missing;
	}

	/** @return the left and the upper end of the middles of the nodes */
	Point corner() {
		Point corner = new Point(Integer.MAX_VALUE, Integer.MAX_VALUE);
		for (Copy copy : copies) {
			corner.setLocation(Math.min(corner.x, copy.centre.x), Math.min(corner.y, copy.centre.y));
		}
		return corner;
	}

	/**
	 * Adds copies to the current MFrag of the model that the nodes are from.
	 *
	 * @return the new nodes, by identity, each with the place where its middle goes when nothing is there
	 */
	Map<Node, Point> paste(EditorController controller, int right, int down) throws Exception {
		return new Paste(controller).run(right, down);
	}

	private static List<StateLink> copies(List<StateLink> links) {
		List<StateLink> copies = new ArrayList<>();
		for (StateLink link : links) {
			StateLink copy = new StateLink(link.getState());
			copy.setGloballyExclusive(link.isGloballyExclusive());
			copies.add(copy);
		}
		return copies;
	}

	/** One paste. The nodes are made first, and then what they say, which can name any of them. */
	/** The nodes, arcs and variables that the last paste made, the variables after the nodes that use them. */
	private final List<Object> added = new ArrayList<>();

	/** @return what the last {@link #paste} added to the model, in an order in which it can be deleted */
	List<Object> getAdded() {
		return added;
	}

	private final class Paste {

		private final EditorController controller;
		private final ModelController commands;
		private final MFrag mfrag;
		private final Map<Node, Node> made = new IdentityHashMap<>();
		/** The variables that this paste made: <code>made</code> also has those that the MFrag had. */
		private final List<Node> newVariables = new ArrayList<>();
		/** Names that aren't the original's: the tables name the nodes in their text. */
		private final Map<String, String> renamed = new LinkedHashMap<>();

		Paste(EditorController controller) {
			this.controller = controller;
			commands = controller.getModelController();
			mfrag = controller.getCurrentMFrag();
		}

		Map<Node, Point> run(int right, int down) throws Exception {
			List<Node> pasted = new ArrayList<>();
			added.clear();
			for (Copy copy : copies) {
				Node node = make(copy, copy.centre.x + right, copy.centre.y + down);
				made.put(copy.original.node, node);
				pasted.add(node);
			}
			// the residents first: an input or a formula that names one has a place for each argument that the resident has by then
			for (boolean residents : new boolean[] {true, false}) {
				for (int i = 0; i < pasted.size(); i++) {
					if (pasted.get(i) instanceof ResidentNode == residents) {
						fill(copies.get(i), pasted.get(i));
					}
				}
			}
			for (Node[] arc : arcs) {
				Node from = made.containsKey(arc[0]) ? made.get(arc[0]) : isHere(arc[0]) ? arc[0] : null;
				if (from != null) { // as the originals have them: no arc leaves the copies, so none can close a new circle
					Edge edge = new Edge(from, made.get(arc[1]));
					controller.insertEdge(edge);
					added.add(edge);
				}
			}
			for (int i = 0; i < pasted.size(); i++) { // last, when every name is known
				if (pasted.get(i) instanceof ResidentNode) {
					((ResidentNode) pasted.get(i)).setTableFunction(withNewNames(copies.get(i).table));
				}
			}
			pasted.stream().filter(node -> !(node instanceof OrdinaryVariable)).forEach(added::add);
			pasted.stream().filter(node -> node instanceof OrdinaryVariable).forEach(added::add);
			newVariables.stream().filter(variable -> !pasted.contains(variable)).forEach(added::add); // the ones it had to add
			Map<Node, Point> places = new IdentityHashMap<>();
			for (int i = 0; i < pasted.size(); i++) {
				Point centre = copies.get(i).centre;
				places.put(pasted.get(i), new Point(centre.x + right, centre.y + down));
			}
			return places;
		}

		private Node make(Copy copy, double x, double y) throws Exception {
			switch (copy.part) {
			case RESIDENT:
				Node resident = controller.insertResidentNode(x, y);
				name(resident, copy.original.name);
				return resident;
			case VARIABLE:
				return variable(copy.original, x, y);
			case INPUT:
				return controller.insertInputNode(x, y);
			default:
				return controller.insertContextNode(x, y);
			}
		}

		private OrdinaryVariable variable(Ref original, double x, double y) throws Exception {
			OrdinaryVariable variable = controller.insertOrdinaryVariable(x, y);
			newVariables.add(variable);
			name(variable, original.name);
			commands.setOrdinaryVariableType(variable, original.type);
			variable.setDescription(variable.getName());
			return variable;
		}

		/** Gives a node the name of its original if that is free, else the next number: Zone, Zone_1, Zone_2. */
		private void name(Node node, String wanted) {
			Matcher numbered = NUMBERED.matcher(wanted);
			String stem = numbered.matches() ? numbered.group(1) : wanted;
			String name = wanted;
			for (int number = 1; !take(node, name); number++) {
				name = stem + "_" + number;
			}
			if (!node.getName().equals(wanted)) {
				renamed.put(wanted, node.getName());
			}
		}

		/** @return false if something else has the name */
		private boolean take(Node node, String name) {
			try {
				if (node instanceof OrdinaryVariable) {
					commands.renameOrdinaryVariable((OrdinaryVariable) node, name);
				} else if (model.getDomainResidentNode(name) != null) { // with polymorphism a second one would be its alias
					return false;
				} else {
					commands.renameResidentNode((ResidentNode) node, name);
				}
				return true;
			} catch (DuplicatedNameException e) {
				return false;
			} catch (ReservedWordException e) {
				return true; // an old file can have such a name; the new node keeps the one it was made with
			}
		}

		private void fill(Copy copy, Node node) throws Exception {
			if (copy.part != Part.VARIABLE || !copy.original.name.equals(copy.description)) { // a new variable describes itself by name
				node.setDescription(copy.description);
			}
			node.setExplanationDescription(copy.explanation);
			if (copy.colour != null) {
				node.setColor(copy.colour);
			}
			if (node instanceof ResidentNode) {
				fillResident(copy, (ResidentNode) node);
			} else if (node instanceof InputNode) {
				fillInput(copy, (InputNode) node);
			} else if (node instanceof ContextNode && copy.formula != null) {
				((ContextNode) node).setFormulaTree(tree(copy.formula, (ContextNode) node));
			}
		}

		private void fillResident(Copy copy, ResidentNode resident) throws Exception {
			for (Ref argument : copy.arguments) {
				resident.addArgument(variableFor(argument, resident), true);
			}
			resident.setPossibleValueLinkList(copies(copy.states)); // each paste its own
			for (StateLink state : resident.getPossibleValueLinkList()) {
				state.getState().addNodeToListIsPossibleValueOf(resident);
			}
			resident.setTypeOfStates(copy.typeOfStates);
			resident.setNumber(copy.number);
			resident.setNumberWithoutType(copy.numberWithoutType);
			resident.setTableFunctionSyntax(copy.tableSyntax);
			resident.setToLimitQuantityOfParentsInstances(copy.limitParents);
		}

		private void fillInput(Copy copy, InputNode input) throws Exception {
			if (copy.builtIn != null) {
				input.setInputInstanceOf(copy.builtIn);
				return;
			}
			ResidentNode resident = copy.use == null ? null : residentFor(copy.use.resident);
			if (resident != null) {
				controller.setInputInstanceOf(input, resident);
				fillArguments(copy.use, input.getResidentNodePointer(), input);
				input.updateLabel();
			}
		}

		private void fillArguments(Use use, ResidentNodePointer pointer, Node owner) throws Exception {
			for (int i = 0; i < Math.min(use.arguments.size(), pointer.getNumberArguments()); i++) {
				if (use.arguments.get(i) != null) {
					pointer.addOrdinaryVariable(variableFor(use.arguments.get(i), owner), i);
				}
			}
		}

		private NodeFormulaTree tree(Formula formula, ContextNode owner) throws Exception {
			String name = formula.name;
			EnumSubType subType = formula.subType;
			Object what = formula.what;
			if (what instanceof Ref) {
				what = variableFor((Ref) what, owner);
				name = ((Node) what).getName();
			} else if (what instanceof Use) {
				ResidentNode resident = residentFor(((Use) what).resident);
				if (resident == null) { // it was deleted since: its place in the formula is empty, for the user to fill
					name = " ";
					subType = EnumSubType.NOTHING;
					what = null;
				} else {
					ResidentNodePointer pointer = new ResidentNodePointer(resident, owner);
					fillArguments((Use) what, pointer, owner);
					name = resident.getName();
					what = pointer;
				}
			}
			NodeFormulaTree tree = new NodeFormulaTree(name, formula.type, subType, what);
			tree.setMnemonic(formula.mnemonic);
			for (Formula part : formula.parts) {
				tree.addChild(tree(part, owner));
			}
			return tree;
		}

		private OrdinaryVariable variableFor(Ref wanted, Node user) throws Exception {
			if (made.containsKey(wanted.node)) {
				return (OrdinaryVariable) made.get(wanted.node);
			}
			if (isHere(wanted.node)) {
				return (OrdinaryVariable) wanted.node;
			}
			OrdinaryVariable same = mfrag.getOrdinaryVariableByName(wanted.name);
			if (same == null || same.getValueType() != wanted.type) {
				same = variable(wanted, user.getPosition().x, user.getPosition().y - ABOVE);
			}
			made.put(wanted.node, same); // one for all that name it
			return same;
		}

		/** @return null when the model doesn't have it any more */
		private ResidentNode residentFor(Ref wanted) {
			if (made.containsKey(wanted.node)) {
				return (ResidentNode) made.get(wanted.node);
			}
			for (ResidentNode resident : controller.residents()) {
				if (resident == wanted.node) {
					return resident;
				}
			}
			return model.getDomainResidentNode(wanted.name);
		}

		/** Whether this very node is in the MFrag: nodes with the same name are equal. */
		private boolean isHere(INode node) {
			return mfrag.getNodes().stream().anyMatch(one -> one == node);
		}

		/** A table names the parents and the arguments of its node in its text. */
		private String withNewNames(String table) {
			if (table == null || renamed.isEmpty()) {
				return table;
			}
			Matcher word = Pattern.compile("\\w+").matcher(table);
			StringBuffer text = new StringBuffer();
			while (word.find()) { // in one pass, so that no name is changed twice
				word.appendReplacement(text, Matcher.quoteReplacement(renamed.getOrDefault(word.group(), word.group())));
			}
			return word.appendTail(text).toString();
		}
	}
}
