package unbbayes.io.msbn.impl;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import junit.framework.TestCase;
import unbbayes.prs.msbn.SingleAgentMSBN;

/**
 * Issue #549: the sections of a folder are loaded sorted by file name, not in file-system order.
 */
public class SectionOrderMSBNIOTest extends TestCase {

	private static final File EXAMPLE = new File("examples/msbn/starTrek");

	private File folder;

	@Override
	protected void setUp() throws Exception {
		folder = Files.createTempDirectory("msbn").toFile();
	}

	@Override
	protected void tearDown() throws Exception {
		for (File file : folder.listFiles()) {
			file.delete();
		}
		folder.delete();
	}

	public void testNetSectionsSortedByName() throws Exception {
		// copy in reverse name order so a creation-order file system would list them reversed
		File[] nets = EXAMPLE.listFiles();
		java.util.Arrays.sort(nets, java.util.Collections.reverseOrder());
		for (File net : nets) {
			Files.copy(net.toPath(), new File(folder, net.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
		}

		SingleAgentMSBN msbn = DefaultMSBNIO.newInstance().loadMSBN(folder);

		String[] expected = { "DistanceTimeslice15", "DistanceTimeslice18", "DistanceTimeslice21", "StarShip0", "Zone8" };
		assertEquals(expected.length, msbn.getNetCount());
		for (int i = 0; i < expected.length; i++) {
			assertEquals(expected[i], msbn.getNetAt(i).getName());
		}
	}
}
