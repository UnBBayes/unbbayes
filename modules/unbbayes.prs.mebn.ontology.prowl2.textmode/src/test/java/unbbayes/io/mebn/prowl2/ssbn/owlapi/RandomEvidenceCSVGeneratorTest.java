package unbbayes.io.mebn.prowl2.ssbn.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.IdAwareCSVMultiEvidenceIO;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.Debug;

/**
 * Basic test for {@link RandomEvidenceCSVGenerator}
 * 
 * @author cardialfly
 *
 */
public class RandomEvidenceCSVGeneratorTest {

	private static boolean debugMode;

	/**
	 * Start debug mode.
	 * 
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * Reset debug mode.
	 * 
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Test method for
	 * {@link unbbayes.io.mebn.prowl2.ssbn.owlapi.RandomEvidenceCSVGenerator#call()}.
	 */
	@Test
	public final void testCall() throws Exception {

		int totalMEO = 100;
		int totalBlue = 500;
		int totalRed = 500;

		// generate individuals
		SimpleTurtleIndividualGenerator individualsGenerator = SimpleTurtleIndividualGenerator.getInstance();
		// set specification
		individualsGenerator.setSpecification(String.join("\n",
				// generate MEO_Defender (without specifying name prefix)
				"MEO_Defender," + totalMEO + ",",
				// generate BLUEFOR (prefix = blue)
				"BLUEFOR," + totalBlue + ",blue",
				// generate REDFOR (prefix = red)
				"REDFOR," + totalRed + ",red"));
		// run the process
		String turtle = Executors.newSingleThreadExecutor().submit(individualsGenerator).get();

		// load network to test: naive Bayes model (1 "Root" and 4 leaves "A1"-"A4")
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(new File(getClass().getResource("/NaiveBayes.net").toURI()));

		// the process to test
		RandomEvidenceCSVGenerator generator = RandomEvidenceCSVGenerator.getInstance(net,
				new Random(System.currentTimeMillis()));

		// use the generated individuals
		generator.setInputSpecification(new ByteArrayInputStream(turtle.getBytes()));

		// run the process
		String evidenceWithIDs = Executors.newSingleThreadExecutor().submit(generator).get();
		assertNotNull(evidenceWithIDs);
		assertFalse(evidenceWithIDs.trim().isEmpty());

		assertTrue(evidenceWithIDs.startsWith("ID	CLASS	A1	A2	A3	A4\n"));
		assertTrue(evidenceWithIDs.contains("	MEO_Defender	"));
		assertTrue(evidenceWithIDs.contains("	BLUEFOR	"));
		assertTrue(evidenceWithIDs.contains("	REDFOR	"));
		for (int i = 1; i <= totalMEO; i++) {
			assertTrue(evidenceWithIDs.contains("MEO_Defender_" + i));
		}
		for (int i = 1; i <= totalBlue; i++) {
			assertTrue(evidenceWithIDs.contains("blue" + i));
		}
		for (int i = 1; i <= totalRed; i++) {
			assertTrue(evidenceWithIDs.contains("red" + i));
		}

		// save content to a temp file
		File tempFile = File.createTempFile(getClass().getSimpleName(), ".evidence.out.txt");
		try (FileWriter writer = new FileWriter(tempFile)) {
			writer.write(evidenceWithIDs);
		}

		// make sure IdAwareCSVMultiEvidenceIO can read the output
		IdAwareCSVMultiEvidenceIO io = IdAwareCSVMultiEvidenceIO.getInstance();
		io.loadEvidences(tempFile, net);
		List<Map<String, String>> loadedEvidence = io.getLastEvidenceRead(net);
		assertEquals(totalMEO + totalBlue + totalRed, loadedEvidence.size());

		// make sure all evidence represents 6 columns
		// (ID, class, and 4 attributes)
		for (Map<String, String> map : loadedEvidence) {
			assertEquals(map.toString(), 6, map.size());
		}

		// make sure the temp file is deleted
		Files.delete(tempFile.toPath());

	}

}
