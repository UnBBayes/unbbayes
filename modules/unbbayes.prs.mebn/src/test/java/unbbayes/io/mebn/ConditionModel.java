package unbbayes.io.mebn;

import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.builtInRV.BuiltInRVAnd;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.builtInRV.BuiltInRVExists;
import unbbayes.prs.mebn.builtInRV.BuiltInRVForAll;
import unbbayes.prs.mebn.builtInRV.BuiltInRVIff;
import unbbayes.prs.mebn.builtInRV.BuiltInRVImplies;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.builtInRV.BuiltInRVOr;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/**
 * A small model for the tests of conditions, and the parts to write conditions with (#3545): starships ST0 and ST1; the variables
 * s and st; IsOwnStarship(s), true or false; OperatorSpecies(s) and SensorReport(s), which both have a state Absurd_Reading.
 */
class ConditionModel {

	final MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("Conditions");
	final MFrag mFrag = new MFrag("Ship_MFrag", mebn);
	final ObjectEntity ship;
	final ObjectEntityInstance st0;
	final OrdinaryVariable s;
	final OrdinaryVariable st;
	final ResidentNode own;
	final ResidentNode species;
	final ResidentNode report;

	ConditionModel() throws Exception {
		ModelController edits = new ModelController(mebn);
		mebn.addDomainMFrag(mFrag);
		ship = mebn.getObjectEntityContainer().createObjectEntity("Starship");
		edits.createEntityInstance(ship, "ST0");
		edits.createEntityInstance(ship, "ST1");
		st0 = mebn.getObjectEntityContainer().getEntityInstanceByName("ST0");
		s = variable("s");
		st = variable("st");
		own = resident("IsOwnStarship");
		edits.addBooleanAsPossibleValue(own);
		own.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES); // as the editors and the loader do
		species = resident("OperatorSpecies");
		edits.addPossibleValue(species, "Klingon");
		edits.addPossibleValue(species, "Absurd_Reading");
		report = resident("SensorReport");
		edits.addPossibleValue(report, "Nothing");
		edits.addPossibleValue(report, state(species, "Absurd_Reading")); // one state, two nodes
	}

	private OrdinaryVariable variable(String name) {
		OrdinaryVariable variable = new OrdinaryVariable(name, ship.getType(), mFrag);
		mFrag.addOrdinaryVariable(variable);
		return variable;
	}

	private ResidentNode resident(String name) throws Exception {
		ResidentNode resident = new ResidentNode(name, mFrag);
		mFrag.addResidentNode(resident);
		resident.addArgument(s, true);
		return resident;
	}

	/** Adds a context node with the condition. */
	ContextNode condition(String name, NodeFormulaTree formula) {
		ContextNode context = new ContextNode(name, mFrag);
		mFrag.addContextNode(context);
		context.setFormulaTree(formula);
		return context;
	}

	NodeFormulaTree is(ResidentNode resident, OrdinaryVariable argument) throws Exception {
		ResidentNodePointer pointer = new ResidentNodePointer(resident, null);
		if (argument != null) {
			pointer.addOrdinaryVariable(argument, 0);
		}
		return new NodeFormulaTree(resident.getName(), EnumType.OPERAND, EnumSubType.NODE, pointer);
	}

	Entity state(ResidentNode resident, String name) {
		return resident.getPossibleValueByName(name).getState();
	}

	static NodeFormulaTree variable(OrdinaryVariable variable) {
		return new NodeFormulaTree(variable.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, variable);
	}

	static NodeFormulaTree entity(Entity entity) {
		return new NodeFormulaTree(entity.getName(), EnumType.OPERAND, EnumSubType.ENTITY, entity);
	}

	/** An operand that isn't filled in yet, as the formula editor makes it. */
	static NodeFormulaTree gap() {
		return new NodeFormulaTree("op_1", EnumType.OPERAND, EnumSubType.NOTHING, null);
	}

	static NodeFormulaTree not(NodeFormulaTree operand) {
		return operator(new BuiltInRVNot(), EnumType.SIMPLE_OPERATOR, EnumSubType.NOT, operand);
	}

	static NodeFormulaTree equal(NodeFormulaTree left, NodeFormulaTree right) {
		return operator(new BuiltInRVEqualTo(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, left, right);
	}

	static NodeFormulaTree and(NodeFormulaTree left, NodeFormulaTree right) {
		return operator(new BuiltInRVAnd(), EnumType.SIMPLE_OPERATOR, EnumSubType.AND, left, right);
	}

	static NodeFormulaTree or(NodeFormulaTree left, NodeFormulaTree right) {
		return operator(new BuiltInRVOr(), EnumType.SIMPLE_OPERATOR, EnumSubType.OR, left, right);
	}

	static NodeFormulaTree implies(NodeFormulaTree left, NodeFormulaTree right) {
		return operator(new BuiltInRVImplies(), EnumType.SIMPLE_OPERATOR, EnumSubType.IMPLIES, left, right);
	}

	static NodeFormulaTree iff(NodeFormulaTree left, NodeFormulaTree right) {
		return operator(new BuiltInRVIff(), EnumType.SIMPLE_OPERATOR, EnumSubType.IFF, left, right);
	}

	static NodeFormulaTree exists(NodeFormulaTree body, OrdinaryVariable... variables) {
		return operator(new BuiltInRVExists(), EnumType.QUANTIFIER_OPERATOR, EnumSubType.EXISTS, bound(variables), body);
	}

	static NodeFormulaTree forAll(NodeFormulaTree body, OrdinaryVariable... variables) {
		return operator(new BuiltInRVForAll(), EnumType.QUANTIFIER_OPERATOR, EnumSubType.FORALL, bound(variables), body);
	}

	private static NodeFormulaTree bound(OrdinaryVariable... variables) {
		NodeFormulaTree sequence = new NodeFormulaTree("Var", EnumType.VARIABLE_SEQUENCE, EnumSubType.NOTHING, null);
		for (OrdinaryVariable variable : variables) {
			sequence.addChild(new NodeFormulaTree(variable.getName(), EnumType.VARIABLE, EnumSubType.VARIABLE, variable));
		}
		return sequence;
	}

	private static NodeFormulaTree operator(BuiltInRV operator, EnumType type, EnumSubType subType, NodeFormulaTree... operands) {
		NodeFormulaTree formula = new NodeFormulaTree(operator.getName(), type, subType, operator);
		formula.setMnemonic(operator.getMnemonic());
		for (NodeFormulaTree operand : operands) {
			formula.addChild(operand);
		}
		return formula;
	}
}
