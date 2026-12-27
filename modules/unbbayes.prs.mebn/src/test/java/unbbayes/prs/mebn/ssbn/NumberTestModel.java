package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.After;
import org.junit.Before;

import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.builtInRV.BuiltInRVAnd;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.builtInRV.BuiltInRVOr;
import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/** Builds small models with numbers and asks them, for tests (#2595). */
public abstract class NumberTestModel {

	private Locale locale;
	protected MultiEntityBayesianNetwork mebn;
	private final List<Finding> findings = new ArrayList<Finding>();

	@Before
	public final void emptyModel() {
		locale = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
		clear();
	}

	@After
	public final void restoreLocale() {
		Locale.setDefault(locale);
	}

	protected final void clear() {
		mebn = new MultiEntityBayesianNetwork("Numbers");
		findings.clear();
	}

	protected final ObjectEntity type(String name, String... entities) throws Exception {
		ObjectEntity type = mebn.getObjectEntityContainer().createObjectEntity(name);
		for (String entity : entities) {
			mebn.getObjectEntityContainer().addEntityInstance(type.addInstance(entity));
		}
		return type;
	}

	/** A type whose entities have an order, such as time steps. */
	protected final ObjectEntity ordered(String name, String... entities) throws Exception {
		ModelController controller = new ModelController(mebn);
		ObjectEntity type = mebn.getObjectEntityContainer().createObjectEntity(name);
		type.setOrdereable(true);
		ObjectEntityInstanceOrdereable previous = null;
		for (String entity : entities) {
			controller.createOrderableEntityInstance(type, entity, previous);
			previous = (ObjectEntityInstanceOrdereable) mebn.getObjectEntityContainer().getEntityInstanceByName(entity);
		}
		return type;
	}

	/** @param variables each as {@code name:Type} */
	protected final MFragOf mfrag(String name, String... variables) throws Exception {
		return new MFragOf(name, variables);
	}

	/** An MFrag where each node or input that is added becomes a parent of the resident nodes that come first in {@link #children}. */
	protected final class MFragOf {
		public final MFrag mfrag;
		private final Map<String, OrdinaryVariable> variables = new LinkedHashMap<String, OrdinaryVariable>();
		private final List<ResidentNode> residents = new ArrayList<ResidentNode>();

		private MFragOf(String name, String... variables) throws Exception {
			mfrag = new MFrag(name, mebn);
			mebn.addDomainMFrag(mfrag);
			for (String each : variables) {
				String[] parts = each.split(":");
				OrdinaryVariable variable = new OrdinaryVariable(parts[0], mebn.getObjectEntityContainer().getObjectEntityByName(parts[1]).getType(), mfrag);
				mfrag.addOrdinaryVariable(variable);
				this.variables.put(parts[0], variable);
			}
		}

		private ResidentNode resident(String name, String... arguments) throws Exception {
			ResidentNode node = new ResidentNode(name, mfrag);
			mfrag.addResidentNode(node);
			for (String argument : arguments) {
				node.addArgument(variables.get(argument), true);
			}
			residents.add(node);
			return node;
		}

		public ResidentNode number(String name, String type, String... arguments) throws Exception {
			return number(name, new NodeNumber(NumericType.parse(type)), arguments);
		}

		public ResidentNode number(String name, NodeNumber number, String... arguments) throws Exception {
			ResidentNode node = resident(name, arguments);
			node.setNumber(number);
			return node;
		}

		public ResidentNode bool(String name, String... arguments) throws Exception {
			ResidentNode node = resident(name, arguments);
			node.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
			node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
			node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
			return node;
		}

		public ResidentNode states(String name, List<String> states, String... arguments) throws Exception {
			ResidentNode node = resident(name, arguments);
			node.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
			for (String state : states) {
				node.addPossibleValueLink(mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(state));
			}
			return node;
		}

		/** A node whose states are the entities of a type. */
		public ResidentNode entity(String name, String type, String... arguments) throws Exception {
			ResidentNode node = resident(name, arguments);
			node.setTypeOfStates(IResidentNode.OBJECT_ENTITY);
			node.addPossibleValueLink(mebn.getObjectEntityContainer().getObjectEntityByName(type));
			return node;
		}

		/** An input node, which becomes a parent of all resident nodes that the MFrag has now. */
		public InputNode input(String name, String... arguments) throws Exception {
			InputNode input = new InputNode("I_" + name + "_" + String.join("_", arguments) + "_" + mfrag.getName(), mfrag);
			mfrag.addInputNode(input);
			input.setInputInstanceOf(mebn.getDomainResidentNode(name));
			for (int i = 0; i < arguments.length; i++) {
				input.getResidentNodePointer().addOrdinaryVariable(variables.get(arguments[i]), i);
			}
			input.updateLabel();
			for (ResidentNode child : residents) {
				edge(input, child);
			}
			return input;
		}

		public void edge(Node parent, Node child) throws Exception {
			mfrag.addEdge(new Edge(parent, child));
		}

		/** The condition {@code variable = node(arguments)}. If nobody says what the node is, the link is unknown. */
		public void link(String variable, String node, String... arguments) throws Exception {
			condition(operator(new BuiltInRVEqualTo(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO,
					new NodeFormulaTree(variable, EnumType.OPERAND, EnumSubType.OVARIABLE, variables.get(variable)), node(node, arguments)));
		}

		/** The same as {@code node(arguments) = variable}. */
		public void linkReversed(String variable, String node, String... arguments) throws Exception {
			condition(operator(new BuiltInRVEqualTo(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, node(node, arguments),
					new NodeFormulaTree(variable, EnumType.OPERAND, EnumSubType.OVARIABLE, variables.get(variable))));
		}

		/** The condition {@code node(arguments)}, a Boolean node. */
		public void holds(String node, String... arguments) throws Exception {
			condition(node(node, arguments));
		}

		public NodeFormulaTree isLink(String variable, String node, String... arguments) throws Exception {
			return operator(new BuiltInRVEqualTo(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO,
					new NodeFormulaTree(variable, EnumType.OPERAND, EnumSubType.OVARIABLE, variables.get(variable)), node(node, arguments));
		}

		public NodeFormulaTree isTrue(String node, String... arguments) throws Exception {
			return node(node, arguments);
		}

		public NodeFormulaTree and(NodeFormulaTree a, NodeFormulaTree b) {
			return operator(new BuiltInRVAnd(), EnumType.SIMPLE_OPERATOR, EnumSubType.AND, a, b);
		}

		public NodeFormulaTree or(NodeFormulaTree a, NodeFormulaTree b) {
			return operator(new BuiltInRVOr(), EnumType.SIMPLE_OPERATOR, EnumSubType.OR, a, b);
		}

		public NodeFormulaTree not(NodeFormulaTree a) {
			return operator(new BuiltInRVNot(), EnumType.SIMPLE_OPERATOR, EnumSubType.NOT, a);
		}

		public void condition(NodeFormulaTree formula) {
			ContextNode context = new ContextNode("CX" + mfrag.getContextNodeList().size() + "_" + mfrag.getName(), mfrag);
			mfrag.addContextNode(context);
			context.setFormulaTree(formula);
		}

		private NodeFormulaTree node(String name, String... arguments) throws Exception {
			ResidentNodePointer pointer = new ResidentNodePointer(mebn.getDomainResidentNode(name), null);
			for (int i = 0; i < arguments.length; i++) {
				pointer.addOrdinaryVariable(variables.get(arguments[i]), i);
			}
			return new NodeFormulaTree(name, EnumType.OPERAND, EnumSubType.NODE, pointer);
		}

		private NodeFormulaTree operator(BuiltInRV operator, EnumType type, EnumSubType subType, NodeFormulaTree... operands) {
			NodeFormulaTree formula = new NodeFormulaTree(operator.getName(), type, subType, operator);
			formula.setMnemonic(operator.getMnemonic());
			for (NodeFormulaTree operand : operands) {
				formula.addChild(operand);
			}
			return formula;
		}

		public OrdinaryVariable variable(String name) {
			return variables.get(name);
		}
	}

	protected final void find(String node, String value, String... arguments) {
		findings.add(new Finding(node, arguments, value));
	}

	protected final List<Finding> findings() {
		return findings;
	}

	protected final void forget() {
		findings.clear();
	}

	protected final Answer ask(String node, String... arguments) throws Exception {
		return run(node, arguments).getAnswers().get(0);
	}

	protected final Result run(String node, String... arguments) throws Exception {
		return HeadlessMebn.query(new HeadlessMebn.Model(mebn, null, "", ""), null, findings, Collections.singletonList(new Question(node, arguments)), new Options());
	}
}
