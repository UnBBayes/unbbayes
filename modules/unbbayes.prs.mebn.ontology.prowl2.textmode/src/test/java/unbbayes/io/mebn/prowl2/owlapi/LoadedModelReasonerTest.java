package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;

import java.io.File;

import org.junit.Test;

import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.StructuralDecompositionReasoner;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * A model that the text mode loads is reasoned about by its own structural reasoner, not by HermiT. The sentence in the knowledge
 * base options and the release page say so: change them together with this (#4272).
 */
public class LoadedModelReasonerTest {

	@Test(timeout = 60000)
	public void aLoadedModelHasTheStructuralReasoner() throws Exception {
		check((MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(model("ubf")));
		check(OWLAPICompatiblePROWL2IO.newInstance().loadMebn(model("owl")));
	}

	private File model(String extension) throws Exception {
		return new File(getClass().getResource("/VehicleIdentification/VehicleIdentification." + extension).toURI());
	}

	private static void check(MultiEntityBayesianNetwork mebn) {
		assertEquals(StructuralDecompositionReasoner.class,
				((IOWLAPIStorageImplementorDecorator) mebn.getStorageImplementor()).getOWLReasoner().getClass());
	}
}
