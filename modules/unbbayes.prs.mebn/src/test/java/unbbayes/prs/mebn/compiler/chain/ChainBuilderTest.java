package unbbayes.prs.mebn.compiler.chain;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.chain.ChainInput.Parent;
import unbbayes.prs.mebn.compiler.chain.CountingChain.Role;
import unbbayes.prs.mebn.compiler.lpd.LpdParser;
import unbbayes.prs.mebn.compiler.lpd.LpdTree;
import unbbayes.prs.mebn.compiler.exception.InvalidProbabilityRangeException;
import unbbayes.prs.mebn.exception.MEBNException;

/** Tests of {@link ChainBuilder} (#2593): what it builds, what it refuses, and the same table as the compiler's. */
public class ChainBuilderTest {

	/** The conditions of the procurement model's IsProcurementDirectedByIndexes, with two parents per index, with rows that do not count. */
	private static final String PROCUREMENT = "if any ind have ( IndexType = Other & IndexMinValue = GreaterThan3 ) [ true = .8, false = 1 - true, absurd = 0 ]"
			+ " else if any ind have ( IndexType = Other & IndexMinValue = Between2and3 ) [ true = .7, false = 1 - true, absurd = 0 ]"
			+ " else if any ind have ( IndexMinValue = GreaterThan3 ) [ true = .4, false = 1 - true, absurd = 0 ]"
			+ " else [ true = .01, false = .99, absurd = 0 ]";

	private static ResidentNode procurement;
	/** the script of the procurement node as it is in the model, before the tests change it */
	private static String procurementCounts;

	@BeforeClass
	public static void load() throws Exception {
		procurement = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/CGU/Procurement_Indexes_EvidenceAsParent.ubf"))
				.getDomainResidentNode("IsProcurementDirectedByIndexes");
		assertNotNull(procurement);
		procurementCounts = procurement.getTableFunction();
	}

	private static LpdTree.Script parse(String script) {
		LpdParser.Result result = LpdParser.parse(script);
		assertNotNull(script + " " + result.getErrors(), result.getScript());
		return result.getScript();
	}

	private static Parent parent(String name, String instance) {
		return new Parent(name + "_" + instance, name, Arrays.asList("a", "b", "c"), Collections.singletonMap("x", instance));
	}

	/** Parents such as Pa(x) and Pb(x) for n instances, of a node with the states yes and no. */
	private static ChainInput input(int n, String... names) {
		List<Parent> parents = new ArrayList<Parent>();
		for (int i = 1; i <= n; i++) {
			for (String name : names) {
				parents.add(parent(name, "x" + i));
			}
		}
		return new ChainInput(Arrays.asList("yes", "no"), parents);
	}

	private static CountingChain chain(String script, ChainInput input) {
		ChainBuilder.Result result = ChainBuilder.build(parse(script), input, true);
		assertNotNull(result.getReason(), result.getChain());
		return result.getChain();
	}

	private static void refused(String reason, String script, ChainInput input) {
		ChainBuilder.Result result = ChainBuilder.build(parse(script), input);
		assertNull(script, result.getChain());
		assertTrue(result.getReason(), result.getReason().contains(reason));
	}

	/** Compares a script on the procurement node with the compiler's table for 0 to {@code max} indexes. */
	private static void sameAsTheCompiler(String script, int max) throws Exception {
		sameAsTheCompiler(procurement, script, max);
	}

	private static void sameAsTheCompiler(ResidentNode node, String script, int max) throws Exception {
		node.setTableFunction(script);
		for (int n = 0; n <= max; n++) {
			GroundNode ground = new GroundNode(node, n);
			CountingChain chain = chain(script, ground.input);
			assertEquals(n + " instances: " + script, 0, GroundNode.difference(ground.compile(), GroundNode.sumOut(chain, ground.input)), 1e-6);
		}
	}

	// ---------------------------------------------------------------- what is built

	@Test
	public void aChainRemembersTheFirstArmThatIsTrue() {
		CountingChain chain = chain("if any x have ( Pa = a ) [ yes = 1 ] else if any x have ( Pa = b ) [ yes = .5 ] else [ yes = 0 ]", input(3, "Pa"));
		assertEquals(4, chain.nodes.size());
		assertEquals(Arrays.asList("chain2", "Pa_x3"), chain.nodes.get(2).parents);
		assertEquals("one state per arm and one for the else", 3, chain.nodes.get(2).states.size());
		CountingChain.Node child = chain.getChild();
		assertEquals(Role.CHILD, child.role);
		assertEquals(Arrays.asList("yes", "no"), child.states);
		assertEquals(Collections.singletonList("chain3"), child.parents);
		// b first, then a: the first arm of the script decides, not the first instance
		double[] table = GroundNode.sumOut(chain, input(3, "Pa"));
		int column = 1 + 3 * 0 + 9 * 2;
		assertEquals(1, table[column * 2], 0);
		assertArrayEquals(new double[] { .5, .5 }, Arrays.copyOfRange(table, 2 * (1 + 3 * 2 + 9 * 2), 2 * (1 + 3 * 2 + 9 * 2) + 2), 0);
	}

	@Test
	public void manyArmsNeedOneStateEach() {
		StringBuilder script = new StringBuilder();
		List<String> states = new ArrayList<String>();
		for (int i = 0; i < 40; i++) {
			states.add("s" + i);
			script.append("if any x have ( Pa = s").append(i).append(" ) [ yes = ").append(i / 100.0).append(" ] else ");
		}
		states.add("other");
		List<Parent> parents = new ArrayList<Parent>();
		for (int i = 0; i < 3; i++) {
			parents.add(new Parent("Pa" + i, "Pa", states, Collections.singletonMap("x", "x" + i)));
		}
		CountingChain chain = chain(script + "[ yes = .9 ]", new ChainInput(Arrays.asList("yes", "no"), parents));
		assertEquals(41, chain.nodes.get(2).states.size());
	}

	@Test
	public void anInstanceWithSeveralParentsGetsAYesNoNode() {
		CountingChain chain = chain("if any x have ( Pa = a & Pb = b ) [ yes = 1 ] else [ yes = 0 ]", input(3, "Pa", "Pb"));
		CountingChain.Node instance = chain.nodes.get(1);
		assertEquals(Role.INSTANCE, instance.role);
		assertEquals(Arrays.asList("Pa_x2", "Pb_x2"), instance.parents);
		assertEquals(2, instance.states.size());
		assertTrue(instance.states.contains("yes") && instance.states.contains("no"));
		assertEquals(Arrays.asList("chain1", "instance2"), chain.nodes.get(2).parents);
	}

	@Test
	public void anyAndAllAreFalseOverNothing() {
		for (String kind : new String[] { "any", "all" }) {
			CountingChain chain = chain("if " + kind + " x have ( Pa = a ) [ yes = 1 ] else [ yes = .25 ]", input(0));
			assertEquals(1, chain.nodes.size());
			assertArrayEquals(new double[] { .25, .75 }, chain.getChild().getTable(), 0);
		}
	}

	@Test
	public void theOrderOfTheParentsDoesNotMatter() {
		String script = "if any x have ( Pa = a & ~ Pb = b ) [ yes = 1 ] else if all x have ( Pb = c ) [ yes = .5 ] else [ yes = 0 ]";
		ChainInput input = input(2, "Pa", "Pb");
		List<Parent> shuffled = Arrays.asList(input.parents.get(3), input.parents.get(0), input.parents.get(2), input.parents.get(1));
		ChainInput other = new ChainInput(input.states, shuffled);
		double[] table = GroundNode.sumOut(chain(script, input), input);
		double[] otherTable = GroundNode.sumOut(chain(script, other), other);
		int[] weight = { 3, 27, 9, 1 }; // of Pa_x1, Pb_x1, Pa_x2, Pb_x2 in the shuffled table
		for (int column = 0; column < 81; column++) {
			int moved = 0;
			for (int i = 0, rest = column; i < 4; i++, rest /= 3) {
				moved += rest % 3 * weight[i];
			}
			assertEquals(table[column * 2], otherTable[moved * 2], 0);
		}
	}

	// ---------------------------------------------------------------- the size

	@Test
	public void theSizesDoNotOverflow() {
		ChainBuilder.Result result = ChainBuilder.build(parse("if any x have ( Pa = a ) [ yes = 1 ] else [ yes = 0 ]"), input(1000, "Pa"));
		assertEquals(BigInteger.valueOf(3).pow(1000).multiply(BigInteger.valueOf(2)), result.getTableCells());
		assertNotNull(result.getChain());
		BigInteger cells = BigInteger.ZERO;
		for (CountingChain.Node node : result.getChain().nodes) {
			cells = cells.add(BigInteger.valueOf(node.getTable().length));
		}
		assertEquals("the cells worked out before are those built", cells, result.getChainCells());
	}

	@Test
	public void aChainThatIsNotSmallerIsNotBuilt() {
		refused("not smaller than the table", "if any x have ( Pa = a ) [ yes = 1 ] else [ yes = 0 ]", input(1, "Pa"));
		assertNotNull(ChainBuilder.build(parse("if any x have ( Pa = a ) [ yes = 1 ] else [ yes = 0 ]"), input(4, "Pa")).getChain());
	}

	/**
	 * Ten arms of all over ten parents per instance: 1,024 letters and 1,024 states, each within its own limit. Together they are too much
	 * work, and that is found while the states are looked for, not after it.
	 */
	@Test(timeout = 20000)
	public void tooManyLettersTimesStatesAreRefusedEarly() {
		StringBuilder script = new StringBuilder();
		List<Parent> parents = new ArrayList<Parent>();
		for (int i = 0; i < 10; i++) {
			script.append("if all x have ( P").append(i).append(" = a ) [ yes = .").append(10 + i).append(" ] else ");
			for (String instance : new String[] { "x1", "x2", "x3" }) {
				parents.add(new Parent("P" + i + "_" + instance, "P" + i, Arrays.asList("a", "b"), Collections.singletonMap("x", instance)));
			}
		}
		refused("too much work", script + "[ yes = .9 ]", new ChainInput(Arrays.asList("yes", "no"), parents));
	}

	/**
	 * Nine arms of all over nine parents per instance are just under the limit of letters times states, and 300 instances must not repeat
	 * that work 300 times before the chain is found to be too large.
	 */
	@Test(timeout = 20000)
	public void manyInstancesJustUnderTheWorkLimitAreRefusedEarly() {
		StringBuilder script = new StringBuilder();
		List<Parent> parents = new ArrayList<Parent>();
		for (int i = 0; i < 9; i++) {
			script.append("if all x have ( P").append(i).append(" = a ) [ yes = .").append(10 + i).append(" ] else ");
			for (int instance = 1; instance <= 300; instance++) {
				parents.add(new Parent("P" + i + "_x" + instance, "P" + i, Arrays.asList("a", "b"), Collections.singletonMap("x", "x" + instance)));
			}
		}
		refused("too large", script + "[ yes = .9 ]", new ChainInput(Arrays.asList("yes", "no"), parents));
	}

	/** The cells worked out while the instances are read are those of the tables that are built, also with nodes per instance and counts. */
	@Test
	public void theCellsWorkedOutAreThoseBuilt() {
		String script = "if any x have ( Pa = a & Pb = b ) [ yes = MIN(.6; .2 * CARDINALITY(x)) ] else if all x have ( Pa = c ) [ yes = .5 ] else [ yes = 0 ]";
		for (int n = 0; n < 12; n++) {
			ChainBuilder.Result result = ChainBuilder.build(parse(script), input(n, "Pa", "Pb"), true);
			long cells = 0;
			for (CountingChain.Node node : result.getChain().nodes) {
				cells += node.getTable().length;
			}
			assertEquals(BigInteger.valueOf(cells), result.getChainCells());
		}
	}

	// ---------------------------------------------------------------- what is refused

	@Test
	public void whatIsNotUnderstoodGetsAReason() {
		String[][] scripts = { { "no if", "[ yes = 1 ]" }, { "empty", " " },
				{ "negative", "if any x have ( Pa = a ) [ yes = 1 - .4 * CARDINALITY(x) ] else [ yes = 0 ]" },
				{ "the function", "if any x have ( Pa = a ) [ yes = UNIFORM() ] else [ yes = 0 ]" },
				{ "is over x, not over X", "if any x have ( Pa = a ) [ yes = 1 ] else if any X have ( Pa = b ) [ yes = 1 ] else [ yes = 0 ]" },
				{ "not a parent", "if any x have ( C = a ) [ yes = 1 ] else [ yes = 0 ]" },
				{ "not a state", "if any x have ( Pa = d ) [ yes = 1 ] else [ yes = 0 ]" },
				{ "not a state", "if any x have ( Pa = a | Pa = A1 ) [ yes = 1 ] else [ yes = 0 ]" },
				{ "not a comparison with a state", "if any x have ( Pa = Pb ) [ yes = 1 ] else [ yes = 0 ]" },
				{ "not a comparison with a state", "if any x have ( Pa = PB ) [ yes = 1 ] else [ yes = 0 ]" },
				{ "other arguments", "if any x have ( Pa(t) = a ) [ yes = 1 ] else [ yes = 0 ]" },
				{ "negative", "if any x have ( Pa = a ) [ yes = .1 - .2 ] else [ yes = 0 ]" },
				{ "less than 1", "if any x have ( Pa = a ) [ yes = 0, no = 0 ] else [ yes = 0 ]" },
				{ "less than 1", "if any x have ( Pa = a ) [ yes = .5, no = .4 ] else [ yes = 0 ]" },
				{ "less than 1", "if any x have ( Pa = a ) [ yes = 1 ] else [ yes = .5, no = .4999 ]" },
				{ "not a number", "if any x have ( Pa = a ) [ yes = 1 / 0 ] else [ yes = 0 ]" },
				{ "twice", "if any x have ( Pa = a ) [ yes = .1, yes = .2 ] else [ yes = 0 ]" },
				{ "not known before", "if any x have ( Pa = a ) [ yes = 1 - no, no = .2 ] else [ yes = 0 ]" } };
		for (String[] script : scripts) {
			if (script[1].trim().isEmpty()) {
				LpdTree.Script empty = LpdParser.parse(script[1]).getScript();
				assertTrue(empty == null || ChainBuilder.build(empty, input(3, "Pa", "Pb")).getReason().contains(script[0]));
			} else {
				refused(script[0], script[1], input(3, "Pa", "Pb"));
			}
		}
	}

	@Test
	public void parentsThatDoNotFitGetAReason() {
		String script = "if any x have ( Pa = a & Pb = b ) [ yes = 1 ] else [ yes = 0 ]";
		List<Parent> parents = new ArrayList<Parent>(input(3, "Pa", "Pb").parents);
		parents.remove(3);
		refused("has no parent Pb", script, new ChainInput(Arrays.asList("yes", "no"), parents));
		parents.add(new Parent("Pb", "Pb", Arrays.asList("a", "b"), Collections.<String, String>emptyMap()));
		refused("belongs to no instance", script, new ChainInput(Arrays.asList("yes", "no"), parents));
		parents = new ArrayList<Parent>(input(3, "Pa", "Pb").parents);
		parents.add(new Parent("another", "Pb", Arrays.asList("a", "b"), Collections.singletonMap("x", "x1")));
		refused("has two parents Pb", script, new ChainInput(Arrays.asList("yes", "no"), parents));
		Parent taken = new Parent("chain2", "Pa", Arrays.asList("a", "b"), Collections.singletonMap("x", "x1"));
		refused("the name of a node of the chain", script, new ChainInput(Arrays.asList("yes", "no"), Collections.singletonList(taken)));
		Parent same = new Parent("same", "Pa", Arrays.asList("a", "b"), Collections.singletonMap("x", "x1"));
		refused("two parents have the id", script, new ChainInput(Arrays.asList("yes", "no"), Arrays.asList(same, same)));
		refused("differ only in case", "if any x have ( Pa = a ) [ yes = 1 ] else [ yes = 0 ]", new ChainInput(Arrays.asList("yes", "no"),
				Arrays.asList(parent("Pa", "x1"), parent("Pa", "X1"), parent("Pa", "x2"))));
		Map<String, String> two = new LinkedHashMap<String, String>();
		two.put("x", "x1");
		two.put("y", "y1");
		refused("parents of different instances: Pa (over x.y) and Pb (over x)", script, new ChainInput(Arrays.asList("yes", "no"),
				Arrays.asList(new Parent("Pa", "Pa", Arrays.asList("a", "b"), two), parent("Pb", "x1"))));
		refused("Pa is a parent over x and over x.y", "if any x have ( Pa = a ) [ yes = 1 ] else [ yes = 0 ]", new ChainInput(
				Arrays.asList("yes", "no"), Arrays.asList(parent("Pa", "x1"), new Parent("both", "Pa", Arrays.asList("a", "b"), two))));
	}

	// ---------------------------------------------------------------- against the compiler

	@Test
	public void theProcurementConditionsGiveTheCompilersTable() throws Exception {
		sameAsTheCompiler(PROCUREMENT, 3);
	}

	@Test
	public void nestedArmsVariablesAndUndeclaredStates() throws Exception {
		sameAsTheCompiler("if all ind have ( ~ IndexType = IE ) [ x = .2, if any ind have ( IndexMinValue = GreaterThan3 ) [ true = x * 2 ]"
				+ " else if all ind have ( IndexType = ILC | IndexType = ILG ) [ false = MAX(x; .1), true = .1 ] else [ absurd = x ] ]"
				+ " else if any ind have ( IndexType = Other ) [ true = 1 ] else [ true = .3, false = .3 ]", 2);
	}

	/** The row that is refused above is one that the compiler refuses, and one that is just enough is normalized by both. */
	@Test
	public void aCompleteRowMustAddUpToOneAsInTheCompiler() throws Exception {
		String script = "if any ind have ( IndexType = Other ) [ true = .5, false = .3, absurd = X ] else [ true = 1 ]";
		procurement.setTableFunction(script.replace("X", ".1"));
		GroundNode ground = new GroundNode(procurement, 1);
		try {
			ground.compile();
			fail("the compiler takes a row that adds up to .9");
		} catch (InvalidProbabilityRangeException expected) {
			refused("less than 1", script.replace("X", ".1"), ground.input);
		}
		sameAsTheCompiler(script.replace("X", ".19998"), 1);
	}

	/** A node that is its own parent over the previous step (tPrev), as the engine builds it. */
	@Test
	public void aRecursiveNodeGivesTheCompilersTable() throws Exception {
		ResidentNode distance = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf")).getDomainResidentNode("DistFromOwn");
		sameAsTheCompiler(distance, "if any tPrev have ( DistFromOwn = OutOfRange ) [ OutOfRange = .6, TorpedoRange = .4 ]"
				+ " else if all tPrev have ( DistFromOwn = TorpedoRange ) [ TorpedoRange = 1 ] else [ Phaser1Range = .7 ]", 3);
	}

	/** Random scripts of any and all, nested, with and, or and not. The seed is fixed. */
	@Test
	public void randomScriptsGiveTheCompilersTable() throws Exception {
		Random random = new Random(2593);
		for (int i = 0; i < 60; i++) {
			sameAsTheCompiler(cases(random, 2), 2);
		}
	}

	// ---------------------------------------------------------------- counts

	/** A cap of 4 matches leaves 5 states, none and 1 to 4, however many instances there are. */
	@Test
	public void aCountStopsAtItsCap() {
		CountingChain chain = chain("if any x have ( Pa = a ) [ yes = MIN(.10; .025 * CARDINALITY(x)) ] else [ yes = .5 ]", input(30, "Pa"));
		CountingChain.Node last = chain.nodes.get(29);
		assertEquals(5, last.states.size());
		assertEquals(5 * 5 * 3, last.getTable().length);
		CountingChain uncapped = chain("if any x have ( Pa = a ) [ yes = .025 * CARDINALITY(x) ] else [ yes = .5 ]", input(30, "Pa"));
		assertEquals("without a cap every count is kept", 31, uncapped.nodes.get(29).states.size());
	}

	/** The count of an arm that an earlier arm has overruled is dropped, so the counts of several arms add up and do not multiply. */
	@Test
	public void theCountsOfSeveralArmsAddUp() {
		CountingChain chain = chain("if any x have ( Pa = a ) [ yes = MIN(.4; .1 * CARDINALITY(x)) ]"
				+ " else if any x have ( Pa = b ) [ yes = MIN(.9; .15 * CARDINALITY(x)) ] else [ yes = 0 ]", input(20, "Pa"));
		assertEquals(4 + 6 + 1, chain.nodes.get(19).states.size());
	}

	@Test
	public void theProcurementModelsOwnScriptGivesTheCompilersTable() throws Exception {
		assertTrue(procurementCounts, procurementCounts.toLowerCase().contains("cardinality"));
		sameAsTheCompiler(procurementCounts, 3);
	}

	@Test
	public void theStarTrekScriptsWithCountsGiveTheCompilersTable() throws Exception {
		ResidentNode danger = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf")).getDomainResidentNode("DangerToSelf");
		String script = danger.getTableFunction();
		assertTrue(script, script.toLowerCase().contains("cardinality"));
		sameAsTheCompiler(danger, script, 3);
	}

	/** Which clause a count refers to: the nearest with those variables, else 0; after all, every instance; without variables, the parents. */
	@Test
	public void aCountRefersToTheClauseThatTheCompilerTakes() throws Exception {
		String[] scripts = {
				"if all ind have ( ~ IndexType = IE ) [ true = .1 * CARDINALITY(ind) ] else [ true = .5 ]",
				"if any ind have ( IndexType = IE ) [ if any ind have ( IndexMinValue = GreaterThan3 ) [ true = .1 * CARDINALITY(ind) ]"
						+ " else [ true = .3 * CARDINALITY(IND) ] ] else [ true = .5 + .1 * CARDINALITY(ind) ]",
				"if any ind have ( IndexType = IE ) [ true = .2 + CARDINALITY(proc) ] else [ true = .05 * CARDINALITY() ]",
				"if any ind have ( IndexType = IE ) [ x = .1 * CARDINALITY(ind), if any ind have ( IndexMinValue = GreaterThan3 )"
						+ " [ true = x + .2 * CARDINALITY(ind) ] else [ true = x ] ] else [ true = 0 ]" };
		for (String script : scripts) {
			sameAsTheCompiler(script, 3);
		}
	}

	/** Random scripts as above, whose rows count. The seed is fixed. */
	@Test
	public void randomScriptsWithCountsGiveTheCompilersTable() throws Exception {
		Random random = new Random(25931);
		for (int i = 0; i < 60; i++) {
			String script = cases(random, 2);
			StringBuilder counting = new StringBuilder();
			for (String part : script.split("(?<=true = )")) {
				counting.append(part);
				if (part.endsWith("true = ")) {
					counting.append(new String[] { "", ".05 * CARDINALITY(ind) + ", "MIN(.2; .15 * CARDINALITY(ind)) + ", ".1 * MAX(1; CARDINALITY(ind)) + ",
							".02 * CARDINALITY() + " }[random.nextInt(5)]);
				}
			}
			sameAsTheCompiler(counting.toString(), i % 6 == 0 ? 3 : 2);
		}
	}

	/** A count too large for the row: the compiler fails on that table, and there is no chain; with fewer instances both work. */
	@Test
	public void aCountThatMakesARowInvalidIsRefusedAsByTheCompiler() throws Exception {
		String script = "if any ind have ( IndexType = IE ) [ true = 1 - .4 * CARDINALITY(ind), false = .4 * CARDINALITY(ind), absurd = 0 ] else [ true = 1 ]";
		sameAsTheCompiler(script, 2);
		GroundNode ground = new GroundNode(procurement, 3);
		try {
			ground.compile();
			fail("the compiler takes a negative probability");
		} catch (InvalidProbabilityRangeException expected) {
			refused("negative", script, ground.input);
		}
	}

	/** The compiler checks every row once with its counts at 0, before it looks at any instance, so such a script never compiles. */
	@Test
	public void aRowThatIsInvalidWithACountOfZeroIsRefusedAsByTheCompiler() throws Exception {
		String[][] scripts = { { "less than 1", "if any ind have ( IndexType = IE ) [ true = .1 * CARDINALITY(ind), false = .9, absurd = 0 ] else [ true = 0 ]" },
				{ "negative", "if any ind have ( IndexType = IE ) [ true = MIN(.3; CARDINALITY(ind) - .05) ] else [ true = 0 ]" },
				{ "negative", "if all ind have ( IndexType = IE ) [ true = CARDINALITY(ind) - .5 ] else [ true = 0 ]" } };
		for (String[] script : scripts) {
			for (int n = 1; n <= 2; n++) {
				refusedByBoth(script[0], script[1], n);
			}
		}
		// valid at 0, which is no state of the chain: none, 1 and 2 matches are
		CountingChain chain = chain("if any x have ( Pa = a ) [ yes = MIN(.2; .1 * CARDINALITY(x)) ] else [ yes = .5 ]", input(9, "Pa"));
		assertEquals(3, chain.nodes.get(8).states.size());
	}

	/** The compiler compares the names of variables and parents exactly, except in CARDINALITY. */
	@Test
	public void aNameInAnotherCaseIsNotTheSameName() throws Exception {
		String script = "if any ind have ( IndexType = IE ) [ true = 1 ] else [ true = 0 ]";
		procurement.setTableFunction(script.replace("any ind", "any IND"));
		GroundNode ground = new GroundNode(procurement, 2);
		for (int column = 0; column < ground.compile().length / 3; column++) {
			assertEquals("the arm over IND matches nothing", 0, ground.compile()[column * 3 + 1], 1e-6);
		}
		refused("not over IND", script.replace("any ind", "any IND"), ground.input);
		refusedByBoth("other arguments", script.replace("IndexType =", "IndexType(IND) ="), 2);
		refusedByBoth("not a parent", script.replace("IndexType", "indextype"), 2);
		sameAsTheCompiler("if any ind have ( IndexType = IE ) [ true = .1 * CARDINALITY(IND) ] else [ true = 0 ]", 2);
	}

	/** Random rows that declare every state, and names in another case: where there is a chain, the compiler gives the same table. */
	@Test
	public void aChainIsOnlyBuiltForWhatTheCompilerTakes() throws Exception {
		Random random = new Random(3165);
		String[] counts = { "CARDINALITY(ind)", "CARDINALITY(IND)", "CARDINALITY()", "MIN(2; CARDINALITY(ind))", "1" };
		int chains = 0;
		int refused = 0;
		for (int i = 0; i < 200; i++) {
			String value = "." + (5 + random.nextInt(40)) + (random.nextBoolean() ? " + " : " - ") + ".0" + (1 + random.nextInt(9)) + " * "
					+ counts[random.nextInt(counts.length)];
			String rest = random.nextInt(3) == 0 ? "." + (50 + random.nextInt(50)) : "1 - true";
			String script = (random.nextBoolean() ? "if any " : "if all ") + (random.nextInt(8) == 0 ? "IND" : "ind") + " have ( "
					+ (random.nextInt(8) == 0 ? "indextype" : "IndexType") + " = IE ) [ true = " + value + ", false = " + rest
					+ ", absurd = 0 ] else [ true = .5 ]";
			procurement.setTableFunction(script);
			GroundNode ground = new GroundNode(procurement, 1 + i % 2);
			ChainBuilder.Result result = ChainBuilder.build(parse(script), ground.input, true);
			if (result.getChain() == null) {
				refused++;
			} else {
				chains++;
				assertEquals(script, 0, GroundNode.difference(ground.compile(), GroundNode.sumOut(result.getChain(), ground.input)), 1e-6);
			}
		}
		assertTrue(chains + " chains, " + refused + " refused", chains > 50 && refused > 50);
	}

	private static void refusedByBoth(String reason, String script, int n) throws Exception {
		procurement.setTableFunction(script);
		GroundNode ground = new GroundNode(procurement, n);
		boolean compiles = true;
		try {
			ground.compile();
		} catch (MEBNException expected) {
			compiles = false;
		}
		assertFalse("the compiler takes " + script, compiles);
		refused(reason, script, ground.input);
	}

	/** 200 instances with a cap of 4 against the binomial distribution. */
	@Test
	public void manyInstancesWithACapGiveTheBinomialAnswer() throws Exception {
		int n = 200;
		double prior = .015;
		ChainInput input = input(n, "Pa");
		ChainBuilder.Result result = ChainBuilder.build(parse("if any x have ( Pa = a ) [ yes = MIN(.8; .2 * CARDINALITY(x)) ] else [ yes = .05 ]"), input);
		assertNotNull(result.getReason(), result.getChain());
		double expected = 0;
		double left = 1;
		double term = Math.pow(1 - prior, n);
		for (int k = 0; k < 4; k++) {
			expected += term * (k == 0 ? .05 : .2 * k);
			left -= term;
			term *= (n - k) / (k + 1.0) * prior / (1 - prior);
		}
		expected += .8 * left;
		Map<String, double[]> priors = Collections.singletonMap("Pa", new double[] { prior, .5, .5 - prior });
		assertEquals(expected, marginal(GroundNode.network(result.getChain(), input, priors), "child", "yes"), 1e-6);
	}

	/** Two counts in one row need every combination of them; beyond the limit the row is refused before any is worked out. */
	@Test
	public void tooManyCombinationsOfCountsAreRefused() {
		String script = "if any x have ( Pa = a ) [ y = .001 * CARDINALITY(x), if any x have ( Pa = b ) [ yes = y + .001 * CARDINALITY(x) ] else [ yes = 0 ] ]"
				+ " else [ yes = 0 ]";
		assertNotNull(ChainBuilder.build(parse(script), input(10, "Pa")).getChain());
		refused("combinations of counts", script, input(100, "Pa"));
	}

	private static String cases(Random random, int depth) {
		StringBuilder script = new StringBuilder();
		for (int arm = random.nextInt(3); arm >= 0; arm--) {
			script.append(random.nextBoolean() ? "if any" : "if all").append(" ind have ( ").append(condition(random, 2)).append(" ) ")
					.append(body(random, depth)).append(" else ");
		}
		return script.append(body(random, depth)).toString();
	}

	private static String body(Random random, int depth) {
		if (depth > 1 && random.nextInt(3) == 0) {
			return "[ " + cases(random, depth - 1) + " ]";
		}
		int p = random.nextInt(50);
		return "[ true = ." + (10 + p) + (random.nextBoolean() ? "" : ", false = ." + (10 + random.nextInt(30))) + " ]";
	}

	private static String condition(Random random, int depth) {
		String[] types = { "IE", "ILC", "ILG", "ISG", "Other" };
		String[] values = { "Between0and1", "Between1and2", "Between2and3", "GreaterThan3" };
		switch (depth == 0 ? 3 : random.nextInt(5)) {
		case 0:
			return "( " + condition(random, depth - 1) + " & " + condition(random, depth - 1) + " )";
		case 1:
			return "( " + condition(random, depth - 1) + " | " + condition(random, depth - 1) + " )";
		case 2:
			return "~ ( " + condition(random, depth - 1) + " )";
		default:
			return random.nextBoolean() ? "IndexType = " + types[random.nextInt(types.length)]
					: "IndexMinValue = " + values[random.nextInt(values.length)];
		}
	}

	// ---------------------------------------------------------------- at sizes where the table cannot be built

	/** An OR of n parents: the chain and the chain written by hand for #1218 give the same answers, before and after a finding. */
	@Test
	public void aLargeOrEqualsTheChainWrittenByHand() throws Exception {
		int n = 100;
		double prior = .01;
		List<Parent> parents = new ArrayList<Parent>();
		for (int i = 1; i <= n; i++) {
			parents.add(new Parent("P" + i, "Parent", Arrays.asList("No", "Yes"), Collections.singletonMap("o", "e" + i)));
		}
		ChainInput input = new ChainInput(Arrays.asList("No", "Yes"), parents);
		ChainBuilder.Result result = ChainBuilder.build(parse("if any o have ( Parent = Yes ) [ Yes = 1, No = 0 ] else [ Yes = 0, No = 1 ]"), input);
		assertNotNull(result.getReason(), result.getChain());
		Map<String, double[]> priors = Collections.singletonMap("Parent", new double[] { 1 - prior, prior });
		ProbabilisticNetwork built = GroundNode.network(result.getChain(), input, priors);

		List<CountingChain.Node> nodes = new ArrayList<CountingChain.Node>();
		String previous = "P1";
		for (int i = 2; i <= n; i++) {
			String id = i == n ? "child" : "C" + i;
			nodes.add(new CountingChain.Node(i == n ? Role.CHILD : Role.CHAIN, id, Arrays.asList("No", "Yes"), Arrays.asList(previous, "P" + i),
					new double[] { 1, 0, 0, 1, 0, 1, 0, 1 }));
			previous = id;
		}
		ProbabilisticNetwork byHand = GroundNode.network(new CountingChain(nodes), input, priors);

		assertEquals(1 - Math.pow(1 - prior, n), marginal(built, "child", "Yes"), 1e-6);
		assertEquals(marginal(byHand, "child", "Yes"), marginal(built, "child", "Yes"), 1e-6);
		for (ProbabilisticNetwork net : Arrays.asList(built, byHand)) {
			ProbabilisticNode child = (ProbabilisticNode) net.getNode("child");
			child.addFinding(child.getStateIndex("Yes"));
			net.updateEvidences();
		}
		assertEquals(prior / (1 - Math.pow(1 - prior, n)), marginal(built, "P1", "Yes"), 1e-6);
		assertEquals(marginal(byHand, "P" + n, "Yes"), marginal(built, "P" + n, "Yes"), 1e-6);
	}

	/** The procurement conditions over 50 indexes against the closed form: an arm decides if some index makes it true and none an earlier one. */
	@Test
	public void manyProcurementIndexesGiveTheClosedForm() throws Exception {
		int n = 50;
		ChainInput one = new GroundNode(procurement, 1).input;
		List<Parent> parents = new ArrayList<Parent>();
		for (int i = 1; i <= n; i++) {
			for (Parent parent : one.parents) {
				parents.add(new Parent(parent.name + i, parent.name, parent.states, Collections.singletonMap("ind", "ind" + i)));
			}
		}
		ChainInput input = new ChainInput(one.states, parents);
		ChainBuilder.Result result = ChainBuilder.build(parse(PROCUREMENT), input);
		assertNotNull(result.getReason(), result.getChain());
		Map<String, double[]> priors = new HashMap<String, double[]>();
		priors.put("IndexType", new double[] { .24, .24, .24, .24, .04 });
		priors.put("IndexMinValue", new double[] { .5, .3, .18, .02 });
		// per index: no earlier arm nor this one, for each arm in turn
		double first = 1 - .04 * .02;
		double second = first - .04 * .18;
		double third = second - .96 * .02;
		double expected = .8 * (1 - Math.pow(first, n)) + .7 * (Math.pow(first, n) - Math.pow(second, n))
				+ .4 * (Math.pow(second, n) - Math.pow(third, n)) + .01 * Math.pow(third, n);
		assertEquals(expected, marginal(GroundNode.network(result.getChain(), input, priors), "child", "true"), 1e-6);
	}

	private static double marginal(ProbabilisticNetwork net, String node, String state) {
		ProbabilisticNode found = (ProbabilisticNode) net.getNode(node);
		return found.getMarginalAt(found.getStateIndex(state));
	}
}
