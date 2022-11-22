package unbbayes.prs.sbn;

import java.io.File;
import java.io.PrintStream;

import org.apache.commons.cli.CommandLine;
import org.apache.commons.cli.DefaultParser;
import org.apache.commons.cli.HelpFormatter;
import org.apache.commons.cli.Options;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Graph;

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
		options.addOption("n", "network", true, "Input SBN model file (e.g., .NET).");
		options.addOption("e", "evidence", true,
				"CSV file specifying the evidence. Typically, the format would be like:\n"
						+ "<NODE NAME 1>,<EVIDENCE STATE>\n" + "<NODE NAME 2>,<EVIDENCE STATE>\n"
						+ "<NODE NAME 3>,<EVIDENCE STATE>\n" + "(...)");
		options.addOption("o", "output", true, "CSV file containing the output.\n"
				+ "If not specified, the output will be printe to the console.\n"
				+ "Typically, the format would be like:\n" + "<NODE NAME 1>,<STATE NAME 1>,<BELIEF VALUE 1>\n"
				+ "<NODE NAME 1>,<STATE NAME 2>,<BELIEF VALUE 2>\n" + "<NODE NAME 1>,uncertainty,<uncertainty VALUE>\n"
				+ "<NODE NAME 2>,<STATE NAME 1>,<BELIEF VALUE 1>\n" + "<NODE NAME 2>,<STATE NAME 2>,<BELIEF VALUE 2>\n"
				+ "<NODE NAME 1>,uncertainty,<uncertainty VALUE>\n" + "(...)");

		// parse the command line arguments
		logger.debug("Reading the command line arguments.");
		CommandLine cmd = new DefaultParser().parse(options, args);

		// print help if argument is set,
		// or if any mandatory argument is not set
		if (cmd.hasOption('h') || !cmd.hasOption("network")) {
			new HelpFormatter().printHelp(
					"java -jar unbbayes.prs.sbn-<VERSION>-jar-with-dependencies.jar",
					options);
			return;
		}

		// "network" is a mandatory argument
		Graph net = null;
		if (cmd.hasOption("network")) {
			String path = cmd.getOptionValue("network");
			logger.debug("Network path = {}", path);
			File file = new File(path).getAbsoluteFile();
			logger.debug("Network file = {}", file);
			net = new CountCompatibleNetIO().load(file);
		}

		String evidencePath = null;
		if (cmd.hasOption("evidence")) {
			evidencePath = cmd.getOptionValue("evidence");
			logger.debug("Evidence path = {}", evidencePath);
		}

		PrintStream out = System.out;
		if (cmd.hasOption("output")) {
			String path = cmd.getOptionValue("output");
			logger.debug("Evidence path = {}", path);
			File file = new File(path).getAbsoluteFile();
			logger.debug("Evidence file = {}", file);
			out = new PrintStream(file);
		}

		// run the algorithm with a driver
		RunnableIterativeJunctionTreeSBNAlgorithm
				.getInstance(new IterativeJunctionTreeSBNAlgorithm(), net, evidencePath, out).run();

	}

}
