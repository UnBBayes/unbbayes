package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Ignore;
import org.junit.Test;

/**
 * 
 * Performs a test that runs a Naive Bayes model to estimate the most likely
 * individuals and saves an OWL file declaring such individuals.
 * 
 * @author cardialfly
 */
public class NaiveBayesHypothesisManagementTest {

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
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
	 * 
	 * @throws Exception
	 */
	@Test
	public final void testGenerateInstances() throws Exception {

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
	 * <h1>Naive-Bayes hypothesis management to keep the N most likely individuals
	 * in an OWL file:</h1>
	 * <p>
	 * The program under test reads a tab/whitespace separated data file that
	 * represents findings. This file has the names of nodes (features) of the naive
	 * Bayes model (a classic BN model stored in the supported formats like: .net,
	 * .xml, .dne, .gzip, etc.) in the 1st row, and the data/evidence in the other
	 * rows. The 1st column indicate the instance/case ID. For example:
	 * </p>
	 * 
	 * <pre>
	 * ID	attrib1	attrib2	attrib3	attrib4
	 * obj1	state1	true	state2	false
	 * obj2	state2	false	state1	true
	 * obj3	state4	false	state3	false
	 * </pre>
	 * <p>
	 * The rows in the above file will be read individually as evidence to the
	 * naiveBayes model and the probability of the non-evidence node (it's usually
	 * the target/root node) will be considered in the next step.
	 * </p>
	 * <p>
	 * This will also also read a separate OWL file and filter out the N
	 * (user-specified number) top most probable individuals represented with the
	 * IDs in the above tab/whitespace separated file. In other words, the
	 * naive-bayes classifier will classify an ID with a give likelihood, and the
	 * instances whose identifiers do not match with the N likely IDs will be
	 * removed from the given OWL file. A new filtered OWL file will be generated as
	 * a consequence.
	 * </p>
	 * 
	 * @see NaiveBayesHypothesisManagement
	 */
	@Test
	@Ignore
	public final void test() throws Exception {

		String pathNaiveBayes = null;
		String pathEvidenceData = null;
		String pathOntologyToFilter = null;

		File outputFile = File.createTempFile("NaiveBayesHypothesisManagement", ".output.owl");
		outputFile.delete();

		NaiveBayesHypothesisManagement hm = NaiveBayesHypothesisManagement.getInstance(pathNaiveBayes, pathEvidenceData,
				pathOntologyToFilter, outputFile.getAbsolutePath(), // path to store output
				1, // state to read from naive bayes
				10, // top 10 instances will be retained
				".*", // 1st OWL class found.
				0.0f // threshold: will consider probabilities above this threshold
		);

		ExecutorService executor = Executors.newSingleThreadExecutor();
		Future<Boolean> future = executor.submit(hm, true);

		assertTrue(future.get());

		fail("Not yet implemented");
	}

}
