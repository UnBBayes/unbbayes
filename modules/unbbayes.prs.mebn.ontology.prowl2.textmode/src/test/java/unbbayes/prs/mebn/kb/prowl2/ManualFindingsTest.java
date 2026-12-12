package unbbayes.prs.mebn.kb.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.util.List;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.util.Debug;

/**
 * Test case that manually inserts entity instances and findings to the MTheory
 * in 'ManualFindingsTest.ubf/owl' via turtle text. This model has 2 object
 * entities [EX1, EX2] and one MFrag [DMFrag1]. The MFrag has two resident
 * nodes: the parent node RX1(OX1), and the child node RX2(OX2). The ordinary
 * variable OX1 isA EX1, and OX2 isA EX2.
 */
public class ManualFindingsTest {

	private static boolean debugMode;
	private KnowledgeBase knowledgeBase;
	private MultiEntityBayesianNetwork mebn;
	private File tBoxFile;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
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

		tBoxFile = new File(getClass().getResource("/ManualFindingsTest.ubf").toURI());

		mebn = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(tBoxFile);
		assertNotNull(mebn);

		knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn, null);
		assertNotNull(knowledgeBase);
		knowledgeBase.createGenerativeKnowledgeBase(mebn);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Create a text file (turtle syntax) representing the findings:
	 * 
	 * <pre>
	 * <code>
	 * {@code
	 * &#64;prefix : <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest-abox.owl#> .
	 * &#64;prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
	 * &#64;prefix test: <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest.owl#> .
	 * &#64;base <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest-abox.owl#> .
	 * <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest-abox.owl> rdf:type owl:Ontology ;
	 * 		owl:imports <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest.owl> .
	 * 
	 * :EX1INST1 rdf:type test:EX1 .
	 * :EX2INST1 rdf:type test:EX2 .
	 * :EX2INST2 rdf:type test:EX2 .
	 * :EX2INST1 test:RX2 "true"^^xsd:boolean .
	 * :EX2INST2 test:RX2 "false"^^xsd:boolean .
	 * }
	 * </code>
	 * </pre>
	 */
	@Test
	public void test() throws Exception {

		// Save the findings as a text file in KIF syntax.
		// Use the same folder so that IRI mappings can be resolved automatically
		// (references to ontologies in the same (sub)directory
		// are automatically resolved)
		File findingsFile = File.createTempFile("ManualFindingsTest", ".owl", tBoxFile.getParentFile());
		try (PrintWriter writer = new PrintWriter(findingsFile)) {

			// Append the header (prefixes, OntologyIRI, owl:import,...):

			// Add default prefix to refer to RDF resources
			writer.println("@prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .");

			// The A-Box (the new ontology you are creating now, to store the findings)
			writer.println("@prefix : <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest-abox.owl#> .");
			writer.println("@base <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest-abox.owl> .");

			// The T-Box PR-OWL2 ontology (the one containing the MTheory)
			writer.println("@prefix tbox: <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest.owl#> .");

			// Indicate that the A-Box imports the T-Box ontology
			// => This is mandatory so that OWL properties are not misinterpreted as
			// annotation properties.
			writer.println(
					"<http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest-abox.owl> rdf:type owl:Ontology ;");
			writer.println("    owl:imports <http://www.pr-owl.org/ontologies/2024/12/ManualFindingsTest.owl> .");

			// End of header...
			// Declaring the body now...

			// Create entity instances...
			// 1 instance of EX1
			writer.println(":EX1INST1 rdf:type tbox:EX1 .");
			// 2 instances of EX2
			writer.println(":EX2INST1 rdf:type tbox:EX2 .");
			writer.println(":EX2INST2 rdf:type tbox:EX2 .");

			// Insert the findings...
			// RX2(EX2INST1) = TRUE
			writer.println(":EX2INST1 tbox:RX2 \"true\"^^xsd:boolean .");
			// RX2(EX2INST2) = FALSE
			writer.println(":EX2INST2 tbox:RX2 \"false\"^^xsd:boolean .");
		}
		assertTrue(findingsFile.exists());
		assertTrue(findingsFile.length() > 0);

		// make sure this text file can be loaded in UnBBayes-MEBN

		// load the findings
		knowledgeBase.loadModule(findingsFile, true);

		// make sure the instances were loaded
		List<String> instances = knowledgeBase
				.getEntityByType(mebn.getObjectEntityContainer().getObjectEntityByName("EX1").getType().getName());
		assertNotNull(instances);
		assertEquals(1, instances.size());

		instances = knowledgeBase
				.getEntityByType(mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getType().getName());
		assertNotNull(instances);
		assertEquals(2, instances.size());

		// make sure the two findings were loaded
		ResidentNode rx2 = mebn.getDomainResidentNode("RX2");
		knowledgeBase.fillFindings(rx2); // ensure findings were filled
		List<RandomVariableFinding> findingsRX2 = rx2.getRandomVariableFindingList();
		assertNotNull(findingsRX2);
		assertEquals(2, findingsRX2.size());

		// Delete the findings file
		Files.delete(findingsFile.toPath());
	}

}
