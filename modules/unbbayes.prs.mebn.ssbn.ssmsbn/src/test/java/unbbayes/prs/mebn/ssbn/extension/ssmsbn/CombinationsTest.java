package unbbayes.prs.mebn.ssbn.extension.ssmsbn;

import static org.junit.Assert.assertEquals;

import java.util.Collections;

import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNNode;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;
import unbbayes.prs.mebn.ssbn.extension.ssmsbn.laskeyalgorithm.LaskeySSMSBNGenerator;

/** A table that asks about a flight and a crew takes each flight with its own crew, also when the network is made of sections (#4192). */
public class CombinationsTest {

	private MultiEntityBayesianNetwork mebn;

	@Before
	public void emptyModel() {
		mebn = new MultiEntityBayesianNetwork("Flights");
	}

	private void type(String name, String... entities) throws Exception {
		ObjectEntity type = mebn.getObjectEntityContainer().createObjectEntity(name);
		for (String entity : entities) {
			mebn.getObjectEntityContainer().addEntityInstance(type.addInstance(entity));
		}
	}

	private MFrag mfrag(String name, String... variables) throws Exception {
		MFrag mfrag = new MFrag(name, mebn);
		mebn.addDomainMFrag(mfrag);
		for (String each : variables) {
			String[] parts = each.split(":");
			mfrag.addOrdinaryVariable(new OrdinaryVariable(parts[0], mebn.getObjectEntityContainer().getObjectEntityByName(parts[1]).getType(), mfrag));
		}
		return mfrag;
	}

	/** @param type the type whose entities are the states; null for a Boolean node */
	private ResidentNode node(MFrag mfrag, String name, String type, String table, String argument) throws Exception {
		ResidentNode node = new ResidentNode(name, mfrag);
		mfrag.addResidentNode(node);
		if (type == null) {
			node.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
			node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
			node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
		} else {
			node.setTypeOfStates(IResidentNode.OBJECT_ENTITY);
			node.addPossibleValueLink(mebn.getObjectEntityContainer().getObjectEntityByName(type));
		}
		node.setTableFunction(table);
		node.addArgument(mfrag.getOrdinaryVariableByName(argument), true);
		return node;
	}

	private void input(MFrag mfrag, ResidentNode child, String name, String argument) throws Exception {
		InputNode input = new InputNode("I_" + name, mfrag);
		mfrag.addInputNode(input);
		input.setInputInstanceOf(mebn.getDomainResidentNode(name));
		input.getResidentNodePointer().addOrdinaryVariable(mfrag.getOrdinaryVariableByName(argument), 0);
		input.updateLabel();
		mfrag.addEdge(new Edge(input, child));
	}

	/** The condition {@code variable = node(f)}, and what it is for F1 and F2. */
	private void condition(MFrag mfrag, String variable, String node, String... values) throws Exception {
		ResidentNode resident = mebn.getDomainResidentNode(node);
		ResidentNodePointer pointer = new ResidentNodePointer(resident, null);
		pointer.addOrdinaryVariable(mfrag.getOrdinaryVariableByName("f"), 0);
		BuiltInRVEqualTo equal = new BuiltInRVEqualTo();
		NodeFormulaTree formula = new NodeFormulaTree(equal.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, equal);
		formula.setMnemonic(equal.getMnemonic());
		formula.addChild(new NodeFormulaTree(variable, EnumType.OPERAND, EnumSubType.OVARIABLE, mfrag.getOrdinaryVariableByName(variable)));
		formula.addChild(new NodeFormulaTree(node, EnumType.OPERAND, EnumSubType.NODE, pointer));
		ContextNode context = new ContextNode("CX_" + node, mfrag);
		mfrag.addContextNode(context);
		context.setFormulaTree(formula);
		for (int i = 0; i < values.length; i++) {
			ObjectEntityInstance flight = mebn.getObjectEntityContainer().getEntityInstanceByName("F" + (i + 1));
			resident.addRandomVariableFinding(new RandomVariableFinding(resident, new ObjectEntityInstance[] { flight },
					mebn.getObjectEntityContainer().getEntityInstanceByName(values[i]), mebn));
		}
	}

	@Test
	public void eachFlightWithItsOwnCrew() throws Exception {
		type("Airport", "A1");
		type("Flight", "F1", "F2");
		type("Crew", "C1", "C2");
		String half = "[ true = 0.5, false = 0.5 ]";
		node(mfrag("Goal_MFrag", "g:Flight"), "Goal", "Airport", "[ A1 = 1 ]", "g");
		node(mfrag("Team_MFrag", "h:Flight"), "Team", "Crew", "[ C1 = 0.5, C2 = 0.5 ]", "h");
		node(mfrag("Loaded_MFrag", "l:Flight"), "Loaded", null, half, "l");
		node(mfrag("Senior_MFrag", "s:Crew"), "Senior", null, half, "s");
		MFrag busy = mfrag("Busy_MFrag", "a:Airport", "f:Flight", "c:Crew");
		ResidentNode node = node(busy, "Busy", null, "if any f.c have ( Loaded = true & Senior = true ) [ true = 0.9, false = 0.1 ] else [ true = 0.2, false = 0.8 ]", "a");
		input(busy, node, "Loaded", "f");
		input(busy, node, "Senior", "c");
		condition(busy, "a", "Goal", "A1", "A1");
		condition(busy, "c", "Team", "C2", "C1");

		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		MEBNQueryService service = new MEBNQueryService();
		service.fillKnowledgeBase(mebn, kb);
		LaskeySSMSBNGenerator generator = (LaskeySSMSBNGenerator) new SSMSBNAlgorithmBuilder().buildSSBNGenerator();
		final SSBN[] ssbn = new SSBN[1];
		generator.setBuildLocalDistribution(new SSMSBNBuilderLocalDistribution() {
			@Override
			public void buildLocalDistribution(SSBN built) throws MEBNException, SSBNNodeGeneralException {
				ssbn[0] = built;
				super.buildLocalDistribution(built);
			}
		});
		try {
			service.executeQuery(mebn, kb, generator, Collections.singletonList(service.createQuery(mebn, "Busy", "A1")));
		} catch (ClassCastException e) {
			// #2969: every question stops at the last step, when the sections replace the network. The tables are there by then.
		}

		PotentialTable table = null;
		for (SSBNNode each : ssbn[0].getSsbnNodeList()) {
			table = each.getResident() == node ? ((ProbabilisticNode) each.getProbNode()).getProbabilityFunction() : table;
		}
		assertEquals("Busy(A1) and its four parents", 5, table.variableCount());
		for (int cell = 0; cell < table.tableSize(); cell++) {
			int[] states = table.getMultidimensionalCoord(cell);
			boolean[] loaded = new boolean[2], senior = new boolean[2];
			for (int i = 1; i < states.length; i++) {
				String name = table.getVariableAt(i).getName();
				(name.startsWith("Loaded") ? loaded : senior)[name.charAt(name.length() - 1) - '1'] = isTrue(table, i, states);
			}
			boolean belongs = loaded[0] && senior[1] || loaded[1] && senior[0];
			double yes = belongs ? .9 : .2;
			assertEquals("cell " + cell, isTrue(table, 0, states) ? yes : 1 - yes, table.getValue(cell), 1e-6);
		}
	}

	private static boolean isTrue(PotentialTable table, int variable, int[] states) {
		return table.getVariableAt(variable).getStateAt(states[variable]).equals("true");
	}
}
