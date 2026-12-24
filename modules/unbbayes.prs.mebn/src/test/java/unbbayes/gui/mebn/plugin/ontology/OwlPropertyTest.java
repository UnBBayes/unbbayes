package unbbayes.gui.mebn.plugin.ontology;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** A property of an ontology, for the tabs of the MEBN 2.0 editor (#2217). */
public class OwlPropertyTest {

	private static boolean isProwlItself(String address) {
		return new OwlProperty(address, OwlProperty.Kind.OBJECT, null).isProwlItself();
	}

	/** An RL model has its own copy of PR-OWL, and its 45 properties were listed among the user's. */
	@Test
	public void theRlVersionOfProwlIsProwlToo() {
		assertTrue(isProwlItself("http://www.pr-owl.org/pr-owl2.owl#hasArgument"));
		assertTrue(isProwlItself("http://www.pr-owl.org/pr-owl2rl.owl#hasArgument"));
		assertFalse(isProwlItself("http://www.pr-owl.org/examples/pr-owl2/ProcurementFraud/ProcurementFraud.owl#hasValue"));
	}
}
