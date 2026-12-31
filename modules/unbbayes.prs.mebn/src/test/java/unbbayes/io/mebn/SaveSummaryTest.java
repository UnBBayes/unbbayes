package unbbayes.io.mebn;

import static org.junit.Assert.*;

import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OwlLinkedNetwork;

/** The line of MEBN's own format in <i>Save as</i>. */
public class SaveSummaryTest {

	@Test
	public void writesThreeFiles() {
		assertEquals("[m.ubf, m.owl, m.repository]", names(UbfIO.getInstance().getFilesWritten(new java.io.File("m.ubf"),
				new MultiEntityBayesianNetwork("m"))));
	}

	private static String names(java.util.List<java.io.File> files) {
		java.util.List<String> names = new java.util.ArrayList<String>();
		for (java.io.File file : files) {
			names.add(file.getName());
		}
		return names.toString();
	}

	@Test
	public void saysWhatIsLostOnlyForAModelLinkedWithAnOntology() {
		assertNull(UbfIO.getInstance().getSaveSummary(new MultiEntityBayesianNetwork("plain")));
		class Linked extends MultiEntityBayesianNetwork implements OwlLinkedNetwork {
			Linked() {
				super("linked");
			}
		}
		assertNotNull(UbfIO.getInstance().getSaveSummary(new Linked()));
		// and it asks before it replaces that model's files
		assertNotNull(UbfIO.getInstance().getSaveOverQuestion(new Linked()));
		assertNull(UbfIO.getInstance().getSaveOverQuestion(new MultiEntityBayesianNetwork("plain")));
	}
}
