package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Unit tests for the file handling of {@link XMLBIFIO#load(File)}: how the network is
 * named after the file, and what is reported when no XMLBIF version can read it.
 */
public class XMLBIFIOTest {

	/** A small, valid XMLBIF (version 0.6) network used as test input. */
	private static final Path WET_GRASS = Paths.get("src/test/resources/testCases/evaluation/WetGrass.xml");

	/** A WetGrass network in XMLBIF version 0.5, which only the fallback loader can read. */
	private static final Path WET_GRASS_V5 = Paths.get("src/test/resources/testCases/evaluation/WetGrass_XMLBIF5.xml");

	/**
	 * WetGrass in XMLBIF 0.6 whose first edge names a parent ("Nowhere") that is not a
	 * variable. The 0.6 loader adds all four nodes and then fails on that edge (#48).
	 */
	private static final Path UNKNOWN_PARENT_V6 = Paths.get("src/test/resources/testCases/io/WetGrass_XMLBIF6_unknownParent.xml");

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

	/**
	 * Reproduces the first half of #48: the XMLBIF 0.6 loader can fail part-way through a
	 * file, after it has already filled the network with nodes. Whatever is tried next must
	 * therefore not reuse that network.
	 */
	@Test
	public void testVersion6LoaderLeavesNodesWhenItFailsPartWay() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		try {
			unbbayes.io.xmlbif.version6.XMLBIFIO.loadXML(UNKNOWN_PARENT_V6.toFile(), net);
			fail("An edge to an unknown node must not load");
		} catch (Exception expected) {
			// the network was changed before the loader gave up
			assertEquals(4, net.getNodeCount());
			assertEquals("name read from the file's header", "New BN", net.getName());
		}
	}

	/**
	 * The same half-read file through {@link XMLBIFIO#load(File)}: 0.6 fails part-way and
	 * the 0.5 and 0.4 loaders reject the 0.6 namespace, so the load fails with one cause per
	 * version. (With the real loaders a dirty network is never returned, because each one
	 * only accepts its own namespace; see {@link #testEachAttemptStartsFromAFreshNetwork()}
	 * for a later attempt that succeeds.)
	 */
	@Test
	public void testHalfReadVersion6FileFailsWithEveryCause() throws Exception {
		try {
			new XMLBIFIO().load(UNKNOWN_PARENT_V6.toFile());
			fail("An edge to an unknown node must not load");
		} catch (LoadException e) {
			assertEquals(3, e.getSuppressed().length);
			// the 0.6 failure, listed first, is the real cause: the unknown edge
			assertTrue(e.getSuppressed()[0] instanceof NullPointerException);
		}
	}

	/**
	 * #48: when an attempt fails after adding nodes, the next attempt must start from an
	 * empty network, so the network returned holds only what the successful loader read.
	 */
	@Test
	public void testEachAttemptStartsFromAFreshNetwork() throws Exception {
		final List<ProbabilisticNetwork> seen = new ArrayList<ProbabilisticNetwork>();
		final RuntimeException halfReadFailure = new RuntimeException("failed after adding a node");
		XMLBIFIO.VersionLoader halfRead = (file, network) -> {
			seen.add(network);
			network.setName("from the failed attempt");
			network.addNode(newNode("Leftover"));
			throw halfReadFailure;
		};
		XMLBIFIO.VersionLoader succeeds = (file, network) -> {
			seen.add(network);
			// the failed attempt's changes must not be visible here
			assertEquals(0, network.getNodeCount());
			network.addNode(newNode("Loaded"));
		};
		File input = tempFolder.newFile("any.xml");

		ProbabilisticNetwork net = new XMLBIFIO().load(input, "any", Arrays.asList(halfRead, succeeds));

		assertEquals(2, seen.size());
		assertNotSame("each attempt gets its own network", seen.get(0), seen.get(1));
		assertSame("the successful attempt's network is returned", seen.get(1), net);
		assertEquals("any", net.getId());
		assertEquals(1, net.getNodeCount());
		assertNotNull(net.getNode("Loaded"));
		assertNull("nothing from the failed attempt", net.getNode("Leftover"));
	}

	/** Failures of every attempt are kept, in the order the loaders were tried (#39, #48). */
	@Test
	public void testFailuresAreSuppressedInLoaderOrder() throws Exception {
		final Exception first = new Exception("first");
		final Exception second = new Exception("second");
		XMLBIFIO.VersionLoader failFirst = (file, network) -> { throw first; };
		XMLBIFIO.VersionLoader failSecond = (file, network) -> { throw second; };

		try {
			new XMLBIFIO().load(tempFolder.newFile("any.xml"), "any", Arrays.asList(failFirst, failSecond));
			fail("no loader succeeds");
		} catch (LoadException e) {
			assertEquals(2, e.getSuppressed().length);
			assertSame(first, e.getSuppressed()[0]);
			assertSame(second, e.getSuppressed()[1]);
		}
	}

	/**
	 * @param name name of the node
	 * @return a two-state probabilistic node, enough to be added to a network
	 */
	private static ProbabilisticNode newNode(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		return node;
	}

}
