package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.Debug;

/**
 * This JUnit test contains test methods associated with
 * {@link CountCompatibleNetIO}.
 * 
 * @author cardialfly
 *
 */
public class CountCompatibleNetIORegressionTest {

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
	 * Regression test of a bug that was happening when loading a file, editing
	 * the tables, and saving the tables (the edit was not reflected).
	 */
	@Test
	public void test() throws Exception {
		File input = new File(
				getClass().getResource("/countTableRegression.net").toURI());
		assertTrue(input.exists());

		// load the net
		BaseIO io = new CountCompatibleNetIOPluginWrapper();
		ProbabilisticNetwork net = (ProbabilisticNetwork) io.load(input);
		assertNotNull(net);
		assertEquals(1, net.getNodeCount());

		// change CPT
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("C1");
		assertNotNull(node);
		assertEquals(2, node.getProbabilityFunction().tableSize());

		// table was [1,0]
		assertEquals(1f, node.getProbabilityFunction().getValue(0), 0.00005f);
		assertEquals(0f, node.getProbabilityFunction().getValue(1), 0.00005f);

		// set table to [.25, .75]
		node.getProbabilityFunction().setValue(0, .25f);
		node.getProbabilityFunction().setValue(1, .75f);
		assertEquals(.25f, node.getProbabilityFunction().getValue(0), 0.00005f);
		assertEquals(.75f, node.getProbabilityFunction().getValue(1), 0.00005f);

		// save the network in a temporary file
		File temp = Files.createTempFile(net.getName(), ".net").toFile();
		temp.deleteOnExit();
		io.save(temp, net);
		assertTrue(temp.exists());

		// load the saved net
		net = (ProbabilisticNetwork) io.load(temp);
		assertNotNull(net);

		// make sure the network structure did not change
		assertEquals(1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode("C1");
		assertNotNull(node);

		// make sure the CPT has changed
		assertEquals(2, node.getProbabilityFunction().tableSize());
		assertEquals(.25f, node.getProbabilityFunction().getValue(0), 0.00005f);
		assertEquals(.75f, node.getProbabilityFunction().getValue(1), 0.00005f);
		
		Files.delete(temp.toPath());
	}

}
