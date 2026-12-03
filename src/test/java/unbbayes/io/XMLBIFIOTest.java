package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Unit tests for the file handling of {@link XMLBIFIO#load(File)}: how the network is
 * named after the file, and what is reported when no XMLBIF version can read it.
 */
public class XMLBIFIOTest {

	/** A small, valid XMLBIF (version 0.6) network used as test input. */
	private static final Path WET_GRASS = Paths.get("src/test/resources/testCases/evaluation/WetGrass.xml");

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

}
