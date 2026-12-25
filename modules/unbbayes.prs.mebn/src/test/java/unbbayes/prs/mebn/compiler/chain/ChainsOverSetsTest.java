package unbbayes.prs.mebn.compiler.chain;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.LpdParser;
import unbbayes.prs.mebn.compiler.lpd.LpdTree;
import unbbayes.prs.mebn.entity.Type;

/**
 * Chains for scripts whose arms are over different variables (#3227), against the tables that the compiler fills. The node is
 * {@code C(st, tt)}, and its parents are {@code OfAgent(agt)}, {@code OfBoth(agt, pln)}, {@code OfPlan(pln)}, {@code OfNode(st)},
 * {@code Mixed(st, pln)} and {@code Alone()}, each with the states a and b; {@code Twice} is a parent as {@code Twice(st, pln)} and as
 * {@code Twice(tt, pln)}.
 */
public class ChainsOverSetsTest {

	private static final String[] PARENTS = { "OfAgent", "OfBoth", "OfPlan", "OfNode", "Mixed", "Alone" };
	/** the name of the parent through two input nodes; only {@link #twice} has it, to keep the tables of the others small */
	private static final String TWICE = "Twice";
	private static final String[][] VARIABLES = { { "agt" }, { "agt", "pln" }, { "pln" }, { "st" }, { "st", "pln" }, {} };

	private static ResidentNode child;
	private static ResidentNode twice;
	private static Map<String, OrdinaryVariable> variables;

	@BeforeClass
	public static void model() throws Exception {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("sets");
		MFrag frag = new MFrag("frag", mebn);
		mebn.addDomainMFrag(frag);
		variables = new HashMap<String, OrdinaryVariable>();
		for (String name : new String[] { "st", "tt", "agt", "pln", "z" }) {
			Type type = name.equals("tt") ? variables.get("st").getValueType() : mebn.getTypeContainer().createType("Type_" + name);
			OrdinaryVariable variable = new OrdinaryVariable(name, type, frag);
			frag.addOrdinaryVariable(variable);
			variables.put(name, variable);
		}
		child = node(mebn, frag, "C", new String[] { "st", "tt" }, "yes", "no", "maybe");
		for (int i = 0; i < PARENTS.length; i++) {
			child.addParent(node(mebn, frag, PARENTS[i], VARIABLES[i], "a", "b"));
		}
		MFrag home = new MFrag("home", mebn);
		mebn.addDomainMFrag(home);
		ResidentNode of = node(mebn, home, TWICE, new String[] { "st", "pln" }, "a", "b");
		twice = node(mebn, frag, "D", new String[] { "st", "tt" }, "yes", "no", "maybe");
		twice.addParent(child.getParents().get(2));
		for (String own : new String[] { "st", "tt" }) {
			InputNode input = new InputNode(TWICE + "_" + own, frag);
			frag.addInputNode(input);
			input.setInputInstanceOf(of);
			input.getResidentNodePointer().addOrdinaryVariable(variables.get(own), 0);
			input.getResidentNodePointer().addOrdinaryVariable(variables.get("pln"), 1);
			input.updateResidentNodePointer();
			twice.addParent(input);
		}
	}

	private static ResidentNode node(MultiEntityBayesianNetwork mebn, MFrag frag, String name, String[] of, String... states) throws Exception {
		ResidentNode node = new ResidentNode(name, frag);
		for (String variable : of) {
			node.addArgument(variables.get(variable), true);
		}
		for (String state : states) {
			node.addPossibleValue(mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(state));
		}
		frag.addResidentNode(node);
		return node;
	}

	private static GroundNode ground(String script, int agents, int plans) throws Exception {
		return ground(child, script, agents, plans);
	}

	private static GroundNode ground(ResidentNode node, String script, int agents, int plans) throws Exception {
		assertNotNull(script, LpdParser.parse(script).getScript());
		node.setTableFunction(script);
		Map<String, Integer> entities = new HashMap<String, Integer>();
		entities.put("agt", agents);
		entities.put("pln", plans);
		return new GroundNode(node, entities);
	}

	private static ChainBuilder.Result build(String script, GroundNode ground, Random order) {
		LpdTree.Script tree = LpdParser.parse(script).getScript();
		return ChainBuilder.build(tree, ground.input, true, order);
	}

	/** Compares the chain with the compiler's table, and with the chains of two other orders of the instances. */
	private static void same(String script, GroundNode ground, CountingChain chain) throws Exception {
		String what = script + " with " + ground.input.parents.size() + " parents";
		double[] table = GroundNode.sumOut(chain, ground.input);
		assertEquals(what, 0, GroundNode.difference(ground.compile(), table), 1e-6);
		for (int seed = 1; seed <= 2; seed++) {
			ChainBuilder.Result other = build(script, ground, new Random(seed));
			assertNotNull(what + ": " + other.getReason(), other.getChain());
			assertArrayEquals(what + " in another order", table, GroundNode.sumOut(other.getChain(), ground.input), 0);
		}
	}

	/** For 0 to 2 agents and plans, and 3 of one of them. */
	private static void sameAsTheCompiler(String script) throws Exception {
		int[][] sizes = { { 0, 0 }, { 1, 0 }, { 0, 1 }, { 1, 1 }, { 2, 1 }, { 1, 2 }, { 2, 2 }, { 3, 0 }, { 0, 3 }, { 3, 1 } };
		for (int[] size : sizes) {
			GroundNode ground = ground(script, size[0], size[1]);
			ChainBuilder.Result result = build(script, ground, null);
			assertNotNull(script + ": " + result.getReason(), result.getChain());
			same(script, ground, result.getChain());
		}
	}

	/** The first arm that is true decides, whatever the order in which the chain reads agents and plans. */
	@Test
	public void theFirstArmWinsWhateverTheOrder() throws Exception {
		sameAsTheCompiler("if any agt have ( OfAgent = a ) [ yes = 1 ] else if any pln have ( OfPlan = a ) [ no = 1 ] else [ maybe = 1 ]");
		sameAsTheCompiler("if all pln have ( OfPlan = a ) [ yes = .7, no = .3 ] else if any agt have ( OfAgent = b ) [ no = 1 ] else [ maybe = 1 ]");
	}

	/** Two arms over agt and over agt.pln read the same parent. */
	@Test
	public void overlappingSetsReadTheSameParent() throws Exception {
		for (String first : new String[] { "any agt", "all agt", "any pln", "all st.agt" }) {
			for (String second : new String[] { "any agt.pln", "all agt.pln" }) {
				sameAsTheCompiler("if " + first + " have ( OfBoth = a ) [ yes = 1 ] else if " + second + " have ( OfBoth = b ) [ no = 1 ] else [ maybe = 1 ]");
			}
		}
	}

	/** Both arms count the same parent up to a limit. */
	@Test
	public void twoArmsCountTheSameParent() throws Exception {
		sameAsTheCompiler("if any agt have ( OfBoth = a ) [ x = MIN(.2; .1 * CARDINALITY(agt)),"
				+ " if any agt.pln have ( OfBoth = b ) [ yes = x, no = MIN(.3; .1 * CARDINALITY(agt.pln)) ] else [ yes = x, no = .7 ] ]"
				+ " else if all agt.pln have ( OfBoth = b ) [ no = .1 * CARDINALITY(agt.pln) ] else [ maybe = 1 ]");
	}

	/** Every arm counts the instances of its own variables. */
	@Test
	public void eachArmCountsItsOwnInstances() throws Exception {
		sameAsTheCompiler("if all agt have ( OfAgent = a ) [ x = .1 * CARDINALITY(agt), if all pln have ( OfPlan = a ) [ yes = x + .05 * CARDINALITY(pln) ]"
				+ " else [ yes = x ] ] else if any pln have ( OfPlan = b ) [ no = .1 * CARDINALITY(pln) + .01 * CARDINALITY() ] else [ maybe = 1 ]");
	}

	/** An arm over no variable of a parent never reads it, so its comparison is never true, and "~" of it always is. A parent without variables
	 * is read by every arm. */
	@Test
	public void anArmDoesNotReadAParentOverOtherVariables() throws Exception {
		for (String kind : new String[] { "any", "all" }) {
			for (String variable : new String[] { "z", "pln", "st" }) {
				for (String condition : new String[] { "OfAgent = a", "~ OfAgent = a", "OfAgent = a | OfPlan = a", "~ OfAgent = a & ~ OfPlan = a",
						"Alone = a", "~ Alone = a", "OfNode = a", "~ OfNode = a" }) {
					sameAsTheCompiler("if " + kind + " " + variable + " have ( " + condition + " ) [ yes = .1 + .1 * CARDINALITY(" + variable
							+ ") ] else if any agt have ( OfAgent = b ) [ no = 1 ] else [ maybe = 1 ]");
				}
			}
		}
	}

	/** As IsAgentOf in the Lahore models: the arm over st reads only the plans of st, that over tt only those of tt, and that over pln all. */
	@Test
	public void aParentThroughTwoInputNodesIsReadByTheArmsOverEach() throws Exception {
		String row = " have ( Twice = a ) [ yes = .1 + .1 * CARDINALITY(%s) ] else ";
		int chains = 0;
		for (String first : new String[] { "any st", "all st", "any tt", "all pln", "any agt", "all st.tt" }) {
			for (String second : new String[] { "any tt", "all tt", "any pln", "all agt" }) {
				String script = "if " + first + String.format(row, first.substring(4)) + "if " + second + " have ( Twice = b & OfPlan = a ) [ no = 1 ] else "
						+ "if " + second + " have ( ~ Twice = b ) [ no = .5 ] else [ maybe = 1 ]";
				for (int plans = 0; plans <= 2; plans++) {
					for (String one : new String[] { script, script.replace(" & OfPlan = a", "") }) {
						GroundNode ground = ground(twice, one, 1, plans);
						ChainBuilder.Result result = build(one, ground, null);
						if (result.getChain() == null) { // the plans of tt are others than those of OfPlan
							assertTrue(result.getReason(), one == script && plans > 0 && result.getReason().contains("has no parent"));
							continue;
						}
						same(one, ground, result.getChain());
						chains++;
					}
				}
			}
		}
		assertTrue(chains + " chains", chains > 90);
	}

	/** One condition over parents of different sets would need pairs of instances: refused, with the parents' names. */
	@Test
	public void aConditionOverTwoSetsIsRefused() throws Exception {
		String script = "if any agt.pln have ( OfAgent = a & OfPlan = a ) [ yes = 1 ] else [ no = 1 ]";
		ChainBuilder.Result result = build(script, ground(script, 2, 2), null);
		assertNull(result.getChain());
		assertTrue(result.getReason(), result.getReason().contains("OfAgent (over agt)") && result.getReason().contains("OfPlan (over pln)"));
	}

	/** Random scripts over any variables: a chain gives the compiler's table, and the only reason for none is a condition over two sets. */
	@Test
	public void randomScriptsGiveTheCompilersTable() throws Exception {
		Random random = new Random(3227);
		int chains = 0;
		int refused = 0;
		for (int i = 0; i < 300; i++) {
			String script = cases(random, 2);
			GroundNode ground = ground(script, random.nextInt(3), random.nextInt(3));
			ChainBuilder.Result result = build(script, ground, null);
			if (result.getChain() == null) {
				assertTrue(script + ": " + result.getReason(), result.getReason().contains("reads parents of different instances"));
				refused++;
			} else {
				same(script, ground, result.getChain());
				chains++;
			}
		}
		assertTrue(chains + " chains, " + refused + " refused", chains > 150 && refused > 10);
	}

	private static String cases(Random random, int depth) {
		String[] sets = { "agt", "pln", "agt.pln", "pln.agt", "st", "st.agt", "z", "z.pln" };
		StringBuilder script = new StringBuilder();
		for (int arm = random.nextInt(3); arm >= 0; arm--) {
			script.append(random.nextBoolean() ? "if any " : "if all ").append(sets[random.nextInt(sets.length)]).append(" have ( ")
					.append(condition(random, 1)).append(" ) ").append(body(random, depth, sets)).append(" else ");
		}
		return script.append(body(random, depth, sets)).toString();
	}

	private static String body(Random random, int depth, String[] sets) {
		if (depth > 1 && random.nextInt(3) == 0) {
			return "[ " + cases(random, depth - 1) + " ]";
		}
		String set = sets[random.nextInt(sets.length)];
		String[] counts = { "", " + .05 * CARDINALITY(" + set + ")", " + MIN(.1; .06 * CARDINALITY(" + set + "))" };
		return "[ yes = ." + (10 + random.nextInt(30)) + counts[random.nextInt(3)] + ", no = ." + (10 + random.nextInt(30)) + " ]";
	}

	private static String condition(Random random, int depth) {
		switch (depth == 0 ? 3 : random.nextInt(6)) {
		case 0:
			return "( " + condition(random, 0) + " & " + condition(random, 0) + " )";
		case 1:
			return "( " + condition(random, 0) + " | " + condition(random, 0) + " )";
		default:
			return (random.nextInt(3) == 0 ? "~ " : "") + PARENTS[random.nextInt(PARENTS.length)] + (random.nextBoolean() ? " = a" : " = b");
		}
	}
}
