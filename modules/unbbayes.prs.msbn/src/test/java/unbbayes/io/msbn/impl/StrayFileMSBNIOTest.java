package unbbayes.io.msbn.impl;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import junit.framework.TestCase;
import unbbayes.prs.msbn.SingleAgentMSBN;

/**
 * Issue #324: an MSBN folder with a file that has no extension (README, Makefile) still loads; the file
 * is skipped instead of aborting the load with an empty RuntimeException.
 */
public class StrayFileMSBNIOTest extends TestCase {

	private static final File EXAMPLE = new File("examples/msbn/5partc");

	private File folder;

	@Override
	protected void setUp() throws Exception {
		folder = Files.createTempDirectory("msbn").toFile();
	}

	@Override
	protected void tearDown() throws Exception {
		File[] files = folder.listFiles();
		if (files != null) {
			for (File file : files) {
				file.delete();
			}
		}
		folder.delete();
	}

	private void addStrayFiles() throws IOException {
		Files.write(new File(folder, "README").toPath(), "notes".getBytes(StandardCharsets.UTF_8));
		Files.write(new File(folder, "Makefile").toPath(), "all:".getBytes(StandardCharsets.UTF_8));
	}

	public void testNetFolderWithExtensionlessFile() throws Exception {
		for (File net : EXAMPLE.listFiles()) {
			Files.copy(net.toPath(), new File(folder, net.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
		}
		addStrayFiles();

		SingleAgentMSBN msbn = DefaultMSBNIO.newInstance().loadMSBN(folder);

		assertEquals(EXAMPLE.listFiles().length, msbn.getNetCount());
	}

	public void testXmlbifFolderWithExtensionlessFile() throws Exception {
		SingleAgentMSBN original = DefaultMSBNIO.newInstance().loadMSBN(EXAMPLE);
		XMLBIFMSBNIO io = XMLBIFMSBNIO.getInstance();
		io.saveMSBN(folder, original);
		addStrayFiles();

		SingleAgentMSBN msbn = io.loadMSBN(folder);

		assertEquals(original.getNetCount(), msbn.getNetCount());
	}
}
