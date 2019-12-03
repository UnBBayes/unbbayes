package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;

import org.junit.Test;

import unbbayes.io.exception.LoadException;
import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.StructuralDecompositionReasonerFactory;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper.PatternMatchReasonerDelegatorFactory;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/**
 * Tests related to handling of aliases by {@link OWLAPICompatiblePROWL2IO}
 * @author cardialfly
 * @see IResidentNode#getAllEquivalentNodes()
 */
public class SaveLoadAliasTest {

	/**
	 * Test method for {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#load(java.io.File)}.
	 * @throws URISyntaxException 
	 * @throws IOException 
	 * @throws LoadException 
	 */
	@Test
	public void testLoad() throws URISyntaxException, LoadException, IOException {

		// use PR-OWL 2 I/O with OWL api
		UbfIO io = UbfIO2Simple.getInstance();
		assertNotNull(io);
		assertTrue(io.getProwlIO() instanceof OWLAPICompatiblePROWL2IO);
		
		// change io to use structural reasoner
		// reasoner that performs delegation based on string pattern occurrence
		((OWLAPICompatiblePROWL2IO)io.getProwlIO()).setReasonerFactory(new PatternMatchReasonerDelegatorFactory("",
				new org.semanticweb.HermiT.ReasonerFactory(),	// delegate to HermiT if pattern is found
				new StructuralDecompositionReasonerFactory()));	// use structural reasoning by default
		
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
		File temp = File.createTempFile(getClass().getSimpleName() + "." , "." + mebnFile.getName());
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
				assertEquals(originalResident.getOrdinaryVariablesInArgument().size(), alteredResident.getOrdinaryVariablesInArgument().size());
				assertEquals(originalResident.getPossibleValueLinkList().size(), alteredResident.getPossibleValueLinkList().size());
			}
			
			// check inputs
			assertEquals(originalMFrag.getInputNodeList().size(), alteredMFrag.getInputNodeList().size());
			// make sure inputs are pointing to some node
			for (InputNode input : alteredMFrag.getInputNodeList()) {
				assertNotNull(input.getResidentNodePointer());
				assertEquals(alteredMEBN.getDomainResidentNode("Parent"), input.getResidentNodePointer().getResidentNode());
			}
			
			// check context
			assertEquals(originalMFrag.getContextNodeList().size(), alteredMFrag.getContextNodeList().size());
			// make sure contexts are pointing to some node
			for (ContextNode context : alteredMFrag.getContextNodeList()) {
				assertEquals(1, context.getFormulaTree().getNodeVariableRecursive().size());
				assertEquals(1, context.getFormulaTree().getVariableList().size());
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

}
