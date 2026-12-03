package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Unit tests for the file handling of {@link XMLBIFIO#load(File)}: how the network is
 * named after the file, and what is reported when no XMLBIF version can read it.
 */
public class XMLBIFIOTest {

	/** A small, valid XMLBIF (version 0.6) network used as test input. */
	private static final Path WET_GRASS = Paths.get("src/test/resources/testCases/evaluation/WetGrass.xml");

	/** A WetGrass network in XMLBIF version 0.5, which only the fallback loader can read. */
	private static final Path WET_GRASS_V5 = Paths.get("src/test/resources/testCases/evaluation/WetGrass_XMLBIF5.xml");

	/** Holds copies of the test network under different file names. */
	@Rule
	public TemporaryFolder tempFolder = new TemporaryFolder();

	/**
	 * Copies the WetGrass network into the temporary folder under the given name.
	 * @param fileName name of the copy
	 * @return the copy
	 */
	private File copyWetGrassAs(String fileName) throws Exception {
		File copy = new File(tempFolder.getRoot(), fileName);
		Files.copy(WET_GRASS, copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
		return copy;
	}

	/** The usual case: the extension is stripped from the network name. */
	@Test
	public void testLoadFileNameWithExtension() throws Exception {
		ProbabilisticNetwork net = new XMLBIFIO().load(copyWetGrassAs("WetGrass.xml"));
		assertEquals("WetGrass", net.getId());
		assertTrue(net.getNodeCount() > 0);
	}

	/**
	 * A file whose name has no dot used to make the loader throw
	 * StringIndexOutOfBoundsException while deriving the network name (#38).
	 * The whole file name must now be used as the network name.
	 */
	@Test
	public void testLoadFileNameWithoutExtension() throws Exception {
		ProbabilisticNetwork net = new XMLBIFIO().load(copyWetGrassAs("WetGrass"));
		assertNotNull(net);
		assertEquals("WetGrass", net.getId());
		assertTrue(net.getNodeCount() > 0);
	}

	/**
	 * A name whose only dot is the leading one (a "hidden" file such as ".xml") has no
	 * extension to strip, so it is kept whole, as NetIO does (#38).
	 */
	@Test
	public void testLoadFileNameWithOnlyLeadingDot() throws Exception {
		ProbabilisticNetwork net = new XMLBIFIO().load(copyWetGrassAs(".xml"));
		assertEquals(".xml", net.getId());
	}

	/**
	 * When no XMLBIF version can read the file, the thrown LoadException must carry the
	 * failure of every attempt (0.6, 0.5 and 0.4, in that order) as suppressed exceptions,
	 * instead of discarding them (#39).
	 */
	@Test
	public void testCorruptFileReportsEveryVersionFailure() throws Exception {
		// Truncated XMLBIF 0.6: the root element is never closed, so no parser accepts it.
		File corrupt = tempFolder.newFile("corrupt.xml");
		Files.write(corrupt.toPath(),
				"<?xml version=\"1.0\"?>\n<BIF VERSION=\"0.6\">\n<NETWORK>\n<NAME>broken"
						.getBytes(StandardCharsets.UTF_8));

		try {
			new XMLBIFIO().load(corrupt);
			fail("A corrupt XMLBIF file must not load");
		} catch (LoadException e) {
			Throwable[] causes = e.getSuppressed();
			assertEquals("one suppressed exception per XMLBIF version tried", 3, causes.length);
			for (Throwable cause : causes) {
				assertNotNull(cause);
			}
			// each attempt contributes its own exception, not three copies of the first one
			assertNotSame(causes[0], causes[1]);
			assertNotSame(causes[1], causes[2]);
			// the generic, user-facing message is unchanged
			assertNotNull(e.getMessage());
		}
	}

	/** A file only an older version can read still loads through the fallback chain. */
	@Test
	public void testLoadFallsBackToVersion5() throws Exception {
		File copy = new File(tempFolder.getRoot(), "WetGrass_XMLBIF5.xml");
		Files.copy(WET_GRASS_V5, copy.toPath(), StandardCopyOption.REPLACE_EXISTING);

		ProbabilisticNetwork net = new XMLBIFIO().load(copy);

		assertEquals("WetGrass_XMLBIF5", net.getId());
		assertTrue(net.getNodeCount() > 0);
	}

}
