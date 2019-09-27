package unbbayes.prs.bn;

import static org.junit.Assert.*;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.cpt.impl.ProbabilisticTableFactory;

/**
 * @author src-shou.matsumoto
 *
 */
public class ProbabilisticTableProxyTest {

	/**
	 * Test method for {@link unbbayes.prs.bn.ProbabilisticTableProxy#disposeProxySubject(java.lang.Integer)}.
	 * @throws URISyntaxException 
	 * @throws IOException 
	 * @throws LoadException 
	 */
	@Test
	public void testDisposeProxySubject() throws LoadException, IOException, URISyntaxException {
		
		((ProbabilisticTableFactory)ProbabilisticTableFactory.getInstance()).setUseProxy(false);
		Runtime.getRuntime().gc();
		long beforeUsedMem=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory();
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File(getClass().getResource("/UniformTables.net").toURI()));
		Runtime.getRuntime().gc();
		long afterUsedMem=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory();
		long actualMemUsed2=afterUsedMem-beforeUsedMem;
		
		assertNotNull(net);
		assertTrue(net.getNodes().size() > 0);
		for (Node node : net.getNodes()) {
			assertTrue(node.toString(), node instanceof ProbabilisticNode);
			PotentialTable table = ((ProbabilisticNode)node).getProbabilityFunction();
			assertNotNull(node.toString(), table);
			assertTrue(node.toString(), table instanceof ProbabilisticTable);
			assertTrue(node.toString() + " : " + table + ", " + ((ProbabilisticTable)table).dataPT.data.length, ((ProbabilisticTable)table).dataPT.data.length > 0);
		}
		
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
			assertTrue(node.toString(), node instanceof ProbabilisticNode);
			PotentialTable table = ((ProbabilisticNode)node).getProbabilityFunction();
			assertNotNull(node.toString(), table);
			assertTrue(node.toString(), table instanceof ProbabilisticTableProxy);
			assertFalse(node.toString(), ((ProbabilisticTableProxy)table).isInitialized());
		}
		
		System.out.println("Used: " + actualMemUsed2 + " VS " + actualMemUsed1);
//		assertTrue(actualMemUsed1 <= actualMemUsed2);
		
	}

}
