package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;

/**
 * Tests for {@link GZIPNetIO}
 * 
 * @author cardialfly
 *
 */
public class GZIPNetIOTest {

	private static boolean debugMode;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Test method for {@link unbbayes.io.GZIPNetIO#load(java.io.File)} and
	 * {@link unbbayes.io.GZIPNetIO#save(java.io.File, unbbayes.prs.Graph)}.
	 */
	@Test
	public void test() throws Exception {

		// load a net file
		File input = new File(
				getClass().getResource("/ChestClinic2.net").toURI());
		Network originalNet = (Network) new NetIO().load(input);
		assertNotNull(originalNet);
		assertTrue(originalNet.getNodeCount() > 0);

		// save as gz
		File output = File.createTempFile(originalNet.getName(), ".net.gz");
		output.deleteOnExit();
		GZIPNetIO gzIO = new GZIPNetIO();
		gzIO.save(output, originalNet);
		assertTrue(output.exists());
		assertTrue(output.isFile());

		// load the gz
		Network loadedNet = (Network) gzIO.load(output);
		assertNotNull(originalNet);

		// compare with original network
		assertEquals(originalNet.getNodeCount(), loadedNet.getNodeCount());
		assertEquals(originalNet.getNodes().size(),
				loadedNet.getNodes().size());
		assertEquals(originalNet.getEdges().size(),
				loadedNet.getEdges().size());

		// make sure to compare prob distribution as well
		JunctionTreeAlgorithm algorithm1 = new JunctionTreeAlgorithm();
		algorithm1.setNet((ProbabilisticNetwork) originalNet);
		algorithm1.run();
		JunctionTreeAlgorithm algorithm2 = new JunctionTreeAlgorithm();
		algorithm2.setNet((ProbabilisticNetwork) loadedNet);
		algorithm2.run();
		// iterate on nodes in original net to compare with nodes in loaded net
		for (Node originalNode : originalNet.getNodes()) {
			// retrieve node in loaded net
			Node loadedNode = loadedNet.getNode(originalNode.getName());
			assertNotNull("Node = " + originalNode, loadedNet);
			// check name
			assertEquals("Node = " + originalNode, originalNode.getName(),
					loadedNode.getName());
			// check description
			assertEquals("Node = " + originalNode,
					originalNode.getDescription(), loadedNode.getDescription());
			// check type
			assertTrue("Node = " + originalNode,
					originalNode instanceof TreeVariable);
			assertTrue("Node = " + loadedNode,
					loadedNode instanceof TreeVariable);
			// check num states
			assertEquals("Node = " + originalNode, originalNode.getStatesSize(),
					loadedNode.getStatesSize());
			for (int state = 0; state < originalNode.getStatesSize(); state++) {
				// check state name
				assertEquals("Node = " + originalNode + ", state = " + state,
						originalNode.getStateAt(state),
						loadedNode.getStateAt(state));
				// check marginal, with some error margin
				assertEquals("Node = " + originalNode + ", state = " + state,
						((TreeVariable) originalNode).getMarginalAt(state),
						((TreeVariable) loadedNode).getMarginalAt(state),
						0.00005f);

			}
		}

		// make sure resources are released
		// (e.g., streams are closed and file can be deleted)
		for (int i = 0; i < 10; i++) {
			// attempt to delete output
			// retry up to 10 times
			if (output.delete()) {
				break;
			}
			// wait a little until next attempt
			Thread.sleep(100);
		}
		// make sure the file was deleted
		assertFalse(output.exists());
	}

}
