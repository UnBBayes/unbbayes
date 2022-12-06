package unbbayes.prs.sbn;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.io.Reader;
import java.io.UncheckedIOException;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * A class that runs {@link IterativeJunctionTreeSBNAlgorithm}
 * 
 * @author Shou Matsumoto
 */
public class RunnableIterativeJunctionTreeSBNAlgorithm implements Runnable {

	private static Logger logger = LoggerFactory.getLogger(RunnableIterativeJunctionTreeSBNAlgorithm.class);

	/**
	 * Default csv format used to store evidence. It's comma separated values.
	 */
	public static final CSVFormat DEFAULT_CSV_FILE_FORMAT = CSVFormat.DEFAULT
			// trim whitespaces
			.withIgnoreSurroundingSpaces().withTrim()
			// use comma as delimiter
			.withDelimiter(',')
			// do not allow missing column names
			.withAllowMissingColumnNames(false)
			// parse empty cells as null
			.withNullString("")
			// use double-quote for strings
			.withQuote('"');

	private CSVFormat csvFormat = DEFAULT_CSV_FILE_FORMAT;

	private String virtualEvidencePrefix = "%VIRTUAL%";

	private IterativeJunctionTreeSBNAlgorithm algorithm;
	private Graph net;
	private String evidencePath;
	private PrintStream out;

	/**
	 * Default constructor
	 */
	protected RunnableIterativeJunctionTreeSBNAlgorithm() {
		this.algorithm = new IterativeJunctionTreeSBNAlgorithm();
		this.out = System.out;
	}

	/**
	 * Constructor initializing fields.
	 * 
	 * @param algorithm    : the algorithm to use
	 * @param net          : the network to run inference. Marginal probabilities in
	 *                     this network will be modified.
	 * @param evidencePath : path to evidence file. It should be a CSV of [node
	 *                     name, state name].
	 * @param out          : print stream where the report will be printed.
	 */
	protected RunnableIterativeJunctionTreeSBNAlgorithm(IterativeJunctionTreeSBNAlgorithm algorithm, Graph net,
			String evidencePath, PrintStream out) {
		this.algorithm = algorithm;
		this.net = net;
		this.evidencePath = evidencePath;
		this.out = out;
	}

	/**
	 * @return a new instance of {@link RunnableIterativeJunctionTreeSBNAlgorithm}
	 */
	public static RunnableIterativeJunctionTreeSBNAlgorithm getInstance() {
		return new RunnableIterativeJunctionTreeSBNAlgorithm();
	}

	/**
	 * 
	 * @param algorithm    : the algorithm to use
	 * @param net          : the network to run inference. Marginal probabilities in
	 *                     this network will be modified.
	 * @param evidencePath : path to evidence file. It should be a CSV of [node
	 *                     name, state name].
	 * @param out          : print stream where the report will be printed.
	 * 
	 * @return a new instance of {@link RunnableIterativeJunctionTreeSBNAlgorithm}
	 */
	public static RunnableIterativeJunctionTreeSBNAlgorithm getInstance(IterativeJunctionTreeSBNAlgorithm algorithm,
			Graph net, String evidencePath, PrintStream out) {
		return new RunnableIterativeJunctionTreeSBNAlgorithm(algorithm, net, evidencePath, out);
	}

	@Override
	public void run() {

		// the algorithm to use
		IterativeJunctionTreeSBNAlgorithm algorithm = getAlgorithm();
		if (algorithm == null) {
			algorithm = new IterativeJunctionTreeSBNAlgorithm();
		}

		// the network to run inference
		Graph graph = getNet();
		if (!(graph instanceof ProbabilisticNetwork)) {
			throw new IllegalArgumentException("An instance of ProbabilisticNetwork was expected.");
		}
		ProbabilisticNetwork net = (ProbabilisticNetwork) graph;
		algorithm.setNet(net);

		// compile network
		logger.debug("Compiling network...");
		algorithm.run();

		// the file containing evidence
		String evidencePath = getEvidencePath();
		if (evidencePath != null && !evidencePath.trim().isEmpty()) {
			logger.debug("Reading evidence file...");
			File evidenceFile = new File(evidencePath).getAbsoluteFile();
			if (!evidenceFile.exists()) {
				throw new UncheckedIOException(
						new FileNotFoundException("Evidence file was not found: " + evidenceFile));
			}

			// read file as csv
			try {
				populateEvidence(net, new BufferedReader(new InputStreamReader(new FileInputStream(evidenceFile))));
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}

		// propagate evidence
		logger.debug("Propagating evidence...");
		algorithm.propagate();

		// the print stream to print report
		logger.debug("Printing posterior probabilities...");
		PrintStream printStream = getOut();
		if (printStream == null) {
			logger.warn("No output stream provided. Printing to the console...");
			printStream = System.out;
		}

		/**
		 * Format:
		 * 
		 * <pre>
		 * Node0, state0, 0.7
		 * Node0, state1, 0.2
		 * Node0, uncertainty, 0.1
		 * Node1, state0, 0.01
		 * Node1, state1, 0.59
		 * Node1, uncertainty, 0.4
		 * (...)
		 * </pre>
		 */
		for (Node node : net.getNodes()) {
			if (node instanceof TreeVariable) {
				for (int stateIndex = 0; stateIndex < node.getStatesSize(); stateIndex++) {
					out.println(node.getName() + "," + node.getStateAt(stateIndex) + ","
							+ ((TreeVariable) node).getMarginalAt(stateIndex));
				}
			} else {
				logger.warn("Could not find marginal probability of node {}", node);
			}
		}

		// close stream if this is not the default system console
		if (printStream != System.out) {
			printStream.close();
		}

	}

	/**
	 * Reads evidence specifications from a CSV file and fill network with such
	 * evidence. The evidence will NOT be propagated.
	 * 
	 * Expected format:
	 * 
	 * <pre>
	 * "Node0","state1"
	 * "Node2","state0"
	 * "Node5","%VIRTUAL%[0.4,0.6,0.0]"
	 * (...)
	 * </pre>
	 * 
	 * @param net
	 * @param evidenceReader
	 * @throws IOException
	 * 
	 * @see {@link TreeVariable#addFinding(int)}
	 * @see #getVirtualEvidencePrefix()
	 * @see {@link TreeVariable#addLikeliHood(float[])}
	 */
	public void populateEvidence(ProbabilisticNetwork net, Reader evidenceReader) throws IOException {

		// open the data stream and parse as CSV
		try (CSVParser csvParser = new CSVParser(
				evidenceReader,
				// use this CSV format configuration
				// (by default, ordinary comma-separated values with headers)
				getCSVFormat())) {

			// iterate on the records and add evidence
			for (CSVRecord record : csvParser) {

				// Process this row.
				if (record.size() != 2) {
					throw new IOException(
							"Record " + record.getRecordNumber() + " had " + record.size() + " columns. Expected 2.");
				}

				// 1st element is node name
				String nodeName = record.get(0);
				Node node = net.getNode(nodeName);
				if (!(node instanceof TreeVariable)) {
					logger.warn("Node {} does not support evidence", nodeName);
					continue;
				}

				// 2nd element is state name
				String stateName = record.get(1);
				if (stateName.startsWith(getVirtualEvidencePrefix())) {
					logger.warn("Virtual evidence is not supported yet...");
					continue;
				}

				// extract the index of such state
				int stateIndex = node.getStateIndex(stateName);
				if (stateIndex < 0) {
					logger.warn("Node {} does not contain state {}...", node, stateName);
					continue;
				}

				// insert the evidence
				logger.debug("Inserting evidence: {} = {} ({})", node, stateIndex, stateName);
				((TreeVariable) node).addFinding(stateIndex);

			}

		}
	}

	/**
	 * @return the algorithm to use
	 */
	public IterativeJunctionTreeSBNAlgorithm getAlgorithm() {
		return algorithm;
	}

	/**
	 * @param algorithm : the algorithm to use
	 */
	public void setAlgorithm(IterativeJunctionTreeSBNAlgorithm algorithm) {
		this.algorithm = algorithm;
	}

	/**
	 * @return the network to run inference. Marginal probabilities in this network
	 *         will be modified.
	 */
	public Graph getNet() {
		return net;
	}

	/**
	 * @param net : the network to run inference. Marginal probabilities in this
	 *            network will be modified.
	 */
	public void setNet(Graph net) {
		this.net = net;
	}

	/**
	 * @return the evidencePath : path to evidence file. It should be a CSV of [node
	 *         name, state name].
	 */
	public String getEvidencePath() {
		return evidencePath;
	}

	/**
	 * @param evidencePath : path to evidence file. It should be a CSV of [node
	 *                     name, state name].
	 */
	public void setEvidencePath(String evidencePath) {
		this.evidencePath = evidencePath;
	}

	/**
	 * @return print stream where the report will be printed.
	 */
	public PrintStream getOut() {
		return out;
	}

	/**
	 * @param out : print stream where the report will be printed.
	 */
	public void setOut(PrintStream out) {
		this.out = out;
	}

	/**
	 * @return the CSV format assumed by {@link #run()} when parsing the
	 *         {@link #getData()}. Set this to a different instance to customize the
	 *         input stream format (e.g., use tabs instead of comma, do not trim
	 *         whitespaces, etc.).
	 * 
	 * @see #DEFAULT_CSV_FILE_FORMAT
	 */
	public CSVFormat getCSVFormat() {
		return csvFormat;
	}

	/**
	 * @param csvFormat : the CSV format assumed by {@link #run()} when parsing the
	 *                  {@link #getData()}. Set this to a different instance to
	 *                  customize the input stream format (e.g., use tabs instead
	 * 
	 *                  of comma, do not trim whitespaces, etc.).
	 * @see #DEFAULT_CSV_FILE_FORMAT
	 */
	public void setCSVFormat(CSVFormat csvFormat) {
		this.csvFormat = csvFormat;
	}

	/**
	 * @return prefix of states in evidence that represent virtual evidence.
	 * 
	 * @see #populateEvidence(ProbabilisticNetwork, File)
	 */
	public String getVirtualEvidencePrefix() {
		return virtualEvidencePrefix;
	}

	/**
	 * @param virtualEvidencePrefix : prefix of states in evidence that represent
	 *                              virtual evidence.
	 * 
	 * @see #populateEvidence(ProbabilisticNetwork, File)
	 */
	public void setVirtualEvidencePrefix(String virtualEvidencePrefix) {
		this.virtualEvidencePrefix = virtualEvidencePrefix;
	}
}
