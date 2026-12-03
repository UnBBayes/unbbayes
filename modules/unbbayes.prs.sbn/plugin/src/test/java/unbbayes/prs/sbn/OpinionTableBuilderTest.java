package unbbayes.prs.sbn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.File;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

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
	
	public static final float PROB_ERROR_MARGIN = 0.00005f;

	@BeforeAll
	public static void setUpBeforeClass() throws Exception {
	}

	@AfterAll
	public static void tearDownAfterClass() throws Exception {
	}

	@BeforeEach
	public void setUp() throws Exception {
	}

	@AfterEach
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

		// count table of D should have size 2 (only the alpha and beta parameter)
		assertEquals(2, countTableD.tableSize());
		
		
		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTableD);
		
		// retrieve the opinion table by invoking getOpinionTable
		PotentialTable opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		
		// make sure the retrieved opinion table contains b,d, and u.
		assertEquals(3, opinionTable.tableSize()); 

		// make sure b + d + u = 1
		assertEquals(1, opinionTable.getValue(0) + opinionTable.getValue(1) + opinionTable.getValue(2), PROB_ERROR_MARGIN);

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
		 assertEquals(0.166666666666667, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		 
		 assertEquals(0.666666666666667, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		 
		 assertEquals(0.166666666666667, opinionTable.getValue(2), PROB_ERROR_MARGIN);

		// repeat the process for nodes E and F too.
		  
		//testing for node E
		// retrieve the "E" node
		Node nodeE = net.getNode("E");
		// make sure the node was retrieved
		assertNotNull(nodeE);

		// retrieve the count tables (i.e., the beta parameters).
		PotentialTable countTableE = builderToTest.getCountTable(net, nodeE);

		// count table of E should have size 4 (only the alpha and beta parameter)
		assertEquals(4, countTableE.tableSize());
			
			
		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTableE);
			
		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

			
		// make sure the retrieved opinion table contains b,d, and u.
		assertEquals(6, opinionTable.tableSize()); 

		// make sure b + d + u = 1
		//assertEquals(1, opinionTable.getValue(0) + opinionTable.getValue(1) + opinionTable.getValue(2), PROB_ERROR_MARGIN);
		
		
		assertEquals(0.5, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		 
		assertEquals(0, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		 
		assertEquals(0.5, opinionTable.getValue(2), PROB_ERROR_MARGIN);
				
		assertEquals(0.2, opinionTable.getValue(3), PROB_ERROR_MARGIN);
		 
		assertEquals(0.6, opinionTable.getValue(4), PROB_ERROR_MARGIN);
		 
		assertEquals(0.2, opinionTable.getValue(5), PROB_ERROR_MARGIN);

		
		//testing for node F
		// retrieve the "F" node
		Node nodeF = net.getNode("F");
		// make sure the node was retrieved
		assertNotNull(nodeF);

		// retrieve the count tables (i.e., the beta parameters).
		PotentialTable countTableF = builderToTest.getCountTable(net, nodeF);

		// count table of F should have size 4 (only the alpha and beta parameter)
		assertEquals(4, countTableF.tableSize());
					
					
		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTableF);
					
		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

					
		// make sure the retrieved opinion table contains b,d, and u.
		assertEquals(6, opinionTable.tableSize()); 

		// make sure b + d + u = 1
		//assertEquals(1, opinionTable.getValue(0) + opinionTable.getValue(1) + opinionTable.getValue(2), PROB_ERROR_MARGIN);
				
				
		assertEquals(0.25, opinionTable.getValue(0), PROB_ERROR_MARGIN);
				 
		assertEquals(0.25, opinionTable.getValue(1), PROB_ERROR_MARGIN);
				 
		assertEquals(0.5, opinionTable.getValue(2), PROB_ERROR_MARGIN);
						
		assertEquals(0.6, opinionTable.getValue(3), PROB_ERROR_MARGIN);
				 
		assertEquals(0.2, opinionTable.getValue(4), PROB_ERROR_MARGIN);
				 
		assertEquals(0.2, opinionTable.getValue(5), PROB_ERROR_MARGIN);
		
		//assertEquals(1, opinionTable.getValue(3) + opinionTable.getValue(4) + opinionTable.getValue(5), PROB_ERROR_MARGIN);
		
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

		Graph graph = new CountCompatibleNetIO().load(new File(getClass().getResource("/DEF.net").toURI()));
		assertNotNull(graph);

		// cast graph to probabilistic network
		ProbabilisticNetwork net = (ProbabilisticNetwork) graph;

		// instantiate the object to test
		OpinionTableBuilder builderToTest = (OpinionTableBuilder) OpinionTableBuilder.getInstance();

		// make sure the static constructor method returned something
		// assertNotNull(builderToTest);

		// retrieve the "D" node
		Node nodeD = net.getNode("D");
		// make sure the node was retrieved
		assertNotNull(nodeD);

		// retrieve the count tables (i.e., the beta parameters).
		PotentialTable countTableD = builderToTest.getCountTable(net, nodeD);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTableD);

		// retrieve the opinion table by invoking getOpinionTable
		PotentialTable opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// extreme case1: d=0; b=0.5; u =0.5
		opinionTable.setValue(0, 0.0f);
		opinionTable.setValue(1, 0.5f);
		opinionTable.setValue(2, 0.5f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTableD = builderToTest.getCountTable(net, nodeD);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTableD);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// checking it overwrote correctly
		assertEquals(0.0f, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		assertEquals(0.5f, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		assertEquals(0.5f, opinionTable.getValue(2), PROB_ERROR_MARGIN);

		// extreme case2: d=0.5; b=0; u =0.5
		opinionTable.setValue(0, 0.5f);
		opinionTable.setValue(1, 0.0f);
		opinionTable.setValue(2, 0.5f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTableD = builderToTest.getCountTable(net, nodeD);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTableD);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// checking it overwrote correctly
		assertEquals(0.5f, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		assertEquals(0.0f, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		assertEquals(0.5f, opinionTable.getValue(2), PROB_ERROR_MARGIN);

		// extreme case3: d=0.5; b=0.5; u =0.0
		opinionTable.setValue(0, 0.5f);
		opinionTable.setValue(1, 0.5f);
		opinionTable.setValue(2, 0.0f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTableD = builderToTest.getCountTable(net, nodeD);

		try {
			// invoke the loadProbabilityFunction with the above count tables
			builderToTest.loadProbabilityFunction(countTableD);

			// retrieve the opinion table by invoking getOpinionTable
			opinionTable = (PotentialTable) builderToTest.getOpinionTable();
			fail("It should throw out NumberFormatException");

		} catch (NumberFormatException e) {
			assertEquals("This implementation does not accept inifinite data", e.getMessage());
		}

		// extreme case4: d=1.0; b=0.0; u =0.0
		opinionTable.setValue(0, 1.0f);
		opinionTable.setValue(1, 0.0f);
		opinionTable.setValue(2, 0.0f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTableD = builderToTest.getCountTable(net, nodeD);

		try {
			// invoke the loadProbabilityFunction with the above count tables
			builderToTest.loadProbabilityFunction(countTableD);

			// retrieve the opinion table by invoking getOpinionTable
			opinionTable = (PotentialTable) builderToTest.getOpinionTable();
			fail("It should throw out NumberFormatException");

		} catch (NumberFormatException e) {
			assertEquals("This implementation does not accept inifinite data", e.getMessage());
		}

		// extreme case5: d=0.0; b=1.0; u =0.0
		opinionTable.setValue(0, 0.0f);
		opinionTable.setValue(1, 1.0f);
		opinionTable.setValue(2, 0.0f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTableD = builderToTest.getCountTable(net, nodeD);

		try {
			// invoke the loadProbabilityFunction with the above count tables
			builderToTest.loadProbabilityFunction(countTableD);

			// retrieve the opinion table by invoking getOpinionTable
			opinionTable = (PotentialTable) builderToTest.getOpinionTable();
			fail("It should throw out NumberFormatException");

		} catch (NumberFormatException e) {
			assertEquals("This implementation does not accept inifinite data", e.getMessage());
		}

		// extreme case6: d=0.0; b=0.0; u =1.0
		opinionTable.setValue(0, 0.0f);
		opinionTable.setValue(1, 0.0f);
		opinionTable.setValue(2, 1.0f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTableD = builderToTest.getCountTable(net, nodeD);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTableD);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// checking it overwrote correctly
		assertEquals(0.0f, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		assertEquals(0.0f, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		assertEquals(1.0f, opinionTable.getValue(2), PROB_ERROR_MARGIN);

		// average case1: d=0.6 ; b=0.2, u=0.2
		opinionTable.setValue(0, 0.6f);
		opinionTable.setValue(1, 0.2f);
		opinionTable.setValue(2, 0.2f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTableD = builderToTest.getCountTable(net, nodeD);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTableD);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// checking it overwrote correctly
		assertEquals(0.6f, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		assertEquals(0.2f, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		assertEquals(0.2f, opinionTable.getValue(2), PROB_ERROR_MARGIN);

		// average case2: d=0.4 ; b=0.5, u=0.1
		opinionTable.setValue(0, 0.4f);
		opinionTable.setValue(1, 0.5f);
		opinionTable.setValue(2, 0.1f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTableD = builderToTest.getCountTable(net, nodeD);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTableD);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// checking it overwrote correctly
		assertEquals(0.4f, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		assertEquals(0.5f, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		assertEquals(0.1f, opinionTable.getValue(2), PROB_ERROR_MARGIN);

		// average case3: d=0.3 ; b=0.2, u=0.5
		opinionTable.setValue(0, 0.3f);
		opinionTable.setValue(1, 0.2f);
		opinionTable.setValue(2, 0.5f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTableD = builderToTest.getCountTable(net, nodeD);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTableD);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// checking it overwrote correctly
		assertEquals(0.3f, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		assertEquals(0.2f, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		assertEquals(0.5f, opinionTable.getValue(2), PROB_ERROR_MARGIN);

		// average case4: d=0.7 ; b=0.1, u=0.2
		opinionTable.setValue(0, 0.7f);
		opinionTable.setValue(1, 0.1f);
		opinionTable.setValue(2, 0.2f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTableD = builderToTest.getCountTable(net, nodeD);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTableD);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// checking it overwrote correctly
		assertEquals(0.7f, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		assertEquals(0.1f, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		assertEquals(0.2f, opinionTable.getValue(2), PROB_ERROR_MARGIN);

		// average case5: d=0.1 ; b=0.6, u=0.3
		opinionTable.setValue(0, 0.1f);
		opinionTable.setValue(1, 0.6f);
		opinionTable.setValue(2, 0.3f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTableD = builderToTest.getCountTable(net, nodeD);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTableD);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// checking it overwrote correctly
		assertEquals(0.1f, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		assertEquals(0.6f, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		assertEquals(0.3f, opinionTable.getValue(2), PROB_ERROR_MARGIN);

		// average case6: d=0.3 ; b=0.1, u=0.6
		opinionTable.setValue(0, 0.3f);
		opinionTable.setValue(1, 0.1f);
		opinionTable.setValue(2, 0.6f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTableD = builderToTest.getCountTable(net, nodeD);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTableD);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// checking it overwrote correctly
		assertEquals(0.3f, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		assertEquals(0.1f, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		assertEquals(0.6f, opinionTable.getValue(2), PROB_ERROR_MARGIN);
	}

	/**
	 * Unit test of
	 * {@link OpinionTableBuilder#applyFunction(unbbayes.prs.bn.PotentialTable))}
	 * for a network with multinomial variables.
	 * 
	 * @throws Exception
	 */
//	@Disabled
	@Test
	public final void testApplyFunctionMultinomialD() throws Exception {

		Graph graph = new CountCompatibleNetIO().load(new File(getClass().getResource("/DEF_multinomial.net").toURI()));
		assertNotNull(graph);

		// cast graph to probabilistic network
		ProbabilisticNetwork net = (ProbabilisticNetwork) graph;

		// instantiate the object to test
		OpinionTableBuilder builderToTest = (OpinionTableBuilder) OpinionTableBuilder.getInstance();

		// retrieve the "D" node
		Node node = net.getNode("D");
		// make sure the node is multinomial
		assertEquals(3, node.getStatesSize());

		// retrieve the count tables (i.e., the beta parameters).
		PotentialTable countTable = builderToTest.getCountTable(net, node);
		assertEquals(3, countTable.tableSize());

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTable);

		// retrieve the opinion table by invoking getOpinionTable
		PotentialTable opinionTable = (PotentialTable) builderToTest.getOpinionTable();
		// opinion table must have +1 state for uncertainty
		assertEquals(4, opinionTable.tableSize());

		// extreme case1: b0=0; b1=0; b2=.5, u=.5
		opinionTable.setValue(0, 0f);
		opinionTable.setValue(1, 0f);
		opinionTable.setValue(2, 0.5f);
		opinionTable.setValue(3, 0.5f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTable = builderToTest.getCountTable(net, node);
		// count table should not have the uncertainty state
		assertEquals(3, countTable.tableSize());

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTable);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();
		// opinion table must have +1 state for uncertainty
		assertEquals(4, opinionTable.tableSize());

		// checking it overwrote correctly
		assertEquals(0f, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		assertEquals(0f, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		assertEquals(0.5f, opinionTable.getValue(2), PROB_ERROR_MARGIN);
		assertEquals(0.5f, opinionTable.getValue(3), PROB_ERROR_MARGIN);

		// extreme case: b0=1/3; b1=1/3, b3=1/3; u =0.0
		opinionTable.setValue(0, 1f / 3f);
		opinionTable.setValue(1, 1f / 3f);
		opinionTable.setValue(2, 1f / 3f);
		opinionTable.setValue(3, 0f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTable = builderToTest.getCountTable(net, node);

		try {
			// invoke the loadProbabilityFunction with the above count tables
			builderToTest.loadProbabilityFunction(countTable);

			// retrieve the opinion table by invoking getOpinionTable
			opinionTable = (PotentialTable) builderToTest.getOpinionTable();
			fail("It should throw out NumberFormatException");

		} catch (NumberFormatException e) {
			assertEquals("This implementation does not accept inifinite data", e.getMessage());
		}

		// extreme case: b0=1.0; u =0.0
		opinionTable.setValue(0, 1f);
		opinionTable.setValue(1, 0.0f);
		opinionTable.setValue(2, 0.0f);
		opinionTable.setValue(3, 0.0f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTable = builderToTest.getCountTable(net, node);

		// extreme case6: u =1.0
		opinionTable.setValue(0, 0.0f);
		opinionTable.setValue(1, 0.0f);
		opinionTable.setValue(2, 0.0f);
		opinionTable.setValue(3, 1.0f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTable = builderToTest.getCountTable(net, node);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTable);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// checking it overwrote correctly
		assertEquals(0.0f, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		assertEquals(0.0f, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		assertEquals(0.0f, opinionTable.getValue(2), PROB_ERROR_MARGIN);
		assertEquals(1.0f, opinionTable.getValue(3), PROB_ERROR_MARGIN);

		// average case1: b0=0.3 ; b1=0.3; b2=0.2, u=0.2
		opinionTable.setValue(0, 0.3f);
		opinionTable.setValue(1, 0.3f);
		opinionTable.setValue(2, 0.2f);
		opinionTable.setValue(3, 0.2f);

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTable = builderToTest.getCountTable(net, node);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTable);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// checking it overwrote correctly
		assertEquals(0.3f, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		assertEquals(0.3f, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		assertEquals(0.2f, opinionTable.getValue(2), PROB_ERROR_MARGIN);
		assertEquals(0.2f, opinionTable.getValue(3), PROB_ERROR_MARGIN);

	}

	/**
	 * Another uinionTableBuilder#applyFunction(unbbayes.prs.bn.PotentialTable))}
	 * for a network with multinomial variables.
	 * 
	 * @throws Exception
	 */
//	@Disabled
	@Test
	public final void testApplyFunctionMultinomialF() throws Exception {

		Graph graph = new CountCompatibleNetIO().load(new File(getClass().getResource("/DEF_multinomial.net").toURI()));
		assertNotNull(graph);

		// cast graph to probabilistic network
		ProbabilisticNetwork net = (ProbabilisticNetwork) graph;

		// instantiate the object to test
		OpinionTableBuilder builderToTest = (OpinionTableBuilder) OpinionTableBuilder.getInstance();

		// retrieve the "D" node
		Node node = net.getNode("F");
		// make sure the node is multinomial
		assertEquals(7, node.getStatesSize());

		// retrieve the count tables (i.e., the beta parameters).
		PotentialTable countTable = builderToTest.getCountTable(net, node);
		assertEquals(3 * 7, countTable.tableSize());

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTable);

		// retrieve the opinion table by invoking getOpinionTable
		PotentialTable opinionTable = (PotentialTable) builderToTest.getOpinionTable();
		// opinion table must have +1 state for uncertainty
		assertEquals(3 * (7 + 1), opinionTable.tableSize());

		// extreme case1: b0=.5; bi=0; u=.5
		for (int pivot = 0; pivot < opinionTable.tableSize(); pivot += (node.getStatesSize() + 1)) {
			// 1st cell in current column
			opinionTable.setValue(pivot, .5f);
			// all other cells in the column
			for (int row = 1; row < node.getStatesSize(); row++) {
				opinionTable.setValue(pivot + row, 0f);
			}
			// uncertainty
			opinionTable.setValue(pivot + node.getStatesSize(), 0.5f);
		}

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTable = builderToTest.getCountTable(net, node);
		// count table should not have the uncertainty state
		assertEquals(3 * 7, countTable.tableSize());

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTable);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();
		// opinion table must have +1 state for uncertainty
		assertEquals(3 * (7 + 1), opinionTable.tableSize());

		// checking it overwrote correctly
		for (int pivot = 0; pivot < opinionTable.tableSize(); pivot += (node.getStatesSize() + 1)) {
			// 1st cell in current column
			assertEquals(.5f, opinionTable.getValue(pivot), PROB_ERROR_MARGIN);
			// all other cells in the column
			for (int row = 1; row < node.getStatesSize(); row++) {
				opinionTable.setValue(pivot + row, 0f);
				assertEquals(0f, opinionTable.getValue(pivot + row), PROB_ERROR_MARGIN);
			}
			// uncertainty
			assertEquals(0.5f, opinionTable.getValue(node.getStatesSize()), PROB_ERROR_MARGIN);
		}

		// extreme case: bi=1/N; u =0.0
		for (int pivot = 0; pivot < opinionTable.tableSize(); pivot += (node.getStatesSize() + 1)) {
			// belief cells
			for (int row = 0; row < node.getStatesSize(); row++) {
				opinionTable.setValue(pivot + row, 1f / node.getStatesSize());
			}
			// uncertainty
			opinionTable.setValue(pivot + node.getStatesSize(), 0f);
		}

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTable = builderToTest.getCountTable(net, node);

		try {
			// invoke the loadProbabilityFunction with the above count tables
			builderToTest.loadProbabilityFunction(countTable);

			// retrieve the opinion table by invoking getOpinionTable
			opinionTable = (PotentialTable) builderToTest.getOpinionTable();
			fail("It should throw out NumberFormatException");

		} catch (NumberFormatException e) {
			assertEquals("This implementation does not accept inifinite data", e.getMessage());
		}

		// average case1: bi=1/(N+1) ; u=1/(N+1)
		for (int pivot = 0; pivot < opinionTable.tableSize(); pivot += (node.getStatesSize() + 1)) {
			for (int row = 0; row <= node.getStatesSize(); row++) {
				opinionTable.setValue(pivot + row, 1f / (node.getStatesSize() + 1f));
			}
		}

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTable = builderToTest.getCountTable(net, node);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTable);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// checking it overwrote correctly
		for (int pivot = 0; pivot < opinionTable.tableSize(); pivot += (node.getStatesSize() + 1)) {
			for (int row = 0; row <= node.getStatesSize(); row++) {
				assertEquals(1f / (node.getStatesSize() + 1f), opinionTable.getValue(pivot + row), PROB_ERROR_MARGIN);
			}
		}

	}
	

	/**
	 * Regression test for a bug that happens in
	 * opinion tables with multiple columns, the 1st column
	 * has very low uncertainty, and other columns
	 * have high uncertainty: the bug causes all columns
	 * in the respective count table to have very
	 * high counts.
	 *
	 *
	 * @throws Exception
	 */
//	@Disabled
	@Test
	public final void testRegressionLowUncertainty1stColumn() throws Exception {
		
		Graph graph = new CountCompatibleNetIO().load(new File(getClass().getResource("/DEF.net").toURI()));
		assertNotNull(graph);

		// cast graph to probabilistic network
		ProbabilisticNetwork net = (ProbabilisticNetwork) graph;

		// instantiate the object to test
		OpinionTableBuilder builderToTest = (OpinionTableBuilder) OpinionTableBuilder.getInstance();

		
		// retrieve the node to test
		Node nodeE = net.getNode("E");
		// make sure the node was retrieved
		assertNotNull(nodeE);

		// retrieve the count tables (i.e., the beta parameters).
		PotentialTable countTable = builderToTest.getCountTable(net, nodeE);

		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTable);

		// retrieve the opinion table by invoking getOpinionTable
		PotentialTable opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// Set very low uncertainty in 1st column
		opinionTable.setValue(0, 0.0f);
		opinionTable.setValue(1, 0.9999f);
		opinionTable.setValue(2, 0.0001f); // uncertainty
		
		// Set high uncertainty in 2nd column
		opinionTable.setValue(3, 0.2f);
		opinionTable.setValue(4, 0.2f);
		opinionTable.setValue(5, 0.6f); // uncertainty

		// overwriting to the original opinion table
		builderToTest.applyFunction(opinionTable);

		// retrieve the count tables (i.e., the beta parameters).
		countTable = builderToTest.getCountTable(net, nodeE);

		// Make sure the absolute counts are consistent
		// Low uncertainty = high counts
		assertTrue(1000 < countTable.getValue(1));
		// High uncertainty = low counts
		assertTrue(1000 > countTable.getValue(2));
		assertTrue(1000 > countTable.getValue(3));
		
		// invoke the loadProbabilityFunction with the above count tables
		builderToTest.loadProbabilityFunction(countTable);

		// retrieve the opinion table by invoking getOpinionTable
		opinionTable = (PotentialTable) builderToTest.getOpinionTable();

		// checking it overwrote correctly
		assertEquals(0.0f, opinionTable.getValue(0), PROB_ERROR_MARGIN);
		assertEquals(0.9999f, opinionTable.getValue(1), PROB_ERROR_MARGIN);
		assertEquals(0.0001f, opinionTable.getValue(2), PROB_ERROR_MARGIN);
		assertEquals(0.2f, opinionTable.getValue(3), PROB_ERROR_MARGIN);
		assertEquals(0.2f, opinionTable.getValue(4), PROB_ERROR_MARGIN);
		assertEquals(0.6f, opinionTable.getValue(5), PROB_ERROR_MARGIN);
		
	}

	

}

