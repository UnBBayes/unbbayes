package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.TextModeRunner;
import unbbayes.io.exception.LoadException;
import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.StructuralDecompositionReasonerFactory;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper.PatternMatchReasonerDelegatorFactory;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.prowl2.PROWL2TextModeRunner;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBase;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure;
import unbbayes.util.Debug;

/**
 * Tests related to handling of aliases by {@link OWLAPICompatiblePROWL2IO}
 * 
 * @author cardialfly
 * @see IResidentNode#getAllEquivalentNodes()
 */
public class SaveLoadAliasTest {
	

	private static boolean debugMode = true;

	/**
	 * Force {@link Debug#setDebug(boolean)} to true.
	 * @throws Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode  = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * Restore {@link Debug#isDebugMode()} to backup
	 * obtained in {@link #setUpBeforeClass()}
	 * @throws Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	/**
	 * Test method for
	 * {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#load(java.io.File)}.
	 * 
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws LoadException
	 */
	@SuppressWarnings("static-access")
	@Test
	public void testLoad() throws URISyntaxException, LoadException, IOException {

		// use PR-OWL 2 I/O with OWL api
		UbfIO io = UbfIO2Simple.getInstance();
		assertNotNull(io);
		assertTrue(io.getProwlIO() instanceof OWLAPICompatiblePROWL2IO);

		// change io to use structural reasoner
		// reasoner that performs delegation based on string pattern occurrence
		((OWLAPICompatiblePROWL2IO) io.getProwlIO()).setReasonerFactory(new PatternMatchReasonerDelegatorFactory("",
				// delegate to HermiT if pattern is found
				new org.semanticweb.HermiT.ReasonerFactory(),
				// use structural reasoning by default
				new StructuralDecompositionReasonerFactory()));

		// make sure load can be performed with no exception
		File mebnFile = new File(getClass().getResource("/childAndParentExample.ubf").toURI());
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io.load(mebnFile);
		assertNotNull(mebn);

		// create the mapping of aliases
		ResidentNode parent = mebn.getDomainResidentNode("Parent");
		assertNotNull(parent);
		ResidentNode subparent = mebn.getDomainResidentNode("SubSubEntityFrag.Parent");
		assertNotNull(subparent);
		ResidentNode anotherparent = mebn.getDomainResidentNode("AnotherEntityMFrag.Parent");
		assertNotNull(anotherparent);

		assertTrue(parent.addEquivalentNode(subparent));
		assertTrue(parent.addEquivalentNode(anotherparent));

		// save the changes in different ontology
		File temp = File.createTempFile(getClass().getSimpleName() + ".", "." + mebnFile.getName());
		io.save(temp, mebn);

		// load it again
		MultiEntityBayesianNetwork alteredMEBN = (MultiEntityBayesianNetwork) io.load(temp);
		assertNotNull(alteredMEBN);

		// check that the expected nodes are present
		for (MFrag originalMFrag : mebn.getMFragList()) {

			MFrag alteredMFrag = alteredMEBN.getMFragByName(originalMFrag.getName());
			assertNotNull(alteredMFrag);

			// check resident
			for (ResidentNode originalResident : originalMFrag.getResidentNodeList()) {
				ResidentNode alteredResident = alteredMFrag.getDomainResidentNodeByName(originalResident.getName());
				assertNotNull(alteredResident);
				assertEquals(originalResident.getOrdinaryVariablesInArgument().size(),
						alteredResident.getOrdinaryVariablesInArgument().size());
				assertEquals(originalResident.getPossibleValueLinkList().size(),
						alteredResident.getPossibleValueLinkList().size());
			}

			// check inputs
			assertEquals(originalMFrag.getInputNodeList().size(), alteredMFrag.getInputNodeList().size());
			// make sure inputs are pointing to some node
			for (InputNode input : alteredMFrag.getInputNodeList()) {
				assertNotNull(input.getResidentNodePointer());
				assertEquals(alteredMEBN.getDomainResidentNode("Parent"),
						input.getResidentNodePointer().getResidentNode());
			}

			// check context
			assertEquals(originalMFrag.getContextNodeList().size(), alteredMFrag.getContextNodeList().size());
			// make sure contexts are pointing to some node
			for (ContextNode context : alteredMFrag.getContextNodeList()) {
				assertEquals(1, context.getFormulaTree().getNodeVariableRecursive().size());
				assertEquals(1, context.getFormulaTree().getVariableList().size());
			}
			
			// check ordinary variables
			assertEquals(originalMFrag.getOrdinaryVariableList().size(), alteredMFrag.getOrdinaryVariableList().size());
			// make sure OVs have same type
			for (OrdinaryVariable original : originalMFrag.getOrdinaryVariableList()) {
				// extract respective OV from altered MFrag
				OrdinaryVariable altered = alteredMFrag.getOrdinaryVariableByName(original.getName());
				assertNotNull(altered);
				
				// basic assertion: make sure they are not using the default "Categorical" type
				assertFalse(altered.getValueType().equals(alteredMEBN.getTypeContainer().typeCategoryLabel));
				
				// assert they preserve types
				assertEquals(original.getValueType().getName(), altered.getValueType().getName());
			}
		}

		// check that the mapping of aliases were properly retrieved
		parent = alteredMEBN.getDomainResidentNode("Parent");
		assertNotNull(parent);
		subparent = alteredMEBN.getDomainResidentNode("SubSubEntityFrag.Parent");
		assertNotNull(subparent);
		anotherparent = alteredMEBN.getDomainResidentNode("AnotherEntityMFrag.Parent");
		assertNotNull(anotherparent);

		assertTrue(parent.getAllEquivalentNodesTransitive().contains(subparent));
		assertTrue(parent.getAllEquivalentNodesTransitive().contains(anotherparent));
		assertTrue(subparent.getAllEquivalentNodesTransitive().contains(parent));
		assertTrue(subparent.getAllEquivalentNodesTransitive().contains(anotherparent));
		assertTrue(anotherparent.getAllEquivalentNodesTransitive().contains(subparent));
		assertTrue(anotherparent.getAllEquivalentNodesTransitive().contains(parent));

		assertTrue(parent.isMainEquivalentNode());
		assertFalse(subparent.isMainEquivalentNode());
		assertFalse(anotherparent.isMainEquivalentNode());

	}

	/**
	 * Test method to build SSBN from a polymorphic MTheory
	 */
	@SuppressWarnings("deprecation")
	@Test
	public void testBuildSSBN() throws Exception {

		// use PR-OWL 2 I/O with OWL api
		UbfIO io = UbfIO2Simple.getInstance();
		assertNotNull(io);
		assertTrue(io.getProwlIO() instanceof OWLAPICompatiblePROWL2IO);

		// change io to use structural reasoner
		// reasoner that performs delegation based on string pattern occurrence
		((OWLAPICompatiblePROWL2IO) io.getProwlIO()).setReasonerFactory(new PatternMatchReasonerDelegatorFactory("",
				// delegate to HermiT if pattern is found
				new org.semanticweb.HermiT.ReasonerFactory(),
				// use structural reasoning by default
				new StructuralDecompositionReasonerFactory()));

		// make sure load can be performed with no exception
		File mebnFile = new File(getClass().getResource("/childAndParentExample.ubf").toURI());
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io.load(mebnFile);
		assertNotNull(mebn);

		// extract some resident nodes
		ResidentNode parent1 = mebn.getDomainResidentNode("Parent");
		assertNotNull(parent1);
		ResidentNode parent2 = mebn.getDomainResidentNode("SubSubEntityFrag.Parent");
		assertNotNull(parent2);
		ResidentNode parent3 = mebn.getDomainResidentNode("AnotherEntityMFrag.Parent");
		assertNotNull(parent3);

		// make sure aliases are clean
		assertTrue(parent1.getAllEquivalentNodes().isEmpty());
		assertTrue(parent2.getAllEquivalentNodes().isEmpty());
		assertTrue(parent3.getAllEquivalentNodes().isEmpty());

		// artificially create transitive alias connections
		parent1.addEquivalentNode(parent2);
		parent2.addEquivalentNode(parent3);

		// extract some entities
		ObjectEntity myEntity = mebn.getObjectEntityContainer().getObjectEntityByName("MyEntity");
		assertNotNull(myEntity);
		ObjectEntity mySubEntity = mebn.getObjectEntityContainer().getObjectEntityByName("MySubEntity");
		assertNotNull(mySubEntity);
		ObjectEntity mySubSubEntity = mebn.getObjectEntityContainer().getObjectEntityByName("MySubSubEntity");
		assertNotNull(mySubSubEntity);
		ObjectEntity anotherEntity = mebn.getObjectEntityContainer().getObjectEntityByName("AnotherEntity");
		assertNotNull(anotherEntity);

		// add individuals to entities as if we were loading with a dl reasoner
		ObjectEntityInstance my1 = myEntity.addInstance("my1");
		mebn.getObjectEntityContainer().addEntityInstance(my1);

		ObjectEntityInstance sub1 = myEntity.addInstance("sub1");
		mebn.getObjectEntityContainer().addEntityInstance(sub1);
		sub1 = mySubEntity.addInstance("sub1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(sub1);

		ObjectEntityInstance subsub1 = myEntity.addInstance("subsub1");
		mebn.getObjectEntityContainer().addEntityInstance(subsub1);
		subsub1 = mySubEntity.addInstance("subsub1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(subsub1);
		subsub1 = mySubSubEntity.addInstance("subsub1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(subsub1);

		ObjectEntityInstance another1 = myEntity.addInstance("another1");
		mebn.getObjectEntityContainer().addEntityInstance(another1);
		another1 = anotherEntity.addInstance("another1");
		mebn.getObjectEntityContainer().getListEntityInstances().add(another1);

		// add some findings by default:
		// isMySubEntityOK(sub1) = true
		ResidentNode resident = mebn.getDomainResidentNode("isMySubEntityOK");
		ObjectEntityInstance[] arguments = { sub1 };
		Entity state = mebn.getBooleanStatesEntityContainer().getTrueStateEntity();
		resident.addRandomVariableFinding(new RandomVariableFinding(resident, arguments, state, mebn));
		// isMySubSubEntityOK(subsub1) = true
		resident = mebn.getDomainResidentNode("isMySubSubEntityOK");
		arguments[0] = subsub1;
		state = mebn.getBooleanStatesEntityContainer().getTrueStateEntity();
		resident.addRandomVariableFinding(new RandomVariableFinding(resident, arguments, state, mebn));
		// isAnotherEntityOK(another1) = false
		resident = mebn.getDomainResidentNode("isAnotherEntityOK");
		arguments[0] = another1;
		state = mebn.getBooleanStatesEntityContainer().getFalseStateEntity();
		resident.addRandomVariableFinding(new RandomVariableFinding(resident, arguments, state, mebn));

		// use an ssbn algorithm which uses the AliasNodeBuilderStructure
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator ssbngenerator = new LaskeySSBNGenerator(parameters);
		ssbngenerator.setBuilderStructure(AliasNodeBuilderStructure.newInstance());

		// prepare the facade to run reasoning
		TextModeRunner runner = new TextModeRunner();
		runner.setSSBNgenerator(ssbngenerator);

		// initialize kb
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		kb = runner.createKnowledgeBase(kb, mebn);

		// run a few queries with polymorphism
		ObjectEntityInstance arg = my1;
		ProbabilisticNetwork bn = runner.callLaskeyAlgorithm(mebn, kb, "Child", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));

		arg = sub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Child", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(3, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubEntityNode__" + arg.getInstanceName()));

		arg = subsub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Child", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(3, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubSubEntityNode__" + arg.getInstanceName()));

		arg = another1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Child", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));

		arg = sub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Parent", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubEntityNode__" + arg.getInstanceName()));

		arg = subsub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Parent", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubSubEntityNode__" + arg.getInstanceName()));

		arg = another1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "AnotherEntityMFrag.Parent", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(1, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Parent", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(1, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));

	}
	
	/**
	 * Performs a test similar to {@link #testBuildSSBN()},
	 * but this time a file already containing aliases will be used.
	 * <br/> <br/>
	 * Other customizations are:
	 * <ul>
	 *  <li>{@link PROWL2TextModeRunner} is used instead of {@link TextModeRunner}</li>
	 *  <li>{@link PROWL2KnowledgeBase} is used instead of {@link PowerLoomKB}</li>
	 * </ul>
	 */
	@SuppressWarnings("deprecation")
	@Test
	public void testCompilePROWL2() throws Exception {

		// use PR-OWL 2 I/O with OWL api
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);

		// change io to use structural reasoner
		// reasoner that performs delegation based on string pattern occurrence
		io.setReasonerFactory(new PatternMatchReasonerDelegatorFactory("",
				// delegate to HermiT if pattern is found
				new org.semanticweb.HermiT.ReasonerFactory(),
				// use structural reasoning by default
				new StructuralDecompositionReasonerFactory()));

		// make sure load can be performed with no exception
		File mebnFile = new File(getClass().getResource("/simple_polymorphism.owl").toURI());
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io.load(mebnFile);
		assertNotNull(mebn);

		// extract some entities
		ObjectEntity myEntity = mebn.getObjectEntityContainer().getObjectEntityByName("MyEntity");
		assertNotNull(myEntity);
		ObjectEntity mySubEntity = mebn.getObjectEntityContainer().getObjectEntityByName("MySubEntity");
		assertNotNull(mySubEntity);
		ObjectEntity mySubSubEntity = mebn.getObjectEntityContainer().getObjectEntityByName("MySubSubEntity");
		assertNotNull(mySubSubEntity);
		ObjectEntity anotherEntity = mebn.getObjectEntityContainer().getObjectEntityByName("AnotherEntity");
		assertNotNull(anotherEntity);

		// extract some default individuals
		ObjectEntityInstance my1 = myEntity.getInstanceByName("my1");
		assertNotNull(my1);
		ObjectEntityInstance sub1 = mySubEntity.getInstanceByName("sub1");
		assertNotNull(sub1);
		ObjectEntityInstance subsub1 = mySubSubEntity.getInstanceByName("subsub1");
		assertNotNull(subsub1);
		ObjectEntityInstance another1 = anotherEntity.getInstanceByName("another1");
		assertNotNull(another1);


		// prepare the facade to run reasoning
		PROWL2TextModeRunner runner = new PROWL2TextModeRunner();
		
		// make sure it is using a builder which supports aliases (polymorphism)
		assertTrue(runner.getSSBNgenerator() instanceof LaskeySSBNGenerator);
		assertTrue(((LaskeySSBNGenerator)runner.getSSBNgenerator()).getBuilderStructure() instanceof AliasNodeBuilderStructure);

		// initialize kb
		KnowledgeBase kb = new PROWL2KnowledgeBaseBuilder().buildKB(mebn, null);
		kb.loadModule(mebnFile, true);

		// run a few queries with polymorphism
		ObjectEntityInstance arg = my1;
		ProbabilisticNetwork bn = runner.callLaskeyAlgorithm(mebn, kb, "Child", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));

		arg = sub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Child", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(3, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubEntityNode__" + arg.getInstanceName()));

		arg = subsub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Child", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(3, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubSubEntityNode__" + arg.getInstanceName()));

		arg = another1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Child", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Child__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));

		arg = sub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Parent", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubEntityNode__" + arg.getInstanceName()));

		arg = subsub1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Parent", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(2, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		assertNotNull(bn.getNode("SubSubEntityNode__" + arg.getInstanceName()));

		arg = another1;
		bn = runner.callLaskeyAlgorithm(mebn, kb, "AnotherEntityMFrag.Parent", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(1, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));
		
		bn = runner.callLaskeyAlgorithm(mebn, kb, "Parent", arg.getInstanceName());
		assertNotNull(bn);
		assertEquals(1, bn.getNodeCount());
		assertNotNull(bn.getNode("Parent__" + arg.getInstanceName()));

	}

}
