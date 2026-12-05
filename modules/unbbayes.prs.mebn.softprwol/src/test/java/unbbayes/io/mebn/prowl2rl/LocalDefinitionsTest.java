package unbbayes.io.mebn.prowl2rl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.File;

import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * A PR-OWL 2 RL file opens without fetching the PR-OWL 2 RL definitions from pr-owl.org (#601).
 * <p>
 * Every PR-OWL 2 RL file imports http://www.pr-owl.org/pr-owl2rl.owl. That address redirects to https,
 * where the file does not exist (404), so the import has to resolve to the copy the plug-in ships
 * ({@code pr-owl/pr-owl2rl.owl}). The reader used to add that mapping only after loading, so opening
 * the plug-in's own example failed with "Problem parsing http://www.pr-owl.org/pr-owl2rl.owl".
 */
public class LocalDefinitionsTest {

	/** The example the plug-in ships, opened with the OWL API reader the RL plug-in falls back to. */
	@Test
	public void theExampleOpensWithTheLocalDefinitions() throws Exception {
		File example = new File("examples/FraudInPublicProcurement.owl");
		assertNotNull("run from the module folder", example.exists() ? example : null);

		MultiEntityBayesianNetwork mtheory = ((OWLAPICompatiblePROWL2RLIO) OWLAPICompatiblePROWL2RLIO.newInstance())
				.loadMebn(example);

		assertNotNull(mtheory);
		assertEquals("FraudPreventionAndDetectionInPublicProcurements_MTheory", mtheory.getName());
	}
}
