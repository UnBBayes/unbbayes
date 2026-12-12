package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.Debug;

public class DneIOTest {

	/**
	 * Fixtures of constructs UnBBayes does not support, whose load must fail
	 * with a clear message (issue #113, see DneConstructsTest).
	 */
	static final java.util.Set<String> UNSUPPORTED = new java.util.HashSet<String>(
			java.util.Arrays.asList("netica-time-delay.dne", "netica-param.dne"));

	private static boolean debugMode;

	/** Holds copies of test files renamed without an extension. */
	@Rule
	public TemporaryFolder tempFolder = new TemporaryFolder();

	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	@Before
	public void setUp() throws Exception {
	}

	@After
	public void tearDown() throws Exception {
	}

	@Test
	public void testLoadFiles() throws Exception {

		// the object to test
		final DneIO io = new DneIO();
		File dir = new File(
				getClass().getResource("/").toURI());
		assertTrue(dir.exists());
		
		// check all dne files
		Files.walkFileTree(dir.toPath(), new SimpleFileVisitor<Path>() {
			@Override
			public FileVisitResult visitFile(Path file,
					BasicFileAttributes attrs) throws IOException {
				// all .dne files, the influence diagram oil-wildcatter.dne included (issue #85)
				if (file.getFileName().toString().endsWith(".dne")
						&& !UNSUPPORTED.contains(file.getFileName().toString())) {

					Debug.println(getClass(), "Loading " + file);

					// load the net
					ProbabilisticNetwork net = io.load(file.toFile());

					// basic assertions
					assertNotNull(file.toString(), net);
					assertTrue(file.toString(), net.getNodeCount() > 0);
					for (Node node : net.getNodes()) {
						assertTrue(
								"Node = " + node + ", file = "
										+ file.toString(),
								node.getStatesSize() >= 1);
						if (node instanceof ProbabilisticNode) {
							PotentialTable table = ((ProbabilisticNode) node)
									.getProbabilityFunction();
							assertTrue(
									"Node = " + node + ", file = "
											+ file.toString(),
									table.tableSize() >= node.getStatesSize());
						}
					}
				}
				return FileVisitResult.CONTINUE;
			}

		});
	}
	
	@Test
	public void testLoadFileEmptyStateTitle() throws Exception {
		
		// the object to test
		DneIO io = new DneIO();
		File input = new File(
				getClass().getResource("/emptyStateTitle.dne").toURI());
		assertTrue(input.exists());
		
		// load the net
		ProbabilisticNetwork net = io.load(input);
		
		// basic assertions
		assertNotNull(net);
		assertEquals(5, net.getNodeCount());
		
		// check content of loaded net...
		
		// node A is a root with 2 states. CPT has 2 cells only
		PotentialTable table = ((ProbabilisticNode) net.getNode("A"))
				.getProbabilityFunction();
		assertEquals(2, table.tableSize());
		// state 0 = 10%
		assertEquals(.1f, table.getValue(0), 0.00005f);
		// state 1 = 90%
		assertEquals(.9f, table.getValue(1), 0.00005f);
		
		// node A4 is a child with 2 states. CPT has 2^5 cells
		table = ((ProbabilisticNode) net.getNode("A4"))
				.getProbabilityFunction();
		assertEquals(2 * 2 * 2 * 2 * 2, table.tableSize());
		// table is constant with values = (.25, .75)
		for (int cell = 0; cell < table.tableSize(); cell++) {
			if (cell % 2 == 0) {
				assertEquals(.25f, table.getValue(cell), 0.00005f);
			} else {
				assertEquals(.75f, table.getValue(cell), 0.00005f);
			}
		}
	}

	/**
	 * A file whose name has no dot used to make {@link DneIO#load(File)} throw
	 * StringIndexOutOfBoundsException while deriving the network name (#38).
	 * The whole file name must now be used as the network name.
	 */
	@Test
	public void testLoadFileNameWithoutExtension() throws Exception {
		File original = new File(
				getClass().getResource("/emptyStateTitle.dne").toURI());
		File noExtension = new File(tempFolder.getRoot(), "emptyStateTitle");
		Files.copy(original.toPath(), noExtension.toPath(), StandardCopyOption.REPLACE_EXISTING);

		ProbabilisticNetwork net = new DneIO().load(noExtension);

		assertNotNull(net);
		assertEquals("emptyStateTitle", net.getId());
		assertEquals(5, net.getNodeCount());
	}

	/**
	 * A name whose only dot is the leading one (a "hidden" file such as ".dne") has no
	 * extension to strip, so it is kept whole, as NetIO does (#38).
	 */
	@Test
	public void testLoadFileNameWithOnlyLeadingDot() throws Exception {
		File original = new File(
				getClass().getResource("/emptyStateTitle.dne").toURI());
		File hidden = new File(tempFolder.getRoot(), ".dne");
		Files.copy(original.toPath(), hidden.toPath(), StandardCopyOption.REPLACE_EXISTING);

		ProbabilisticNetwork net = new DneIO().load(hidden);

		assertNotNull(net);
		assertEquals(".dne", net.getId());
	}

}
