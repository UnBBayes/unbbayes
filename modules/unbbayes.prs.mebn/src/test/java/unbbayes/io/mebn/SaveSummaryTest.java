package unbbayes.io.mebn;

import static org.junit.Assert.*;

import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OwlLinkedNetwork;

/** The line of MEBN's own format in <i>Save as</i>. */
public class SaveSummaryTest {

	@Test
	public void saysWhatIsLostOnlyForAModelLinkedWithAnOntology() {
		assertNull(UbfIO.getInstance().getSaveSummary(new MultiEntityBayesianNetwork("plain")));
		class Linked extends MultiEntityBayesianNetwork implements OwlLinkedNetwork {
			Linked() {
				super("linked");
			}
		}
		assertNotNull(UbfIO.getInstance().getSaveSummary(new Linked()));
	}
}
