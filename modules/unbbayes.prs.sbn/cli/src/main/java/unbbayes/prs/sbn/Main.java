package unbbayes.prs.sbn;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.Map;
import java.util.Map.Entry;

import org.apache.commons.cli.CommandLine;
import org.apache.commons.cli.DefaultParser;
import org.apache.commons.cli.HelpFormatter;
import org.apache.commons.cli.Options;
import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.learning.preprocessor.DataPreprocessor;
import unbbayes.learning.preprocessor.NodeNamePreprocessor;
import unbbayes.prs.Graph;
import unbbayes.prs.sbn.sensitivity.ISBNSensitivityAnalysis;
import unbbayes.prs.sbn.sensitivity.WhatIfSBNSensitivityAnalysis;

/**
 *
 * Alternative entry point -- a command line interface to execute the SBN
 * reasoning process.
 * 
 * For editing, we should use UnBBayes GUI instead.
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 *
 */
public class Main {

	private static Logger logger = LoggerFactory.getLogger(Main.class);

	public Main() {
		// Auto-generated constructor stub
	}

	/**
	 * @param args
	 */
	public static void main(String[] args) throws Exception {

		// set up the command line arguments
		Options options = new Options();
		options.addOption("h", "help", false, "Prints this help.");
		options.addOption("n", "network", true,
				"Input SBN model file (e.g., .NET).\nThis will be used as a template structure in training mode.");
		options.addOption("t", "training", true,
				"Enables training (parameter learning) mode by specifying the training data."
						+ "\nThe data should be a tab-separated file. The 1st row should be the header (i.e., node names)\n"
						+ "and the other rows should be the data entries (names of states).");
		options.addOption("e", "evidence", true,
				"CSV file specifying the evidence. This will be ignored in training mode. Typically, the format would be like:\n"
						+ "<NODE NAME 1>,<EVIDENCE STATE>\n" + "<NODE NAME 2>,<EVIDENCE STATE>\n"
						+ "<NODE NAME 3>,<EVIDENCE STATE>\n" + "(...)");
		options.addOption("o", "output", true,
				"Where to write the trained network (if training mode is on) or the CSV file containing the posterior marginal probabilities (if training mode is off).\n"
						+ "If not specified, the output will be printed to the console.\n"
						+ "Typically, the format of the posterior marginal probabilities would be like:\n"
						+ "<NODE NAME 1>,<STATE NAME 1>,<BELIEF VALUE 1>\n"
						+ "<NODE NAME 1>,<STATE NAME 2>,<BELIEF VALUE 2>\n"
						+ "<NODE NAME 1>,uncertainty,<uncertainty VALUE>\n"
						+ "<NODE NAME 2>,<STATE NAME 1>,<BELIEF VALUE 1>\n"
						+ "<NODE NAME 2>,<STATE NAME 2>,<BELIEF VALUE 2>\n"
						+ "<NODE NAME 1>,uncertainty,<uncertainty VALUE>\n" + "(...)\n\n\n"
						+ "If running in sensitivity analysis mode, then the outcoume will be:\n"
						+ "NODE,MIN,MAX\n"
						+ "<NODE NAME 1>,<MIN1>,<MAX1>\n"
						+ "<NODE NAME 2>,<MIN2>,<MAX2>\n"
						+ "(...)" );
		options.addOption("s", "sensitivity", true,
				"Runs in sensitivity analysis mode. The node and state to analyze must be specified as \"<NODE NAME>,<STATE INDEX>\"."
						+ "\n\n\"<STATE INDEX>\" can be substituted with an in-fix expression like 'b + 0.5u' or 'b0+b1+b2+b3', with the following default variable definitions:"
						+ "\n\n\t - BOOLEAN NODE:"
						+ "\n\t\t -- b: belief ('<STATE INDEX> = 0');"
						+ "\n\t\t -- d: disbelief ('<STATE INDEX> = 1');"
						+ "\n\t\t -- u: uncertainty mass ('<STATE INDEX> = 2')."
						+ "\n\n\t - DISCRETE NODE:"
						+ "\n\t\t -- b0: belief mass of state at index 0;" 
						+ "\n\t\t -- b1: belief mass of state at index 1;"
						+ "\n\t\t -- b2: belief mass of state at index 2;"
						+ "\n\t\t (...)"
						+ "\n\t\t -- u: uncertainty mass.");
		options.addOption("p", "preprocess", true,
				"Preprocess/correct the training data with the specified instance of '" + DataPreprocessor.class + "'"
				+ "\n\t Example: " + NodeNamePreprocessor.class);

		// parse the command line arguments
		logger.debug("Reading the command line arguments.");
		CommandLine cmd = new DefaultParser().parse(options, args);

		// print help if argument is set,
		// or if any mandatory argument is not set
		if (cmd.hasOption('h') || !cmd.hasOption("network")) {
			new HelpFormatter().printHelp("java -jar unbbayes.prs.sbn-<VERSION>-jar-with-dependencies.jar", options);
			return;
		}

		// check if training (parameter learning) mode is on
		// training data will become non-null if it's in training mode
//		InputStream trainingData = null;
		File trainingDataFile = null;
		if (cmd.hasOption("training")) {
			String path = cmd.getOptionValue("training");
			logger.debug("Training data path = {}", path);
			trainingDataFile = new File(path).getAbsoluteFile();
//			trainingData = new FileInputStream(trainingDataFile);
		}
		

		// "network" is a mandatory argument
		Graph net = null;
		File networkFile = null;
		if (cmd.hasOption("network")) {
			String path = cmd.getOptionValue("network");
			logger.debug("Network path = {}", path);
			networkFile = new File(path).getAbsoluteFile();
			logger.debug("Network file = {}", networkFile);
			net = new CountCompatibleNetIO().load(networkFile);
		}

		// check if we should automatically fix the training data
		if (cmd.hasOption("preprocess")) {
			String clz = cmd.getOptionValue("preprocess");
			logger.debug("Loading preprocessor '{}'", clz);
			try {
				// load processor with reflection
				DataPreprocessor processor = (DataPreprocessor) Main.class.getClassLoader().loadClass(clz)
						.getConstructor().newInstance();

				// write corrected data to temporary file
				File correctedTrainingDataFile = Files.createTempFile(trainingDataFile.getName(), ".corrected.txt")
						.toFile();
				processor.process(networkFile.toPath(), trainingDataFile.toPath(), correctedTrainingDataFile.toPath());

				// use the new file from now on
				trainingDataFile = correctedTrainingDataFile;
			} catch (Exception e) {
				logger.warn("Failed to use '{}' to preprocess/correct data '{}'", clz, trainingDataFile, e);
			}
		}

		String evidencePath = null;
		if (trainingDataFile == null // not in training mode
				&& cmd.hasOption("evidence")) {
			evidencePath = cmd.getOptionValue("evidence");
			logger.debug("Evidence path = {}", evidencePath);
		}

		File outputFile = null;
		if (cmd.hasOption("output")) {
			String path = cmd.getOptionValue("output");
			logger.debug("Output path = {}", path);
			outputFile = new File(path).getAbsoluteFile();
			logger.debug("Output file = {}", outputFile);
		}
		
		String sensitivityNode = null;
		String sensitivityOutputExpression = "0";
		if (cmd.hasOption("sensitivity")) {
			String nodeState = cmd.getOptionValue("sensitivity");
			logger.debug("Sensitivity analysis mode: {}", nodeState);
			String[] split = nodeState.split(",");
			sensitivityNode = split[0];
			sensitivityOutputExpression = split[1];
		}

		if (sensitivityNode != null) {
			logger.debug("Running sensitivity analysis. Node =  {}, outupt = {}", sensitivityNode, sensitivityOutputExpression);

			ISBNSensitivityAnalysis analysis = WhatIfSBNSensitivityAnalysis.getInstance();
			Map<String, StatisticalSummary> result = analysis.run(net, sensitivityNode, sensitivityOutputExpression);

			// print directly to file or to a temporary stream
			ByteArrayOutputStream byteArrayOutStream = new ByteArrayOutputStream();
			try (PrintStream out = ((outputFile != null)?new PrintStream(outputFile):new PrintStream(byteArrayOutStream))) {
				// print header
				out.println("NODE,MIN,MAX");

				// print values
				for (Entry<String, StatisticalSummary> entry : result.entrySet()) {
					// <NODE>,<MIN>,<MAX>
					out.print(entry.getKey());
					out.print(',');
					out.print(entry.getValue().getMin());
					out.print(',');
					out.print(entry.getValue().getMax());
					out.println();
				}

			} finally {
				// log to console
				if (outputFile == null) {
					System.out.println(byteArrayOutStream.toString());
				}
			}
			
		} else if (trainingDataFile == null) {

			logger.debug("Starting SBN inference...");
			
			// print directly to file or to a temporary stream
			ByteArrayOutputStream byteArrayOutStream = new ByteArrayOutputStream();
			try (PrintStream out = ((outputFile != null)?new PrintStream(outputFile):new PrintStream(byteArrayOutStream))) {
				// not in training mode: run the algorithm with a driver
				RunnableIterativeJunctionTreeSBNAlgorithm
				// instantiate and set up the algorithm
				.getInstance(new IterativeJunctionTreeSBNAlgorithm(), net, evidencePath, out)
				// run the algorithm
				.run();
			} finally {
				// log to console
				if (outputFile == null) {
					System.out.println(byteArrayOutStream.toString());
				}
			}

		} else {

			logger.debug("Setting up SBN parameter learning...");

			// training mode: run parameter learning
			final Graph networkStructure = net;
			Graph trainedNet = null;
			try (InputStream trainingDataInputStream = new FileInputStream(trainingDataFile)) {
				RunnableSBNParameterLearning learning = RunnableSBNParameterLearning.getInstance(
						// just provide the network structure as-is
						() -> networkStructure,
						// just provide the input stream as-is
						() -> trainingDataInputStream);

				// run the parameter learning
				logger.debug("Starting SBN parameter learning...");
				learning.run();

				// retrieve the learned network
				logger.debug("Retrieving trained network...");
				trainedNet = learning.getTrainedNet();
			}

			if (trainedNet == null) {
				throw new IllegalStateException("Failed to generate trained network.");
			}

			// save the trained network
			logger.debug("Saving/printing trained network...");
			CountCompatibleNetIO io = new CountCompatibleNetIO();
			// write to the output print stream instead of file
			ByteArrayOutputStream byteArrayOutStream = new ByteArrayOutputStream();
			// print directly to file or to a temporary stream
			try (PrintStream stream = ((outputFile != null)?new PrintStream(outputFile):new PrintStream(byteArrayOutStream))) {
				io.setPrintStreamBuilder(
						// file will be ignored.
						file -> stream);
				io.save(
						// file will be ignored, but we need to provide a non-null file...
						new File("./" + Main.class + ".net"),
						// the network to write to print stream
						trainedNet);
			} finally {
				// log to console
				if (outputFile == null) {
					System.out.println(byteArrayOutStream.toString());
				}
			}

		} // end of training mode

	}

}
