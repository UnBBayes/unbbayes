package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.Debug;

/**
 * Unit test for {@link IdAwareCSVMultiEvidenceIO}
 * 
 * @author cardialfly
 *
 */
public class IdAwareCSVMultiEvidenceIOTest {

	private static boolean debugMode;

	/**
	 * Enable debug mode
	 * 
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		// backup original config
		debugMode = Debug.isDebugMode();
		// enable debug mode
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
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Converts a positive integer number to its binary format.
	 * 
	 * @param number : positive integer to convert to binary.
	 * @param size   : size of the array to return
	 * @return Array containing 0 or 1. The value at index 0 is the most significant
	 *         position.
	 */
	private byte[] getBinary(int number, int size) {

		// number should be positive
		if (number < 0) {
			throw new NumberFormatException("Negative integers are not supported.");
		}
		if (size < 0 || size > 32) {
			throw new ArrayIndexOutOfBoundsException("Integer of size '" + size + "' is not supported.");
		}

		// Creating and assigning binary array size
		byte[] binary = new byte[size];

		// Fill binary array.
		// Index 0 is the most significant bit,
		// so fill backwards (from last index to 0).
		for (int index = size - 1; index >= 0; index--) {
			binary[index] = (byte) (number % 2);
			number /= 2;
		}

		return binary;
	}

	/**
	 * Test method for
	 * {@link unbbayes.io.IdAwareCSVMultiEvidenceIO#loadEvidences(java.io.File, unbbayes.prs.Graph)}.
	 * An evidence file with following content will be used for the test:
	 * 
	 * <pre>
	 * ID	A1	A2	A3	A4
	 * 0	false	false	false	false
	 * 1	false	false	false	true
	 * 2	false	false	true	false
	 * 3	false	false	true	true
	 * 4	false	true	false	false
	 * 5	false	true	false	true
	 * 6	false	true	true	false
	 * 7	false	true	true	true
	 * 8	true	false	false	false
	 * 9	true	false	false	true
	 * 10	true	false	true	false
	 * 11	true	false	true	true
	 * 12	true	true	false	false
	 * 13	true	true	false	true
	 * 14	true	true	true	false
	 * 15	true	true	true	true
	 * </pre>
	 * 
	 * A Naive Bayes model with 1 root ("Root") and 4 leaves ("A1", "A2", "A3",
	 * "A4") will be loaded.
	 */
	@Test
	public final void testLoadEvidences() throws Exception {

		// The object to test
		IdAwareCSVMultiEvidenceIO io = IdAwareCSVMultiEvidenceIO.getInstance();

		// Load the naive Bayes model (1 "Root" and 4 leaves "A1"-"A4")
		File netFile = new File(getClass().getResource("/NaiveBayes.net").toURI());
		assertTrue(netFile.exists());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(netFile);
		assertNotNull(net);
		assertEquals(5, net.getNodeCount());

		// Load the evidence data file
		File evidenceFile = new File(getClass().getResource("/IdAwareCSVMultiEvidenceIOTest.txt").toURI());
		assertTrue(netFile.exists());

		// make sure no evidence is read yet
		assertTrue(io.getLastEvidenceRead(net).isEmpty());

		// load the evidence to net
		io.loadEvidences(evidenceFile, net);

		// read the loaded evidence list
		List<Map<String, Integer>> evidenceList = io.getLastEvidenceRead(net);
		assertNotNull(evidenceList);

		// sanity check on its content
		assertEquals(16, evidenceList.size());
		for (int i = 0; i < 16; i++) {
			// extract the current evidence
			Map<String, Integer> evidence = evidenceList.get(i);
			assertNotNull("i = " + i, evidence);

			// evidence should contain the ID + 4 values
			assertEquals("i = " + i, 5, evidence.size());

			// the evidence in this test must contain an "ID"
			assertTrue("i = " + i, evidence.containsKey("ID"));

			// check the content of the evidence
			for (int attribIndex = 1; attribIndex <= 4; attribIndex++) {
				// the key must be in {"A1", "A2", "A3", "A4"}
				assertTrue("i = " + i + "; attrib = " + attribIndex, evidence.containsKey("A" + attribIndex));

				/*
				 * The value must match the binary of row number (i.e., ID number), with A1
				 * being the most significant bit, and A4 the least significant one. For
				 * instance, if ID = 5, then its binary is "1001". This means: {A1 = 1, A2 = 0,
				 * A3 = 0, A4 = 1}.
				 */
				assertEquals("i = " + i + "; attrib = " + attribIndex,
						// convert the current ID to binary,
						// ...and get the bit at index of current attribute
						getBinary(i, 4)[attribIndex - 1], evidence.get("A" + attribIndex).intValue());
			}
		}

	}

	/**
	 * Test method for
	 * {@link unbbayes.io.CSVMultiEvidenceIO#saveEvidence(java.io.File, unbbayes.prs.Graph)}.
	 */
	@Test
	public final void testSaveEvidence() throws Exception {

		// The object to test
		IdAwareCSVMultiEvidenceIO io = IdAwareCSVMultiEvidenceIO.getInstance();

		// Load the naive Bayes model (1 "Root" and 4 leaves "A1"-"A4")
		File netFile = new File(getClass().getResource("/NaiveBayes.net").toURI());
		assertTrue(netFile.exists());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(netFile);
		assertNotNull(net);
		assertEquals(5, net.getNodeCount());

		// Load the evidence data file
		File evidenceFile = new File(getClass().getResource("/IdAwareCSVMultiEvidenceIOTest.txt").toURI());
		assertTrue(netFile.exists());

		// load the evidence to net
		io.loadEvidences(evidenceFile, net);

		// save evidence to a different file
		File temp = File.createTempFile(getClass().getSimpleName(), ".out.txt");
		io.saveEvidence(temp, net);

		// reload saved evidence
		// use a clean instance (just to make sure)
		io = IdAwareCSVMultiEvidenceIO.getInstance();
		io.getLastEvidenceRead(net).clear();
		assertTrue(io.getLastEvidenceRead(net).isEmpty());
		io.loadEvidences(temp, net);

		// read the loaded evidence list
		List<Map<String, Integer>> evidenceList = io.getLastEvidenceRead(net);
		assertFalse(evidenceList.isEmpty());

		// sanity check on its content
		assertEquals(16, evidenceList.size());
		for (int i = 0; i < 16; i++) {
			// extract the current evidence
			Map<String, Integer> evidence = evidenceList.get(i);
			assertNotNull("i = " + i, evidence);

			// evidence should contain the ID + 4 values
			assertEquals("i = " + i, 5, evidence.size());

			// the evidence in this test must contain an "ID"
			assertTrue("i = " + i, evidence.containsKey("ID"));

			// check the content of the evidence
			for (int attribIndex = 1; attribIndex <= 4; attribIndex++) {
				// the key must be in {"A1", "A2", "A3", "A4"}
				assertTrue("i = " + i + "; attrib = " + attribIndex, evidence.containsKey("A" + attribIndex));

				/*
				 * The value must match the binary of row number (i.e., ID number), with A1
				 * being the most significant bit, and A4 the least significant one. For
				 * instance, if ID = 5, then its binary is "1001". This means: {A1 = 1, A2 = 0,
				 * A3 = 0, A4 = 1}.
				 */
				assertEquals("i = " + i + "; attrib = " + attribIndex,
						// convert the current ID to binary,
						// ...and get the bit at index of current attribute
						getBinary(i, 4)[attribIndex - 1], evidence.get("A" + attribIndex).intValue());
			}
		}

		Files.delete(temp.toPath());

	}

}
