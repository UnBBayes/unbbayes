package unbbayes.prs.sbn;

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
		
		

		
		// invoke the loadProbabilityFunction with the above count tables
		
		// retrieve the opinion table by invoking getProbabilityFunction
		
		// make sure the retrieved opinion table contains b,d, and u.
		
		// make sure b + d + u = 1
		
		// "manually" calculate what's the (b,d,u) values expected from the above beta parameters
		// and compare with the (b,d,u) values returned by the getProbabilityFunction
		// (run the "assertions")

//		double expected = 1;
//		double obtained = 1.0001;
//		double errorMargin= 0.005;
//		assertEquals("Some message", expected,  obtained, errorMargin);
		
		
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
		// TODO test the translation from opinion to counts, extreme cases (infinite or zero u)
		throw new UnsupportedOperationException("Not implemented yet");
	}

}
