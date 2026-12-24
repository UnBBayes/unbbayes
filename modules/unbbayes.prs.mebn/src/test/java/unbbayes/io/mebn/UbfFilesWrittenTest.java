package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** Saving a model as X.ubf also writes X.owl and X.repository, and the format says so, so that UnBBayes can ask about all of them (#3047). */
public class UbfFilesWrittenTest {

	private static final String STARTREK = "../../examples/mebn/StarTrek/StarTrek.ubf";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** What the format says is what appears in the folder, with and without the extension in the name. */
	@Test
	public void saysTheFilesThatSavingWrites() throws Exception {
		MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(new File(STARTREK));
		for (String name : new String[] { "X.ubf", "Y" }) {
			File target = folder.newFolder();
			File chosen = new File(target, name);
			List<File> said = UbfIO.getInstance().getFilesWritten(chosen, model);
			String base = name.substring(0, 1);
			assertEquals(Arrays.asList(new File(target, base + ".ubf"), new File(target, base + ".owl"),
					new File(target, base + ".repository")), said);
			UbfIO.getInstance().save(chosen, model);
			assertEquals(new TreeSet<File>(said), new TreeSet<File>(Arrays.asList(target.listFiles())));
		}
	}

	/** The same for a model saved as PR-OWL alone. */
	@Test
	public void saysTheFilesOfAnOwlFileToo() throws Exception {
		MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(new File(STARTREK));
		File target = folder.newFolder();
		File chosen = new File(target, "X.owl");
		List<File> said = new PrOwlIO().getFilesWritten(chosen, model);
		new PrOwlIO().save(chosen, model);
		assertEquals(new TreeSet<File>(said), new TreeSet<File>(Arrays.asList(target.listFiles())));
	}
}
