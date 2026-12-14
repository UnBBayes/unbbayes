package unbbayes.io;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Random;

import org.junit.Test;

import unbbayes.io.exception.LoadException;

/**
 * A file that is not a DNE network is refused (#1200): an empty file, random bytes or text without the
 * {@code bnet} declaration used to load as a network with 0 nodes, so a damaged upload or File &gt; Open
 * looked like it had worked. Real DNE examples still load.
 */
public class DneIoRefusesNonNetworkTest {

	private static File write(byte[] content) throws IOException {
		File f = File.createTempFile("notdne", ".dne");
		f.deleteOnExit();
		Files.write(f.toPath(), content);
		return f;
	}

	/** Empty, random and garbage files fail with a LoadException, not an empty network. */
	@Test
	public void emptyAndGarbageFilesAreRefused() throws Exception {
		byte[] noise = new byte[200];
		new Random(42).nextBytes(noise);
		byte[][] bad = { new byte[0], noise, "\u0000\u0001garbage".getBytes(StandardCharsets.UTF_8),
				"// only a comment\n".getBytes(StandardCharsets.UTF_8) };
		for (byte[] content : bad) {
			try {
				new DneIO().load(write(content));
				fail("accepted as a network: " + content.length + " bytes");
			} catch (LoadException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains("bnet"));
			}
		}
	}

	/** An example network still loads. */
	@Test
	public void exampleStillLoads() throws Exception {
		assertTrue(new DneIO().load(new File("examples/bn/dne/01 - ChestClinic.dne")).getNodeCount() > 0);
	}
}
