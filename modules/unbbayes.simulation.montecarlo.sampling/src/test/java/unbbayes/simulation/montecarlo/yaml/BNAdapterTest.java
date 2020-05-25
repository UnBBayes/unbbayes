package unbbayes.simulation.montecarlo.yaml;


import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import unbbayes.simulation.montecarlo.yaml.model.*;


public class BNAdapterTest {
	List<Node> nodeL;
	List<Edge> edgeL ;
	
	String bnResultFolder = "src/main/resources/test/bn/";
	
	
	public BNAdapterTest() {
	}

	@Before
	public void setUp() throws Exception {
		
		/************* BUILD NODES ***************/
		nodeL = new ArrayList<>();
		
		Node n1 = new Node("n1", "n1-name", "n1-desc", "ProbabilisticVariable");
		n1.setState("falso");
		n1.setState("verdadeiro");
		float[] n1_cpt = { 0.3f, 0.7f };
		n1.setCpt(n1_cpt);
		nodeL.add(n1);
		
		Node n2 = new Node("n2", "n2-name", "n2-desc", "ProbabilisticVariable");
		n2.setState("false");
		n2.setState("true");
		float[] n2_cpt = { 1.0f, 0.0f };
		n2.setCpt(n2_cpt);
		nodeL.add(n2);
		
		Node n3 = new Node("n3", "n3-name", "n3-desc", "ProbabilisticVariable");
		n3.setState("false");
		n3.setState("true");
		n3.setState("state_new");

		float[] n3_cpt = { 0.3f, 0.7f, 0.0f, 0.6f, 0.4f, 0.0f, 1.0f, 0.0f, 0.0f, 0.6f, 0.4f, 0.0f };
		n3.setCpt(n3_cpt);
		nodeL.add(n3);
				
		/************* BUILD EDGES ***************/
		edgeL = new ArrayList<>();
		
		Edge edg1 = new Edge("n1_n3", n1, n3);
		edgeL.add(edg1);

		Edge edg2 = new Edge("n2_n3", n2, n3);
		edgeL.add(edg2);

	}

	
	@Test
	public void testCreateBN() {
		IBayesianNetwork bn = BayesianNetworkFactory.createBN("bn-test", "bn-test-name", "bn-test-description", nodeL, edgeL);
		bn.compile();
		
		assertNotNull(bn);
	}
	
	
	@Test
	public void testSaveBN() {
		IBayesianNetwork bn = BayesianNetworkFactory.createBN("bn-test", "bn-test-name", "bn-test-description", nodeL, edgeL);
		boolean result = bn.save(bnResultFolder, "testeBNNew");
		assertTrue(result);
	}
	
	@Test
	public void testLoadBN() {
		IBayesianNetwork bn = BayesianNetworkFactory.createBNFromFile(bnResultFolder+"testeBNNew/", "testeBNNew.xml");
		assertNotNull(bn);
		assertNotNull(bn.getProbabilisticNetwork());
	}
	
	
	@Test
	public void testCompileFromFile() {
		IBayesianNetwork bn = BayesianNetworkFactory.createBNFromFile(bnResultFolder+"testeBNNew/", "testeBNNew.xml");

		Hashtable<String, Node> nodeL = bn.compile();
		
		Node n3 = nodeL.get("n3");
		float[] marginal = n3.getMarginal();

		assertTrue(marginal.length == 3);

		assertEquals(0.51, marginal[0], 2);
		
		Node n1 = nodeL.get("n1");
		
		marginal = n1.getMarginal();

		assertTrue(marginal.length == 2);

		assertEquals(0.7, marginal[1], 2);
		

	}
	
	@Test
	public void testCompileInMemory() {
		IBayesianNetwork bn = BayesianNetworkFactory.createBN("bn-test", "bn-test-name", "bn-test-description", nodeL, edgeL);

		Hashtable<String, Node> nodeL = bn.compile();
		
		Node n3 = nodeL.get("n3");
		float[] marginal = n3.getMarginal();

		assertTrue(marginal.length == 3);

		assertEquals(0.51, marginal[0], 2);
		
	}
	
	
	
	@Test
	public void testPropagationOfEvidenceFromFile() {
		IBayesianNetwork bn = BayesianNetworkFactory.createBNFromFile(bnResultFolder+"testeBNNew/", "testeBNNew.xml");

		// set evidence = n1.verdadeiro
		List<Evidence> evL = new ArrayList<>();
		
		Evidence ev1 = new Evidence("n1", 1); // n1 = verdadeiro
		evL.add(ev1);
		
		Evidence ev2 = new Evidence ("n2",0 ); //C1 = st3
		evL.add(ev2);
		
		
		Hashtable<String, Node> nodeL = bn.setEvidences(evL);
		
		Node n3 = nodeL.get("n3");

		float[] marginal = n3.getMarginal();
	
		assertEquals(0.6, marginal[0], 2);
		
		evL = new ArrayList<>();
		Evidence ev4 = new Evidence ("n3", 1);
		evL.add(ev4);
		
		nodeL = bn.setEvidences(evL);
		
		Node n1 = nodeL.get("n1");

		marginal = n1.getMarginal();
	
		assertEquals(0.4286, marginal[0], 2);
		assertEquals(0.5714, marginal[1], 2);
		
	}
	
	@Test
	public void testUpdateBN() {
		IBayesianNetwork bn = BayesianNetworkFactory.createBN("bn-test", "bn-test-name", "bn-test-description", nodeL, edgeL);
		Hashtable<String, Node> nodeDb = bn.compile();
		
		Node infern3 = nodeDb.get("n3");
		float[] marginal = infern3.getMarginal();

		assertTrue(marginal.length == 3);

		assertEquals(0.51, marginal[0], 2);

		
		List<Node> nNodeL = new ArrayList<>();
		
		Node n1 = new Node("n1", "n1-name", "n1-desc", "ProbabilisticVariable");
		n1.setState("falso");
		n1.setState("verdadeiro");
		float [] n1_cpt = {0.4f,0.6f,0.1f, 0.9f};
		n1.setCpt(n1_cpt);
		nNodeL.add(n1);
		
		Node n2 = new Node("n2", "n2-name", "n2-desc", "ProbabilisticVariable");
		n2.setState("false");
		n2.setState("true");
		float[] n2_cpt = { 1.0f, 0.0f };
		n2.setCpt(n2_cpt);
		nNodeL.add(n2);
		
		Node n3 = new Node("n3", "n3-name", "n3-desc", "ProbabilisticVariable");
		n3.setState("false");
		n3.setState("true");
		n3.setState("state_new");

		float[] n3_cpt = { 0.3f, 0.7f, 0.0f, 0.6f, 0.4f, 0.0f, 1.0f, 0.0f, 0.0f, 0.6f, 0.4f, 0.0f };
		n3.setCpt(n3_cpt);
		nNodeL.add(n3);
				
		List<Edge>nEdgeL = new ArrayList<>();
		
		Edge edg1 = new Edge("n1_n3", n1, n3);
		nEdgeL.add(edg1);

		Edge edg2 = new Edge("n2_n3", n2, n3);
		nEdgeL.add(edg2);
		
		Edge edg3 = new Edge ("n2-n1",n2,n1);
		nEdgeL.add(edg3);

		Hashtable<String, Node> nNodeDb = bn.updateBN(nNodeL, nEdgeL);
		
		assertNotNull(nNodeDb);

		n1 = nNodeDb.get("n1");
		marginal = n1.getMarginal();

		assertTrue(marginal.length == 2);

		assertEquals(0.43, marginal[0], 2);
	
	}

}
