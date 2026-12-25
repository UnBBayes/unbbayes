package unbbayes.io.mebn;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.io.File;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.prowl2rl.OWLAPICompatiblePROWL2RLIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** One PR-OWL 2 RL reader gives each file its own model, also after a save (#3263). */
public class OneReaderManyFilesRlTest {

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private static MultiEntityBayesianNetwork classic() throws Exception {
		return UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
	}

	/** Without Protege's part, the file opened as the model that was saved just before. */
	@Test
	public void eachOwlFileIsRead() throws Exception {
		File one = new File(temporary.getRoot(), "One.owl");
		File two = new File(temporary.getRoot(), "Two.owl");
		MultiEntityBayesianNetwork model = classic();
		model.getMFragByName("Starship_MFrag").setName("Renamed_MFrag");
		OWLAPICompatiblePROWL2RLIO.newInstance().saveMebn(one, model);

		MebnIO io = OWLAPICompatiblePROWL2RLIO.newInstance();
		io.saveMebn(two, classic());
		assertNotNull(io.loadMebn(one).getMFragByName("Renamed_MFrag"));
		assertNull(io.loadMebn(two).getMFragByName("Renamed_MFrag"));
	}
}
