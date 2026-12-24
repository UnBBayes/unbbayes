package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** Saving a model as X.ubf also writes X.owl, and the format says so, so that UnBBayes can ask about both (#3047). */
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
			List<File> said = UbfIO.getInstance().getFilesWritten(chosen);
			String base = name.substring(0, 1);
			assertEquals(Arrays.asList(new File(target, base + ".ubf"), new File(target, base + ".owl")), said);
			UbfIO.getInstance().save(chosen, model);
			assertEquals(new TreeSet<File>(said), new TreeSet<File>(Arrays.asList(target.listFiles())));
		}
	}

	/** Other extensions name one file. */
	@Test
	public void anotherExtensionIsOneFile() {
		assertEquals(Collections.singletonList(new File("X.owl")), UbfIO.getInstance().getFilesWritten(new File("X.owl")));
	}
}
