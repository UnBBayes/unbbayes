package unbbayes.prs.sbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Unit test of {@link OpinionTableBuilder}
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 */
public class OpinionTableBuilderTest {

	private static Logger logger = LoggerFactory.getLogger(OpinionTableBuilderTest.class);

	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
	}

	@AfterClass
	public static void tearDownAfterClass() throws Exception {
	}

	@Before
	public void setUp() throws Exception {
	}

	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Unit test for
	 * {@link OpinionTableBuilder#loadProbabilityFunction(unbbayes.prs.bn.IProbabilityFunction)}
	 * and {@link OpinionTableBuilder#getProbabilityFunction()}
	 * 
	 * @throws Exception
	 */
	@Test
	public final void testGetProbabilityFunction() throws Exception {

		// [MODELING/TRAINING]

		// load a sample network from file
		// Load the "E<-D->F" network
		Graph graph = new CountCompatibleNetIO().load(new File(getClass().getResource("/DEF.net").toURI()));
		assertNotNull(graph);

		// make sure the loaded graph is a probabilistic network (e.g., Second-order BN)
		assertTrue(graph instanceof ProbabilisticNetwork);

		// cast graph to probabilistic network
		ProbabilisticNetwork net = (ProbabilisticNetwork) graph;

		// instantiate the object to test
		OpinionTableBuilder builderToTest = (OpinionTableBuilder) OpinionTableBuilder.getInstance();

		// make sure the static constructor method returned something
		assertNotNull(builderToTest);

		// retrieve the "D" node
		Node nodeD = net.getNode("D");
		// make sure the node was retrieved
		assertNotNull(nodeD);

		// retrieve the count tables (i.e., the beta parameters).
		PotentialTable countTableD = builderToTest.getCountTable(net, nodeD);

		builderToTest.loadProbabilityFunction(countTableD);
		PotentialTable opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// count table of D should have size 2 (only the alpha and beta parameter)

		// invoke the loadProbabilityFunction with the above count tables

		// retrieve the opinion table by invoking getProbabilityFunction

		// make sure the retrieved opinion table contains b,d, and u.

		// make sure b + d + u = 1

		// "manually" calculate what's the (b,d,u) values expected from the above beta
		// parameters
		// and compare with the (b,d,u) values returned by the getProbabilityFunction
		// (run the "assertions")

		/**
		 * The values to test are:
		 * 
		 * <pre>
		 * Child|	index	|	s	|	r	|	d					|		b				|	u
		 * ======================================================================================================
		 * D	|	0, 1	|	2	|	8	|	0.166666666666667	|	0.666666666666667	|	0.166666666666667
		 * E	|	0, 1	|	2	|	0	|	0.5					|	0					|	0.5
		 * E	|	2, 3	|	2	|	6	|	0.2					|	0.6					|	0.2
		 * F	|	0, 1	|	1	|	1	|	0.25				|	0.25				|	0.5
		 * F	|	2, 3	|	6	|	2	|	0.6					|	0.2					|	0.2
		 * </pre>
		 */
		/**
		 * The indexes of table of owner = [false, true] with no parent would look like:
		 * 
		 * <pre>
		 * ==================
		 * |false	|	0	|
		 * |true	|	1	|
		 * ==================
		 * </pre>
		 * 
		 * This is the case of D.
		 */
		/**
		 * The indexes of table of owner = [false, true] with parent = [false, true]
		 * would look like:
		 * 
		 * <pre>
		 * ==========================
		 * |parent	|false	|true	|
		 * ==========================
		 * |false	|	0	|	2	|
		 * |true	|	1	|	3	|
		 * ==========================
		 * </pre>
		 * 
		 * This is the case of E and F
		 */
		/**
		 * Similarly, the indexes of opinion table of owner = [d, b, u] would look like:
		 * 
		 * <pre>
		 * =============
		 * |d	|	0	|
		 * |b	|	1	|
		 * |u	|	2	|
		 * =============
		 * </pre>
		 * 
		 * This is the case of D.
		 */
		/**
		 * Similarly, the indexes of opinion table of owner = [d, b, u] given parent =
		 * [false, true] would look like:
		 * 
		 * <pre>
		 * ==========================
		 * |parent	| false	|true	|
		 * ==========================
		 * |	d	|	0	|	3	|
		 * |	b	|	1	|	4	|
		 * |	u	|	2	|	5	|
		 * ==========================
		 * </pre>
		 * 
		 * This is the case of E and F
		 */
		float obtained = opinionTable.getValue(0);
		float error = 0.00005f;
		float expected = 0.166666666666667f;
		assertEquals("Message to be printed when failed", expected, obtained, error);

		// repeat the process for nodes E and F too.

		// count table of E and F should have size 4

	}

	/**
	 * Unit test for
	 * {@link OpinionTableBuilder#applyFunction(unbbayes.prs.bn.PotentialTable))}
	 * 
	 * @throws Exception
	 */
	@Test
	public final void testApplyFunction() throws Exception {
		// [Reasoning/testing/production]
		// TODO test the translation from opinion to counts, extreme cases (infinite or
		// zero u)
		throw new UnsupportedOperationException("Not implemented yet");
	}

}
