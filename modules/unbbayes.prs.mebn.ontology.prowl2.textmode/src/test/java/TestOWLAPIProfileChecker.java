import static org.junit.Assert.*;

import java.io.File;
import java.net.URISyntaxException;

import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.profiles.OWLProfile;
import org.semanticweb.owlapi.profiles.OWLProfileReport;
import org.semanticweb.owlapi.profiles.OWLProfileViolation;
import org.semanticweb.owlapi.profiles.Profiles;

import unbbayes.io.mebn.prowl2.owlapi.IPROWL2ModelUser;

/**
 * @author Shou Matsumoto
 */
public class TestOWLAPIProfileChecker {

	/**
	 * This is just an example of how to use OWLAPI to check for compliance with OWL
	 * direct semantics. I'm using OWLAPI 5. This example is tested in OWLAPI 5.1.11
	 * 
	 * @throws URISyntaxException
	 * @throws OWLOntologyCreationException
	 */
	@Test
	public void test() throws OWLOntologyCreationException, URISyntaxException {

		// The manager to be used to load the ontology from a file
		OWLOntologyManager manager = OWLManager.createOWLOntologyManager();

		// I'm just loading an arbitrary OWL ontology which
		// I know in advance it is compliant with OWL direct semantics.
		// This one is in src/test/resources/
		File file = new File(IPROWL2ModelUser.PROWL2_MODEL_FILE_PATH);
		assertTrue(file.exists());
		assertTrue(file.isFile());
		// This should work with any syntax (e.g., turtle, manchester, rdf...) as well.
		OWLOntology ontology = manager.loadOntologyFromOntologyDocument(file);

		// DL is the profile equivalent with OWL direct/default semantics
		OWLProfile profile = Profiles.OWL2_DL;

		// check for compliance
		OWLProfileReport report = profile.checkOntology(ontology);

		// isInProfile() indicates whether it passed the compliance test
		assertTrue(report.isInProfile());

		// following code can be used to print what went wrong
		for (OWLProfileViolation violation : report.getViolations()) {
			System.out.println(violation.toString());
		}
		assertTrue(report.getViolations().isEmpty());
	}

}
