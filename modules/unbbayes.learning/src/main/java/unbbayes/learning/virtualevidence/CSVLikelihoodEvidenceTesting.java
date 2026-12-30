package unbbayes.learning.virtualevidence;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

import org.apache.commons.csv.CSVRecord;

import unbbayes.io.IEvidenceIO;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * <p>
 * Default implementation of {@link VirtualEvidenceTesting} that will read CSV
 * data in the following format (but without the tabs):
 * </p>
 * 
 * <pre>
 * 
 * ClassVar,	Var_1,	Var_2,	Var_3,	...
 * state_1,	0.91,	0.2,	0.85,	...
 * state_2,	0.93,	0.12,	0.8,	...
 * state_1,	0.71,	0.25,	0.87,	...
 * state_4,	0.85,	0.01,	0.7,	...
 * ...
 * </pre>
 * 
 * <p>
 * It is assumed that Var_N are Boolean variables.
 * </p>
 * 
 * <p>
 * This class will add likelihood evidence to Var_N .
 * </p>
 * <p>
 * The number in the input data will be interpreted as the likelihood of
 * Var_N=true, while the likelihood of Var_N=false will be interpreted as
 * 1-number.
 * </p>
 * <p>
 * This test class will perform reasoning and output the predicted probability
 * of the class variable as a CSV file (this can be configured with
 * {@link #setEvidenceIO(IEvidenceIO)}), as follows:
 * </p>
 * 
 * <pre>
 * state1, state2, ..., stateN
 * 0.1, 0.2, ..., 0.01
 * 0.14, 0.12, ..., 0.001
 * 0.005, 0.22, ..., 0.02
 * ...
 * </pre>
 * 
 * @author Shou Matsumoto
 * 
 * @see CSVLikelihoodEvidenceParameterLearning
 */
public class CSVLikelihoodEvidenceTesting extends CSVLikelihoodEvidenceParameterLearning
		implements VirtualEvidenceTesting, IEvidenceIO {

	private OutputStream output;
	private IEvidenceIO evidenceIO;
	private ProbabilisticNode classVariable;
	private File tempOutputFile;

	/**
	 * Default constructor is protected to restrict direct access. Use
	 * {@link #getInstance(ProbabilisticNetwork, InputStream, IInferenceAlgorithm)}
	 * for public access.
	 */
	public CSVLikelihoodEvidenceTesting() {
		// do not allow to update the CPTs because we are not leaning the parameters.
		setUpdateClassVarCPT(false);
	}

	/**
	 * Default constructor method with no parameters
	 * 
	 * @return a new instance of {@link CSVLikelihoodEvidenceParameterLearning}
	 */
	public static VirtualEvidenceTesting getInstance() {
		return new CSVLikelihoodEvidenceTesting();
	}

	/**
	 * Default constructor method specifying fields.
	 * 
	 * @param net       : the network to train
	 * @param csvStream : the training data
	 * @return a new instance of {@link CSVLikelihoodEvidenceParameterLearning}
	 */
	public static VirtualEvidenceTesting getInstance(ProbabilisticNetwork net, InputStream csvStream,
			OutputStream output) {
		VirtualEvidenceTesting ret = getInstance();
		ret.setNet(net);
		ret.setData(csvStream);
		ret.setOutput(output);
		return ret;
	}

	@Override
	public void run() {

		// point to a temporary file to save the processed records
		// BUT DO NOT CREATE IT YET
		File file;
		do {
			file = new File(System.getProperty("java.io.tmpdir"),
					getClass().getName() + System.currentTimeMillis() + ".csv");
			// Make sure we are not overwriting existing one
			if (file.exists()) {
				try {
					// wait a while before retrying
					Thread.sleep(1);
				} catch (InterruptedException e) {
					Debug.println(getClass(), "Failed to sleep while preparing a temporary file path", e);
				}
			}
		} while (file.exists());
		setTempOutputFile(file);

		super.run();

		// copy the content of the temporary file to output stream
		if (file.exists()) {
			try (OutputStream out = getOutput()) {
				Path path = getTempOutputFile().toPath();
				Files.copy(path, out);
				out.flush();
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}

		// try to delete the file
		try {
			Files.deleteIfExists(file.toPath());
		} catch (IOException e) {
			Debug.println(getClass(), "Failed to delete temporary file " + file + ", but the program will continue.",
					e);
		}
	}

	/** Does nothing: testing a network learns nothing, so the network has no more from the file than before (#3409). */
	@Override
	protected void noteLearnedFromFile(ProbabilisticNetwork net, List<String> columns) {
	}

	/** Does nothing: a clue may be anywhere in the network, because its number is a finding here. */
	@Override
	protected void checkHeader(ProbabilisticNode[] headerNodes) {
	}

	/** Does nothing: testing a network learns nothing. */
	@Override
	protected void updateTables(ProbabilisticNode[] headerNodes, int[] classVarAbsoluteFrequency) {
	}

	/**
	 * Just insert virtual evidence (without conditioning to class variable) and
	 * propagate.
	 */
	@Override
	protected void processRecord(IInferenceAlgorithm algorithm, CSVRecord record, ProbabilisticNode[] headerNodes,
			int[] classVarAbsoluteFrequency) {

		// basic assertions
		if (algorithm == null || record == null || headerNodes == null) {
			throw new NullPointerException("All arguments of 'processRecord' should be non-null");
		}
		if (headerNodes.length != record.size()) {
			throw new IllegalArgumentException("Header had " + headerNodes.length + " columns, but record "
					+ record.getRecordNumber() + " had " + record.size() + " columns.");
		}

		setClassVariable(headerNodes[0]);

		Debug.println(getClass(), "Processing record " + record.getRecordNumber());

		// extract the state (a.k.a. value) of the class variable
		String classVarValue = record.get(getClassVariable().getName());

		// find index of this state in the class variable
		int classVarValueIndex = getClassVariable().getStateIndex(classVarValue);
		if (classVarValueIndex < 0) {
			throw new IllegalArgumentException(
					"The state " + classVarValue + " was not found in the class variable " + getClassVariable());
		}

		// each record starts without the findings of the one before, also where it has an empty cell (#4282)
		algorithm.reset();

		// iterate on other columns
		// (assuming that the class variable was in the column 0)
		for (int column = 1; column < record.size(); column++) {
			try {
				// extract the node and likelihood
				ProbabilisticNode node = headerNodes[column];
				// this will throw NumberFormatException if not a number
				float likelihood = Float.parseFloat(record.get(column));

				// add likelihood evidence P(node)
				addVirtualEvidence(node, likelihood,
						// marginal has no conditions
						null, null);
			} catch (Exception e) {
				// the other columns are still used
				skipCell(record, column, headerNodes[column], e);
			}
		}

		// we can propagate all likelihood evidence of this record at once
		algorithm.propagate();

		// a row of zeros is no answer (#4238)
		double total = 0;
		for (int state = 0; state < getClassVariable().getStatesSize(); state++) {
			total += getClassVariable().getMarginalAt(state);
		}
		if (!(total > 0)) { // NaN isn't an answer either
			throw new IllegalStateException("The findings of record " + record.getRecordNumber() + " can't all be true in this network.");
		}

		// save the current evidence/status to file
		try {
			getEvidenceIO().saveEvidence(getTempOutputFile(), getNet());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}

	}

	@Override
	public boolean supports(File file, boolean isLoadOnly) {
		return !isLoadOnly;
	}

	@Override
	public void saveEvidence(File file, Graph g) throws IOException {

		if (!(g instanceof ProbabilisticNetwork)) {
			throw new IOException("Current version can only handle instances of " + ProbabilisticNetwork.class);
		}
		ProbabilisticNetwork net = (ProbabilisticNetwork) g;

		// obtain the class variable in the network
		ProbabilisticNode classVar = (ProbabilisticNode) net.getNode(
				// name is the main identifier
				getClassVariable().getName());
		if (classVar == null) {
			throw new IOException("Class variable " + getClassVariable() + " must be present in the network " + net);
		}

		StringBuilder rowBuilder = new StringBuilder();
		if (!file.exists()) {
			// initialize with header
			for (int stateIndex = 0; stateIndex < classVar.getStatesSize(); stateIndex++) {
				rowBuilder.append(classVar.getStateAt(stateIndex));
				if (stateIndex + 1 < classVar.getStatesSize()) {
					rowBuilder.append(',');
				}
			}
		} else {
			// just append state/evidence of the class variable
			// do not forget to add new line
			rowBuilder.append('\n');
			// append the probabilities
			for (int stateIndex = 0; stateIndex < classVar.getStatesSize(); stateIndex++) {
				rowBuilder.append(classVar.getMarginalAt(stateIndex));
				if (stateIndex + 1 < classVar.getStatesSize()) {
					rowBuilder.append(',');
				}
			}
		}

		Files.write(file.toPath(), rowBuilder.toString().getBytes(), StandardOpenOption.APPEND);
	}

	@Override
	public void loadEvidences(File file, Graph net) throws IOException {
		throw new UnsupportedOperationException("This default I/O instance can be used only to save the results.");
	}

	@Override
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		if (isLoadOnly) {
			return "";
		}
		return "Single-column csv";
	}

	@Override
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		if (isLoadOnly) {
			return new String[0];
		}
		String[] ret = { "txt", "csv" };
		return ret;
	}

	@Override
	public String getName() {
		return "Save-only likelihood evidence testing output";
	}

	@Override
	public void setOutput(OutputStream output) {
		this.output = output;
	}

	public OutputStream getOutput() {
		return this.output;
	}

	@Override
	public synchronized void setEvidenceIO(IEvidenceIO evidenceIO) {
		this.evidenceIO = evidenceIO;
	}

	/**
	 * @return instance of {@link IEvidenceIO} to be used in {@link #run()} to save
	 *         the output in the location specified by {@link #getOutput()}. If
	 *         null, a default (save-only) I/O class will be used.
	 */
	public synchronized IEvidenceIO getEvidenceIO() {
		if (evidenceIO == null) {
			evidenceIO = this;
		}
		return evidenceIO;
	}

	/**
	 * @return the classVariable loaded in
	 *         {@link #processRecord(IInferenceAlgorithm, CSVRecord, ProbabilisticNode[], int[])}
	 * 
	 * @see #saveEvidence(File, Graph)
	 */
	protected ProbabilisticNode getClassVariable() {
		return classVariable;
	}

	/**
	 * @param classVariable : the classVariable loaded in
	 *                      {@link #processRecord(IInferenceAlgorithm, CSVRecord, ProbabilisticNode[], int[])}
	 * 
	 * @see #saveEvidence(File, Graph)
	 */
	protected void setClassVariable(ProbabilisticNode classVariable) {
		this.classVariable = classVariable;
	}

	/**
	 * @return the tempOutputFile
	 */
	public File getTempOutputFile() {
		return tempOutputFile;
	}

	/**
	 * @param tempOutputFile the tempOutputFile to set
	 */
	public void setTempOutputFile(File tempOutputFile) {
		this.tempOutputFile = tempOutputFile;
	}

}
