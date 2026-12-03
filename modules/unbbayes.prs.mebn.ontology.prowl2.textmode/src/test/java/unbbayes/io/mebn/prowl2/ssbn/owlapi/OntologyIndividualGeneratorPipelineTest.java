package unbbayes.io.mebn.prowl2.ssbn.owlapi;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.Random;
import java.util.concurrent.Executors;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.Debug;

/**
 * Basic tests for {@link OntologyIndividualGeneratorPipeline}
 * 
 * @author smats
 *
 */
public class OntologyIndividualGeneratorPipelineTest {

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
	 * {@link unbbayes.io.mebn.prowl2.ssbn.owlapi.OntologyIndividualGeneratorPipeline#call()}.
	 */
	@Test
	public final void testCall() throws Exception {

		int totalMEO = 10;
		int totalBlue = 50;
		int totalRed = 50;

		// load network to test: naive Bayes model (1 "Root" and 4 leaves "A1"-"A4")
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(new File(getClass().getResource("/NaiveBayes.net").toURI()));

		// the object to test
		OntologyIndividualGeneratorPipeline pipe = OntologyIndividualGeneratorPipeline.getInstance(
				// pipeline of 2 instance generators
				SimpleTurtleIndividualGenerator.getInstance(),
				RandomEvidenceCSVGenerator.getInstance(net, new Random(System.currentTimeMillis())));

		// set specification
		pipe.setInputSpecification(new ByteArrayInputStream(String.join("\n",
				// generate MEO_Defender (without specifying name prefix)
				"MEO_Defender," + totalMEO + ",",
				// generate BLUEFOR (prefix = blue)
				"BLUEFOR," + totalBlue + ",blue",
				// generate REDFOR (prefix = red)
				"REDFOR," + totalRed + ",red").getBytes()));

		// run the pipeline
		String output = Executors.newSingleThreadExecutor().submit(pipe).get();
		assertNotNull(output);
		assertFalse(output.trim().isEmpty());

		// The output should match with the one expected for the last generator.
		assertTrue(output.startsWith("ID	CLASS	A1	A2	A3	A4\n"));
		assertTrue(output.contains("	MEO_Defender	"));
		assertTrue(output.contains("	BLUEFOR	"));
		assertTrue(output.contains("	REDFOR	"));
		for (int i = 1; i <= totalMEO; i++) {
			assertTrue(output.contains("MEO_Defender_" + i));
		}
		for (int i = 1; i <= totalBlue; i++) {
			assertTrue(output.contains("blue" + i));
		}
		for (int i = 1; i <= totalRed; i++) {
			assertTrue(output.contains("red" + i));
		}

	}

}
