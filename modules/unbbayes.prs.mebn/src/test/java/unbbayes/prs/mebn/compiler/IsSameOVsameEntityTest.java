package unbbayes.prs.mebn.compiler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Random;

import junit.framework.TestCase;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler.EntityAndArguments;
import unbbayes.prs.mebn.compiler.Compiler.TempTableHeader;
import unbbayes.prs.mebn.compiler.Compiler.TempTableHeaderCell;
import unbbayes.prs.mebn.compiler.Compiler.TempTableHeaderParent;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBNNode;

/**
 * Pins {@link Compiler.TempTableHeaderCell#isSameOVsameEntity()} (issue 2670: the compiler calls it once per
 * combination of parent states, and it was 19% of a headless MEBN query) to
 * {@link Compiler.TempTableHeaderCell#isSameOVsameEntityReference()}, the method as it was before the change.
 * <p>
 * The edge cases are written out (same OV with different entities, repeated OVs, OV names that differ only in case,
 * leaves without arguments, known-value leaves, a leaf listed twice, a varsetname that changes between two calls);
 * after them, a seeded random search compares both methods on tens of thousands of states and requires that both
 * answers occur, so the comparison is not vacuous.
 * It uses no file and no knowledge base, so it runs in well under a second.
 */
public class IsSameOVsameEntityTest extends TestCase {

	private static final String[] OV_NAMES = { "st", "ST", "t", "z", "Z0" };
	private static final String[] ENTITIES = { "ST0", "st0", "ST1", "T0", "T1" };

	private Compiler compiler;
	private MFrag mFrag;
	private ResidentNode resident;
	private Type plainType;
	private Type orderedType;
	private SSBNNode ssbnNode;

	protected void setUp() throws Exception {
		super.setUp();
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("IsSameOVsameEntityTest");
		this.mFrag = new MFrag("frag", mebn);
		this.resident = new ResidentNode("Node", this.mFrag);
		this.plainType = mebn.getTypeContainer().createType("Plain");
		this.orderedType = mebn.getTypeContainer().createType("Ordered");
		this.orderedType.setHasOrder(true);
		this.compiler = new Compiler();
		this.ssbnNode = SSBNNode.getInstance(null, this.resident, new ProbabilisticNode());
	}

	private OVInstance arg(String ovName, boolean ordered, String entity) {
		OrdinaryVariable ov = new OrdinaryVariable(ovName, ordered ? orderedType : plainType, mFrag);
		return OVInstance.getInstance(ov, LiteralEntityInstance.getInstance(entity, ov.getValueType()));
	}

	/** A leaf (parent) whose current state has the given arguments. */
	private TempTableHeader leaf(OVInstance... args) {
		List<EntityAndArguments> states = new ArrayList<EntityAndArguments>();
		states.add(compiler.new EntityAndArguments(null, new ArrayList<OVInstance>(Arrays.asList(args))));
		TempTableHeader leaf = compiler.new TempTableHeaderParent(resident, null, null, states);
		leaf.resetEvaluationList();
		return leaf;
	}

	/** A leaf with several states, as the compiler gives it (one per entity the parent can take). */
	private TempTableHeader leafWithStates(List<OVInstance[]> states) {
		List<EntityAndArguments> list = new ArrayList<EntityAndArguments>();
		for (OVInstance[] args : states) {
			list.add(compiler.new EntityAndArguments(null, new ArrayList<OVInstance>(Arrays.asList(args))));
		}
		TempTableHeader leaf = compiler.new TempTableHeaderParent(resident, null, null, list);
		leaf.resetEvaluationList();
		return leaf;
	}

	/**
	 * Walks every combination of the leaves' states, as the compiler does for one column of a table, with one memo, and
	 * requires the memoized answer to be the reference's at each of them. Returns how many combinations were accepted.
	 */
	private int walkAllCombinations(TempTableHeaderCell cell, List<TempTableHeader> leaves) {
		IdentityHashMap<TempTableHeader, Boolean> seen = new IdentityHashMap<TempTableHeader, Boolean>();
		List<TempTableHeader> distinct = new ArrayList<TempTableHeader>();
		for (TempTableHeader leaf : leaves) {
			if (!leaf.isKnownValue() && seen.put(leaf, Boolean.TRUE) == null) {
				distinct.add(leaf);
			}
			leaf.resetEvaluationList();
		}
		TempTableHeaderCell.SameOVMemo memo = cell.newSameOVMemo();
		int accepted = 0;
		while (true) {
			boolean expected = cell.isSameOVsameEntityReference();
			assertEquals(expected, cell.isSameOVsameEntity(memo));
			assertEquals(expected, cell.isSameOVsameEntity());
			if (expected) {
				accepted++;
			}
			int k = 0;
			while (k < distinct.size() && !distinct.get(k).hasNextEvaluation()) {
				distinct.get(k).resetEvaluationList();
				k++;
			}
			if (k == distinct.size()) {
				return accepted;
			}
			distinct.get(k).getNextEvaluation();
		}
	}

	private TempTableHeader knownLeaf() {
		TempTableHeader leaf = leaf();
		leaf.setKnownValue(true);
		return leaf;
	}

	private TempTableHeaderCell cell(String varset, TempTableHeader... leaves) {
		compiler.setSSBNNode(ssbnNode); // the cell reads the OV separator from the compiler, the arguments from its own node
		TempTableHeaderCell cell = compiler.new TempTableHeaderCell(new ArrayList<TempTableHeader>(Arrays.asList(leaves)),
				false, false, ssbnNode);
		cell.setVarsetname(varset);
		return cell;
	}

	/** Both methods must return the same, whatever it is; returns it. */
	private boolean same(TempTableHeaderCell cell) {
		boolean expected = cell.isSameOVsameEntityReference();
		assertEquals(expected, cell.isSameOVsameEntity());
		// a second call (the compiler calls it many times per cell) must not change the answer
		assertEquals(expected, cell.isSameOVsameEntity());
		return expected;
	}

	public void testSameOVSameEntityIsAccepted() {
		assertTrue(same(cell("st", leaf(arg("st", false, "ST0")), leaf(arg("st", false, "ST0")))));
	}

	public void testSameOVDifferentEntityIsRejected() {
		assertFalse(same(cell("st", leaf(arg("st", false, "ST0")), leaf(arg("st", false, "ST1")))));
	}

	public void testRepeatedOVInOneLeafWithDifferentEntitiesIsRejectedAgainstLaterLeaf() {
		// the first leaf has st twice (the second time with another entity); the later leaf has st=ST1
		assertFalse(same(cell("st", leaf(arg("st", false, "ST0"), arg("st", false, "ST1")), leaf(arg("st", false, "ST1")))));
	}

	public void testOVNamesDifferingOnlyInCaseAreTheSameOV() {
		// the varset's names are matched with their case, the OV names of two leaves and their entities without it
		assertFalse(same(cell("st.ST", leaf(arg("st", false, "ST0")), leaf(arg("ST", false, "ST1")))));
		assertTrue(same(cell("st.ST", leaf(arg("st", false, "ST0")), leaf(arg("ST", false, "st0")))));
		assertFalse(same(cell("st", leaf(arg("st", false, "ST0")), leaf(arg("ST", false, "st0")))));
	}

	public void testLeafWithoutArgumentsAndKnownLeafAreIgnored() {
		assertTrue(same(cell("st", leaf(), leaf(arg("st", false, "ST0")), knownLeaf())));
	}

	public void testOVOutsideTheVarsetIsRejected() {
		assertFalse(same(cell("t", leaf(arg("st", false, "ST0")))));
		assertTrue(same(cell("t,st".replace(',', '.'), leaf(arg("st", false, "ST0")))));
	}

	public void testExactMatchRejectsAnUndeclaredStrongOVButNotAnOrderedOne() {
		compiler.setExactMatchStrongOV(true);
		assertFalse(same(cell("t", leaf(arg("st", false, "ST0"), arg("t", false, "T0")))));
		assertTrue(same(cell("t", leaf(arg("z", true, "ST0"), arg("t", false, "T0")))));
		compiler.setExactMatchStrongOV(false);
		assertTrue(same(cell("t", leaf(arg("st", false, "ST0"), arg("t", false, "T0")))));
	}

	public void testArgumentsOfTheSSBNNodeMustMatch() throws Exception {
		ssbnNode.addArgument(arg("st", false, "ST0"));
		assertTrue(same(cell("st", leaf(arg("st", false, "ST0")))));
		assertFalse(same(cell("st", leaf(arg("st", false, "ST1")))));
		assertFalse(same(cell("st", leaf(arg("ST", false, "ST1")))));
	}

	public void testSameLeafListedTwiceAndVarsetChangedBetweenCalls() {
		TempTableHeader leaf = leaf(arg("st", false, "ST0"));
		TempTableHeaderCell cell = cell("st", leaf, leaf);
		assertTrue(same(cell));
		cell.setVarsetname("t"); // the cached set of names must follow the varsetname
		assertFalse(same(cell));
		cell.setVarsetname("t.st");
		assertTrue(same(cell));
	}

	/** Two leaves with so many states that their pairs are not memoized must still agree with the reference. */
	public void testLeavesWithTooManyStatesForAPairMemoAgreeWithTheReference() {
		Random random = new Random(26700);
		List<OVInstance[]> statesA = new ArrayList<OVInstance[]>();
		List<OVInstance[]> statesB = new ArrayList<OVInstance[]>();
		for (int i = 0; i < 3000; i++) { // 3000 x 3000 pairs is above the memo's limit
			statesA.add(new OVInstance[] { arg("st", false, ENTITIES[random.nextInt(ENTITIES.length)]), arg("t", false, ENTITIES[random.nextInt(ENTITIES.length)]) });
			statesB.add(new OVInstance[] { arg("ST", false, ENTITIES[random.nextInt(ENTITIES.length)]) });
		}
		TempTableHeader a = leafWithStates(statesA);
		TempTableHeader b = leafWithStates(statesB);
		TempTableHeaderCell cell = cell("st.ST.t", a, b);
		TempTableHeaderCell.SameOVMemo memo = cell.newSameOVMemo();
		int accepted = 0, rejected = 0;
		for (int i = 0; i < 3000; i++) {
			for (int j = 0; j < 40; j++) {
				boolean expected = cell.isSameOVsameEntityReference();
				assertEquals(expected, cell.isSameOVsameEntity(memo));
				assertEquals(expected, cell.isSameOVsameEntity(memo)); // a second time, as the walk does
				if (expected) accepted++; else rejected++;
				if (b.hasNextEvaluation()) b.getNextEvaluation(); else b.resetEvaluationList();
			}
			if (a.hasNextEvaluation()) a.getNextEvaluation(); else a.resetEvaluationList();
		}
		assertTrue(accepted > 100 && rejected > 100);
	}

	public void testRandomStatesAgreeWithTheReference() throws Exception {
		Random random = new Random(2670);
		int accepted = 0, rejected = 0;
		for (int trial = 0; trial < 30000; trial++) {
			ssbnNode = SSBNNode.getInstance(null, resident, new ProbabilisticNode());
			for (int i = random.nextInt(3); i > 0; i--) {
				ssbnNode.addArgument(randomArg(random));
			}
			compiler.setExactMatchStrongOV(random.nextBoolean());
			List<TempTableHeader> leaves = new ArrayList<TempTableHeader>();
			for (int i = 1 + random.nextInt(4); i > 0; i--) {
				if (random.nextInt(6) == 0 && !leaves.isEmpty()) {
					leaves.add(leaves.get(random.nextInt(leaves.size()))); // a leaf listed twice
				} else if (random.nextInt(8) == 0) {
					leaves.add(knownLeaf());
				} else {
					List<OVInstance[]> states = new ArrayList<OVInstance[]>();
					for (int st = 1 + random.nextInt(3); st > 0; st--) {
						OVInstance[] args = new OVInstance[random.nextInt(4)];
						for (int a = 0; a < args.length; a++) {
							args[a] = randomArg(random);
						}
						states.add(args);
					}
					leaves.add(leafWithStates(states));
				}
			}
			StringBuilder varset = new StringBuilder();
			for (int i = 1 + random.nextInt(3); i > 0; i--) {
				if (varset.length() > 0) {
					varset.append(ssbnNode.getStrongOVSeparator());
				}
				varset.append(OV_NAMES[random.nextInt(OV_NAMES.length)]);
			}
			TempTableHeaderCell cell = cell(varset.toString(), leaves.toArray(new TempTableHeader[0]));
			int acceptedHere = walkAllCombinations(cell, leaves);
			accepted += acceptedHere;
			rejected += (acceptedHere == 0) ? 1 : 0;
		}
		assertTrue("no combination was accepted, the comparison is vacuous", accepted > 1000);
		assertTrue("every column accepted something, the comparison is vacuous", rejected > 1000);
	}

	/**
	 * Sets the states of one row on a leaf, as getCPT does: one state per entity, each carrying the given argument
	 * lists (the same objects from row to row, #2770).
	 */
	private void setRow(TempTableHeader leaf, List<List<OVInstance>> arguments) {
		List<EntityAndArguments> states = new ArrayList<EntityAndArguments>();
		for (List<OVInstance> args : arguments) {
			states.add(compiler.new EntityAndArguments(null, args));
		}
		leaf.setEvaluationList(states);
	}

	/** Walks every combination of the leaves' states with the memo the cell gives for this row, against the reference. */
	private void walkRow(TempTableHeaderCell cell, TempTableHeader a, TempTableHeader b, TempTableHeaderCell.SameOVMemo memo) {
		a.resetEvaluationList();
		while (true) {
			b.resetEvaluationList();
			while (true) {
				assertEquals(cell.isSameOVsameEntityReference(), cell.isSameOVsameEntity(memo));
				if (!b.hasNextEvaluation()) {
					break;
				}
				b.getNextEvaluation();
			}
			if (!a.hasNextEvaluation()) {
				return;
			}
			a.getNextEvaluation();
		}
	}

	/** A list of a few random argument lists, each its own object. */
	private List<List<OVInstance>> randomArgumentLists(Random random) {
		List<List<OVInstance>> out = new ArrayList<List<OVInstance>>();
		int n = 1 + random.nextInt(4);
		for (int i = 0; i < n; i++) {
			List<OVInstance> args = new ArrayList<OVInstance>();
			int m = random.nextInt(3);
			for (int k = 0; k < m; k++) {
				args.add(randomArg(random));
			}
			out.add(args);
		}
		return out;
	}

	/**
	 * The rows of one table give the leaves new states that carry the same argument lists: the cell keeps one memo for
	 * all of them (#2770), and its answers stay the reference's.
	 */
	public void testOneMemoServesRowsWithTheSameArgumentLists() {
		TempTableHeader a = leafWithStates(Arrays.asList(new OVInstance[] { arg("st", false, "ST0") },
				new OVInstance[] { arg("st", false, "ST1") }));
		TempTableHeader b = leafWithStates(Arrays.asList(new OVInstance[] { arg("st", false, "ST1"), arg("t", false, "T0") },
				new OVInstance[] { arg("st", false, "ST0"), arg("t", false, "T1") }));
		TempTableHeaderCell cell = cell("st.t", a, b);
		List<List<OVInstance>> argsOfA = new ArrayList<List<OVInstance>>();
		for (EntityAndArguments e : a.getEvaluationList()) {
			argsOfA.add(e.arguments);
		}
		List<List<OVInstance>> argsOfB = new ArrayList<List<OVInstance>>();
		for (EntityAndArguments e : b.getEvaluationList()) {
			argsOfB.add(e.arguments);
		}
		TempTableHeaderCell.SameOVMemo first = cell.obtainSameOVMemo();
		walkRow(cell, a, b, first);
		for (int row = 0; row < 3; row++) {
			setRow(a, argsOfA);
			setRow(b, argsOfB);
			TempTableHeaderCell.SameOVMemo memo = cell.obtainSameOVMemo();
			assertSame("row " + row + " got a new memo", first, memo);
			walkRow(cell, a, b, memo);
		}
	}

	/**
	 * Rows whose leaves carry other argument lists (other objects, often other OVs and entities) must not reuse a verdict
	 * computed for the old lists: a seeded random walk over rows that keep or replace each leaf's lists, compared with the
	 * reference at every combination of every row.
	 */
	public void testAMemoForgetsTheVerdictsOfALeafWhoseArgumentListsChange() {
		Random random = new Random(2770);
		TempTableHeader a = leafWithStates(Arrays.<OVInstance[]>asList(new OVInstance[] { arg("st", false, "ST0") }));
		TempTableHeader b = leafWithStates(Arrays.<OVInstance[]>asList(new OVInstance[] { arg("st", false, "ST0") }));
		TempTableHeaderCell cell = cell("st.t.z", a, b);
		List<List<OVInstance>> argsOfA = randomArgumentLists(random);
		List<List<OVInstance>> argsOfB = randomArgumentLists(random);
		int kept = 0;
		int replaced = 0;
		for (int row = 0; row < 3000; row++) {
			int change = random.nextInt(4);
			if (change == 1 || change == 3) {
				argsOfA = randomArgumentLists(random);
				replaced++;
			} else {
				kept++;
			}
			if (change == 2 || change == 3) {
				argsOfB = randomArgumentLists(random);
			}
			setRow(a, argsOfA);
			setRow(b, argsOfB);
			walkRow(cell, a, b, cell.obtainSameOVMemo());
		}
		assertTrue(kept > 0 && replaced > 0);
	}

	/** A memo made for other leaves, another varsetname or another SSBN node is not reused. */
	public void testAMemoIsNotReusedForAnotherVarsetname() {
		TempTableHeader a = leafWithStates(Arrays.asList(new OVInstance[] { arg("st", false, "ST0") },
				new OVInstance[] { arg("t", false, "T0") }));
		TempTableHeaderCell cell = cell("st", a);
		TempTableHeaderCell.SameOVMemo first = cell.obtainSameOVMemo();
		assertSame(first, cell.obtainSameOVMemo());
		cell.setVarsetname("t");
		TempTableHeaderCell.SameOVMemo second = cell.obtainSameOVMemo();
		assertNotSame(first, second);
		a.resetEvaluationList();
		assertEquals(cell.isSameOVsameEntityReference(), cell.isSameOVsameEntity(second));
	}

	/** The compiler's exact-match flag changes a leaf's verdict, so a memo made under the other value is not reused. */
	public void testAMemoIsNotReusedWhenTheExactMatchFlagChanges() {
		TempTableHeader a = leafWithStates(Arrays.asList(new OVInstance[] { arg("st", false, "ST0"), arg("z", false, "T0") },
				new OVInstance[] { arg("st", false, "ST1") }));
		TempTableHeaderCell cell = cell("st", a);
		boolean flag = compiler.isExactMatchStrongOV();
		try {
			TempTableHeaderCell.SameOVMemo first = cell.obtainSameOVMemo();
			a.resetEvaluationList();
			boolean before = cell.isSameOVsameEntity(first);
			assertEquals(cell.isSameOVsameEntityReference(), before);
			compiler.setExactMatchStrongOV(!flag);
			TempTableHeaderCell.SameOVMemo second = cell.obtainSameOVMemo();
			assertNotSame(first, second);
			a.resetEvaluationList();
			assertEquals(cell.isSameOVsameEntityReference(), cell.isSameOVsameEntity(second));
			// the state z = T0 is outside the varsetname "st": accepted or not depending on the flag
			assertTrue(before != cell.isSameOVsameEntity(second));
		} finally {
			compiler.setExactMatchStrongOV(flag);
		}
	}

	private OVInstance randomArg(Random random) {
		return arg(OV_NAMES[random.nextInt(OV_NAMES.length)], random.nextInt(4) == 0, ENTITIES[random.nextInt(ENTITIES.length)]);
	}
}
