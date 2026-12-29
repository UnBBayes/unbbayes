package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.parameters.Imports;
import org.semanticweb.owlapi.reasoner.NodeSet;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.io.mebn.prowl2.ssbn.owlapi.SimpleTurtleIndividualGenerator;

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
	 * A miscellaneous test for
	 * {@link NaiveBayesHypothesisManagement#generateClassNameToIDRanking(Map, Map, float, int)},
	 * which generates a ranking of IDs by marginal probabilities, separated by
	 * Class name, with a limit on the number of IDs in the ranking.
	 * 
	 * @throws Exception
	 */
	@Test
	public final void testRankingStreamCollector() throws Exception {

		float probThreshold = .5f;
		int limit = 3;

		Map<String, Float> idToProbMap = new HashMap<>();
		Map<String, String> idToClassNameMap = new HashMap<>();

		// 3 IDs of ClassA
		idToProbMap.put("A1", 0.3f); // below threshold
		idToProbMap.put("A2", 0.5f); // equal to threshold
		idToProbMap.put("A3", 0.9f); // above threshold
		idToClassNameMap.put("A1", "ClassA");
		idToClassNameMap.put("A2", "ClassA");
		idToClassNameMap.put("A3", "ClassA");

		// 3 IDs of ClassB
		idToProbMap.put("B1", 0.8f); // above threshold
		idToProbMap.put("B2", 0.4f); // below threshold
		idToProbMap.put("B3", 0.1f); // below threshold
		idToClassNameMap.put("B1", "ClassB");
		idToClassNameMap.put("B2", "ClassB");
		idToClassNameMap.put("B3", "ClassB");

		// 4 IDs of ClassC
		// The one with lowest probability will be discarded due to limit.
		idToProbMap.put("C1", 0.9f); // above threshold
		idToProbMap.put("C2", 0.8f); // above threshold
		idToProbMap.put("C3", 0.7f); // above threshold
		idToProbMap.put("C4", 0.6f); // above threshold (but will be discarded due to limit)
		idToClassNameMap.put("C1", "ClassC");
		idToClassNameMap.put("C2", "ClassC");
		idToClassNameMap.put("C3", "ClassC");
		idToClassNameMap.put("C4", "ClassC");

		// 3 IDs of "Ignored"
		// All these individuals shall be ignored by the class name regex.
		idToProbMap.put("Null1", 0.9f); // above threshold
		idToProbMap.put("Null2", 0.99f); // above threshold
		idToProbMap.put("Null3", 0.999f); // above threshold
		idToClassNameMap.put("Null1", "Ignored");
		idToClassNameMap.put("Null2", "Ignored");
		idToClassNameMap.put("Null3", "Ignored");

		// Instantiate NaiveBayesHypothesisManagement and invoke the method to test.
		Map<String, List<String>> ranking = NaiveBayesHypothesisManagement.getInstance(
				// the argument can be anything,
				// because we'll just invoke generateClassNameToIDRanking
				// which does not use any of these arguments.
				null, null)
				// Invoke the method to test.
				.generateClassNameToIDRanking(idToProbMap, idToClassNameMap,
						// Only consider class names: "ClassX"
						"Class.{1}", probThreshold, limit);
		// Total of 3 classes
		assertEquals(3, ranking.size());

		// 2 IDs of ClassA above threshold
		assertEquals(2, ranking.get("ClassA").size());
		// Ranking: [A3, A2]
		assertEquals("A3", ranking.get("ClassA").get(0));
		assertEquals("A2", ranking.get("ClassA").get(1));

		// 1 ID of ClassB above threshold
		assertEquals(1, ranking.get("ClassB").size());
		// Ranking: [B1]
		assertEquals("B1", ranking.get("ClassB").get(0));

		// 3 IDs of ClassC above threshold and below limit
		assertEquals(3, ranking.get("ClassC").size());
		// Ranking: [C1, C2, C3]
		assertEquals("C1", ranking.get("ClassC").get(0));
		assertEquals("C2", ranking.get("ClassC").get(1));
		assertEquals("C3", ranking.get("ClassC").get(2));

		// Re-run the experiment with a null regex filter

		// Instantiate NaiveBayesHypothesisManagement and invoke the method to test.
		ranking = NaiveBayesHypothesisManagement.getInstance(
				// the argument can be anything,
				// because we'll just invoke generateClassNameToIDRanking
				// which does not use any of these arguments.
				null, null)
				// Invoke the method to test.
				.generateClassNameToIDRanking(idToProbMap, idToClassNameMap,
						// No filtering by class name...
						null, probThreshold, limit);

		// Total of 4 classes
		assertEquals(4, ranking.size());

		// 2 IDs of ClassA above threshold
		assertEquals(2, ranking.get("ClassA").size());

		// 1 ID of ClassB above threshold
		assertEquals(1, ranking.get("ClassB").size());

		// 3 IDs of ClassC above threshold and below limit
		assertEquals(3, ranking.get("ClassC").size());

		// 3 IDs of "Ignored" class
		assertEquals(3, ranking.get("Ignored").size());
		// Ranking: [Null3, Null2, Null1]
		assertEquals("Null3", ranking.get("Ignored").get(0));
		assertEquals("Null2", ranking.get("Ignored").get(1));
		assertEquals("Null1", ranking.get("Ignored").get(2));

		// Re-run the experiment with an empty regex filter

		// Instantiate NaiveBayesHypothesisManagement and invoke the method to test.
		ranking = NaiveBayesHypothesisManagement.getInstance(
				// the argument can be anything,
				// because we'll just invoke generateClassNameToIDRanking
				// which does not use any of these arguments.
				null, null)
				// Invoke the method to test.
				.generateClassNameToIDRanking(idToProbMap, idToClassNameMap,
						// Empty regex...
						"", probThreshold, limit);

		// Total of 4 classes
		assertEquals(4, ranking.size());

		// 3 IDs of "Ignored" class
		assertEquals(3, ranking.get("Ignored").size());
		// Ranking: [Null3, Null2, Null1]
		assertEquals("Null3", ranking.get("Ignored").get(0));
		assertEquals("Null2", ranking.get("Ignored").get(1));
		assertEquals("Null1", ranking.get("Ignored").get(2));

	}

	/**
	 * Test method for
	 * {@link NaiveBayesHypothesisManagement#removeIndividuals(org.semanticweb.owlapi.model.OWLOntology, java.util.Set)}
	 * and
	 * {@link NaiveBayesHypothesisManagement#saveOntology(org.semanticweb.owlapi.model.OWLOntology, String)}
	 * 
	 * @throws Exception
	 * 
	 * @see {@link SimpleTurtleIndividualGenerator}
	 */
	@Test
	public final void testRemoveIndividualsNotInRanking() throws Exception {

		// Save the auto-generated ontology to a temporary file.
		File tempOntology = generateTempOntology();

		// Also prepare a temporary file to save the final outcome.
		File tempOutput = File.createTempFile(getClass().getSimpleName(),
				".testRemoveIndividualsNotInRanking.output.owl");

		// Instantiate the object to test.
		// Probably, the arguments won't be used in this test,
		// but let's fill them with consistent values anyway...
		NaiveBayesHypothesisManagement manager = NaiveBayesHypothesisManagement.getInstance(
				// The Naive Bayes model to be used to filter the individuals.
				getClass().getResource("/NaiveBayes.net").getPath(),
				// The path to the ontology to filter.
				tempOntology.getPath(),
				// Where to save the results
				tempOutput.getPath(),
				// Read state 1 (true)
				1,
				// Only consider the top N instances...
				10,
				// Do not use a regex to restrict the class names to consider
				null,
				// Only consider instances with this minimum likelihood
				0.1f);

		// Load the ontology from temp file.
		OWLOntology ontology = manager.getOWLOntology(tempOntology.getPath());
		assertEquals(2062, ontology.individualsInSignature(Imports.INCLUDED).count());
		assertEquals(8, ontology.classesInSignature(Imports.INCLUDED).count());

		// Manually generate a map of ranking
		Map<String, List<String>> ranking = new HashMap<>();
		// 1 GEO asset out of 1
		List<String> individuals = Collections.singletonList("GEO_Asset_1");
		ranking.put("GEO", individuals);
		// 5 MEO assets out of 5
		individuals = Arrays.asList("MEO_Asset_1", "MEO_Asset_2", "MEO_Asset_3", "MEO_Asset_4", "MEO_Asset_5");
		ranking.put("MEO", individuals);
		// 5 NEO assets out of 500
		individuals = Arrays.asList("NEO_Asset_500", "NEO_Asset_22", "NEO_Asset_499", "NEO_Asset_333", "NEO_Asset_1");
		ranking.put("NEO", individuals);
		// 5 GEO defenders out of 5
		individuals = Arrays.asList("GEO_Defender_5", "GEO_Defender_4", "GEO_Defender_3", "GEO_Defender_2",
				"GEO_Defender_1");
		ranking.put("GEO_Defender", individuals);
		// 5 MEO defenders out of 50
		individuals = Arrays.asList("MEO_Defender_5", "MEO_Defender_20", "MEO_Defender_1", "MEO_Defender_49",
				"MEO_Defender_50");
		ranking.put("MEO_Defender", individuals);
		// 5 NEO defenders out of 500
		individuals = Arrays.asList("NEO_Defender_5", "NEO_Defender_500", "NEO_Defender_55", "NEO_Defender_11",
				"NEO_Defender_111");
		ranking.put("NEO_Defender", individuals);
		// 1 ground base observatory out of 1
		individuals = Collections.singletonList("ground1");
		ranking.put("GroundBasedObservatory", individuals);
		// 5 enemy satellites out of 1000
		individuals = Arrays.asList("red999", "red2", "red1000", "red1", "red500");
		ranking.put("REDFOR", individuals);

		// Remove the individuals from ontology
		manager.removeIndividuals(ontology, ontology.individualsInSignature().map(ind -> ind.getIRI().getFragment())
				.filter(id -> ranking.values().stream().noneMatch(ids -> ids.contains(id))).collect(Collectors.toSet()));

		// Save the ontology as a new temp file
		manager.saveOntology(ontology, tempOutput.getPath());

		// Reload the output ontology
		ontology = manager.getOWLOntology(tempOutput.getPath());
		// The number of classes should remain
		assertEquals(8, ontology.classesInSignature(Imports.INCLUDED).count());
		// The number of individuals should be smaller.
		assertEquals(32, ontology.individualsInSignature(Imports.INCLUDED).count());

		// Make sure we can delete the temporary files
		// (i.e. resources should be released).
		Files.delete(tempOutput.toPath());
		Files.delete(tempOntology.toPath());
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
	public final void test() throws Exception {

		// Auto-generate temporary ontology file.
		File tempOntology = generateTempOntology();
		tempOntology.deleteOnExit();

		File outputFile = File.createTempFile(getClass().getSimpleName(), ".test.output.owl");
		// testRemoveIndividualsNotInRanking ran fine with existing file.
		// Check if we can run with non-existing file as well...
		outputFile.delete();
		Files.deleteIfExists(outputFile.toPath());
		assertFalse(outputFile.exists());

		NaiveBayesHypothesisManagement manager = NaiveBayesHypothesisManagement.getInstance(
				// Naive Bayes model to use for the filtering.
				getClass().getResource("/NaiveBayes.net").getPath(),
				// Path to ontology to filter.
				tempOntology.getPath(),
				// path to store output
				outputFile.getAbsolutePath(),
				// state to read from Naive bayes (1 := true)
				1,
				// top 10 instances will be retained.
				10,
				// Match any OWL class names
				".*",
				// threshold: will consider probabilities above this threshold
				0.5f);

		// Make sure we can run via executors.
		ExecutorService executor = Executors.newSingleThreadExecutor();
		Future<Boolean> future = executor.submit(manager, true);

		// Wait until it finishes.
		assertTrue(future.get());

		// Make sure we can delete the input ontology at this point
		// (i.e., resource/access is released).
		Files.delete(tempOntology.toPath());

		// Make sure it wrote something to output.
		assertTrue(outputFile.exists());

		// Make sure we can read the output as an ontology
		OWLOntology ontology = manager.getOWLOntology(outputFile.getPath());
		long numIndividuals = ontology.individualsInSignature().count();
		assertTrue("Number of individuals = " + numIndividuals, numIndividuals > 0);
		long numClasses = ontology.classesInSignature().count();
		assertTrue("Number of OWL classes = " + numClasses, numClasses > 0);

		// Use a reasoner to check the number of individuals per class
		OWLReasoner reasoner = manager.getReasonerFactory().createReasoner(ontology);
		NodeSet<OWLClass> subClasses = reasoner
				.getSubClasses(ontology.getOWLOntologyManager().getOWLDataFactory().getOWLThing(), false);

		assertEquals(numClasses, subClasses.entities()
				// ignore owl:Nothing
				.filter(c -> !c.isBottomEntity()).count());
		for (OWLClass owlClass : subClasses.entities().filter(c -> !c.isBottomEntity()).collect(Collectors.toSet())) {
			NodeSet<OWLNamedIndividual> instances = reasoner.getInstances(owlClass, false);
			long count = instances.entities().count();
			assertTrue("Class: " + owlClass + ", num instances = " + count, count <= 10);
		}

		// Make sure we can delete the temporary files
		// (i.e. resource/access should be released).
		Files.delete(outputFile.toPath());
	}

	private File generateTempOntology() throws Exception {

		// Object to auto-generate ontology with individuals.
		SimpleTurtleIndividualGenerator generator = SimpleTurtleIndividualGenerator.getInstance();

		// Configuration to generate:
		generator.setSpecification(String.join("\n",
				// 1 GEO asset to defend
				"GEO,1,GEO_Asset_",
				// 5 MEO assets to defend
				"MEO,5,MEO_Asset_",
				// 500 NEO assets to defend
				"NEO,500,NEO_Asset_",
				// 5 GEO defenders
				"GEO_Defender,5,",
				// 50 MEO defenders
				"MEO_Defender,50,",
				// 500 NEO defenders
				"NEO_Defender,500,",
				// 1 ground base observatory
				"GroundBasedObservatory,1,ground",
				// 1000 enemy satellites
				"REDFOR,1000,red"));

		// Save the auto-generated ontology to a temporary file.
		File tempOntology = File.createTempFile(getClass().getSimpleName(),
				".testRemoveIndividualsNotInRanking.ttl.owl");
		try (FileWriter writer = new FileWriter(tempOntology)) {
			// Generate the turtle ontology and save
			writer.write(generator.call());
		}

		return tempOntology;
	}

}
