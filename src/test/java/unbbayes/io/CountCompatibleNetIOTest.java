package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.Iterator;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.util.Debug;

/**
 * This JUnit test contains test methods associated with
 * {@link CountCompatibleNetIO}.
 * 
 * @author cardialfly
 *
 */
public class CountCompatibleNetIOTest {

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
	public void testNodeEditRegression() throws Exception {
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

	/**
	 * Manually creates a Bayes net with counts, saves it and then loads it to
	 * check that the count tables were stored.
	 * 
	 * @throws Exception
	 */
	@Test
	public void testSaveLoadCounts() throws Exception {

		// manually create a Bayes net E<-D->F with 3 states
		ProbabilisticNetwork net = new ProbabilisticNetwork(
				"Manual_DEF_with_counts");

		// the nodes
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("D");
		for (int i = 0; node.getStatesSize() < 3; i++) {
			node.appendState("s" + i);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);

		node = new ProbabilisticNode();
		node.setName("E");
		for (int i = 0; node.getStatesSize() < 3; i++) {
			node.appendState("s" + i);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);

		node = new ProbabilisticNode();
		node.setName("F");
		for (int i = 0; node.getStatesSize() < 3; i++) {
			node.appendState("s" + i);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);

		// the arcs
		net.addEdge(new Edge(net.getNode("D"), net.getNode("E")));
		net.addEdge(new Edge(net.getNode("D"), net.getNode("F")));

		// instantiate a CPT normalizer
		NormalizeTableFunction normalizer = new NormalizeTableFunction();

		// in this version, the CPT can be any value
		// randomly change the CPT of D
		node = (ProbabilisticNode) net.getNode("D");
		PotentialTable table = node.getProbabilityFunction();
		assertEquals(3, table.tableSize());
		for (int cell = 0; cell < table.tableSize(); cell++) {
			table.setValue(cell, (float) Math.random());
		}
		// make sure the table is normalized
		normalizer.applyFunction(table);

		// randomly change the CPT of E
		node = (ProbabilisticNode) net.getNode("E");
		table = node.getProbabilityFunction();
		assertEquals(3 * 3, table.tableSize());
		for (int cell = 0; cell < table.tableSize(); cell++) {
			table.setValue(cell, (float) Math.random());
		}
		// make sure the table is normalized
		normalizer.applyFunction(table);

		// randomly change the CPT of F
		node = (ProbabilisticNode) net.getNode("F");
		table = node.getProbabilityFunction();
		assertEquals(3 * 3, table.tableSize());
		for (int cell = 0; cell < table.tableSize(); cell++) {
			table.setValue(cell, (float) Math.random());
		}
		// make sure the table is normalized
		normalizer.applyFunction(table);

		// now, randomly create the count tables

		// count table of D
		table = (PotentialTable) ((ProbabilisticNode) net.getNode("D"))
				.getProbabilityFunction()
				// use a clone to instantiate a new table with same size
				.clone();
		assertEquals(3, table.tableSize());
		for (int cell = 0; cell < table.tableSize(); cell++) {
			table.setValue(cell, Math.round(100f * (float) Math.random()));
		}
		// count tables are stored in a property with this name
		net.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX
				+ table.getVariableAt(0).getName(), table);

		// count table of E
		table = (PotentialTable) ((ProbabilisticNode) net.getNode("E"))
				.getProbabilityFunction()
				// use a clone to instantiate a new table with same size
				.clone();
		assertEquals(3 * 3, table.tableSize());
		for (int cell = 0; cell < table.tableSize(); cell++) {
			table.setValue(cell, Math.round(100f * (float) Math.random()));
		}
		// count tables are stored in a property with this name
		net.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX
				+ table.getVariableAt(0).getName(), table);

		// count table of F
		table = (PotentialTable) ((ProbabilisticNode) net.getNode("F"))
				.getProbabilityFunction()
				// use a clone to instantiate a new table with same size
				.clone();
		assertEquals(3 * 3, table.tableSize());
		for (int cell = 0; cell < table.tableSize(); cell++) {
			table.setValue(cell, Math.round(100f * (float) Math.random()));
		}
		// count tables are stored in a property with this name
		net.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX
				+ table.getVariableAt(0).getName(), table);

		// save the network in a temporary file
		File temp = Files.createTempFile(net.getName(), ".net").toFile();
		temp.deleteOnExit();
		CountCompatibleNetIO io = new CountCompatibleNetIO();
		io.save(temp, net);
		assertTrue(temp.exists());

		// load the saved net
		ProbabilisticNetwork loadedNet = (ProbabilisticNetwork) io.load(temp);
		assertNotNull(loadedNet);

		// make sure the network structure did not change

		// check the number of nodes and arcs
		assertEquals(net.getNodeCount(), loadedNet.getNodeCount());
		assertEquals(net.getEdges().size(), loadedNet.getEdges().size());

		// iterate on all nodes
		for (Iterator<Node> iterator = net.getNodes().iterator(); iterator
				.hasNext();) {
			node = (ProbabilisticNode) iterator.next();

			// check that the node exist
			ProbabilisticNode loadedNode = (ProbabilisticNode) loadedNet
					.getNode(node.getName());
			assertNotNull("Expected = " + node, loadedNode);

			// check parents
			assertEquals(node.getParentNodes().size(),
					loadedNode.getParentNodes().size());
			for (INode parent : node.getParentNodes()) {
				assertNotNull("Expected = " + parent,
						loadedNet.getNode(parent.getName()));
			}

			// check the count tables
			table = (PotentialTable) net
					.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX
							+ node.getName());
			assertNotNull("Node = " + node, table);
			PotentialTable loadedTable = (PotentialTable) net
					.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX
							+ loadedNode.getName());
			assertNotNull("Node = " + loadedNode, loadedTable);

			// make sure the variables match
			assertEquals(
					"Original table = " + table + ", loaded = " + loadedTable,
					table.getVariablesSize(), loadedTable.getVariablesSize());
			for (int varIndex = 0; varIndex < table
					.variableCount(); varIndex++) {
				assertEquals(
						"Original table = " + table + ", loaded = "
								+ loadedTable,
						table.getVariableAt(varIndex).getName(),
						loadedTable.getVariableAt(varIndex).getName());
			}

			// make sure the cells match
			assertEquals(
					"Original table = " + table + ", loaded = " + loadedTable,
					table.tableSize(), loadedTable.tableSize());
			for (int cell = 0; cell < table.tableSize(); cell++) {
				assertEquals(
						"Original table = " + table + ", loaded = "
								+ loadedTable,
						table.getValue(cell), loadedTable.getValue(cell),
						// error margin is half of precision of 1 digit
						0.5f);
			}
		}

		Files.delete(temp.toPath());
	}

	/**
	 * A file of probabilities (alarm.net) loads with the very numbers {@link NetIO} reads: the
	 * count-to-probability normalization must not rewrite columns that already sum to 1 within float
	 * rounding, or the web service's import would differ from the desktop's in the last bit of
	 * the posteriors (#863, DesktopParityTest). A table of counts is still normalized.
	 */
	@Test
	public void probabilityFilesKeepTheirNumbersAndCountsAreNormalized() throws Exception {
		File file = new File("examples/bn/net/alarm.net");
		ProbabilisticNetwork plain = (ProbabilisticNetwork) new NetIO().load(file);
		ProbabilisticNetwork counted = (ProbabilisticNetwork) new CountCompatibleNetIO().load(file);
		assertEquals(plain.getNodeCount(), counted.getNodeCount());
		for (Node node : plain.getNodes()) {
			PotentialTable expected = ((ProbabilisticNode) node).getProbabilityFunction();
			PotentialTable actual = ((ProbabilisticNode) counted.getNode(node.getName())).getProbabilityFunction();
			for (int cell = 0; cell < expected.tableSize(); cell++) {
				assertEquals(node.getName() + " cell " + cell,
						Float.floatToIntBits(expected.getValue(cell)), Float.floatToIntBits(actual.getValue(cell)));
			}
		}
	}

}
