package unbbayes.io.mebn.prowl2;

import static org.junit.Assert.*;

import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OwlLinkedNetwork;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;

/** The line of the text-mode PR-OWL 2 format in <i>Save as</i>. */
public class SaveSummaryTextModeTest {

	@Test
	public void writesTwoFiles() {
		assertEquals(2, UbfIO2Simple.getInstance().getFilesWritten(new java.io.File("m.ubf"), new MultiEntityBayesianNetwork("m")).size());
	}

	@Test
	public void saysWhatTheOntologyHolds() {
		assertNotNull(UbfIO2Simple.getInstance().getSaveSummary(new MultiEntityBayesianNetwork("model")));
		assertTrue(OwlLinkedNetwork.class.isAssignableFrom(IRIAwareMultiEntityBayesianNetwork.class));
	}
}
