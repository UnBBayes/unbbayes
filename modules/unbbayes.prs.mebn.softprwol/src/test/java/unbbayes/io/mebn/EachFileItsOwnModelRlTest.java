package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.protege.ProtegeStorageImplementorDecorator;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * Each PR-OWL 2 RL file opens as its own model when Protege's part runs (#3911). Before, the reader took the editor kit
 * that Protege had opened last, whichever file it was of: a second file gave the first one's model, or an empty one
 * after an ordinary PR-OWL 2 file, without an error.
 */
public class EachFileItsOwnModelRlTest {

	private static final String[] NAMES = {"First_MFrag", "Second_MFrag"};

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	/** Two models that differ in the name of one MFrag, each in its own file. */
	private final File[] files = new File[NAMES.length];

	private static MultiEntityBayesianNetwork model(String name) throws Exception {
		MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
		model.getMFragByName("Starship_MFrag").setName(name);
		return model;
	}

	@Before
	public void saveTheFiles() throws Exception {
		for (int i = 0; i < files.length; i++) {
			files[i] = new File(temporary.getRoot(), "Model" + i + ".ubf");
			UbfIO2RL.getInstance().saveMebn(files[i], model(NAMES[i]));
		}
	}

	/** Fails if the opened model isn't the one of the file with this number, or has lost its MFrags. */
	private void assertOpens(UbfIO io, int number) throws Exception {
		MultiEntityBayesianNetwork opened = io.loadMebn(files[number]);
		assertFalse("empty model", opened.getMFragList().isEmpty());
		assertNotNull("not the model of file " + number, opened.getMFragByName(NAMES[number]));
		assertNull("the model of the other file", opened.getMFragByName(NAMES[1 - number]));
		assertProtegeUsed(opened);
	}

	/** Without a display Protege can't open a file, and the reader reads it without Protege. With one, that would be a loss. */
	private static void assertProtegeUsed(MultiEntityBayesianNetwork opened) {
		if (!GraphicsEnvironment.isHeadless()) {
			assertTrue("read without Protege", opened.getStorageImplementor() instanceof ProtegeStorageImplementorDecorator);
		}
	}

	/** Also back to the first file, whose kit is open but isn't the last one. */
	@Test
	public void oneReader() throws Exception {
		UbfIO io = UbfIO2RL.getInstance();
		assertOpens(io, 0);
		assertOpens(io, 1);
		assertOpens(io, 0);
	}

	@Test
	public void aNewReaderForEachFile() throws Exception {
		assertOpens(UbfIO2RL.getInstance(), 0);
		assertOpens(UbfIO2RL.getInstance(), 1);
	}

	/** The last kit is of a file of the other kind, in which this reader finds nothing. */
	@Test
	public void afterAnOrdinaryProwl2File() throws Exception {
		File ordinary = new File(temporary.getRoot(), "Ordinary.ubf");
		UbfIO2.getInstance().saveMebn(ordinary, model("Ordinary_MFrag"));
		int size = UbfIO2.getInstance().loadMebn(ordinary).getMFragList().size();
		UbfIO io = UbfIO2RL.getInstance();
		assertOpens(io, 1);
		assertEquals(size, io.loadMebn(files[1]).getMFragList().size());
	}

	/** The same file, written again by a program between two openings: the open kit has the old content. */
	@Test
	public void aFileWrittenAgain() throws Exception {
		UbfIO io = UbfIO2RL.getInstance();
		assertOpens(io, 0);
		UbfIO2RL.getInstance().saveMebn(files[0], model("Changed_MFrag"));
		MultiEntityBayesianNetwork opened = io.loadMebn(files[0]);
		assertNotNull("the old content", opened.getMFragByName("Changed_MFrag"));
		assertProtegeUsed(opened);
	}
}
