package unbbayes.prs.sbn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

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
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import unbbayes.gui.table.extension.CountTablePanelBuilder;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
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
	@BeforeAll
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterAll
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	private boolean isAddCountToBetaParameters = false;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeEach
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterEach
	public void tearDown() throws Exception {
	}

	/**
	 * Test method for
	 * {@link unbbayes.prs.sbn.RunnableIterativeJunctionTreeSBNAlgorithm#run()}.
	 */
	@Test
	final void testRun() throws Exception {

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
				assertEquals(3, record.size(), "[" + i + "] " + record.toString());

				// last column must be a number between 0 and 1 (with error margin)
				assertTrue(Double.parseDouble(record.get(2)) >= -PROB_ERROR, "[" + i + "] " + record.toString());
				assertTrue(Double.parseDouble(record.get(2)) <= 1 + PROB_ERROR, "[" + i + "] " + record.toString());

				// check 1st column (node name)
				if (i <= 2) {
					// first 3 rows are about D
					assertEquals("D", record.get(0), "[" + i + "] " + record.toString());
				} else if (i <= 5) {
					// next 3 rows are about E
					assertEquals("E", record.get(0), "[" + i + "] " + record.toString());
					evidence = 1;
				} else {
					// last 3 rows are about F
					evidence = 0;
					assertEquals("F", record.get(0), "[" + i + "] " + record.toString());
				}

				// check 2nd column
				switch (i % 3) {
				case 0:
					// 1st row is about false
					assertEquals("false", record.get(1), "[" + i + "] " + record.toString());
					if (evidence == 0) {
						assertEquals(1d, Double.parseDouble(record.get(2)), PROB_ERROR,
								"[" + i + "] " + record.toString());
					} else if (evidence == 1) {
						assertEquals(0d, Double.parseDouble(record.get(2)), PROB_ERROR,
								"[" + i + "] " + record.toString());
					}
					break;
				case 1:
					// 2nd row is about true
					assertEquals("true", record.get(1), "[" + i + "] " + record.toString());
					if (evidence == 0) {
						assertEquals(0d, Double.parseDouble(record.get(2)), PROB_ERROR,
								"[" + i + "] " + record.toString());
					} else if (evidence == 1) {
						assertEquals(1d, Double.parseDouble(record.get(2)), PROB_ERROR,
								"[" + i + "] " + record.toString());
					}
					break;
				default:
					// 3rd row is about uncertainty
					assertEquals("uncertainty", record.get(1), "[" + i + "] " + record.toString());
					if (evidence >= 0) {
						assertEquals(0d, Double.parseDouble(record.get(2)), PROB_ERROR,
								"[" + i + "] " + record.toString());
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
	final void test() throws Exception {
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
				assertEquals(3, record.size(), "[" + i + "] " + record.toString());

				// last column must be a number between 0 and 1 (with error margin)
				assertTrue(Double.parseDouble(record.get(2)) >= -PROB_ERROR, "[" + i + "] " + record.toString());
				assertTrue(Double.parseDouble(record.get(2)) <= 1 + PROB_ERROR, "[" + i + "] " + record.toString());

				// check 1st column (node name)
				if (i <= 2) {
					// first 3 rows are about D
					assertEquals("D", record.get(0), "[" + i + "] " + record.toString());
					evidence = 1;
				} else if (i <= 5) {
					// next 3 rows are about E
					assertEquals("E", record.get(0), "[" + i + "] " + record.toString());
				} else {
					// last 3 rows are about F
					assertEquals("F", record.get(0), "[" + i + "] " + record.toString());
				}

				// check 2nd column
				switch (i % 3) {
				case 0:
					// 1st row is about false
					assertEquals("false", record.get(1), "[" + i + "] " + record.toString());
					if (evidence == 0) {
						assertEquals(1d, Double.parseDouble(record.get(2)), PROB_ERROR,
								"[" + i + "] " + record.toString());
					} else if (evidence == 1) {
						assertEquals(0d, Double.parseDouble(record.get(2)), PROB_ERROR,
								"[" + i + "] " + record.toString());
					}
					break;
				case 1:
					// 2nd row is about true
					assertEquals("true", record.get(1), "[" + i + "] " + record.toString());
					if (evidence == 0) {
						assertEquals(0d, Double.parseDouble(record.get(2)), PROB_ERROR,
								"[" + i + "] " + record.toString());
					} else if (evidence == 1) {
						assertEquals(1d, Double.parseDouble(record.get(2)), PROB_ERROR,
								"[" + i + "] " + record.toString());
					}
					break;
				default:
					// 3rd row is about uncertainty
					assertEquals("uncertainty", record.get(1), "[" + i + "] " + record.toString());
					if (evidence >= 0) {
						assertEquals(0d, Double.parseDouble(record.get(2)), PROB_ERROR,
								"[" + i + "] " + record.toString());
					}
					break;
				}

			}

		}

		Files.delete(evidenceFile.toPath());
		Files.delete(outputFile.toPath());
	}

	/**
	 * Test method for {@link unbbayes.prs.sbn.RunnableSBNParameterLearning#run()}
	 * invoked via {@link Main}.
	 */
	@Test
	final void testTraining() throws Exception {

		// create an evidence CSV file that sets D=true.
		File evidenceFile = File.createTempFile(getClass().getName(), ".evidence.csv");
		try (PrintWriter writer = new PrintWriter(evidenceFile)) {
			writer.println("\"D\",\"true\"");
		}
		evidenceFile.deleteOnExit();

		// the output file location
		File outputFile = File.createTempFile(getClass().getName(), ".trained.net");
		outputFile.delete();

		String[] args = {
				// network to load
				"-n", new File(getClass().getResource("/DEF.net").toURI()).getAbsolutePath(),
				// training data to use
				"-t", new File(getClass().getResource("/DEF_TrainingData.txt").toURI()).getAbsolutePath(),
				// where to write the output
				"-o", outputFile.getAbsolutePath() };
		Main.main(args);

		// load the output as a net file
		assertTrue(outputFile.exists());
		Graph loadedGraph = new CountCompatibleNetIO().load(outputFile);
		assertTrue(loadedGraph instanceof ProbabilisticNetwork);
		ProbabilisticNetwork trainedNet = (ProbabilisticNetwork) loadedGraph;

		// Network: E<-D->F
		assertEquals(3, trainedNet.getNodeCount());
		assertEquals(2, trainedNet.getEdges().size());

		// object to handle count tables
		OpinionTableBuilder countTableHandler = (OpinionTableBuilder) OpinionTableBuilder.getInstance();

		for (Node trainedNode : trainedNet.getNodes()) {

			// the CPT must not be uniform anymore after parameter learning
			PotentialTable table = ((ProbabilisticNode) trainedNode).getProbabilityFunction();
			boolean isAllUniform = true;
			for (int cell = 0; cell < table.tableSize(); cell++) {
				// if any cell is not 50%, then it is not uniform distribution
				if (Math.abs(.5f - table.getValue(cell)) > PROB_ERROR) {
					isAllUniform = false;
					break;
				}
			}
			assertFalse(isAllUniform, trainedNode.toString());

			// the count tables must exist
			PotentialTable countTable = countTableHandler.getCountTable(trainedNet, trainedNode);
			assertNotNull(countTable, trainedNode.toString());
			assertEquals(table.tableSize(), countTable.tableSize(), trainedNode.toString());

			// the sum of counts must be 30 (number of rows in the training data)
			assertEquals(30, countTable.getSum(), trainedNode.toString());

			// the normalized count table should match cpt
			if (isAddCountToBetaParameters) {
				// add 1 to cells
				for (int cell = 0; cell < countTable.tableSize(); cell++) {
					countTable.setValue(cell, countTable.getValue(cell) + 1);
				}
			}

			// normalize
			new NormalizeTableFunction().applyFunction(countTable);
			// compare with error margin
			for (int cell = 0; cell < countTable.tableSize(); cell++) {
				assertEquals(table.getValue(cell), countTable.getValue(cell), PROB_ERROR,
						"Node = " + trainedNode + ", cell = " + cell);
			}

		} // end of iteration on nodes

		// make sure the temporary files are cleaned up
		Files.delete(outputFile.toPath());
	}

	@Test
	final void testRegressionTrue() throws Exception {

		// the output file location
		File outputFile = File.createTempFile(getClass().getName() + ".testRegressionTrue", ".trained.net");
		outputFile.delete();

		String[] args = {
				// network to load
				"-n", new File(getClass().getResource("/DEF_initial.net").toURI()).getAbsolutePath(),
				// training data to use
				"-t", new File(getClass().getResource("/DEF_TrainingData_true.txt").toURI()).getAbsolutePath(),
				// where to write the output
				"-o", outputFile.getAbsolutePath() };
		Main.main(args);

		// load the output as a net file
		assertTrue(outputFile.exists());
		Graph loadedGraph = new CountCompatibleNetIO().load(outputFile);
		assertTrue(loadedGraph instanceof ProbabilisticNetwork);
		ProbabilisticNetwork trainedNet = (ProbabilisticNetwork) loadedGraph;

		// Network: E<-D->F
		assertEquals(3, trainedNet.getNodeCount());
		assertEquals(2, trainedNet.getEdges().size());

		// object to handle count tables
		OpinionTableBuilder countTableHandler = (OpinionTableBuilder) OpinionTableBuilder.getInstance();

		// the count tables must exist
		ProbabilisticNode trainedNode = (ProbabilisticNode) trainedNet.getNode("E");
		assertNotNull(trainedNode);
		PotentialTable countTable = countTableHandler.getCountTable(trainedNet, trainedNode);
		assertNotNull(countTable, trainedNode.toString());
		assertEquals(2, countTable.tableSize(), trainedNode.toString());

		// the false state must have no data
		assertEquals(0f, countTable.getValue(0), 0.00005f);
		// the true state must have full data
		assertEquals(2640f, countTable.getValue(1), 0.00005f);

		// make sure the temporary files are cleaned up
		Files.delete(outputFile.toPath());
	}

	/**
	 * Regression test method for {@link unbbayes.prs.sbn.Main#main(String[])} for
	 * newest_sv6.net and test_newest_100.txt. This configuration is adding 1 to the
	 * false count table.
	 */
	@Test
	final void vtSV6RegressionTest() throws Exception {

		// create an evidence CSV file that sets D=true.
		File trainingFile = new File(getClass().getResource("/test_newest_100.txt").toURI()).getAbsoluteFile();

		// the output file location
		File outputFile = File.createTempFile(getClass().getName(), ".vtSV6RegressionTest.output.csv");
		outputFile.delete();

		String[] args = {
				// network to load
				"-n", new File(getClass().getResource("/newest_sv6.net").toURI()).getAbsolutePath(),
				// training file
				"-t", trainingFile.getAbsolutePath(),
				// where to write the output
				"-o", outputFile.getAbsolutePath() };
		Main.main(args);

		assertTrue(outputFile.exists());

		// load the trained network file
		ProbabilisticNetwork trainedNet = (ProbabilisticNetwork) new CountCompatibleNetIO().load(outputFile);
		assertNotNull(trainedNet);
		assertTrue(trainedNet.getNodeCount() > 0);

		CountTablePanelBuilder countTableHandler = new CountTablePanelBuilder();
		countTableHandler.setNetwork(trainedNet);

		// check count tables
		for (Node node : trainedNet.getNodes()) {
			// ignore some deterministic nodes that are not actually "trained"
			if (node.getName().startsWith("OR") || node.getName().startsWith("AND")
					|| node.getName().startsWith("sv6")) {
				continue;
			}
			countTableHandler.setProbabilityFunctionOwner(node);
			PotentialTable countTable = countTableHandler.getCountTable();
			assertNotNull(countTable, node.toString());
			assertEquals(300, countTable.getSum(), 0.05d, node.toString());
		}

		// Exact counts of two families whose parent is a deterministic node that is not in the data (#2719). Every
		// parent of OR14 and AND1 is observed, so these are the complete-data counts. Before #2719, EM gave OR14 and
		// AND1 a uniform table, never converged (200 iterations, 75 s) and learned 19.5 / 19.5 for the first two cells.
		// Cells are given by state, false = 0 and true = 1: { sv4_ccs0_10, s4_ccs0_10, OR14, count }.
		int[][] sv4 = { { 0, 0, 0, 24 }, { 1, 0, 0, 0 }, { 0, 0, 1, 15 }, { 1, 0, 1, 0 }, { 0, 1, 0, 21 },
				{ 1, 1, 0, 23 }, { 0, 1, 1, 95 }, { 1, 1, 1, 122 } };
		assertCounts(countTableHandler, trainedNet, "sv4_ccs0_10", new String[] { "sv4_ccs0_10", "s4_ccs0_10", "OR14" },
				sv4);
		// { outcome, AND1, count }
		int[][] outcome = { { 0, 0, 225 }, { 1, 0, 0 }, { 0, 1, 0 }, { 1, 1, 75 } };
		assertCounts(countTableHandler, trainedNet, "outcome", new String[] { "outcome", "AND1" }, outcome);

		Files.delete(outputFile.toPath());
	}

	/** Each row of {@code cells} is the states of {@code variables}, then the count expected for them. */
	private static void assertCounts(CountTablePanelBuilder handler, ProbabilisticNetwork net, String nodeName,
			String[] variables, int[][] cells) {
		handler.setProbabilityFunctionOwner(net.getNode(nodeName));
		PotentialTable counts = handler.getCountTable();
		assertNotNull(counts, nodeName);
		for (int[] cell : cells) {
			int[] coord = new int[counts.getVariablesSize()];
			for (int v = 0; v < coord.length; v++) {
				String name = counts.getVariableAt(v).getName();
				int at = -1;
				for (int k = 0; k < variables.length; k++) {
					if (variables[k].equals(name)) {
						at = k;
					}
				}
				assertTrue(at >= 0, nodeName + ": unexpected variable " + name);
				coord[v] = cell[at];
			}
			assertEquals(cell[variables.length], counts.getValue(counts.getLinearCoord(coord)), 0.05d,
					nodeName + " " + java.util.Arrays.toString(cell));
		}
	}

	/**
	 * Test of main on sensitivity analysis mode.
	 * 
	 * @throws Exception
	 */
	@Test
	final void mainSensitivityAnalysisTest() throws Exception {

		File netFile = new File(getClass().getResource("/sbn_trained.net").toURI());

		String missionNodeName = "Mission";

		String[] args = {
				// network to load
				"-n", netFile.getAbsolutePath(),
				// sensitivity analysis mode: analyze 'Mission' node, state 0 (belief)
				"-s", missionNodeName + ",0" };

		// Create a stream to hold the console output
		ByteArrayOutputStream byteArrayStream = new ByteArrayOutputStream();
		PrintStream printStream = new PrintStream(byteArrayStream);

		// Backup the original System.out
		PrintStream backup = System.out;
		// Tell Java to print console output to this byte array instead
		System.setOut(printStream);

		// Print the what-if analysis to the print stream
		Main.main(args);

		printStream.flush();
		byteArrayStream.flush();

		// Restore backup
		System.out.flush();
		System.setOut(backup);

		// read the console content as string
		String consoleOutput = byteArrayStream.toString();
		System.out.println(consoleOutput);

		// make sure the header was printed
		assertTrue(consoleOutput.contains("NODE,MIN,MAX"), consoleOutput);

		// read the network to compare
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(netFile);
		// make sure all nodes (except the Mission) was printed
		// (the analysed node is not its own input; the check used to pass only because
		// log lines on stdout happened to contain its name)
		for (Node node : net.getNodes()) {
			if ("Mission".equals(node.getName())) {
				continue;
			}
			assertTrue(consoleOutput.contains(node.getName() + ","), node.toString() + ":\n\n" + consoleOutput);
		}

	}

	/**
	 * Test of main on sensitivity analysis mode, for the uncertainty mass.
	 * 
	 * @throws Exception
	 */
	@Test
	final void mainSensitivityAnalysisUncertaintyTest() throws Exception {

		File netFile = new File(getClass().getResource("/sbn_trained.net").toURI());

		String missionNodeName = "Mission";

		String[] args = {
				// network to load
				"-n", netFile.getAbsolutePath(),
				// sensitivity analysis mode: analyze 'Mission' node, state 2 (uncertainty mass)
				"-s", missionNodeName + ",2" };

		// Create a stream to hold the console output
		ByteArrayOutputStream byteArrayStream = new ByteArrayOutputStream();
		PrintStream printStream = new PrintStream(byteArrayStream);

		// Backup the original System.out
		PrintStream backup = System.out;
		// Tell Java to print console output to this byte array instead
		System.setOut(printStream);

		// Print the what-if analysis to the print stream
		Main.main(args);

		printStream.flush();
		byteArrayStream.flush();

		// Restore backup
		System.out.flush();
		System.setOut(backup);

		// read the console content as string
		String consoleOutput = byteArrayStream.toString();
		System.out.println(consoleOutput);

		// make sure the header was printed
		assertTrue(consoleOutput.contains("NODE,MIN,MAX"), consoleOutput);

		// read the network to compare
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(netFile);
		// make sure all nodes (except the Mission) was printed
		// (the analysed node is not its own input; the check used to pass only because
		// log lines on stdout happened to contain its name)
		for (Node node : net.getNodes()) {
			if ("Mission".equals(node.getName())) {
				continue;
			}
			assertTrue(consoleOutput.contains(node.getName() + ","), node.toString() + ":\n\n" + consoleOutput);
		}

	}

	/**
	 * Test of main on sensitivity analysis mode.
	 * 
	 * @throws Exception
	 */
	@Test
	final void mainSensitivityAnalysisFileTest() throws Exception {

		// the output file location
		File outputFile = File.createTempFile(getClass().getName(), ".sensitivity.output.csv");
		outputFile.delete();

		File netFile = new File(getClass().getResource("/sbn_trained.net").toURI());

		String[] args = {
				// network to load
				"-n", netFile.getAbsolutePath(),
				// sensitivity analysis mode: analyze 'Mission' node, state 1
				"-s", "Mission,1",
				// where to write the output
				"-o", outputFile.getAbsolutePath() };
		Main.main(args);

		assertTrue(outputFile.exists());

		// load the output as CSV
		String readString = Files.readString(outputFile.toPath());
		CSVParser parser = CSVParser.parse(readString, CSVFormat.DEFAULT.withFirstRecordAsHeader());
		List<CSVRecord> records = parser.getRecords();

		// read the network to compare
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(netFile);

		// number of records should match number of nodes minus the tested node
		assertEquals(net.getNodeCount() - 1, records.size());

		for (CSVRecord rec : records) {

			assertEquals(3, rec.size());

			// 1st column should be node name
			String nodeName = rec.get(0);
			assertNotNull(net.getNode(nodeName), rec.toString());

			// 2nd column should be min
			double min = Double.parseDouble(rec.get(1));
			assertFalse(Double.isNaN(min), rec.toString());
			assertTrue(min < (1 + PROB_ERROR), rec.toString());
			assertTrue(min > -PROB_ERROR, rec.toString());

			// 3rd column should be max
			double max = Double.parseDouble(rec.get(1));
			assertFalse(Double.isNaN(max), rec.toString());
			assertTrue(max < (1 + PROB_ERROR), rec.toString());
			assertTrue(max >= min, rec.toString());
		}
		parser.close();

		outputFile.deleteOnExit();
		outputFile.delete();
	}

	/**
	 * Test of main on sensitivity analysis mode for the UAV_SBN_simple.net.
	 * 
	 * @throws Exception
	 */
	@Test
	final void mainSensitivityAnalysisUAVFileTest() throws Exception {

		// the output file location
		File outputFile = File.createTempFile(getClass().getName(), "GMU_UAV_SBN.net.sensitivity.output.csv");
		outputFile.delete();

		File netFile = new File(getClass().getResource("/GMU_UAV_SBN.net").toURI());

		String[] args = {
				// network to load
				"-n", netFile.getAbsolutePath(),
				// sensitivity analysis mode: analyze 'Goal' node, uncertainty mass (state 2)
				"-s", "Goal,2",
				// where to write the output
				"-o", outputFile.getAbsolutePath() };
		Main.main(args);

		assertTrue(outputFile.exists());

		// load the output as CSV
		String readString = Files.readString(outputFile.toPath());
		CSVParser parser = CSVParser.parse(readString, CSVFormat.DEFAULT.withFirstRecordAsHeader());
		List<CSVRecord> records = parser.getRecords();

		// read the network to compare
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(netFile);

		// number of records should match number of nodes minus the tested node
		assertEquals(net.getNodeCount() - 1, records.size());

		for (CSVRecord rec : records) {

			assertEquals(3, rec.size());

			// 1st column should be node name
			String nodeName = rec.get(0);
			assertNotNull(net.getNode(nodeName), rec.toString());

			// 2nd column should be min
			double min = Double.parseDouble(rec.get(1));
			assertFalse(Double.isNaN(min), rec.toString());
			assertTrue(min < (1 + PROB_ERROR), rec.toString());
			assertTrue(min > -PROB_ERROR, rec.toString());

			// 3rd column should be max
			double max = Double.parseDouble(rec.get(1));
			assertFalse(Double.isNaN(max), rec.toString());
			assertTrue(max < (1 + PROB_ERROR), rec.toString());
			assertTrue(max >= min, rec.toString());
		}
		parser.close();

		outputFile.deleteOnExit();
		outputFile.delete();
	}

	/**
	 * Test of main on sensitivity analysis mode, with the output specified as an
	 * expression instead of the state index.
	 * 
	 * @throws Exception
	 */
	@Test
	final void mainSensitivityAnalysisExpressionTest() throws Exception {

		// the output file location
		File outputFile = File.createTempFile(getClass().getName(), ".sensitivity.output.csv");
		outputFile.delete();

		File netFile = new File(getClass().getResource("/sbn_trained.net").toURI());

		String[] args = {
				// network to load
				"-n", netFile.getAbsolutePath(),
				// sensitivity analysis mode: analyze 'Mission' node, expression = 'b + 0.5*u' 
				// (i.e., belief + a * uncertainty; with a = 1/2)
				"-s", "Mission,b + 0.5u",
				// where to write the output
				"-o", outputFile.getAbsolutePath() };
		Main.main(args);

		assertTrue(outputFile.exists());

		// load the output as CSV
		String readString = Files.readString(outputFile.toPath());
		CSVParser parser = CSVParser.parse(readString, CSVFormat.DEFAULT.withFirstRecordAsHeader());
		List<CSVRecord> records = parser.getRecords();

		// read the network to compare
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(netFile);

		// number of records should match number of nodes minus the tested node
		assertEquals(net.getNodeCount() - 1, records.size());

		for (CSVRecord rec : records) {

			assertEquals(3, rec.size());

			// 1st column should be node name
			String nodeName = rec.get(0);
			assertNotNull(net.getNode(nodeName), rec.toString());

			// 2nd column should be min
			double min = Double.parseDouble(rec.get(1));
			assertFalse(Double.isNaN(min), rec.toString());
			assertTrue(min < (1 + PROB_ERROR), rec.toString());
			assertTrue(min > -PROB_ERROR, rec.toString());

			// 3rd column should be max
			double max = Double.parseDouble(rec.get(1));
			assertFalse(Double.isNaN(max), rec.toString());
			assertTrue(max < (1 + PROB_ERROR), rec.toString());
			assertTrue(max >= min, rec.toString());
		}
		parser.close();

		outputFile.deleteOnExit();
		outputFile.delete();
	}

	/**
	 * Regression test method for {@link unbbayes.prs.sbn.Main#main(String[])} for
	 * iotTrainingRegressionTest.net and iotTrainingRegressionTest.txt. This
	 * configuration is failing in the parameter learning (a node in data seems to
	 * be absent in the network).
	 */
	@Test
	final void iotTrainingRegressionTest() throws Exception {

		// training data for parameter learning
		File trainingFile = new File(getClass().getResource("/iotTrainingRegressionTest.txt").toURI())
				.getAbsoluteFile();

		File netFile = new File(getClass().getResource("/iotTrainingRegressionTest.net").toURI());

		// the output file location
		File outputFile = File.createTempFile(getClass().getName(), ".iotTrainingRegressionTest.output.csv");
		// make sure it doesn't exist before run
		Files.deleteIfExists(outputFile.toPath());

		String[] args = {
				// network to load
				"-n", netFile.getAbsolutePath(),
				// training file
				"-t", trainingFile.getAbsolutePath(),
				// where to write the output
				"-o", outputFile.getAbsolutePath() };
		try {
			Main.main(args);
			fail("Should fail because net does not contain some of the nodes...");
		} catch (Exception e) {
			assertTrue(e instanceof NullPointerException);
		}

		// make sure output doesn't exist before next run
		Files.deleteIfExists(outputFile.toPath());

		// rerun with preprocessed/corrected data and new output location
		String[] correctedArgs = {
				// network to load
				"-n", netFile.getAbsolutePath(),
				// training file
				"-t", trainingFile.getAbsolutePath(),
				// where to write the output
				"-o", outputFile.getAbsolutePath(),
				// fix the training file so that it does not contain extra nodes
				"-p", "unbbayes.learning.preprocessor.NodeNamePreprocessor" };
		Main.main(correctedArgs);

		// sanity check on the trained network file
		assertTrue(outputFile.exists());
		ProbabilisticNetwork trainedNet = (ProbabilisticNetwork) new CountCompatibleNetIO().load(outputFile);
		assertNotNull(trainedNet);
		assertTrue(trainedNet.getNodeCount() > 0);

		CountTablePanelBuilder countTableHandler = new CountTablePanelBuilder();
		countTableHandler.setNetwork(trainedNet);

		// make sure the output net file is deleted after test
		Files.delete(outputFile.toPath());
	}

}
