package unbbayes.prs.mebn.compiler;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler.EntityAndArguments;
import unbbayes.prs.mebn.compiler.Compiler.TempTableHeader;
import unbbayes.prs.mebn.compiler.Compiler.TempTableHeaderCell;
import unbbayes.prs.mebn.entity.CategoricalStatesEntityContainer;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBNNode;

/**
 * An if-clause walks the combinations of its parents' states once and visits only the accepted ones in the later rows of a table
 * (issue 3628). Each test compares such a clause with a new one for every row, which walks them all: the truth value, the number of
 * parent sets that CARDINALITY reads, and the state each leaf is left in must be the same.
 */
public class AcceptedCombinationsTest {

	private Compiler compiler;
	private MFrag mFrag;
	private Type type;
	private SSBNNode ssbnNode;
	private Entity yes, no;
	private ResidentNode[] residents;

	@Before
	public void setUp() throws Exception {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("AcceptedCombinationsTest");
		mFrag = new MFrag("frag", mebn);
		type = mebn.getTypeContainer().createType("Thing");
		compiler = new Compiler();
		ssbnNode = SSBNNode.getInstance(null, new ResidentNode("Child", mFrag), new ProbabilisticNode());
		compiler.setSSBNNode(ssbnNode);
		CategoricalStatesEntityContainer states = new CategoricalStatesEntityContainer();
		yes = states.createCategoricalEntity("yes");
		no = states.createCategoricalEntity("no");
		residents = new ResidentNode[] { new ResidentNode("A", mFrag), new ResidentNode("B", mFrag), new ResidentNode("C", mFrag) };
	}

	/** The argument list (ov, entity) of one state. */
	private List<OVInstance> args(String ov, String entity) {
		OrdinaryVariable variable = new OrdinaryVariable(ov, type, mFrag);
		return new ArrayList<OVInstance>(Arrays.asList(OVInstance.getInstance(variable, LiteralEntityInstance.getInstance(entity, type))));
	}

	/** The leaf "parent = yes". */
	private TempTableHeader leaf(int parent) {
		return compiler.new TempTableHeaderParent(residents[parent], yes);
	}

	/** An if-clause over the leaves, joined by "and" or by "or". */
	private TempTableHeaderCell clause(boolean any, boolean and, List<TempTableHeader> leaves) {
		TempTableHeaderCell cell = compiler.new TempTableHeaderCell(leaves, any, false, ssbnNode);
		cell.setVarsetname("st");
		Compiler.ICompilerBooleanValue tree = leaves.get(0);
		for (TempTableHeader leaf : leaves.subList(1, leaves.size())) {
			tree = and ? compiler.new CompilerAndValue(tree, leaf) : compiler.new CompilerOrValue(tree, leaf);
		}
		cell.setBooleanExpressionTree(tree);
		return cell;
	}

	/** One parent's part of a row: its states, given as one letter each (y or n), with the argument lists that all rows share. */
	private List<EntityAndArguments> states(List<List<OVInstance>> arguments, String values) {
		List<EntityAndArguments> ret = new ArrayList<EntityAndArguments>();
		for (int i = 0; i < arguments.size(); i++) {
			ret.add(compiler.new EntityAndArguments(values.charAt(i) == 'y' ? yes : no, arguments.get(i)));
		}
		return ret;
	}

	/** Evaluates a row with the clause and with a new one, requires the same outcome, and returns the truth value. */
	private boolean evaluate(TempTableHeaderCell cell, boolean and, Map<String, List<EntityAndArguments>> row) {
		TempTableHeaderCell fresh = clause(cell.isAny(), and, cell.getParents());
		boolean expected = fresh.evaluateBooleanExpressionTree(row);
		Object[] left = current(fresh.getParents());
		assertEquals(expected, cell.evaluateBooleanExpressionTree(row));
		assertEquals("valid parent sets", fresh.getValidParentSetCount(), cell.getValidParentSetCount());
		assertArrayEquals("the states the leaves are left in", left, current(cell.getParents()));
		return expected;
	}

	private static Object[] current(List<TempTableHeader> leaves) {
		Object[] ret = new Object[leaves.size()];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = leaves.get(i).isKnownValue() ? "known" : leaves.get(i).getCurrentEntityAndArguments();
		}
		return ret;
	}

	private Map<String, List<EntityAndArguments>> row(List<List<OVInstance>> argsA, String a, List<List<OVInstance>> argsB, String b) {
		Map<String, List<EntityAndArguments>> row = new HashMap<String, List<EntityAndArguments>>();
		row.put("A", states(argsA, a));
		row.put("B", states(argsB, b));
		return row;
	}

	/** An ALL that is false stops its walk early: the combinations seen so far must not stand for all of them in the next row. */
	@Test(timeout = 60000)
	public void anAllThatStopsEarlyKeepsNoList() {
		List<List<OVInstance>> argsA = Arrays.asList(args("st", "S0"), args("st", "S1")), argsB = Arrays.asList(args("st", "S0"), args("st", "S1"));
		TempTableHeaderCell cell = clause(false, true, new ArrayList<TempTableHeader>(Arrays.asList(leaf(0), leaf(1))));
		assertFalse(evaluate(cell, true, row(argsA, "ny", argsB, "yy"))); // false at the first accepted combination
		assertNull(cell.obtainSameOVMemo().acceptedCombinations());
		assertTrue(evaluate(cell, true, row(argsA, "yy", argsB, "yy")));
		assertEquals(2, cell.getValidParentSetCount());
		assertNotNull(cell.obtainSameOVMemo().acceptedCombinations());
		assertFalse("the second combination decides", evaluate(cell, true, row(argsA, "yn", argsB, "yy")));
		assertFalse(evaluate(cell, true, row(argsA, "yy", argsB, "yn")));
		assertTrue(evaluate(cell, true, row(argsA, "yy", argsB, "yy")));
	}

	/** A leaf with a known value rules nothing out, so the accepted combinations change when a leaf becomes known. */
	@Test(timeout = 60000)
	public void aLeafThatBecomesKnownDropsTheList() {
		List<List<OVInstance>> argsA = Arrays.asList(args("st", "S0"), args("st", "S1")), argsB = Arrays.asList(args("st", "S0"));
		TempTableHeader b = leaf(1);
		TempTableHeaderCell cell = clause(true, false, new ArrayList<TempTableHeader>(Arrays.asList(leaf(0), b)));
		assertFalse("S1 of A has no partner in B", evaluate(cell, false, row(argsA, "ny", argsB, "n")));
		b.setKnownValue(true);
		assertTrue("B no longer rules S1 out", evaluate(cell, false, row(argsA, "ny", argsB, "n")));
		b.setKnownValue(false);
		assertFalse("B rules S1 out again", evaluate(cell, false, row(argsA, "ny", argsB, "n")));
	}

	/** Only the flag changes: B has no states before and after, which the comparison of the argument lists can't see. */
	@Test(timeout = 60000)
	public void theKnownFlagAloneDropsTheList() {
		TempTableHeader a = leaf(0), b = leaf(1);
		TempTableHeaderCell cell = clause(true, false, new ArrayList<TempTableHeader>(Arrays.asList(a, b)));
		b.setKnownValue(true);
		cell.evaluateBooleanExpressionTree(row(Arrays.asList(args("st", "S0")), "y", new ArrayList<List<OVInstance>>(), ""));
		assertNotNull(cell.obtainSameOVMemo().acceptedCombinations());
		b.setKnownValue(false);
		assertNull(cell.obtainSameOVMemo().acceptedCombinations());
	}

	/** Without an accepted combination the clause is false, for ANY and for ALL, in the first row and in the later ones. */
	@Test(timeout = 60000)
	public void noAcceptedCombinationIsFalse() {
		List<List<OVInstance>> argsA = Arrays.asList(args("st", "S0")), argsB = Arrays.asList(args("st", "S1"));
		for (boolean any : new boolean[] { true, false }) {
			TempTableHeaderCell cell = clause(any, true, new ArrayList<TempTableHeader>(Arrays.asList(leaf(0), leaf(1))));
			for (int i = 0; i < 3; i++) {
				assertFalse(evaluate(cell, true, row(argsA, "y", argsB, "y")));
				assertEquals(0, cell.getValidParentSetCount());
			}
			assertEquals(0, cell.obtainSameOVMemo().acceptedCombinations().length);
		}
	}

	/** Above the limit nothing is kept, and every row walks as before. */
	@Test(timeout = 60000)
	public void tooManyCombinationsAreNotKept() {
		List<List<OVInstance>> argsA = new ArrayList<List<OVInstance>>(), argsB = new ArrayList<List<OVInstance>>();
		char[] ny = new char[800];
		Arrays.fill(ny, 'n');
		ny[799] = 'y';
		for (int i = 0; i < ny.length; i++) { // 800 x 800 accepted combinations of two indexes each
			argsA.add(args("st", "S0"));
			argsB.add(args("st", "S0"));
		}
		assertTrue(2 * 800 * 800 > TempTableHeaderCell.SameOVMemo.MAX_COMBINATION_INDEXES);
		TempTableHeaderCell cell = clause(true, true, new ArrayList<TempTableHeader>(Arrays.asList(leaf(0), leaf(1))));
		for (int i = 0; i < 2; i++) {
			assertTrue(evaluate(cell, true, row(argsA, new String(ny), argsB, new String(ny))));
			assertEquals(1, cell.getValidParentSetCount());
			assertNull(cell.obtainSameOVMemo().acceptedCombinations());
		}
	}

	/** Random clauses and rows: equal leaves, known leaves, argument lists that change between two rows. */
	@Test(timeout = 60000)
	public void randomRowsAgreeWithANewClause() {
		Random random = new Random(3628);
		int fromTheList = 0, trueRows = 0, falseRows = 0;
		for (int trial = 0; trial < 3000; trial++) {
			List<TempTableHeader> leaves = new ArrayList<TempTableHeader>();
			for (int i = 1 + random.nextInt(4); i > 0; i--) {
				leaves.add(leaf(random.nextInt(3))); // often two equal leaves, as in "A = yes | A = yes"
			}
			boolean and = random.nextBoolean();
			TempTableHeaderCell cell = clause(random.nextBoolean(), and, leaves);
			List<List<List<OVInstance>>> arguments = new ArrayList<List<List<OVInstance>>>();
			for (int parent = 0; parent < 3; parent++) {
				arguments.add(randomArguments(random));
			}
			for (int r = 0; r < 8; r++) {
				if (random.nextInt(6) == 0) {
					arguments.set(random.nextInt(3), randomArguments(random));
				}
				if (random.nextInt(8) == 0) {
					leaves.get(random.nextInt(leaves.size())).setKnownValue(random.nextBoolean());
				}
				Map<String, List<EntityAndArguments>> row = new HashMap<String, List<EntityAndArguments>>();
				for (int parent = 0; parent < 3; parent++) {
					StringBuilder values = new StringBuilder();
					for (int i = 0; i < arguments.get(parent).size(); i++) {
						values.append(random.nextInt(4) == 0 ? 'n' : 'y');
					}
					row.put(residents[parent].getName(), states(arguments.get(parent), values.toString()));
				}
				TempTableHeaderCell.SameOVMemo memo = cell.obtainSameOVMemo();
				int[] before = memo.acceptedCombinations();
				if (evaluate(cell, and, row)) {
					trueRows++;
				} else {
					falseRows++;
				}
				if (before != null && cell.obtainSameOVMemo().acceptedCombinations() == before) {
					assertSame(memo, cell.obtainSameOVMemo());
					fromTheList++;
				}
			}
		}
		assertTrue(fromTheList + " rows from the list, " + trueRows + " true, " + falseRows + " false",
				fromTheList > 5000 && trueRows > 3000 && falseRows > 3000);
	}

	private List<List<OVInstance>> randomArguments(Random random) {
		List<List<OVInstance>> ret = new ArrayList<List<OVInstance>>();
		for (int i = 1 + random.nextInt(4); i > 0; i--) {
			ret.add(random.nextInt(8) == 0 ? new ArrayList<OVInstance>() : args(random.nextInt(8) == 0 ? "t" : "st", "S" + random.nextInt(3)));
		}
		return ret;
	}
}
