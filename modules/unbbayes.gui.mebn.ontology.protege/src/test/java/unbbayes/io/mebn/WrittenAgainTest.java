package unbbayes.io.mebn;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;

import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.protege.Protege41CompatiblePROWL2IO;
import unbbayes.io.mebn.protege.ProtegeStorageImplementorDecorator;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * A PR-OWL 2 file that is written again between two openings in the same program opens with its new content (#4213).
 * Before, the reader took the editor kit that Protege still had open for a file of this name, with the old content.
 */
public class WrittenAgainTest {

	private static final File STAR_TREK = new File("../../examples/mebn/StarTrek/StarTrek.ubf");

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	/** Tests run with Java's assertions on, and one in HermiT fails; the plug-in's reader turns it off before HermiT is loaded. */
	@BeforeClass
	public static void hermitWithoutItsAssertion() {
		Protege41CompatiblePROWL2IO.newInstance();
	}

	/** Saves StarTrek with its Starship_MFrag under the given name. */
	private static void save(File file, String name) throws Exception {
		MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(STAR_TREK);
		model.getMFragByName("Starship_MFrag").setName(name);
		UbfIO2.getInstance().saveMebn(file, model);
	}

	/** Fails if the opened model doesn't have the MFrag of that name. With a display, Protege has to have read it. */
	private static void assertOpens(UbfIO2 io, File file, String name, String old) throws Exception {
		MultiEntityBayesianNetwork opened = io.loadMebn(file);
		assertNotNull("not the new content", opened.getMFragByName(name));
		assertNull("the old content", opened.getMFragByName(old));
		if (!GraphicsEnvironment.isHeadless()) {
			assertTrue("read without Protege", opened.getStorageImplementor() instanceof ProtegeStorageImplementorDecorator);
		}
	}

	@Test
	public void sameReader() throws Exception {
		check(true);
	}

	@Test
	public void newReader() throws Exception {
		check(false);
	}

	private void check(boolean sameReader) throws Exception {
		File file = new File(temporary.getRoot(), (sameReader ? "Same" : "New") + "Reader.ubf");
		save(file, "First_MFrag");
		UbfIO2 io = UbfIO2.getInstance();
		assertOpens(io, file, "First_MFrag", "Second_MFrag");
		save(file, "Second_MFrag");
		assertOpens(sameReader ? io : UbfIO2.getInstance(), file, "Second_MFrag", "First_MFrag");
	}
}
