package unbbayes.io.mebn;

import static org.junit.Assert.*;

import org.junit.Test;

import unbbayes.prs.mebn.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OwlLinkedNetwork;

/** The line of the PR-OWL 2 format in <i>Save as</i>. */
public class SaveSummary2Test {

	@Test
	public void writesTwoFiles() {
		assertEquals(2, UbfIO2.getInstance().getFilesWritten(new java.io.File("m.ubf"), new MultiEntityBayesianNetwork("m")).size());
	}

	@Test
	public void saysWhatTheOntologyHolds() {
		String line = UbfIO2.getInstance().getSaveSummary(new MultiEntityBayesianNetwork("model"));
		assertNotNull(line);
		assertFalse(line.equals(UbfIO.getInstance().getSaveSummary(IRIAwareMultiEntityBayesianNetwork.getInstance("model"))));
		assertTrue(OwlLinkedNetwork.class.isAssignableFrom(IRIAwareMultiEntityBayesianNetwork.class));
	}
}
