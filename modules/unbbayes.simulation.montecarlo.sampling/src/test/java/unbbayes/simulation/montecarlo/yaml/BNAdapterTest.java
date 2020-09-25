package unbbayes.simulation.montecarlo.yaml;


import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.montecarlo.yaml.model.*;


public class BNAdapterTest {
	List<ProbabilisticNode> nodeL;
	List<Edge> edgeL ;
	float[] cpt1 = {0.3f, 0.7f};
	float[] cpt2 = { 1.0f, 0.0f };
	float[] cpt3 = { 0.3f, 0.7f, 0.0f, 0.6f, 0.4f, 0.0f, 1.0f, 0.0f, 0.0f, 0.6f, 0.4f, 0.0f };
	ProbabilisticNode n1 = null;
	ProbabilisticNode n2 = null;
	ProbabilisticNode n3 = null;
	
	String bnResultFolder = "src/main/resources/test/bn/";
	
	
	public BNAdapterTest() {
	}

	@Before
	public void setUp() throws Exception {
		
		/************* BUILD NODES ***************/
		nodeL = new ArrayList<>();
		
		List<String>stateL = new ArrayList<String>();
		stateL.add("falso");
		stateL.add("verdadeiro");
		
		n1 = ADGBNEntityFactory.createProbabilisticNode("n1", "n1-label", 
				"n1-desc", "property", stateL);
		nodeL.add(n1);
		
		n2 = ADGBNEntityFactory.createProbabilisticNode("n2", "n2-label", "n2-desc", "task",
				stateL);
		nodeL.add(n2);
		
		List<String> stateL3 = new ArrayList<String>();
		stateL3.add("falso");
		stateL3.add("verdadeiro");
		stateL3.add("state_new");
		
		n3 = ADGBNEntityFactory.createProbabilisticNode("n3", "n3-label", "n3-desc", "effect",
				stateL3);
		nodeL.add(n3);
				
		/************* BUILD EDGES ***************/
		edgeL = new ArrayList<>();
		
		Edge edg1 = ADGBNEntityFactory.createEdge(n1, n3);
		edgeL.add(edg1);

		Edge edg2 = ADGBNEntityFactory.createEdge(n2, n3);
		edgeL.add(edg2);
	}

	
	@Test
	public void testCreateBN() {
		ProbabilisticNetwork bn = ADGBayesianNetworkFactory.createBN("bn1", "bn-label" ,
				nodeL, edgeL);
		assertNotNull(bn);
		
		ADGBNEntityFactory.setCPT(n1, bn, cpt1);
		ADGBNEntityFactory.setCPT(n2, bn, cpt2);
		ADGBNEntityFactory.setCPT(n3, bn, cpt3);
		
		String result = ADGBayesianNetworkFactory.compileBN(bn);
		assertEquals("OK", result);
		
		ProbabilisticNode n3 = (ProbabilisticNode)bn.getNode("n3");
		float marginal = n3.getMarginalAt(0);
		assertEquals(0.51, marginal, 2);
		
		ProbabilisticNode n1 = (ProbabilisticNode)bn.getNode("n1");
		marginal = n1.getMarginalAt(1);
		assertEquals(0.7, marginal, 2);
	}
	
	
	@Test
	public void testSaveBN() {
		ProbabilisticNetwork bn = ADGBayesianNetworkFactory.createBN("bn-test", "bn-test-label",
				nodeL, edgeL);
		assertNotNull(bn);
		
		ADGBNEntityFactory.setCPT(n1, bn, cpt1);
		ADGBNEntityFactory.setCPT(n2, bn, cpt2);
		ADGBNEntityFactory.setCPT(n3, bn, cpt3);
		
		String result = ADGBayesianNetworkFactory.compileBN(bn);
		assertEquals("OK", result);
		boolean result2 = ADGBayesianNetworkFactory.save(bn,bnResultFolder, "testeBNNew");
		assertTrue(result2);
	}
	
	@Test
	public void testLoadBN() {
		ProbabilisticNetwork bn = ADGBayesianNetworkFactory.createBNFromFile(bnResultFolder+"testeBNNew/",
				"testeBNNew.xml");		
		assertNotNull(bn);
		String result = ADGBayesianNetworkFactory.compileBN(bn);
		assertEquals("OK", result);
		
		ProbabilisticNode n3 = (ProbabilisticNode)bn.getNode("n3");
		float marginal = n3.getMarginalAt(0);
		assertEquals(0.51, marginal, 2);
		
		ProbabilisticNode n1 = (ProbabilisticNode)bn.getNode("n1");
		marginal = n1.getMarginalAt(1);
		assertEquals(0.7, marginal, 2);
	}
	
	
	@Test
	public void testPropagationOfEvidenceFromFile() {
		ProbabilisticNetwork bn = ADGBayesianNetworkFactory.createBNFromFile(bnResultFolder+"testeBNNew/",
				"testeBNNew.xml");		
		assertNotNull(bn);
		String result = ADGBayesianNetworkFactory.compileBN(bn);
		assertEquals("OK", result);
		
		Hashtable<ProbabilisticNode,Integer>evidences = new Hashtable<>();
		ProbabilisticNode n1 = (ProbabilisticNode) bn.getNode("n1" );
		evidences.put(n1, Integer.valueOf(1));
		
		ProbabilisticNode n2 = (ProbabilisticNode) bn.getNode("n2" );
		evidences.put(n2, Integer.valueOf(0));
		
		ADGBayesianNetworkFactory.setEvidences(bn, evidences);
		
		ProbabilisticNode n3 = (ProbabilisticNode)bn.getNode("n3");
		float marginal = n3.getMarginalAt(0);
		assertEquals(0.6, marginal, 2);
		
		evidences = new Hashtable<>();
		evidences.put(n3, Integer.valueOf(1));
		
		ADGBayesianNetworkFactory.setEvidences(bn, evidences);
		marginal = n1.getMarginalAt(0);
		assertEquals(0.4286, marginal, 2);
		marginal = n1.getMarginalAt(1);
		assertEquals(0.5714, marginal, 2);
		
	}
	
	@Test
	public void testDetectionOfCycles() {
		List<String>stateL = new ArrayList<String>();
		stateL.add("falso");
		stateL.add("verdadeiro");
		ProbabilisticNode c1 = ADGBNEntityFactory.createProbabilisticNode("c1", "c1-label", 
				"c1-desc", "property", stateL);
		nodeL.add(c1);
		
		Edge n3c1 = ADGBNEntityFactory.createEdge(n3, c1);
		Edge c1n2 = ADGBNEntityFactory.createEdge(c1, n2);
		edgeL.add(n3c1);
		edgeL.add(c1n2);
		
		ProbabilisticNetwork bn = ADGBayesianNetworkFactory.createBN("bn1", "bn-label" ,
				nodeL, edgeL);
		assertNull(bn);
	}

}
