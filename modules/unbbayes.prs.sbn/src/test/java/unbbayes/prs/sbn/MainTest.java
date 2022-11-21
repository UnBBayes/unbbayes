package unbbayes.prs.sbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.Debug;

/**
 * JUnit test for
 * {@link unbbayes.prs.sbn.RunnableIterativeJunctionTreeSBNAlgorithm} and
 * {@link unbbayes.prs.sbn.Main}
 * 
 * @author Shou Matsumoto
 */
public class MainTest {

	public static final float PROB_ERROR = 0.00005f;

	private static boolean debugMode;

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
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Test method for
	 * {@link unbbayes.prs.sbn.RunnableIterativeJunctionTreeSBNAlgorithm#run()}.
	 */
	@Test
	public final void testRun() throws Exception {

		// stream to print the output report
		ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

		// create an evidence CSV file that sets E=true, F=false.
		File tempFile = File.createTempFile(getClass().getName(), ".tempFile.csv").getAbsoluteFile();
		try (PrintWriter writer = new PrintWriter(tempFile)) {
			writer.println("\"E\",\"true\"");
			writer.println("\"F\",\"false\"");
		}
		tempFile.deleteOnExit();

		// Load the "E<-D->F" network,
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO()
				.load(new File(getClass().getResource("/DEF.net").toURI()));

		// prepare a runner for the SBN algorithm
		RunnableIterativeJunctionTreeSBNAlgorithm.getInstance(
				// the algorithm to run
				new IterativeJunctionTreeSBNAlgorithm(),
				// the network to update
				net,
				// temporary evidence file
				tempFile.getPath(),
				// print to byte array/string
				new PrintStream(outputStream))
				// execute the algorithm
				.run();

		// delete the temporary evidence file
		Files.delete(tempFile.toPath());

		// algorithm should not have inserted/removed any node
		assertEquals(3, net.getNodeCount());
		assertEquals(3, net.getNodes().size());

		// check consistency of evidence node E=true
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("E");
		assertEquals(3, node.getStatesSize());
		assertEquals(0f, node.getMarginalAt(0), PROB_ERROR);
		assertEquals(1f, node.getMarginalAt(1), PROB_ERROR);
		assertEquals(0f, node.getMarginalAt(2), PROB_ERROR);

		// check consistency of evidence node F=false
		node = (ProbabilisticNode) net.getNode("F");
		assertEquals(3, node.getStatesSize());
		assertEquals(1f, node.getMarginalAt(0), PROB_ERROR);
		assertEquals(0f, node.getMarginalAt(1), PROB_ERROR);
		assertEquals(0f, node.getMarginalAt(2), PROB_ERROR);

		// check consistency of node D
		node = (ProbabilisticNode) net.getNode("D");
		assertEquals(3, node.getStatesSize());
		// marginals should be between 0 and 1.
		for (int state = 0; state < node.getStatesSize(); state++) {
			assertTrue(node.getMarginalAt(state) >= -PROB_ERROR);
			assertTrue(node.getMarginalAt(state) <= 1f + PROB_ERROR);
		}

		/**
		 * Expected report format:
		 * 
		 * <pre>
		 * D,false,0.1
		 * D,true,0.8
		 * D,uncertainty,0.1
		 * E,false,0
		 * E,true,1
		 * E,uncertainty,0
		 * F,false,1
		 * F,true,0
		 * F,uncertainty,0
		 * </pre>
		 */
		outputStream.close();
		try (CSVParser csvParser = new CSVParser(
				new InputStreamReader(new ByteArrayInputStream(outputStream.toByteArray())),
				// comma-separated values
				CSVFormat.DEFAULT
						// trim whitespaces
						.withIgnoreSurroundingSpaces().withTrim()
						// use comma as delimiter
						.withDelimiter(',')
						// do not allow missing column names
						.withAllowMissingColumnNames(false)
						// parse empty cells as null
						.withNullString("")
						// use double-quote for strings
						.withQuote('"'))) {

			List<CSVRecord> records = csvParser.getRecords();
			assertEquals(9, records.size());

			// check all records
			for (int i = 0; i < records.size(); i++) {
				CSVRecord record = records.get(i);

				int evidence = -1;

				// must have node name, state, and probability
				assertEquals("[" + i + "] " + record.toString(), 3, record.size());

				// last column must be a number between 0 and 1 (with error margin)
				assertTrue("[" + i + "] " + record.toString(), Double.parseDouble(record.get(2)) >= -PROB_ERROR);
				assertTrue("[" + i + "] " + record.toString(), Double.parseDouble(record.get(2)) <= 1 + PROB_ERROR);

				// check 1st column (node name)
				if (i <= 2) {
					// first 3 rows are about D
					assertEquals("[" + i + "] " + record.toString(), "D", record.get(0));
				} else if (i <= 5) {
					// next 3 rows are about E
					assertEquals("[" + i + "] " + record.toString(), "E", record.get(0));
					evidence = 1;
				} else {
					// last 3 rows are about F
					evidence = 0;
					assertEquals("[" + i + "] " + record.toString(), "F", record.get(0));
				}

				// check 2nd column
				switch (i % 3) {
				case 0:
					// 1st row is about false
					assertEquals("[" + i + "] " + record.toString(), "false", record.get(1));
					if (evidence == 0) {
						assertEquals("[" + i + "] " + record.toString(), 1d, Double.parseDouble(record.get(2)),
								PROB_ERROR);
					} else if (evidence == 1) {
						assertEquals("[" + i + "] " + record.toString(), 0d, Double.parseDouble(record.get(2)),
								PROB_ERROR);
					}
					break;
				case 1:
					// 2nd row is about true
					assertEquals("[" + i + "] " + record.toString(), "true", record.get(1));
					if (evidence == 0) {
						assertEquals("[" + i + "] " + record.toString(), 0d, Double.parseDouble(record.get(2)),
								PROB_ERROR);
					} else if (evidence == 1) {
						assertEquals("[" + i + "] " + record.toString(), 1d, Double.parseDouble(record.get(2)),
								PROB_ERROR);
					}
					break;
				default:
					// 3rd row is about uncertainty
					assertEquals("[" + i + "] " + record.toString(), "uncertainty", record.get(1));
					if (evidence >= 0) {
						assertEquals("[" + i + "] " + record.toString(), 0d, Double.parseDouble(record.get(2)),
								PROB_ERROR);
					}
					break;
				}

			}

		}

	}

	/**
	 * Test method for {@link unbbayes.prs.sbn.Main#main(String[])}.
	 */
	@Test
	public final void test() throws Exception {
		String[] help = { "-h" };
		Main.main(help);

		// create an evidence CSV file that sets D=true.
		File evidenceFile = File.createTempFile(getClass().getName(), ".evidence.csv");
		try (PrintWriter writer = new PrintWriter(evidenceFile)) {
			writer.println("\"D\",\"true\"");
		}
		evidenceFile.deleteOnExit();

		// the output file location
		File outputFile = File.createTempFile(getClass().getName(), ".output.csv");
		outputFile.delete();

		String[] args = {
				// network to load
				"-n", new File(getClass().getResource("/DEF.net").toURI()).getAbsolutePath(),
				// evidence file
				"-e", evidenceFile.getAbsolutePath(),
				// where to write the output
				"-o", outputFile.getAbsolutePath() };
		Main.main(args);

		assertTrue(outputFile.exists());

		/**
		 * Expected report format:
		 * 
		 * <pre>
		 * D,false,0
		 * D,true,1
		 * D,uncertainty,0
		 * E,false,0.1
		 * E,true,0.2
		 * E,uncertainty,0.7
		 * F,false,0.3
		 * F,true,0.4
		 * F,uncertainty,0.3
		 * </pre>
		 */
		try (CSVParser csvParser = new CSVParser(new InputStreamReader(new FileInputStream(outputFile)),
				// comma-separated values
				CSVFormat.DEFAULT
						// trim whitespaces
						.withIgnoreSurroundingSpaces().withTrim()
						// use comma as delimiter
						.withDelimiter(',')
						// do not allow missing column names
						.withAllowMissingColumnNames(false)
						// parse empty cells as null
						.withNullString("")
						// use double-quote for strings
						.withQuote('"'))) {

			List<CSVRecord> records = csvParser.getRecords();
			assertEquals(9, records.size());

			// check all records
			for (int i = 0; i < records.size(); i++) {
				CSVRecord record = records.get(i);

				int evidence = -1;

				// must have node name, state, and probability
				assertEquals("[" + i + "] " + record.toString(), 3, record.size());

				// last column must be a number between 0 and 1 (with error margin)
				assertTrue("[" + i + "] " + record.toString(), Double.parseDouble(record.get(2)) >= -PROB_ERROR);
				assertTrue("[" + i + "] " + record.toString(), Double.parseDouble(record.get(2)) <= 1 + PROB_ERROR);

				// check 1st column (node name)
				if (i <= 2) {
					// first 3 rows are about D
					assertEquals("[" + i + "] " + record.toString(), "D", record.get(0));
					evidence = 1;
				} else if (i <= 5) {
					// next 3 rows are about E
					assertEquals("[" + i + "] " + record.toString(), "E", record.get(0));
				} else {
					// last 3 rows are about F
					assertEquals("[" + i + "] " + record.toString(), "F", record.get(0));
				}

				// check 2nd column
				switch (i % 3) {
				case 0:
					// 1st row is about false
					assertEquals("[" + i + "] " + record.toString(), "false", record.get(1));
					if (evidence == 0) {
						assertEquals("[" + i + "] " + record.toString(), 1d, Double.parseDouble(record.get(2)),
								PROB_ERROR);
					} else if (evidence == 1) {
						assertEquals("[" + i + "] " + record.toString(), 0d, Double.parseDouble(record.get(2)),
								PROB_ERROR);
					}
					break;
				case 1:
					// 2nd row is about true
					assertEquals("[" + i + "] " + record.toString(), "true", record.get(1));
					if (evidence == 0) {
						assertEquals("[" + i + "] " + record.toString(), 0d, Double.parseDouble(record.get(2)),
								PROB_ERROR);
					} else if (evidence == 1) {
						assertEquals("[" + i + "] " + record.toString(), 1d, Double.parseDouble(record.get(2)),
								PROB_ERROR);
					}
					break;
				default:
					// 3rd row is about uncertainty
					assertEquals("[" + i + "] " + record.toString(), "uncertainty", record.get(1));
					if (evidence >= 0) {
						assertEquals("[" + i + "] " + record.toString(), 0d, Double.parseDouble(record.get(2)),
								PROB_ERROR);
					}
					break;
				}

			}

		}

		Files.delete(evidenceFile.toPath());
		Files.delete(outputFile.toPath());
	}

}
