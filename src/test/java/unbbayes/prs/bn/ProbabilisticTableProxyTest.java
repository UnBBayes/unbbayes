package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;

import org.junit.Rule;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.Edge;
import unbbayes.prs.JointProbabilityTest;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticTableProxy.ProbabilisticTableProxySizeOverflowException;
import unbbayes.prs.bn.cpt.impl.ProbabilisticTableFactory;
import unbbayes.testutil.RestoreGlobalState;

/**
 * @author src-shou.matsumoto
 *
 */
public class ProbabilisticTableProxyTest {

	/** Restores the table factory (proxies on/off) and other global settings after each test (issue #123). */
	@Rule
	public final RestoreGlobalState globalState = new RestoreGlobalState();

	/**
	 * Test method for {@link unbbayes.prs.bn.ProbabilisticTableProxy#disposeProxySubject(boolean)}.
	 * @throws URISyntaxException 
	 * @throws IOException 
	 * @throws LoadException 
	 */
	@Test
	public void testDisposeProxySubject() throws Exception {
		this.testDisposeProxySubjectFromFile(new File(getClass().getResource("/UniformTables.net").toURI()));
		this.testDisposeProxySubjectFromFile(new File(getClass().getResource("/UnchangedAtGUI.net").toURI()));
	}
	

	/**
	 * This is called in {@link #testDisposeProxySubject()} to check whether 
	 * {@link unbbayes.prs.bn.ProbabilisticTableProxy#disposeProxySubject(boolean)}
	 * works for networks loaded from specified file.
	 * @param netFile : file to read
	 * @throws Exception
	 */
	public void testDisposeProxySubjectFromFile(File netFile) throws Exception {
		
		// disable proxy
		((ProbabilisticTableFactory)ProbabilisticTableFactory.getInstance()).setUseProxy(false);
		Runtime.getRuntime().gc();
		long beforeUsedMem=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory();
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(netFile);
		Runtime.getRuntime().gc();
		long afterUsedMem=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory();
		long actualMemUsed2=afterUsedMem-beforeUsedMem;
		
		assertNotNull(net);
		assertTrue(net.getNodes().size() > 0);
		for (Node node : net.getNodes()) {
			assertTrue("<" + netFile.toString() + "> " + node.toString(), node instanceof ProbabilisticNode);
			PotentialTable table = ((ProbabilisticNode)node).getProbabilityFunction();
			assertNotNull("<" + netFile.toString() + "> " + node.toString(), table);
			assertTrue("<" + netFile.toString() + "> " + node.toString(), table instanceof ProbabilisticTable);
			assertTrue("<" + netFile.toString() + "> " + node.toString() + " : " + table + ", " + ((ProbabilisticTable)table).dataPT.data.length, ((ProbabilisticTable)table).dataPT.data.length > 0);
		}
		
		// enable proxy
		((ProbabilisticTableFactory)ProbabilisticTableFactory.getInstance()).setUseProxy(true);
		Runtime.getRuntime().gc();
		beforeUsedMem=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory();
		net = (ProbabilisticNetwork) new NetIO().load(new File(getClass().getResource("/UniformTables.net").toURI()));
		Runtime.getRuntime().gc();
		afterUsedMem=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory();
		long actualMemUsed1=afterUsedMem-beforeUsedMem;
		
		assertNotNull(net);
		assertTrue(net.getNodes().size() > 0);
		for (Node node : net.getNodes()) {
			assertTrue("<" + netFile.toString() + "> " + node.toString(), node instanceof ProbabilisticNode);
			PotentialTable table = ((ProbabilisticNode)node).getProbabilityFunction();
			assertNotNull("<" + netFile.toString() + "> " + node.toString(), table);
			assertTrue("<" + netFile.toString() + "> " + node.toString(), table instanceof ProbabilisticTableProxy);
			assertFalse("<" + netFile.toString() + "> " + node.toString(), ((ProbabilisticTableProxy)table).isInitialized());
			assertTrue("<" + netFile.toString() + "> " + node.toString(), ((ProbabilisticTableProxy)table).dataPT == null || ((ProbabilisticTableProxy)table).dataPT.data.length <= 0);
			assertTrue("<" + netFile.toString() + "> " + node.toString(), ((ProbabilisticTableProxy)table).getProxySubject().dataPT == null || ((ProbabilisticTableProxy)table).getProxySubject().dataPT.data.length <= 0);
			assertTrue("<" + netFile.toString() + "> " + node.toString(), ((ProbabilisticTableProxy)table).dataCopy == null || ((ProbabilisticTableProxy)table).dataCopy.data.length <= 0);
			assertTrue("<" + netFile.toString() + "> " + node.toString(), ((ProbabilisticTableProxy)table).getProxySubject().dataCopy == null || ((ProbabilisticTableProxy)table).getProxySubject().dataCopy.data.length <= 0);
		}
		
		System.out.println("<" + netFile.toString() + "> " + "Used: " + actualMemUsed2 + " (eager loaded) VS " + actualMemUsed1 + " (proxy)");
//		assertTrue(actualMemUsed1 <= actualMemUsed2);
		
	}
	
	/**
	 * Runs junction tree algorithm with and without proxy
	 * and checks that the outcome is the same.
	 * @see #testExactInferenceForFile(File)
	 */
	@Test
	public void testExactInference() throws Exception {
		this.testExactInferenceForFile(new File(getClass().getResource("/testCases/asia.net").toURI()));
		this.testExactInferenceForFile(new File(getClass().getResource("/testCases/DEF_flat.net").toURI()));
		this.testExactInferenceForFile(new File(getClass().getResource("/testCases/testmodel_defg.net").toURI()));
		this.testExactInferenceForFile(new File(getClass().getResource("/UniformTables.net").toURI()));
		this.testExactInferenceForFile(new File(getClass().getResource("/UnchangedAtGUI.net").toURI()));
		this.testExactInferenceForFile(new File(getClass().getResource("/toyNetwork.net").toURI()));
	}
	
	/**
	 * This is called in {@link #testExactInference()} to compare
	 * inference with/without proxy and given network file.
	 * @param netFile
	 * @throws Exception
	 */
	public void testExactInferenceForFile(File netFile) throws Exception {

		// disable proxy
		((ProbabilisticTableFactory)ProbabilisticTableFactory.getInstance()).setUseProxy(false);
		
		// load net
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(netFile);
		assertNotNull("<" + netFile.toString() + "> " + net);
		assertNotNull("<" + netFile.toString() + "> " + net.getNodes());
		assertEquals("<" + netFile.toString() + "> ", net.getNodes().size(), net.getNodeCount());
		assertTrue("<" + netFile.toString() + "> ", net.getNodeCount() > 0);
		
		// make sure proxy is disabled
		for (Node node : net.getNodes()) {
			assertTrue("<" + netFile.toString() + "> " + node.toString(), node instanceof ProbabilisticNode);
			assertFalse("<" + netFile.toString() + "> " + node.toString(), ((ProbabilisticNode)node).getProbabilityFunction() instanceof ProbabilisticTableProxy);
			// backup cpt of all nodes
			assertTrue("<" + netFile.toString() + "> " + node.toString(), ((ProbabilisticNode)node).getProbabilityFunction() instanceof PotentialTable);
			((PotentialTable)((ProbabilisticNode)node).getProbabilityFunction()).copyData();
		}
		
		
		// compile junction tree
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		
		

		// enable proxy
		((ProbabilisticTableFactory)ProbabilisticTableFactory.getInstance()).setUseProxy(true);
		
		// load net with proxy enabled
		ProbabilisticNetwork netWithProxy = (ProbabilisticNetwork) new NetIO().load(netFile);
		assertNotNull("<" + netFile.toString() + "> " + netWithProxy);
		assertNotNull("<" + netFile.toString() + "> " + netWithProxy.getNodes());
		assertEquals("<" + netFile.toString() + "> ",  net.getNodeCount(), netWithProxy.getNodeCount());
		
		// compile junction tree with proxy cpt
		JunctionTreeAlgorithm algorithmWithProxy = new JunctionTreeAlgorithm(netWithProxy);
		algorithmWithProxy.run();
		
		for (Node nodeWithProxy : netWithProxy.getNodes()) {
			assertTrue("<" + netFile.toString() + "> " + nodeWithProxy.toString(), nodeWithProxy instanceof ProbabilisticNode);
			// make sure proxy is enabled
			assertTrue("<" + netFile.toString() + "> " + nodeWithProxy.toString(), ((ProbabilisticNode)nodeWithProxy).getProbabilityFunction() instanceof ProbabilisticTableProxy);
			
			// extract node in the network without proxy
			Node node = net.getNode(nodeWithProxy.getName());
			assertNotNull("<" + netFile.toString() + "> " + nodeWithProxy.toString(), node);
			
			// compare marginals
			for (int state = 0; state < node.getStatesSize(); state++) {
				assertEquals("<" + netFile.toString() + "> " + node.toString() + ", state = " + state, node.getStateAt(state), nodeWithProxy.getStateAt(state));
				assertEquals("<" + netFile.toString() + "> " + node.toString() + ", state = " + state, ((ProbabilisticNode)node).getMarginalAt(state), ((ProbabilisticNode)nodeWithProxy).getMarginalAt(state), 0.00005);
			}
			
			// compare the cpts
			PotentialTable table = ((ProbabilisticNode)node).getProbabilityFunction();
			PotentialTable proxy = ((ProbabilisticNode)nodeWithProxy).getProbabilityFunction();
			assertEquals("<" + netFile.toString() + "> " + node.toString(), table.getVariablesSize(), proxy.getVariablesSize());
			assertEquals("<" + netFile.toString() + "> " + node.toString(), table.tableSize(), proxy.tableSize());
			// compare the cells in the CPTs
			for (int cell = 0; cell < table.tableSize(); cell++) {
				int cellInProxy = proxy.translateTableIndex(table, cell);
				assertTrue("<" + netFile.toString() + "> " + proxy + ", cell = " + cell , cellInProxy >= 0);
				assertTrue("<" + netFile.toString() + "> " + proxy + ", cell = " + cell , cellInProxy < proxy.tableSize());
				assertEquals("<" + netFile.toString() + "> " + proxy + ", cell = " + cell , table.getValue(cell), proxy.getValue(cellInProxy), 0.00005);
			}
			
		}
		
		
		
	}
	

	/**
	 * Makes sure that {@link JointProbabilityTest#testJointProbability2()} will run
	 * OK with proxy.
	 * This is actually a regression test, because it was discovered that DNEIO 
	 * assumes that CPTs are initialized with zeros.
	 */
	@Test
	public void testJointProbability() {
		
		// enable proxy
		((ProbabilisticTableFactory)ProbabilisticTableFactory.getInstance()).setUseProxy(true);
		
		// make sure JointProbabilityTest#testJointProbability2 runs fine
		new JointProbabilityTest("testJointProbability2").testJointProbability2();
		
	}

	@Test
	public void testIntegerOverflow() throws Exception {

		// enable proxy
		((ProbabilisticTableFactory) ProbabilisticTableFactory.getInstance())
				.setUseProxy(true);

		ProbabilisticNetwork net = new ProbabilisticNetwork("Test");

		// create child node
		ProbabilisticNode child = new ProbabilisticNode();
		child.setName("Child");
		child.appendState("0");
		child.appendState("1");
		child.getProbabilityFunction().addVariable(child);
		net.addNode(child);

		assertEquals(2, child.getProbabilityFunction().tableSize());

		int numNodesOverflow = 0;
		for (; numNodesOverflow < Integer.MAX_VALUE; numNodesOverflow++) {
			if (Math.pow(child.getStatesSize(),
					numNodesOverflow) > Integer.MAX_VALUE) {
				break;
			}
		}

		assertEquals(31, numNodesOverflow);
		assertTrue(Math.pow(child.getStatesSize(), numNodesOverflow - 1) <= Integer.MAX_VALUE);
		assertTrue(Math.pow(child.getStatesSize(), numNodesOverflow) > Integer.MAX_VALUE);

		// add parent nodes
		for (int numNodesInTable = 1; numNodesInTable < numNodesOverflow; numNodesInTable++) {

			assertTrue(
					"Num vars = "
							+ child.getProbabilityFunction().variableCount()
							+ ", table size = "
							+ child.getProbabilityFunction().tableSize(),
					child.getProbabilityFunction().tableSize() > 0);

			ProbabilisticNode parent = new ProbabilisticNode();
			parent.setName("Parent" + numNodesInTable);
			for (int state = 0; state < child.getStatesSize(); state++) {
				parent.appendState(Integer.toString(state));
			}
			parent.getProbabilityFunction().addVariable(parent);
			net.addNode(parent);
			net.addEdge(new Edge(parent, child));

			assertEquals(numNodesInTable + 1,
					child.getProbabilityFunction().variableCount());
		}

		// negative should indicate overflow
		try {
			assertTrue(child.getProbabilityFunction().tableSize() < 0);
		} catch (ProbabilisticTableProxySizeOverflowException e) {
			assertTrue(e.getMessage().toLowerCase().contains("overflow"));
		}

	}

}
