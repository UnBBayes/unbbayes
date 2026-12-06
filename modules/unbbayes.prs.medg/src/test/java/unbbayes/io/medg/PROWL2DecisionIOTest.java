/**
 * 
 */
package unbbayes.io.medg;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;

import junit.framework.TestCase;
import unbbayes.io.exception.LoadException;
import unbbayes.io.medg.owlapi.IPROWL2DecisionModelUser;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * @author Shou Matsumoto
 *
 */
public class PROWL2DecisionIOTest extends TestCase {

	public PROWL2DecisionIOTest(String name) {
		super(name);
	}

	/**
	 * @throws java.lang.Exception
	 */
	protected void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	protected void tearDown() throws Exception {
	}

	
	/**
	 * The PR-OWL 2 Decision definitions and the ontologies they import resolve to the copies the plug-in ships,
	 * so loading a MEDG file needs no network: pr-owl.org answers these IRIs with an HTML redirect (#681).
	 */
	public final void testImportsResolveToLocalCopies() {
		PROWL2DecisionIO io = (PROWL2DecisionIO) PROWL2DecisionIO.getInstance();
		org.semanticweb.owlapi.model.OWLOntologyIRIMapper mapper = io.getPROWL2DecisionDefinitionIRIMapper();
		for (String iri : new String[] { IPROWL2DecisionModelUser.PROWL2_DECISION_URI,
				"http://www.pr-owl.org/pr-owl2.owl", "http://www.pr-owl.org/pr-owl2-base.owl",
				"http://www.pr-owl.org/pr-owl-ssbn.owl" }) {
			org.semanticweb.owlapi.model.IRI local = mapper.getDocumentIRI(org.semanticweb.owlapi.model.IRI.create(iri));
			assertNotNull(iri, local);
			assertEquals(iri, "file", local.getScheme());
		}
		assertNull("other IRIs are left to the OWL API",
				mapper.getDocumentIRI(org.semanticweb.owlapi.model.IRI.create("http://example.org/other.owl")));
	}

	/**
	 * Test method for {@link PROWL2DecisionIO#load(File)}, to check that punning individuals (individuals with
	 * same URI of the class it belongs to) is supported.
	 * @throws LoadException
	 * @throws IOException
	 * @throws URISyntaxException
	 */
	public final void testLoadPunningIndividual() throws IOException, URISyntaxException {
		PROWL2DecisionIO io = (PROWL2DecisionIO) PROWL2DecisionIO.getInstance();
		
		MultiEntityBayesianNetwork medg = (MultiEntityBayesianNetwork) io.load(new File(getClass().getResource("/PunningTest.owl").toURI()));
		assertNotNull(medg);
		
		// make sure the entity exists
		assertEquals(2, medg.getObjectEntityContainer().getListEntity().size());	// it supposedly have only 1 entity (and extra owl:Thing entity)
		assertNotNull(medg.getObjectEntityContainer().getObjectEntityByName("PunningTestEntity"));
		
		// make sure the individual exists
		assertEquals(1, medg.getObjectEntityContainer().getObjectEntityByName("PunningTestEntity").getInstanceList().size());
		assertNotNull(medg.getObjectEntityContainer().getObjectEntityByName("PunningTestEntity").getInstanceByName("PunningTestEntity"));
		assertNotNull(medg.getObjectEntityContainer().getEntityInstanceByName("PunningTestEntity"));
		
	}

}
