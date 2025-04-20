package unbbayes.io.mebn.prowl2.ssbn.owlapi;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.util.Debug;

/**
 * Test unit for {@link SimpleTurtleIndividualGenerator}
 * 
 * @author cardialfly
 *
 */
public class SimpleTurtleIndividualGeneratorTest {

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
	 * Simple smoke test.
	 * 
	 * @throws Exception
	 */
	@Test
	public final void test() throws Exception {

		// the process to test
		SimpleTurtleIndividualGenerator generator = SimpleTurtleIndividualGenerator.getInstance();

		// set specification
		generator.setSpecification(String.join("\n",
				// generate 1 MEO_Defender (without specifying name prefix)
				"MEO_Defender,1,",
				// generate 2 BLUEFOR (prefix = blue)
				"BLUEFOR,2,blue",
				// generate 2 REDFOR (prefix = red)
				"REDFOR,2,red"));

		// start the callable object
		Future<String> future = Executors.newSingleThreadExecutor().submit(generator);

		// Wait until it finishes execution.
		String turtle = future.get();

		// it should have generated the desired turtle format
		assertNotNull(turtle);
		assertFalse(turtle.trim().isEmpty());
		assertTrue(turtle.contains(":MEO_Defender_1 rdf:type owl:NamedIndividual , :MEO_Defender ."));
		assertTrue(turtle.contains(":blue1 rdf:type owl:NamedIndividual , :BLUEFOR ."));
		assertTrue(turtle.contains(":blue2 rdf:type owl:NamedIndividual , :BLUEFOR ."));
		assertTrue(turtle.contains(":red1 rdf:type owl:NamedIndividual , :REDFOR ."));
		assertTrue(turtle.contains(":red2 rdf:type owl:NamedIndividual , :REDFOR ."));

	}

	/**
	 * Test method for
	 * {@link unbbayes.io.mebn.prowl2.ssbn.owlapi.SimpleTurtleIndividualGenerator#call()}
	 * for higher number of individuals.
	 */
	@Test
	public void testCall() throws Exception {

		int numInstances = 1000;

		// the process to test
		SimpleTurtleIndividualGenerator generator = SimpleTurtleIndividualGenerator.getInstance();

		// set specification
		generator.setSpecification(String.join("\n",
				// generate 500 BLUEFOR (prefix = blue)
				"BLUEFOR," + numInstances + ",blue",
				// generate 500 REDFOR (prefix = red)
				"REDFOR," + numInstances + ",red"));

		// start the callable object
		Future<String> future = Executors.newSingleThreadExecutor().submit(generator);

		// Wait until it finishes execution.
		String turtle = future.get();

		// write to a temp file
		File out = File.createTempFile(this.getClass().getName(), ".ttl");
		out.deleteOnExit();
		try (BufferedWriter writer = new BufferedWriter(new FileWriter(out))) {
			writer.write(turtle);
		}
		assertTrue(out.getAbsolutePath(), out.length() > 0);
		turtle = null;

		// read again
		turtle = new String(Files.readAllBytes(out.toPath()));

		// it should have read the desired turtle format
		assertNotNull(turtle);
		assertFalse(turtle.trim().isEmpty());

		for (int i = 1; i <= numInstances; i++) {
			assertTrue("i = " + i, turtle.contains(":blue1 rdf:type owl:NamedIndividual , :BLUEFOR ."));
			assertTrue("i = " + i, turtle.contains(":red1 rdf:type owl:NamedIndividual , :REDFOR ."));
		}

		Files.deleteIfExists(out.toPath());
	}

}
