package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Ignore;
import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.formats.TurtleDocumentFormatFactory;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.reasoner.NodeSet;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.io.NetIO;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.StructuralDecompositionReasonerFactory;
import unbbayes.io.mebn.prowl2.ssbn.owlapi.IPROWL2SSBNIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.util.Debug;

/**
 * These are test methods for the PR-OWL-SSBN profile.
 * 
 * @author Shou Matsumoto
 */
public class SaveBNInPROWLSSBNTest {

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
	 * Test method for
	 * {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#save(java.io.File, unbbayes.prs.Graph)}
	 * of an ordinary BN (without any link to SSBN/MEBN).
	 */
	@Test
	public void testSaveOrdinaryBN() throws Exception {
		// the ordinary BN to use
		File bnFile = new File(getClass().getResource("/ChestClinic3.net").toURI());
		assertTrue(bnFile.exists());

		// load the ordinary BN
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(bnFile);
		// basic assertions
		assertNotNull(net);
		assertEquals(net.getNodes().toString(), 7, net.getNodes().size());
		assertEquals(net.getNodes().toString(), net.getNodes().size(), net.getNodeCount());
		assertEquals(net.getEdges().toString(), 6, net.getEdges().size());
		// check the nodes
		assertNotNull(net.getNodes().toString(), net.getNode("Asia"));
		assertNotNull(net.getNodes().toString(), net.getNode("Tuberculosis"));
		assertNotNull(net.getNodes().toString(), net.getNode("LungCancer"));
		assertNotNull(net.getNodes().toString(), net.getNode("Bronchitis"));
		assertNotNull(net.getNodes().toString(), net.getNode("TuberculosisOrCancer"));
		assertNotNull(net.getNodes().toString(), net.getNode("Xray"));
		assertNotNull(net.getNodes().toString(), net.getNode("Dyspnoea"));

		// check the parents of Asia
		assertEquals(net.getNode("Asia").getParentNodes().toString(), 0, net.getNode("Asia").getParentNodes().size());

		// check the parents of Tuberculosis
		assertEquals(net.getNode("Tuberculosis").getParentNodes().toString(), 1,
				net.getNode("Tuberculosis").getParentNodes().size());
		assertTrue(net.getNode("Tuberculosis").getParentNodes().toString(),
				net.getNode("Tuberculosis").getParentNodes().contains(net.getNode("Asia")));

		// check the parents of LungCancer
		assertEquals(net.getNode("LungCancer").getParentNodes().toString(), 0,
				net.getNode("LungCancer").getParentNodes().size());

		// check the parents of Bronchitis
		assertEquals(net.getNode("Bronchitis").getParentNodes().toString(), 0,
				net.getNode("Bronchitis").getParentNodes().size());

		// check the parents of TuberculosisOrCancer
		assertEquals(net.getNode("TuberculosisOrCancer").getParentNodes().toString(), 2,
				net.getNode("TuberculosisOrCancer").getParentNodes().size());
		assertTrue(net.getNode("TuberculosisOrCancer").getParentNodes().toString(),
				net.getNode("TuberculosisOrCancer").getParentNodes().contains(net.getNode("Tuberculosis")));
		assertTrue(net.getNode("TuberculosisOrCancer").getParentNodes().toString(),
				net.getNode("TuberculosisOrCancer").getParentNodes().contains(net.getNode("LungCancer")));

		// check the parents of Xray
		assertEquals(net.getNode("Xray").getParentNodes().toString(), 1, net.getNode("Xray").getParentNodes().size());
		assertTrue(net.getNode("Xray").getParentNodes().toString(),
				net.getNode("Xray").getParentNodes().contains(net.getNode("TuberculosisOrCancer")));

		// check the parents of Dyspnoea
		assertEquals(net.getNode("Dyspnoea").getParentNodes().toString(), 2,
				net.getNode("Dyspnoea").getParentNodes().size());
		assertTrue(net.getNode("Dyspnoea").getParentNodes().toString(),
				net.getNode("Dyspnoea").getParentNodes().contains(net.getNode("TuberculosisOrCancer")));
		assertTrue(net.getNode("Dyspnoea").getParentNodes().toString(),
				net.getNode("Dyspnoea").getParentNodes().contains(net.getNode("Bronchitis")));

		// prepare the I/O class to save the BN
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);

		// save in ttl format
		io.setOntologyFormatFactory(new TurtleDocumentFormatFactory());

		// save the BN in PR-OWL2-SSBN format
		File output = File.createTempFile(net.getName(), ".owl");
		output.deleteOnExit();
		io.save(output, net);
		assertTrue(output.toString(), output.exists());

		// make sure the text was created
		String turtle = Files.readString(Path.of(output.toURI()));
		assertNotNull(turtle);
		assertFalse(turtle.trim().isEmpty());
		Debug.println(turtle);

		// load as an ontology to check its content
		OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
		OWLOntology ontology = manager.loadOntologyFromOntologyDocument(output);
		assertNotNull(ontology);

		// generate reasoner
		OWLReasoner reasoner = OWLAPIStorageImplementorDecorator.newInstance(ontology,
				// use the structural (non-DL) reasoner for this test
				new StructuralDecompositionReasonerFactory()).getOWLReasoner();

		// get the individual of pr-owl-ssbn:SSBN
		NodeSet<OWLNamedIndividual> ssbnIndividuals = reasoner.getInstances(manager.getOWLDataFactory()
				.getOWLClass(IPROWL2SSBNIO.PROWL2_SSBN_NAMESPACEURI + "#" + IPROWL2SSBNIO.SSBNOWLClass));
		assertNotNull(ssbnIndividuals);
		assertEquals(ssbnIndividuals.toString(), 1, ssbnIndividuals.entities().count());
		OWLNamedIndividual ssbnIndividual = ssbnIndividuals.entities().findAny().orElseThrow();
		assertEquals(ssbnIndividual.toString(), IPROWL2SSBNIO.SSBN_NAME_PREFIX + net.getName(),
				ssbnIndividual.getIRI().getFragment());

		// get all instances of RandomVariable
		NodeSet<OWLNamedIndividual> nodeInstances = reasoner.getInstances(
				manager.getOWLDataFactory()
						.getOWLClass(IPROWL2ModelUser.PROWL2_NAMESPACEURI + "#" + IPROWL2ModelUser.RANDOMVARIABLE),
				// load only the direct instances
				true);
		assertTrue(nodeInstances.toString(), net.getNodeCount() < nodeInstances.entities().count());

		// get RandomVariable associated with the ssbn
		nodeInstances = reasoner.getObjectPropertyValues(ssbnIndividual, manager.getOWLDataFactory()
				.getOWLObjectProperty(IPROWL2SSBNIO.PROWL2_SSBN_NAMESPACEURI + "#" + IPROWL2SSBNIO.HASSSBNNODE));
		assertEquals(nodeInstances.toString(), net.getNodeCount(), nodeInstances.entities().count());

		output.delete();
	}

	/**
	 * Test method for
	 * {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#save(java.io.File, unbbayes.prs.Graph)}
	 * and
	 * {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#load(File)} of
	 * an ordinary BN (without any link to SSBN/MEBN).
	 */
	@Test
	@Ignore("Ignore until debugging is complete")
	public void testSaveLoadOrdinaryBN() throws Exception {

		// the ordinary BN to use
		File bnFile = new File(getClass().getResource("/ChestClinic3.net").toURI());
		assertTrue(bnFile.exists());

		// load the ordinary BN
		ProbabilisticNetwork originalNet = (ProbabilisticNetwork) new NetIO().load(bnFile);

		// prepare the I/O class to save the BN
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);

		// save the BN in PR-OWL2-SSBN format
		File output = File.createTempFile(originalNet.getName(), ".owl");
		output.deleteOnExit();
		io.save(output, originalNet);
		assertTrue(output.toString(), output.exists());

		// load the file we just saved
		MultiEntityBayesianNetwork emptyMEBNWith1SSBN = (MultiEntityBayesianNetwork) io.load(output);
		assertNotNull(emptyMEBNWith1SSBN);

		// extract the SSBN
		Collection<SSBN> generatedSSBNs = emptyMEBNWith1SSBN.getGeneratedSSBNs();
		assertNotNull(generatedSSBNs);
		assertEquals(generatedSSBNs.toString(), 1, generatedSSBNs.size());

		// extract the BN
		Network net = generatedSSBNs.iterator().next().getNetwork();
		// basic assertions
		assertNotNull(net);

		// check the nodes
		assertEquals(net.getNodes().toString(), originalNet.getNodeCount(), net.getNodeCount());
		// check that all nodes in original net are present in the loaded net
		for (Node originalNode : originalNet.getNodes()) {
			// extract the loaded node
			Node node = net.getNode(originalNode.getName());
			// make sure the node exists
			assertNotNull(originalNode.toString(), node);
			// names must be the same
			assertEquals(originalNode.toString(), originalNode.getName(), node.getName());
			// check the states
			assertEquals(originalNode.toString(), originalNode.getStatesSize(), node.getStatesSize());
			for (int state = 0; state < originalNode.getStatesSize(); state++) {
				assertTrue("State = " + originalNode.getStateAt(state),
						node.getStateIndex(originalNode.getStateAt(state)) >= 0);
				assertEquals(originalNode.toString(), originalNode.getStateAt(state),
						node.getStateAt(node.getStateIndex(originalNode.getStateAt(state))));
			}
			// check the parents
			assertEquals(originalNode.getParentNodes().toString(), originalNode.getParentNodes().size(),
					node.getParentNodes().size());
			for (INode originalParent : originalNode.getParentNodes()) {
				// extract the parent in loaded net
				Node parent = net.getNode(originalParent.getName());
				// check that the parent is present in loaded node
				assertNotNull(originalParent.toString(), parent);
				assertTrue(node.getParentNodes().toString(), node.getParentNodes().contains(parent));
			}

			// check the conditional probability tables
			assertTrue(originalNode.getClass().toString(), originalNode instanceof ProbabilisticNode);
			assertTrue(node.getClass().toString(), node instanceof ProbabilisticNode);
			PotentialTable originalTable = ((ProbabilisticNode) originalNode).getProbabilityFunction();
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			assertNotNull(originalTable);
			assertNotNull(table);

			// check the variables in the table
			assertEquals("Original = " + originalTable + ", obtained = " + table, originalTable.getVariablesSize(),
					table.getVariablesSize());
			for (int varIndex = 0; varIndex < originalTable.getVariablesSize(); varIndex++) {
				// extract the variable in the table
				INode originalVar = originalTable.getVariableAt(varIndex);
				// extract respective variable in the loaded net
				Node var = originalNet.getNode(originalVar.getName());
				assertEquals(originalVar.toString(), originalVar.getName(), var.getName());
				// make sure the variable exists in the table
				assertTrue(table.toString(), table.getVariableIndex(var) >= 0);
			}

			// check the content of the cells
			assertEquals("Original = " + originalTable + ", obtained = " + table, originalTable.tableSize(),
					table.tableSize());
			// iterate on the cells in the original table
			for (int origIndex = 0; origIndex < originalTable.tableSize(); origIndex++) {
				// translate to the index in the loaded table
				int translatedIndex = table.translateTableIndex(originalTable, origIndex);
				assertTrue("Index = " + translatedIndex, translatedIndex >= 0);
				// values in this cell must match
				assertEquals(originalTable.getValue(origIndex), table.getValue(translatedIndex), 0.00005f);
			}
		}

		// check the arcs
		for (Edge originalEdge : originalNet.getEdges()) {
			// extract the edge in loaded net
			Edge edge = net.getEdge(net.getNode(originalEdge.getOriginNode().getName()),
					net.getNode(originalEdge.getOriginNode().getName()));
			assertNotNull(edge);
			assertEquals("Original = " + originalEdge + ", obtained = " + edge, originalEdge.getOriginNode().getName(),
					edge.getOriginNode().getName());
			assertEquals("Original = " + originalEdge + ", obtained = " + edge,
					originalEdge.getDestinationNode().getName(), edge.getDestinationNode().getName());
		}

		output.delete();
	}

}
