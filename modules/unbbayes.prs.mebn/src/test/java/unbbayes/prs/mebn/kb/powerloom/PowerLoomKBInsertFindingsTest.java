package unbbayes.prs.mebn.kb.powerloom;

import java.io.File;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;

import junit.framework.TestCase;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.KnowledgeBase;

/**
 * Test unit to insert evidence programmatically.
 * 
 * @author cardialfly
 */
public class PowerLoomKBInsertFindingsTest extends TestCase {

	/**
	 * @param arg0
	 */
	public PowerLoomKBInsertFindingsTest(String arg0) {
		super(arg0);
	}

	/**
	 * Test case that inserts entity instances and findings to the
	 * PowerLoomKBInsertFindingsTest.ubf/owl via UnBBayes-MEBN API. This model has 2
	 * object entities [EX1, EX2] and one MFrag [DMFrag1]. The MFrag has two
	 * resident nodes: the parent node RX1(OX1), and the child node RX2(OX2). The
	 * ordinary variable OX1 isA EX1, and OX2 isA EX2.
	 * 
	 * @throws Exception
	 */
	public void testMEBNAPI() throws Exception {

		// load the MEBN model
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance()
				.load(new File(getClass().getResource("/PowerLoomKBInsertFindingsTest.ubf").toURI()));
		assertNotNull(mebn);

		// instantiate and initialize set up the knowledge base
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		assertNotNull(kb);
		kb.createGenerativeKnowledgeBase(mebn);

		// Create an instance of EX1
		ObjectEntityInstance ex1Inst1 = mebn.getObjectEntityContainer().getObjectEntityByName("EX1")
				.addInstance("ex1Inst1");
		assertNotNull(ex1Inst1);
		mebn.getObjectEntityContainer().addEntityInstance(ex1Inst1);

		// create two instances of EX2
		ObjectEntityInstance ex2Inst1 = mebn.getObjectEntityContainer().getObjectEntityByName("EX2")
				.addInstance("ex2Inst1");
		assertNotNull(ex2Inst1);
		mebn.getObjectEntityContainer().addEntityInstance(ex2Inst1);

		ObjectEntityInstance ex2Inst2 = mebn.getObjectEntityContainer().getObjectEntityByName("EX2")
				.addInstance("ex2Inst2");
		assertNotNull(ex2Inst2);
		mebn.getObjectEntityContainer().addEntityInstance(ex2Inst2);

		// insert the instances to the knowledge base
		kb.insertEntityInstance(ex1Inst1);
		kb.insertEntityInstance(ex2Inst1);
		kb.insertEntityInstance(ex2Inst2);

		// Insert the finding RX2(ex2Inst1) = true.
		kb.insertRandomVariableFinding(new RandomVariableFinding(
				// the node to add finding: RX2
				mebn.getDomainResidentNode("RX2"),
				// arguments: array containing only the literal "ex2Inst1"
				Collections.singletonList(ex2Inst1).toArray(new ObjectEntityInstance[1]),
				// the value of the finding = true
				mebn.getBooleanStatesEntityContainer().getTrueStateEntity(),
				// the MTheory we're considering
				mebn));

		// Also insert the finding RX2(ex2Inst2) = false.
		kb.insertRandomVariableFinding(new RandomVariableFinding(
				// the node to add finding: RX2
				mebn.getDomainResidentNode("RX2"),
				// arguments: array containing only the literal "ex2Inst2"
				Collections.singletonList(ex2Inst2).toArray(new ObjectEntityInstance[1]),
				// the value of the finding = false
				mebn.getBooleanStatesEntityContainer().getFalseStateEntity(),
				// the MTheory we're considering
				mebn));

		// save the findings to a file (temporary)
		File findingsFile = File.createTempFile("PowerLoomKBInsertFindingsTest_testMEBNAPI", ".plm");
		findingsFile.deleteOnExit();
		kb.saveFindings(mebn, findingsFile);
		assertTrue(findingsFile.exists());
		assertTrue(findingsFile.length() > 0);

		// open the saved PLM file as a text
//		String findingsFileContent = Files.readString(findingsFile.toPath());
		String findingsFileContent = new String(Files.readAllBytes(findingsFile.toPath()));
		assertNotNull(findingsFileContent);
		assertFalse(findingsFileContent.trim().isEmpty());

		// check its content

		// make everything uppercase (so that tests are case insensitive)
		findingsFileContent = findingsFileContent.toUpperCase();

		// ensure the entity instances were included
		assertTrue(findingsFileContent.contains("(ASSERT (EX1_LABEL EX1INST1))"));
		assertTrue(findingsFileContent.contains("(ASSERT (EX2_LABEL EX2INST1))"));
		assertTrue(findingsFileContent.contains("(ASSERT (EX2_LABEL EX2INST2))"));

		// ensure the findings were included
		assertTrue(findingsFileContent.contains("(ASSERT (RX2 EX2INST1))"));
		assertTrue(findingsFileContent.contains("(ASSERT (NOT (RX2 EX2INST2)))"));

		Files.delete(findingsFile.toPath());
	}

	/**
	 * Performs the same test of {@link #testMEBNAPI()}, but findings will be stored
	 * directly as text files in KIF format instead of using the UnBBayes-MEBN API.
	 * 
	 * The output format is:
	 * 
	 * <pre>
	 * (CL:IN-PACKAGE "STELLA")
	 * (DEFMODULE "/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1" :CASE-SENSITIVE? FALSE)
	 * (IN-MODULE "/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1")
	 * (IN-DIALECT :KIF)
	 * 
	 * (ASSERT (EX1_LABEL EX1INST1))
	 * (ASSERT (EX2_LABEL EX2INST1))
	 * (ASSERT (EX2_LABEL EX2INST2))
	 * (ASSERT (RX2 EX2INST1))
	 * (ASSERT (not (RX2 EX2INST2)))
	 * </pre>
	 * 
	 * @throws Exception
	 */
	public void testKIF() throws Exception {

		// save the findings as a text file in KIF syntax
		File findingsFile = File.createTempFile("PowerLoomKBInsertFindingsTest_testKIF", ".plm");
		try (PrintWriter writer = new PrintWriter(findingsFile)) {
			/**
			 * Append a default header:
			 * 
			 * <pre>
			 * (CL:IN-PACKAGE "STELLA")
			 * (DEFMODULE "/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1" :CASE-SENSITIVE? FALSE)
			 * (IN-MODULE "/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1")
			 * (IN-DIALECT :KIF)
			 * </pre>
			 */
			writer.println("(CL:IN-PACKAGE \"STELLA\")\n"
					+ "(DEFMODULE \"/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1\" :CASE-SENSITIVE? FALSE)\n"
					+ "(IN-MODULE \"/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1\")\n"
					+ "(IN-DIALECT :KIF)");

			// create entity instances
			// 1 instance of EX1
			writer.println("(ASSERT (EX1_LABEL EX1INST1))");
			// 2 instances of EX2
			writer.println("(ASSERT (EX2_LABEL EX2INST1))");
			writer.println("(ASSERT (EX2_LABEL EX2INST2))");

			// insert the findings
			// RX2(EX2INST1) = TRUE
			writer.println("(ASSERT (RX2 EX2INST1))");
			// RX2(EX2INST2) = FALSE
			writer.println("(ASSERT (not (RX2 EX2INST2)))");
		}
		assertTrue(findingsFile.exists());
		assertTrue(findingsFile.length() > 0);

		// make sure this text file can be loaded in UnBBayes-MEBN

		// load the MEBN model
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance()
				.load(new File(getClass().getResource("/PowerLoomKBInsertFindingsTest.ubf").toURI()));
		assertNotNull(mebn);

		// instantiate and initialize set up the knowledge base
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		assertNotNull(kb);
		kb.createGenerativeKnowledgeBase(mebn);

		// load the findings
		kb.loadModule(findingsFile, true);

		// make sure the instances were loaded
		List<String> instances = kb.getEntityByType("EX1_label");
		assertNotNull(instances);
		assertEquals(1, instances.size());

		instances = kb.getEntityByType("EX2_label");
		assertNotNull(instances);
		assertEquals(2, instances.size());

		// make sure the findings were loaded
		ResidentNode rx2 = mebn.getDomainResidentNode("RX2");
		kb.fillFindings(rx2);
		List<RandomVariableFinding> findingsRX2 = rx2.getRandomVariableFindingList();
		assertNotNull(findingsRX2);
		assertEquals(2, findingsRX2.size());

		Files.delete(findingsFile.toPath());
	}

}
