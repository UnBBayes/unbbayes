package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.Collections;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * #2592: an SSBN whose tables would not fit is refused before they are built, with a message that names the node, its
 * ground parents and the budget.
 *
 * <p>In {@code or.ubf} (the Noisy-MAX example, copied to the test resources), {@code OR(x)} reads {@code Parent(y)} for
 * every entity, so with n entities {@code OR__a} has n two-state ground parents and 2^(n+1) cells. With 30 entities that
 * is 2^31 cells, more than a Java array holds.</p>
 */
public class SSBNTableBudgetTest {

	private static final File OR_UBF = new File("src/test/resources/tablebudget/or.ubf");

	@BeforeClass
	public static void quiet() {
		Debug.setDebug(false);
	}

	/** The issue's case: 30 entities fail in under a second, naming OR__a, its 30 ground parents and the budget. */
	@Test
	public void thirtyEntitiesAreRefusedInUnderASecond() throws Exception {
		MultiEntityBayesianNetwork mtheory = orWithEntities(30);
		LaskeySSBNGenerator generator = generator();
		generator.setCountingChains(CountingChains.Mode.OFF); // with chains it is answered (#2593): see CountingChainsTest
		long budget = SSBNTableBudget.heapTableCells(Runtime.getRuntime().maxMemory());
		assertEquals(budget, generator.getMaxTableCells());
		long start = System.nanoTime();
		try {
			queryOrA(mtheory, generator);
			fail("OR__a has 30 ground parents: 2^31 cells");
		} catch (SSBNTableTooLargeException e) {
			long millis = (System.nanoTime() - start) / 1000000L;
			assertTrue("refused after " + millis + " ms", millis < 1000);
			assertEquals("OR__a", e.getWhat());
			assertEquals(30, e.getGroundParents());
			assertEquals(1L << 31, e.getCells());
			assertEquals(budget, e.getBudget());
			assertTrue(e.getMessage(), e.getMessage().contains("OR__a"));
			assertTrue(e.getMessage(), e.getMessage().contains("2147483648 cells (30 ground parents)"));
			assertTrue(e.getMessage(), e.getMessage().contains("budget of " + budget + " cells"));
			assertTrue(e.getMessage(), e.getMessage().contains((Runtime.getRuntime().maxMemory() / (1024L * 1024L)) + " MB"));
			assertTrue(e.getMessage(), e.getMessage().contains(SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY));
		}
	}

	/** The default family budget is the heap over 2048 bytes a cell, and never less than 2^20 cells (#2592, the TL's review). */
	@Test
	public void theDefaultBudgetFollowsTheHeap() {
		long mb = 1024L * 1024L;
		assertEquals("2 GB, the measured heap", 1L << 20, SSBNTableBudget.heapTableCells(2048 * mb));
		assertEquals("8 GB", 1L << 22, SSBNTableBudget.heapTableCells(8192 * mb));
		assertEquals("32 GB", 1L << 24, SSBNTableBudget.heapTableCells(32768 * mb));
		assertEquals("a heap a little under 2 GB keeps the floor", 1L << 20, SSBNTableBudget.heapTableCells(2047 * mb));
		assertEquals("512 MB keeps the floor", 1L << 20, SSBNTableBudget.heapTableCells(512 * mb));
		assertEquals("no limit", 1L << 20, SSBNTableBudget.heapTableCells(Long.MAX_VALUE));
		assertEquals("unknown", 1L << 20, SSBNTableBudget.heapTableCells(0));
		assertEquals(SSBNTableBudget.heapTableCells(Runtime.getRuntime().maxMemory()), SSBNTableBudget.defaultMaxTableCells());
		String old = System.getProperty(SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY);
		try {
			System.setProperty(SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY, "12345");
			assertEquals("the property wins over the heap", 12345L, SSBNTableBudget.defaultMaxTableCells());
		} finally {
			if (old == null) {
				System.clearProperty(SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY);
			} else {
				System.setProperty(SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY, old);
			}
		}
	}

	/** The default budget lets a small SSBN through: 10 entities, 2,048 cells. */
	@Test
	public void aSmallTableStillAnswers() throws Exception {
		SSBN ssbn = queryOrA(orWithEntities(10), generator());
		assertNotNull(ssbn.getNetwork().getNode("OR__a"));
	}

	/** The budget is configurable: a budget under the table refuses it, and 0 turns the check off. */
	@Test
	public void theTableBudgetIsConfigurable() throws Exception {
		LaskeySSBNGenerator tight = generator();
		tight.setCountingChains(CountingChains.Mode.OFF); // with chains it is answered (#2593)
		tight.setMaxTableCells(2047);
		try {
			queryOrA(orWithEntities(10), tight);
			fail("2,048 cells with a budget of 2,047");
		} catch (SSBNTableTooLargeException e) {
			assertEquals(2048L, e.getCells());
			assertEquals(10, e.getGroundParents());
		}
		LaskeySSBNGenerator exact = generator();
		exact.setMaxTableCells(2048);
		assertNotNull(queryOrA(orWithEntities(10), exact).getNetwork().getNode("OR__a"));
		LaskeySSBNGenerator off = generator();
		off.setMaxTableCells(0);
		assertNotNull(queryOrA(orWithEntities(10), off).getNetwork().getNode("OR__a"));
	}

	/** The junction tree estimate runs before the compile: over its budget the SSBN is refused, naming the largest clique. */
	@Test
	public void theJunctionTreeBudgetRefusesBeforeTheCompile() throws Exception {
		LaskeySSBNGenerator tight = generator();
		tight.setMaxJunctionTreeCells(1000);
		try {
			queryOrA(orWithEntities(10), tight);
			fail("a clique of 2,048 cells with a junction tree budget of 1,000");
		} catch (SSBNTableTooLargeException e) {
			assertEquals(-1, e.getGroundParents());
			assertEquals(1000L, e.getBudget());
			assertTrue(e.getWhat(), e.getWhat().contains("OR__a"));
			assertTrue(e.getMessage(), e.getMessage().contains("more than 1000 table cells"));
			assertTrue(e.getMessage(), e.getMessage().contains(SSBNTableBudget.MAX_JUNCTION_TREE_CELLS_PROPERTY));
		}
		LaskeySSBNGenerator off = generator();
		off.setMaxJunctionTreeCells(0);
		assertNotNull(queryOrA(orWithEntities(10), off).getNetwork().getNode("OR__a"));
	}

	/** @return or.ubf with n entities: its own a, b and c, then e4, ..., en */
	private static MultiEntityBayesianNetwork orWithEntities(int n) throws Exception {
		MultiEntityBayesianNetwork mtheory = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(OR_UBF);
		ObjectEntity type = mtheory.getObjectEntityContainer().getEntityInstanceByName("a").getInstanceOf();
		assertEquals("or.ubf's own entities", 3, type.getInstanceList().size());
		for (int i = 4; i <= n; i++) {
			mtheory.getObjectEntityContainer().addEntityInstance(type.addInstance("e" + i));
		}
		return mtheory;
	}

	/**
	 * #2705: an unknown link counts. In duplicateMultiplexor2.ubf, Main(E1)'s SSBN has an undecided context
	 * ({@code MyEntity = Reference(E1)}), so the residents under it get Reference(E1) as a parent (#4173), with one state per possible entity. The
	 * largest table, measured in the SSBN built without a budget, is refused at one cell less and built at its own size: the
	 * check counts the link's states, as the table has them.
	 */
	@Test
	public void anUnknownLinkCountsInTheTable() throws Exception {
		LaskeySSBNGenerator open = generator();
		open.setMaxTableCells(0);
		SSBN ssbn = queryMain(open);
		unbbayes.prs.Node largest = null;
		int cells = 0;
		for (unbbayes.prs.Node n : ssbn.getNetwork().getNodes()) {
			if (n instanceof unbbayes.prs.bn.ProbabilisticNode) {
				int size = ((unbbayes.prs.bn.ProbabilisticNode) n).getProbabilityFunction().tableSize();
				if (size > cells) {
					cells = size;
					largest = n;
				}
			}
		}
		assertNotNull(largest);
		boolean multiplexed = false;
		for (unbbayes.prs.INode parent : largest.getParentNodes()) {
			multiplexed |= parent.getName().equals("Reference__E1");
		}
		assertTrue("the largest table has the multiplexor as a parent: " + largest + " " + largest.getParentNodes(), multiplexed);

		LaskeySSBNGenerator tight = generator();
		tight.setMaxTableCells(cells - 1);
		try {
			queryMain(tight);
			fail(largest + " has " + cells + " cells, over a budget of " + (cells - 1));
		} catch (SSBNTableTooLargeException e) {
			assertEquals(e.getMessage(), cells, e.getCells());
			assertTrue(e.getMessage(), largest.getName().equalsIgnoreCase(e.getWhat()));
		}

		LaskeySSBNGenerator exact = generator();
		exact.setMaxTableCells(cells);
		assertNotNull(queryMain(exact).getNetwork().getNode(largest.getName()));
	}

	/** Queries Main(E1) in duplicateMultiplexor2.ubf, keeping the engine's trace off the build log. */
	private static SSBN queryMain(LaskeySSBNGenerator generator) throws Exception {
		MultiEntityBayesianNetwork mtheory = UbfIO.getInstance().loadMebn(new File("src/test/resources/duplicateMultiplexor2.ubf"));
		MEBNQueryService service = new MEBNQueryService();
		PrintStream out = System.out;
		System.setOut(new PrintStream(new ByteArrayOutputStream()));
		try {
			return service.executeQuery(mtheory, PowerLoomKB.getNewInstanceKB(), generator,
					Collections.singletonList(service.createQuery(mtheory, "Main", "E1")));
		} finally {
			System.setOut(out);
		}
	}

	/** @return Laskey's algorithm, as MEBN Options' "Default Algorithm" sets it up */
	private static LaskeySSBNGenerator generator() {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters);
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		return generator;
	}

	/** Queries OR(a), keeping the engine's trace off the build log. */
	private static SSBN queryOrA(MultiEntityBayesianNetwork mtheory, LaskeySSBNGenerator generator) throws Exception {
		MEBNQueryService service = new MEBNQueryService();
		PrintStream out = System.out;
		System.setOut(new PrintStream(new ByteArrayOutputStream()));
		try {
			return service.executeQuery(mtheory, PowerLoomKB.getNewInstanceKB(), generator,
					Collections.singletonList(service.createQuery(mtheory, "OR", "a")));
		} finally {
			System.setOut(out);
		}
	}
}
