package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.Collections;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.formats.TurtleDocumentFormatFactory;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAnnotation;
import org.semanticweb.owlapi.model.OWLLiteral;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyIRIMapper;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.reasoner.NodeSet;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.semanticweb.owlapi.search.EntitySearcher;
import org.semanticweb.owlapi.vocab.OWLRDFVocabulary;

import unbbayes.io.NetIO;
import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.io.mebn.prowl2.owlapi.mapper.AutoVersionIRIMapper;
import unbbayes.io.mebn.prowl2.owlapi.mapper.AutoVersionIRIMapperFactory;
import unbbayes.io.mebn.prowl2.owlapi.mapper.IRIMapperFactory;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.StructuralDecompositionReasonerFactory;
import unbbayes.io.mebn.prowl2.ssbn.owlapi.IPROWL2SSBNIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.PROWL2TextModeRunner;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNNode;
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
	 * @return a mapper to the local copies of the PR-OWL 2 ontologies on the test classpath.
	 * @see #localPROWLMapperFactory()
	 */
	private static OWLOntologyIRIMapper localPROWLMapper() throws URISyntaxException {
		File prowlFolder = new File(SaveBNInPROWLSSBNTest.class.getResource("/pr-owl-ssbn.owl").toURI()).getParentFile();
		return new AutoVersionIRIMapper(prowlFolder, false);
	}

	/**
	 * The files saved here import http://www.pr-owl.org/pr-owl-ssbn.owl (which imports pr-owl2-base.owl).
	 * The default {@link AutoVersionIRIMapperFactory} only resolves imports from the folder of the saved file,
	 * so these tests downloaded them from www.pr-owl.org. The pom puts the module's local copies (pr-owl/) on
	 * the test classpath; this factory keeps the default mapper and falls back to that folder (#160).
	 * @return a mapper factory that resolves the PR-OWL 2 ontologies without the network.
	 * @see #localPROWLMapper()
	 */
	private static IRIMapperFactory localPROWLMapperFactory() throws URISyntaxException {
		OWLOntologyIRIMapper prowlMapper = localPROWLMapper();
		IRIMapperFactory defaultFactory = new AutoVersionIRIMapperFactory();
		return source -> {
			OWLOntologyIRIMapper sameFolderMapper = defaultFactory.createMapper(source);
			return iri -> {
				IRI document = sameFolderMapper.getDocumentIRI(iri);
				return (document != null) ? document : prowlMapper.getDocumentIRI(iri);
			};
		};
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

		// force all nodes to have description and explanation text
		for (Node node : net.getNodes()) {
			node.setDescription("This is the label of " + node.getName());
			node.setExplanationDescription("This is the explanation of " + node.getName());
		}

		// prepare the I/O class to save the BN
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);
		io.setOntologyIRIMapperFactory(localPROWLMapperFactory());

		// save in ttl format
		io.setOntologyFormatFactory(new TurtleDocumentFormatFactory());

		// save the BN in PR-OWL2-SSBN format
		File output = File.createTempFile(net.getName(), ".owl");
		output.deleteOnExit();
		io.save(output, net);
		assertTrue(output.toString(), output.exists());

		// make sure the text was created
//		String turtle = Files.readString(Path.of(output.toURI()));
		String turtle = new String(Files.readAllBytes(Paths.get(output.toURI())));
		assertNotNull(turtle);
		assertFalse(turtle.trim().isEmpty());
		Debug.println(turtle);

		// load as an ontology to check its content
		OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
		manager.getIRIMappers().add(localPROWLMapper());
		OWLOntology ontology = manager.loadOntologyFromOntologyDocument(output);
		assertNotNull(ontology);

		// generate reasoner
		OWLReasoner reasoner = OWLAPIStorageImplementorDecorator.newInstance(ontology,
				// use the structural (non-DL) reasoner for this test
				new StructuralDecompositionReasonerFactory()).getOWLReasoner();

		// get the individual of pr-owl-ssbn:SSBN
		NodeSet<OWLNamedIndividual> ssbnIndividuals = reasoner.getInstances(manager.getOWLDataFactory()
				.getOWLClass(IPROWL2SSBNIO.PROWL2_SSBN_NAMESPACEURI + "#" + IPROWL2SSBNIO.SSBN_OWL_CLASS));
		assertNotNull(ssbnIndividuals);
		assertEquals(ssbnIndividuals.toString(), 1, ssbnIndividuals.entities().count());
		OWLNamedIndividual ssbnIndividual = ssbnIndividuals.entities().findAny().orElseThrow(() -> new NullPointerException(ssbnIndividuals.toString()));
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

		// check for label and comments
		for (OWLNamedIndividual individual : nodeInstances.entities().collect(Collectors.toList())) {
			// load labels
			Stream<OWLAnnotation> annotations = EntitySearcher.getAnnotationObjects(individual, ontology,
					manager.getOWLDataFactory().getOWLAnnotationProperty(OWLRDFVocabulary.RDFS_LABEL.getIRI()));
			// pick the 1st one
			Optional<OWLAnnotation> label = annotations.filter(annot -> annot.getValue() instanceof OWLLiteral)
					.findFirst();
			assertTrue("Labels = " + annotations, label.isPresent());
			assertTrue("Label = " + label,
					label.get().literalValue().get().getLiteral().startsWith("This is the label of "));

			// load comments
			annotations = EntitySearcher.getAnnotationObjects(individual, ontology,
					manager.getOWLDataFactory().getOWLAnnotationProperty(OWLRDFVocabulary.RDFS_COMMENT.getIRI()));
			// pick the 1st one
			Optional<OWLAnnotation> comment = annotations.filter(annot -> annot.getValue() instanceof OWLLiteral)
					.findFirst();
			assertTrue("Comments = " + annotations, comment.isPresent());
			assertTrue("Comment = " + comment,
					comment.get().literalValue().get().getLiteral().startsWith("This is the explanation of "));
		}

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
	public void testSaveLoadOrdinaryBN() throws Exception {

		// the ordinary BN to use
		File bnFile = new File(getClass().getResource("/ChestClinic3.net").toURI());
		assertTrue(bnFile.exists());

		// load the ordinary BN
		ProbabilisticNetwork originalNet = (ProbabilisticNetwork) new NetIO().load(bnFile);

		// force all nodes to have description and explanation text
		for (Node node : originalNet.getNodes()) {
			node.setDescription("This is the label of " + node.getName());
			node.setExplanationDescription("This is the explanation of " + node.getName());
		}

		// prepare the I/O class to save the BN
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);
		io.setOntologyIRIMapperFactory(localPROWLMapperFactory());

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

			// descriptions must match
			assertEquals(originalNode.toString(), originalNode.getDescription(), node.getDescription());

			// explanations must match
			assertEquals(originalNode.toString(), originalNode.getExplanationDescription(),
					node.getExplanationDescription());

			// check the states
			assertEquals(originalNode.toString(), originalNode.getStatesSize(), node.getStatesSize());
			for (int state = 0; state < originalNode.getStatesSize(); state++) {
				assertTrue("State = " + originalNode.getStateAt(state),
						node.getStateIndex(originalNode.getStateAt(state)) >= 0);
				assertEquals(originalNode.toString(), originalNode.getStateAt(state),
						node.getStateAt(node.getStateIndex(originalNode.getStateAt(state))));
			}
			// check the parents
			assertEquals("Expected = " + originalNode.getParentNodes() + ", obtained = " + node.getParentNodes(),
					originalNode.getParentNodes().size(), node.getParentNodes().size());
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

			// check the position of the nodes
			assertEquals(originalNode.toString(), originalNode.getPosition().getX(), node.getPosition().getX(), .5d);
			assertEquals(originalNode.toString(), originalNode.getPosition().getY(), node.getPosition().getY(), .5d);
		}

		// check the arcs
		for (Edge originalEdge : originalNet.getEdges()) {
			// extract the edge in loaded net
			Edge edge = net.getEdge(net.getNode(originalEdge.getOriginNode().getName()),
					net.getNode(originalEdge.getDestinationNode().getName()));
			assertNotNull(originalEdge.toString(), edge);
			assertEquals("Original = " + originalEdge + ", obtained = " + edge, originalEdge.getOriginNode().getName(),
					edge.getOriginNode().getName());
			assertEquals("Original = " + originalEdge + ", obtained = " + edge,
					originalEdge.getDestinationNode().getName(), edge.getDestinationNode().getName());
		}

		output.delete();
	}

	/**
	 * Test method for
	 * {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#save(java.io.File, unbbayes.prs.Graph)}
	 * and
	 * {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#load(File)} of
	 * a {@link MultiEntityBayesianNetwork} associated with an {@link SSBN} (to save
	 * both the {@link MultiEntityBayesianNetwork} and {@link SSBN} in the same
	 * file). The generated PR-OWL-SSBN file will only contain conditional
	 * probabilities in declarative (script) form.
	 * 
	 * @see #testSaveLoadMEBNwithSSBN(OWLAPICompatiblePROWL2IO)
	 */
	@Test
	public void testSaveLoadMEBNwithSSBNDeclarativeDist() throws Exception {
		// the object to test
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);
		// force the object to save conditional probabilities in
		// declarative (script) form.
		io.setSaveSSBNDeclarativeDistribution(true);
		testSaveLoadMEBNwithSSBN(io);
	}

	/**
	 * Test method for
	 * {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#save(java.io.File, unbbayes.prs.Graph)}
	 * and
	 * {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#load(File)} of
	 * a {@link MultiEntityBayesianNetwork} associated with an {@link SSBN} (to save
	 * both the {@link MultiEntityBayesianNetwork} and {@link SSBN} in the same
	 * file). The generated PR-OWL-SSBN file will only contain conditional
	 * probabilities in PR-OWL Table form.
	 * 
	 * @see #testSaveLoadMEBNwithSSBN(OWLAPICompatiblePROWL2IO)
	 */
	@Test
//	@Ignore("Ignored until bugfixes are complete")
	public void testSaveLoadMEBNwithSSBNPROWLTable() throws Exception {
		// the object to test
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);
		// force the object to save conditional probabilities in
		// table (PR-OWLTable) form.
		io.setSaveSSBNDeclarativeDistribution(false);
		testSaveLoadMEBNwithSSBN(io);
	}

	/**
	 * Test method for
	 * {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#save(java.io.File, unbbayes.prs.Graph)}
	 * and
	 * {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#load(File)} of
	 * a {@link MultiEntityBayesianNetwork} associated with an {@link SSBN} (to save
	 * both the {@link MultiEntityBayesianNetwork} and {@link SSBN} in the same
	 * file).
	 * 
	 * @see #testSaveLoadMEBNwithSSBNDeclarativeDist()
	 * @see #testSaveLoadMEBNwithSSBNPROWLTable()
	 */
	public void testSaveLoadMEBNwithSSBN(OWLAPICompatiblePROWL2IO io) throws Exception {

		io.setOntologyIRIMapperFactory(localPROWLMapperFactory());

		// the MTheory to use
		File mtheoryFile = new File(getClass().getResource("/explanationTest.ubf").toURI());
		assertTrue(mtheoryFile.exists());

		// load the MEBN object
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(mtheoryFile);
		assertNotNull(mebn);
		assertEquals("Resident nodes = " + mebn.getDomainResidentNodes(), 2, mebn.getDomainResidentNodes().size());

		// instantiate a class which is responsible to run a query (to generate an SSBN)
		PROWL2TextModeRunner runner = new PROWL2TextModeRunner();

		// set up the data/knowledge base
		KnowledgeBase kb = runner.createKnowledgeBase(new PROWL2KnowledgeBaseBuilder().buildKB(mebn, null), mebn);
		assertNotNull(kb);

		// set up the query
		Query query = runner.buildQuery(mebn, "MainNode", "a");
		assertNotNull(query);

		// obtain an ssbn by running the query
		ProbabilisticNetwork net = runner.executeQueryLaskeyAlgorithm(Collections.singletonList(query), kb, mebn);

		// make sure the query returned a network with 2 nodes
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 2, net.getNodes().size());

		// make sure the network has a reference to the SSBN object
		SSBN ssbn = (SSBN) net.getProperty(SSBN.SSBN_NETWORK_PROPERTY_KEY);
		assertNotNull(ssbn);
		assertEquals(mebn, ssbn.getMEBN());
		assertEquals(net, ssbn.getNetwork());
		assertEquals(2, ssbn.getSsbnNodeList().size());
		for (SSBNNode ssbnNode : ssbn.getSsbnNodeList()) {
			// the SSBNNode must be associated with some resident node
			assertNotNull("Node = " + ssbnNode, ssbnNode.getResident());
			// there are only 2 possible resident nodes: MainNode and AnotherNode
			assertTrue("Node = " + ssbnNode + ", resident = " + ssbnNode.getResident(),
					ssbnNode.getResident().getName().equals("MainNode")
							|| ssbnNode.getResident().getName().equals("AnotherNode"));
			assertEquals("Node = " + ssbnNode + ", prob node = " + ssbnNode.getProbNode(),
					net.getNode(ssbnNode.getProbNode().getName()), ssbnNode.getProbNode());
			assertEquals("Node = " + ssbnNode + ", states = " + ssbnNode.getActualValues(),
					ssbnNode.getProbNode().getStatesSize(), ssbnNode.getActualValues().size());
		}

		// make sure the MEBN has a reference to the SSBN object
		assertEquals("SSBNs = " + mebn.getGeneratedSSBNs(), 1, mebn.getGeneratedSSBNs().size());
		assertEquals(ssbn, mebn.getGeneratedSSBNs().iterator().next());

		// save the MEBN in PR-OWL2-SSBN format
		File output = File.createTempFile(mebn.getName(), ".owl");
		output.deleteOnExit();
		io.save(output, mebn);
		assertTrue(output.toString(), output.exists());

		// load the file we just saved
		MultiEntityBayesianNetwork loadedMEBN = (MultiEntityBayesianNetwork) io.load(output);
		assertNotNull(loadedMEBN);

		// basic assertions on the loaded MEBN
		assertEquals(mebn.getDomainMFragList().size(), loadedMEBN.getDomainMFragList().size());
		for (MFrag mFrag : mebn.getDomainMFragList()) {
			MFrag loadedMFrag = loadedMEBN.getMFragByName(mFrag.getName());
			assertNotNull("MFrag = " + mFrag, loadedMFrag);
			assertEquals("MFrag = " + mFrag + ", resident nodes = " + loadedMFrag.getResidentNodeList(),
					mFrag.getResidentNodeList().size(), loadedMFrag.getResidentNodeList().size());
			assertEquals("MFrag = " + mFrag + ", input nodes = " + loadedMFrag.getInputNodeList(),
					mFrag.getInputNodeList().size(), loadedMFrag.getInputNodeList().size());
			assertEquals("MFrag = " + mFrag + ", context nodes = " + loadedMFrag.getContextNodeList(),
					mFrag.getContextNodeList().size(), loadedMFrag.getContextNodeList().size());
			assertEquals("MFrag = " + mFrag + ", ordinary variables = " + loadedMFrag.getOrdinaryVariableList(),
					mFrag.getOrdinaryVariableList().size(), loadedMFrag.getOrdinaryVariableList().size());
		}

		// extract the SSBN
		Collection<SSBN> generatedSSBNs = loadedMEBN.getGeneratedSSBNs();
		assertNotNull(generatedSSBNs);
		assertEquals(generatedSSBNs.toString(), 1, generatedSSBNs.size());
		SSBN loadedSSBN = generatedSSBNs.iterator().next();

		// check the loaded SSBN
		assertEquals(loadedMEBN, loadedSSBN.getMEBN());
		assertEquals(ssbn.getFindingList().size(), loadedSSBN.getFindingList().size());
		assertEquals(ssbn.getSsbnNodeList().size(), loadedSSBN.getSsbnNodeList().size());
		for (SSBNNode ssbnNode : ssbn.getSsbnNodeList()) {

			// find respective node by name
			SSBNNode loadedSSBNNode = loadedSSBN.getSsbnNodeList().stream()
					.filter(node -> node.getName().equals(ssbnNode.getName())).findAny().get();

			// descriptions must match
			assertEquals(loadedSSBNNode.toString(), ssbnNode.getProbNode().getDescription(),
					loadedSSBNNode.getProbNode().getDescription());

			// parents must match
			assertEquals("Original = " + ssbnNode + ", loaded = " + loadedSSBNNode, ssbnNode.getParents().size(),
					loadedSSBNNode.getParents().size());
			for (SSBNNode parent : ssbnNode.getParents()) {
				assertTrue("Original = " + ssbnNode + ", loaded = " + loadedSSBNNode + ", parent = " + parent,
						loadedSSBNNode.getParents().stream().anyMatch(p -> p.getName().equals(parent.getName())));
			}
			// children must match
			assertEquals("Original = " + ssbnNode + ", loaded = " + loadedSSBNNode, ssbnNode.getChildren().size(),
					loadedSSBNNode.getChildren().size());
			for (SSBNNode child : ssbnNode.getChildren()) {
				assertTrue("Original = " + ssbnNode + ", loaded = " + loadedSSBNNode + ", child = " + child,
						loadedSSBNNode.getChildren().stream().anyMatch(c -> c.getName().equals(child.getName())));
			}

			// values/states must be the same, but not necessarily in same order
			assertEquals("Original = " + ssbnNode + ", loaded = " + loadedSSBNNode, ssbnNode.getActualValues().size(),
					loadedSSBNNode.getActualValues().size());
			for (Entity value : ssbnNode.getActualValues()) {
				assertTrue(
						"Original = " + ssbnNode + ", loaded = " + loadedSSBNNode + ", values = "
								+ loadedSSBNNode.getActualValues(),
						loadedSSBNNode.getActualValues().stream()
								.anyMatch(val -> val.getName().equals(value.getName())));
			}

			// arguments must follow the same order
			assertEquals("Original = " + ssbnNode + ", loaded = " + loadedSSBNNode, ssbnNode.getArguments().size(),
					loadedSSBNNode.getArguments().size());

			// the network referenced by the SSBN must be the same of the one
			// referenced by the node.
			assertEquals("Node = " + loadedSSBNNode + ", net = " + loadedSSBNNode.getProbabilisticNetwork(),
					loadedSSBN.getNetwork(), loadedSSBNNode.getProbabilisticNetwork());
			// the node referenced by the SSBNNode must belong to the referenced BN
			assertEquals("Node = " + loadedSSBNNode + ", prob node = " + loadedSSBNNode.getProbNode(),
					loadedSSBN.getNetwork().getNode(loadedSSBNNode.getProbNode().getName()),
					loadedSSBNNode.getProbNode());
			
			// check the position of the nodes
			assertEquals(ssbnNode.toString(), ssbnNode.getProbNode().getPosition().getX(),
					loadedSSBNNode.getProbNode().getPosition().getX(), .5d);
			assertEquals(ssbnNode.toString(), ssbnNode.getProbNode().getPosition().getY(),
					loadedSSBNNode.getProbNode().getPosition().getY(), .5d);
		}

		// extract the BN
		Network loadedNet = loadedSSBN.getNetwork();
		// basic assertions
		assertNotNull(loadedNet);

		// check the nodes
		assertEquals(loadedNet.getNodes().toString(), net.getNodeCount(), loadedNet.getNodeCount());
		// check that all nodes in original net are present in the loaded net
		for (Node originalNode : net.getNodes()) {
			// extract the loaded node
			Node node = loadedNet.getNode(originalNode.getName());
			// make sure the node exists
			assertNotNull(originalNode.toString(), node);
			// names must be the same
			assertEquals(originalNode.toString(), originalNode.getName(), node.getName());

			// descriptions must match
			assertEquals(originalNode.toString(), originalNode.getDescription(), node.getDescription());

			// explanations must match
			assertEquals(originalNode.toString(), originalNode.getExplanationDescription(),
					node.getExplanationDescription());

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
				Node parent = loadedNet.getNode(originalParent.getName());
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
				Node var = net.getNode(originalVar.getName());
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
			
			// check the position of the nodes
			assertEquals(originalNode.toString(), originalNode.getPosition().getX(), node.getPosition().getX(), .5d);
			assertEquals(originalNode.toString(), originalNode.getPosition().getY(), node.getPosition().getY(), .5d);
		}

		// check the arcs
		for (Edge originalEdge : net.getEdges()) {
			// extract the edge in loaded net
			Edge edge = loadedNet.getEdge(loadedNet.getNode(originalEdge.getOriginNode().getName()),
					loadedNet.getNode(originalEdge.getDestinationNode().getName()));
			assertNotNull(originalEdge.toString(), edge);
			assertEquals("Original = " + originalEdge + ", obtained = " + edge, originalEdge.getOriginNode().getName(),
					edge.getOriginNode().getName());
			assertEquals("Original = " + originalEdge + ", obtained = " + edge,
					originalEdge.getDestinationNode().getName(), edge.getDestinationNode().getName());
		}

		output.delete();
	}

}
