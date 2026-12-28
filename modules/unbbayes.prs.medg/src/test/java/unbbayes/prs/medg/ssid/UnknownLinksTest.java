package unbbayes.prs.medg.ssid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.TreeVariable;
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
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.medg.MultiEntityDecisionNode;
import unbbayes.prs.medg.MultiEntityUtilityNode;

/**
 * MEDG and links that nobody knows (#4193): the expected utilities are compared with a count by hand. MEDG builds its diagram with MEBN's own
 * builder, so MEBN's repairs count here too: unknown links (#4173), links that a condition searches for (#4183), and the steps before (#4199).
 */
public class UnknownLinksTest {

	private MultiEntityBayesianNetwork mebn;
	private SSBN answer;

	@Before
	public void emptyModel() {
		mebn = new MultiEntityBayesianNetwork("Decisions");
	}

	private void type(String name, boolean ordered, String... entities) throws Exception {
		ObjectEntity type = mebn.getObjectEntityContainer().createObjectEntity(name);
		type.setOrdereable(ordered);
		ObjectEntityInstanceOrdereable previous = null;
		for (String entity : entities) {
			if (ordered) {
				new ModelController(mebn).createOrderableEntityInstance(type, entity, previous);
				previous = (ObjectEntityInstanceOrdereable) mebn.getObjectEntityContainer().getEntityInstanceByName(entity);
			} else {
				mebn.getObjectEntityContainer().addEntityInstance(type.addInstance(entity));
			}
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

	private static <N extends ResidentNode> N arguments(N node, MFrag mfrag, String... arguments) throws Exception {
		for (String argument : arguments) {
			node.addArgument(mfrag.getOrdinaryVariableByName(argument), true);
		}
		return node;
	}

	private ResidentNode bool(MFrag mfrag, String name, String table, String... arguments) throws Exception {
		ResidentNode node = new ResidentNode(name, mfrag);
		mfrag.addResidentNode(node);
		node.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
		node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
		node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
		node.setTableFunction(table);
		return arguments(node, mfrag, arguments);
	}

	private ResidentNode link(MFrag mfrag, String name, String type, String table, String... arguments) throws Exception {
		ResidentNode node = new ResidentNode(name, mfrag);
		mfrag.addResidentNode(node);
		node.setTypeOfStates(IResidentNode.OBJECT_ENTITY);
		node.addPossibleValueLink(mebn.getObjectEntityContainer().getObjectEntityByName(type));
		node.setTableFunction(table);
		return arguments(node, mfrag, arguments);
	}

	private ResidentNode decision(MFrag mfrag, String name, String... arguments) throws Exception {
		MultiEntityDecisionNode node = new MultiEntityDecisionNode(name, mfrag);
		node.onAddToMFrag(mfrag);
		for (String state : new String[] { "go", "stay" }) {
			node.addPossibleValueLink(mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(state));
		}
		return arguments(node, mfrag, arguments);
	}

	private ResidentNode utility(MFrag mfrag, String name, String table, String... arguments) throws Exception {
		MultiEntityUtilityNode node = new MultiEntityUtilityNode(name, mfrag);
		node.onAddToMFrag(mfrag);
		node.setTableFunction(table);
		return arguments(node, mfrag, arguments);
	}

	private void input(MFrag mfrag, ResidentNode child, String name, String... arguments) throws Exception {
		InputNode input = new InputNode("I" + mfrag.getInputNodeList().size() + "_" + mfrag.getName(), mfrag);
		mfrag.addInputNode(input);
		input.setInputInstanceOf(mebn.getDomainResidentNode(name));
		for (int i = 0; i < arguments.length; i++) {
			input.getResidentNodePointer().addOrdinaryVariable(mfrag.getOrdinaryVariableByName(arguments[i]), i);
		}
		input.updateLabel();
		mfrag.addEdge(new Edge(input, child));
	}

	/** The condition {@code variable = node(arguments)}. */
	private void condition(MFrag mfrag, String variable, String node, String... arguments) throws Exception {
		ResidentNodePointer pointer = new ResidentNodePointer(mebn.getDomainResidentNode(node), null);
		for (int i = 0; i < arguments.length; i++) {
			pointer.addOrdinaryVariable(mfrag.getOrdinaryVariableByName(arguments[i]), i);
		}
		BuiltInRVEqualTo equal = new BuiltInRVEqualTo();
		NodeFormulaTree formula = new NodeFormulaTree(equal.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, equal);
		formula.setMnemonic(equal.getMnemonic());
		formula.addChild(new NodeFormulaTree(variable, EnumType.OPERAND, EnumSubType.OVARIABLE, mfrag.getOrdinaryVariableByName(variable)));
		formula.addChild(new NodeFormulaTree(node, EnumType.OPERAND, EnumSubType.NODE, pointer));
		ContextNode context = new ContextNode("CX" + mfrag.getContextNodeList().size() + "_" + mfrag.getName(), mfrag);
		mfrag.addContextNode(context);
		context.setFormulaTree(formula);
	}

	private void find(String node, String value, String... arguments) throws Exception {
		ResidentNode resident = mebn.getDomainResidentNode(node);
		ObjectEntityInstance[] entities = new ObjectEntityInstance[arguments.length];
		for (int i = 0; i < arguments.length; i++) {
			entities[i] = mebn.getObjectEntityContainer().getEntityInstanceByName(arguments[i]);
		}
		Entity state = value.equals("true") ? mebn.getBooleanStatesEntityContainer().getTrueStateEntity() : value.equals("false")
				? mebn.getBooleanStatesEntityContainer().getFalseStateEntity() : mebn.getObjectEntityContainer().getEntityInstanceByName(value);
		resident.addRandomVariableFinding(new RandomVariableFinding(resident, entities, state, mebn));
	}

	/** @return the expected utility of each choice of the decision that is asked about, or the probability of each state */
	private Map<String, Double> ask(String node, String... arguments) throws Exception {
		return ask(new SSIDGeneratorBuilder().buildSSBNGenerator(), node, arguments);
	}

	private Map<String, Double> ask(ISSBNGenerator generator, String node, String... arguments) throws Exception {
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		MEBNQueryService service = new MEBNQueryService();
		service.fillKnowledgeBase(mebn, kb);
		List<Query> queries = new ArrayList<Query>();
		Query query = service.createQuery(mebn, node, arguments);
		queries.add(query);
		answer = service.executeQuery(mebn, kb, generator, queries);
		TreeVariable asked = (TreeVariable) SSIDGenerator.nodeOf(answer.getNetwork(), query);
		Map<String, Double> values = new LinkedHashMap<String, Double>();
		for (int i = 0; i < asked.getStatesSize(); i++) {
			values.put(asked.getStateAt(i), (double) asked.getMarginalAt(i));
		}
		return values;
	}

	private void places(boolean known) throws Exception {
		type("Region", false, "R1", "R2");
		type("Thing", false, "X1");
		link(mfrag("At_MFrag", "y:Thing"), "At", "Region", "[R1 = 0.8, R2 = 0.2]", "y");
		bool(mfrag("Rough_MFrag", "q:Region"), "Rough", "[true = 0.3, false = 0.7]", "q");
		find("Rough", "true", "R1");
		find("Rough", "false", "R2");
		if (known) {
			find("At", "R1", "X1");
		}
	}

	private static final String COST = "if any r have ( Rough = true ) [ if any x have ( Act = go ) [ utility = 0 - 100 ] else [ utility = 10 ] ]"
			+ " else [ if any x have ( Act = go ) [ utility = 100 ] else [ utility = 10 ] ]";

	private void costWithTheLink() throws Exception {
		MFrag cost = mfrag("Cost_MFrag", "x:Thing", "r:Region");
		ResidentNode act = decision(cost, "Act", "x");
		ResidentNode utility = utility(cost, "Cost", COST, "x");
		cost.addEdge(new Edge(act, utility));
		input(cost, utility, "Rough", "r");
		condition(cost, "r", "At", "x");
	}

	@Test
	public void knownLinkAtTheUtility() throws Exception {
		places(true);
		costWithTheLink();
		Map<String, Double> utilities = ask("Act", "X1");
		assertEquals(-100, utilities.get("go"), 1e-3);
		assertEquals(10, utilities.get("stay"), 1e-3);
	}

	/** Go is bad if a loaded flight has a senior crew. A table that asks about both takes each flight with its own crew (#4192), in any order. */
	@Test
	public void eachFlightWithItsOwnCrew() throws Exception {
		String old = "if any f.c have ( Loaded = true & Senior = true ) [ if any x have ( Act = go ) [ utility = 0 - 100 ] else [ utility = 10 ] ]"
				+ " else [ if any x have ( Act = go ) [ utility = 100 ] else [ utility = 10 ] ]";
		for (String table : new String[] { old, old.replace("f.c", "c.f") }) {
			for (boolean loadedHasSenior : new boolean[] { true, false }) {
				emptyModel();
				type("Thing", false, "X1");
				type("Flight", false, "F1", "F2");
				type("Crew", false, "C1", "C2");
				link(mfrag("Goal_MFrag", "g:Flight"), "Goal", "Thing", "[X1 = 1]", "g");
				link(mfrag("Team_MFrag", "h:Flight"), "Team", "Crew", "[C1 = 0.5, C2 = 0.5]", "h");
				bool(mfrag("Loaded_MFrag", "l:Flight"), "Loaded", "[true = 0.5, false = 0.5]", "l");
				bool(mfrag("Senior_MFrag", "s:Crew"), "Senior", "[true = 0.5, false = 0.5]", "s");
				MFrag cost = mfrag("Cost_MFrag", "x:Thing", "f:Flight", "c:Crew");
				ResidentNode act = decision(cost, "Act", "x");
				ResidentNode utility = utility(cost, "Cost", table, "x");
				cost.addEdge(new Edge(act, utility));
				input(cost, utility, "Loaded", "f");
				input(cost, utility, "Senior", "c");
				condition(cost, "x", "Goal", "f");
				condition(cost, "c", "Team", "f");
				find("Goal", "X1", "F1");
				find("Goal", "X1", "F2");
				find("Team", loadedHasSenior ? "C1" : "C2", "F1");
				find("Team", loadedHasSenior ? "C2" : "C1", "F2");
				find("Loaded", "true", "F1");
				find("Loaded", "false", "F2");
				find("Senior", "true", "C1");
				find("Senior", "false", "C2");
				Map<String, Double> utilities = ask("Act", "X1");
				assertEquals(table + loadedHasSenior, loadedHasSenior ? -100 : 100, utilities.get("go"), 1e-3);
				assertEquals(10, utilities.get("stay"), 1e-3);
			}
		}
	}

	/** The deprecated generator can't answer this model (#4241). It has to stop and name the utility: a number would be worse than no answer. */
	@Test
	@SuppressWarnings("deprecation")
	public void theDeprecatedGeneratorStopsAtAUtilityOfADecision() throws Exception {
		type("Thing", false, "X1");
		MFrag cost = mfrag("Cost_MFrag", "x:Thing");
		ResidentNode act = decision(cost, "Act", "x");
		cost.addEdge(new Edge(act, utility(cost, "Cost", "if any x have ( Act = go ) [ utility = 100 ] else [ utility = 10 ]", "x")));
		assertEquals(100, ask("Act", "X1").get("go"), 1e-3);
		Map<String, Double> answered;
		try {
			answered = ask(DelegationSSIDGenerator.getInstance(), "Act", "X1");
		} catch (Exception e) {
			assertTrue(String.valueOf(e.getMessage()), String.valueOf(e.getMessage()).contains("Cost"));
			return;
		}
		fail("it answers " + answered);
	}

	/** 0.8 * -100 + 0.2 * 100 = -60. The old answer counted both regions the same: 0. */
	@Test
	public void unknownLinkAtTheUtility() throws Exception {
		places(false);
		costWithTheLink();
		Map<String, Double> utilities = ask("Act", "X1");
		assertEquals(-60, utilities.get("go"), 1e-3);
		assertEquals(10, utilities.get("stay"), 1e-3);
		assertEquals("MEBN's message about the unknown link", 1, answer.getWarningList().size());
	}

	/** The link is in the MFrag of a chance node: Slow is 0.9 in a rough region, else 0.1. P(Slow) = 0.8 * 0.9 + 0.2 * 0.1 = 0.74. */
	@Test
	public void unknownLinkAtAChanceNode() throws Exception {
		places(false);
		MFrag slow = mfrag("Slow_MFrag", "x:Thing", "r:Region");
		ResidentNode node = bool(slow, "Slow", "if any r have ( Rough = true ) [ true = 0.9, false = 0.1 ] else [ true = 0.1, false = 0.9 ]", "x");
		input(slow, node, "Rough", "r");
		condition(slow, "r", "At", "x");
		costOfSlow("x:Thing", "x");
		Map<String, Double> utilities = ask("Act", "X1");
		assertEquals(0.74 * -100 + 0.26 * 100, utilities.get("go"), 1e-3);
		assertEquals(10, utilities.get("stay"), 1e-3);
	}

	/** Random models with one or two things: where each is, whether it is known, what was seen there. Compared with a sum over all cases. */
	@Test
	public void likeASumOverAllCases() throws Exception {
		Random random = new Random(4193);
		for (int k = 0; k < 40; k++) {
			for (boolean searched : new boolean[] { false, true }) {
				emptyModel();
				int things = 1 + random.nextInt(2);
				type("Region", false, "R1", "R2");
				type("Thing", false, things == 1 ? new String[] { "X1" } : new String[] { "X1", "X2" });
				link(mfrag("At_MFrag", "y:Thing"), "At", "Region", "[R1 = 0.8, R2 = 0.2]", "y");
				// what counts is a property of the region, or of the thing that has to be searched for
				bool(mfrag("Rough_MFrag", searched ? "z:Thing" : "z:Region"), "Rough", "[true = 0.3, false = 0.7]", "z");
				MFrag slow = mfrag("Slow_MFrag", "x:Thing", "r:Region");
				String asked = searched ? "r" : "x", counted = searched ? "x" : "r";
				ResidentNode node = bool(slow, "Slow", "if any " + counted + " have ( Rough = true ) [ true = 0.9, false = 0.1 ] else [ true = 0.1, false = 0.9 ]", asked);
				input(slow, node, "Rough", counted);
				condition(slow, "r", "At", "x");
				MFrag seen = mfrag("Seen_MFrag", searched ? "s:Region" : "s:Thing");
				input(seen, bool(seen, "Seen", "if any s have ( Slow = true ) [ true = 0.7, false = 0.3 ] else [ true = 0.2, false = 0.8 ]", "s"), "Slow", "s");
				costOfSlow(searched ? "r:Region" : "x:Thing", asked);

				int roughs = searched ? things : 2, slows = searched ? 2 : things;
				Boolean[] rough = new Boolean[roughs], saw = new Boolean[slows];
				Integer[] at = new Integer[things];
				for (int i = 0; i < things; i++) {
					if (random.nextInt(3) == 0) {
						find("At", "R" + ((at[i] = random.nextInt(2)) + 1), "X" + (i + 1));
					}
				}
				for (int i = 0; i < roughs; i++) {
					if (random.nextInt(2) == 0) {
						find("Rough", String.valueOf(rough[i] = random.nextBoolean()), (searched ? "X" : "R") + (i + 1));
					}
				}
				for (int i = 0; i < slows; i++) {
					if (random.nextInt(2) == 0) {
						find("Seen", String.valueOf(saw[i] = random.nextBoolean()), (searched ? "R" : "X") + (i + 1));
					}
				}
				double all = 0;
				double[] isSlow = new double[slows];
				for (int world = 0; world < 1 << things + roughs + slows; world++) {
					double p = 1;
					for (int i = 0; i < things; i++) {
						int place = world >> i & 1;
						p *= at[i] != null ? (at[i] == place ? 1 : 0) : place == 0 ? 0.8 : 0.2;
					}
					for (int i = 0; i < roughs; i++) {
						boolean is = (world >> things + i & 1) == 0;
						p *= rough[i] != null ? (rough[i] == is ? 1 : 0) : is ? 0.3 : 0.7;
					}
					for (int i = 0; i < slows; i++) {
						boolean any = false;
						if (searched) {
							for (int x = 0; x < things; x++) {
								any |= (world >> x & 1) == i && (world >> things + x & 1) == 0;
							}
						} else {
							any = (world >> things + (world >> i & 1) & 1) == 0;
						}
						boolean is = (world >> things + roughs + i & 1) == 0;
						p *= is == any ? 0.9 : 0.1;
						if (saw[i] != null) {
							p *= saw[i] ? is ? 0.7 : 0.2 : is ? 0.3 : 0.8;
						}
					}
					all += p;
					for (int i = 0; i < slows; i++) {
						isSlow[i] += (world >> things + roughs + i & 1) == 0 ? p : 0;
					}
				}
				double go = 100 - 200 * isSlow[0] / all, others = 0;
				for (int i = 1; i < slows; i++) {
					others += Math.max(10, 100 - 200 * isSlow[i] / all); // the best choice there
				}
				String what = k + ", searched " + searched + ", at " + Arrays.toString(at) + ", rough " + Arrays.toString(rough) + ", seen " + Arrays.toString(saw);
				Map<String, Double> utilities = ask("Act", searched ? "R1" : "X1");
				assertEquals(what, go + others, utilities.get("go"), 1e-2);
				assertEquals(what, 10 + others, utilities.get("stay"), 1e-2);
			}
		}
	}

	private void costOfSlow(String variable, String argument) throws Exception {
		MFrag cost = mfrag("Cost_MFrag", variable);
		ResidentNode act = decision(cost, "Act", argument);
		ResidentNode utility = utility(cost, "Cost", COST.replace("any r have ( Rough", "any " + argument + " have ( Slow").replace("any x have", "any " + argument + " have"), argument);
		cost.addEdge(new Edge(act, utility));
		input(cost, utility, "Slow", argument);
	}

	/** Which things are in the region has to be searched for: Busy(R1) depends on the loud things there, and X1 is there with 0.8. */
	@Test
	public void searchedLink() throws Exception {
		type("Region", false, "R1", "R2");
		type("Thing", false, "X1", "X2");
		link(mfrag("At_MFrag", "y:Thing"), "At", "Region", "[R1 = 0.8, R2 = 0.2]", "y");
		bool(mfrag("Loud_MFrag", "z:Thing"), "Loud", "[true = 0.5, false = 0.5]", "z");
		MFrag busy = mfrag("Slow_MFrag", "r:Region", "x:Thing");
		ResidentNode node = bool(busy, "Slow", "if any x have ( Loud = true ) [ true = 0.9, false = 0.1 ] else [ true = 0.1, false = 0.9 ]", "r");
		input(busy, node, "Loud", "x");
		condition(busy, "r", "At", "x");
		costOfSlow("r:Region", "r");
		find("At", "R2", "X2");
		find("Loud", "true", "X1");
		find("Loud", "true", "X2");
		Map<String, Double> utilities = ask("Act", "R1");
		// the decision about R2 has its own utility, and its best choice adds 10
		assertEquals(0.74 * -100 + 0.26 * 100 + 10, utilities.get("go"), 1e-3);
		assertEquals(10 + 10, utilities.get("stay"), 1e-3);
	}

	/**
	 * X1 is in R2 at T0 and in R1 at T1, and only R2 is rough. Slow at T0 is 0.8; at T1 it is 0.6 after a slow step, else 0.1:
	 * 0.8 * 0.6 + 0.2 * 0.1 = 0.5. Without the parent Rough(R2) of the step before, it would be 0.15.
	 */
	@Test
	public void laterTimeStep() throws Exception {
		type("Region", false, "R1", "R2");
		type("Thing", false, "X1");
		type("TimeStep", true, "T0", "T1");
		bool(mfrag("Rough_MFrag", "q:Region"), "Rough", "[true = 0.3, false = 0.7]", "q");
		link(mfrag("At_MFrag", "y:Thing", "u:TimeStep"), "At", "Region", "[R1 = 0.5, R2 = 0.5]", "y", "u");
		MFrag slow = mfrag("Slow_MFrag", "x:Thing", "t:TimeStep", "p:TimeStep", "r:Region");
		ResidentNode node = bool(slow, "Slow", "if any r have ( Rough = true ) [ true = 0.8, false = 0.2, absurd = 0 ] else if any p have ( Slow = true ) [ true = 0.6, false = 0.4, absurd = 0 ]"
				+ " else [ true = 0.1, false = 0.9, absurd = 0 ]", "x", "t");
		input(slow, node, "Rough", "r");
		input(slow, node, "Slow", "x", "p");
		condition(slow, "r", "At", "x", "t");
		MFrag cost = mfrag("Cost_MFrag", "x:Thing", "t:TimeStep");
		ResidentNode act = decision(cost, "Act", "x", "t");
		ResidentNode utility = utility(cost, "Cost", COST.replace("any r have ( Rough", "any x.t have ( Slow").replace("any x have", "any x.t have"), "x", "t");
		cost.addEdge(new Edge(act, utility));
		input(cost, utility, "Slow", "x", "t");
		find("At", "R2", "X1", "T0");
		find("At", "R1", "X1", "T1");
		find("Rough", "false", "R1");
		find("Rough", "true", "R2");
		Map<String, Double> utilities = ask("Act", "X1", "T1");
		// the decision at T0 has its own utility, and its best choice adds 10
		assertEquals(0.5 * -100 + 0.5 * 100 + 10, utilities.get("go"), 1e-3);
		assertEquals(10 + 10, utilities.get("stay"), 1e-3);
	}
}
