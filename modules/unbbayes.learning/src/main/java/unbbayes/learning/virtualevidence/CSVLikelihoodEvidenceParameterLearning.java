package unbbayes.learning.virtualevidence;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Predicate;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.exception.LoadException;
import unbbayes.io.extension.jpf.PluginAwareFileExtensionIODelegator;
import unbbayes.learning.LearnedFromFileNote;
import unbbayes.learning.LearningWindows;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.LikelihoodExtractor;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * <p>
 * Default implementation of {@link VirtualEvidenceParameterLearning} that will
 * read CSV data in the following format (but without the tabs):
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
 * The state of Var_N that counts as true (#4532): the one that {@link #setTrueState(String, String)} named; else the
 * only state whose whole name is one of {@link #TRUE_STATE_NAMES} (capitals and spaces around it don't matter);
 * <i>1</i> counts only beside <i>0</i>, and <i>t</i> only beside <i>f</i>, as the node's only two states.
 * Otherwise it is a guess, the first state with <i>true</i> in its name, or <i>T</i> or <i>yes</i>, or else the last
 * state: {@link #getGuessedTrueStates()} names these clues.
 * </p>
 * 
 * <p>
 * Each record is a case of its own, and its number for Var_N is the chance, from 0 to 1, that Var_N is true in
 * that case. So for a class state with n records that have a number for Var_N (#4238):
 * </p>
 * 
 * <pre>
 * P(Var_N = true | state) = (prior + sum of the numbers) / (2 * prior + n)
 * </pre>
 * 
 * <p>
 * The prior is {@link #getDirichletDefaultPrior()}, the same as for the class variable. If Var_N has k states, k takes
 * the place of 2, and the states other than the true one share the rest equally. The tables that the network had before
 * don't count. If the run fails, no table changes.
 * </p>
 * <p>
 * The overall parameter learning will implicitly assume a Naive-Bayes model
 * (because all variables other than the class variable are assumed to be
 * independent -- conditionally independent given the class variable).
 * </p>
 * 
 * @author Shou Matsumoto
 */
public class CSVLikelihoodEvidenceParameterLearning implements VirtualEvidenceParameterLearning, BaseIO {

	/**
	 * Default csv format used to store evidence. It's a comma separated value
	 * stream with a header in the 1st row
	 */
	public static final CSVFormat DEFAULT_CSV_FILE_FORMAT = CSVFormat.DEFAULT
			// force 1st row to be headers
			.withFirstRecordAsHeader()
			// ignore case on headers
			.withIgnoreHeaderCase()
			// trim whitespaces
			.withIgnoreSurroundingSpaces().withTrim()
			// use comma as delimiter
			.withDelimiter(',')
			// do not allow missing column names
			.withAllowMissingColumnNames(false)
			// parse empty cells as null
			.withNullString("");

	/**
	 * A state with one of these names, and no other state of its node with one, is surely the true state.
	 * <i>1</i> is such a name only if the node's two states are <i>1</i> and <i>0</i>, and <i>t</i> only if they are
	 * <i>t</i> and <i>f</i>: elsewhere they can be a level or a letter.
	 */
	public static final List<String> TRUE_STATE_NAMES = Collections.unmodifiableList(
			Arrays.asList("true", "t", "yes", "1", "verdadeiro", "sim", "present", "presente"));

	/** The states that a program named with {@link #setTrueState(String, String)}; the key is the node's name in lower case. */
	private final Map<String, String> namedTrueStates = new HashMap<String, String>();

	/** The guesses of the last {@link #run()}, see {@link #getGuessedTrueStates()}. */
	private final Map<String, String> guessedTrueStates = new LinkedHashMap<String, String>();

	private Predicate<Map<String, String>> guessConfirmation = null;

	private boolean cancelled = false;

	private CSVFormat csvFormat = DEFAULT_CSV_FILE_FORMAT;

	private IInferenceAlgorithm virtualEvidencePropagationAlgorithm = null;

	private InputStream trainingData = null;

	private ProbabilisticNetwork probNet;

	private ITableFunction likelihoodTableNormalizer = new NormalizeTableFunction();

	private float dirichletDefaultPrior = 1f;

	private BaseIO ioDelegator = PluginAwareFileExtensionIODelegator.newInstance();

	private String name = "Likelihood evidence learning kit";

	private boolean isUpdateClassVarCPT = true;

	/** Cells of the last {@link #run()} that were not used, see {@link #getSkippedCells()}. */
	private final List<String> skippedCells = new ArrayList<String>();

	/** States of the class variable that no record of the last {@link #run()} had. */
	private final List<String> classStatesWithoutRecords = new ArrayList<String>();

	/** [column][class state]: the sum of the numbers read by {@link #run()} so far, and how many there were. */
	private double[][] clueSums;
	private int[][] clueCounts;

	/**
	 * Default constructor is protected to restrict direct access. Use
	 * {@link #getInstance(ProbabilisticNetwork, InputStream, IInferenceAlgorithm)}
	 * for public access.
	 */
	protected CSVLikelihoodEvidenceParameterLearning() {
		// empty constructor
	}

	/**
	 * Default constructor method with no parameters
	 * 
	 * @return a new instance of {@link CSVLikelihoodEvidenceParameterLearning}
	 */
	public static VirtualEvidenceParameterLearning getInstance() {
		return new CSVLikelihoodEvidenceParameterLearning();
	}

	/**
	 * Default constructor method specifying fields.
	 * 
	 * @param net       : the network to train
	 * @param csvStream : the training data
	 * @return a new instance of {@link CSVLikelihoodEvidenceParameterLearning}
	 */
	public static VirtualEvidenceParameterLearning getInstance(ProbabilisticNetwork net, InputStream csvStream) {
		VirtualEvidenceParameterLearning ret = getInstance();
		ret.setNet(net);
		ret.setData(csvStream);
		return ret;
	}

	@Override
	public void setNet(Graph graph) {
		probNet = (ProbabilisticNetwork) graph;
	}

	@Override
	public ProbabilisticNetwork getNet() {
		return probNet;
	}

	/**
	 * @param trainingData : the training data (CSV) in the following format (but
	 *                     without the tabs):
	 * 
	 *                     <pre>
	 * ClassVar,	Var_1,	Var_2,	Var_3,	...
	 * state_1,	0.91,	0.2,	0.85,	...
	 * state_2,	0.93,	0.12,	0.8,	...
	 * state_1,	0.71,	0.25,	0.87,	...
	 * state_4,	0.85,	0.01,	0.7,	...
	 * ...
	 *                     </pre>
	 * 
	 *                     It is assumed that Var_N are Boolean variables. The
	 *                     number for Var_N is the chance that Var_N is true in
	 *                     that record, which is a case of its own.
	 */
	@Override
	public void setData(InputStream trainingData) {
		this.trainingData = trainingData;
	}

	/**
	 * @return the training data (CSV) in the following format (but without the
	 *         tabs):
	 * 
	 *         <pre>
	 * ClassVar,	Var_1,	Var_2,	Var_3,	...
	 * state_1,	0.91,	0.2,	0.85,	...
	 * state_2,	0.93,	0.12,	0.8,	...
	 * state_1,	0.71,	0.25,	0.87,	...
	 * state_4,	0.85,	0.01,	0.7,	...
	 * ...
	 *         </pre>
	 * 
	 *         It is assumed that Var_N are Boolean variables. The number for
	 *         Var_N is the chance that Var_N is true in that record, which is a
	 *         case of its own.
	 */
	public InputStream getData() {
		return trainingData;
	}

	@Override
	public void run() {

		// extract the Bayes net to train
		ProbabilisticNetwork net = getNet();

		// extract the algorithm to propagate likelihood evidence
		IInferenceAlgorithm algorithm = getAlgorithm();
		// make sure the algorithm refers to the same network
		if (algorithm.getNetwork() != net) {
			algorithm.setNetwork(net);
		}

		// compile the network
		// (initialize the prior probability distribution)
		algorithm.run();

		skippedCells.clear();
		classStatesWithoutRecords.clear();
		guessedTrueStates.clear();
		cancelled = false;

		// open the data stream and parse as CSV
		try (CSVParser csvParser = new CSVParser(new BufferedReader(new InputStreamReader(getData())),
				// use this CSV format configuration
				// (by default, ordinary comma-separated values with headers)
				getCSVFormat())) {

			// Map: the names in the header -> column number.
			Map<String, Integer> headerMap = csvParser.getHeaderMap();

			// Create an array of nodes whose indexes match with the header.
			// headerMap supposedly iterates in column order,
			// but future versions may not behave the same...
			// ...So preallocate space in the list by adding a null value
			// and insert variable to that index.
			ProbabilisticNode[] headerNodes = new ProbabilisticNode[headerMap.size()];
			// Object[] in java are supposedly initialized with null

			// find a node associated to each header column
			for (Entry<String, Integer> entry : headerMap.entrySet()) {

				// extract the node with this name
				Node node = net.getNode(entry.getKey());
				if (node == null) {
					// search node again (case insensitive)
					node = net.getNodes().stream()
							// case insensitive
							.filter(n -> n.getName().equalsIgnoreCase(entry.getKey()))
							// names are supposedly unique in net, so get any match
							.findAny()
							// throw exception if not found
							.orElseThrow(() -> new IllegalArgumentException(
									"Network " + net + " did not contain the node " + entry.getKey()));
				}

				// only probabilistic node supported
				if (node instanceof ProbabilisticNode) {

					// extract the position of this header entry
					int positionToInsert = entry.getValue().intValue();

					// insert to that position
					headerNodes[positionToInsert] = (ProbabilisticNode) node;

				} else {
					throw new IOException(entry + " was not a probabilistic node in " + net);
				}
			}

			// count the frequency of class variable to update its CPT after loop
			int[] classVarAbsoluteFrequency = new int[headerNodes[0].getStatesSize()];

			checkHeader(headerNodes);

			// before any number is used: which state each clue's numbers count for (#4532)
			for (int column = 1; column < headerNodes.length; column++) {
				ProbabilisticNode clue = headerNodes[column];
				if (!namedTrueStates.containsKey(clue.getName().toLowerCase(Locale.ROOT)) && getSureTrueState(clue) < 0) {
					guessedTrueStates.put(clue.getName(), clue.getStateAt(getTrueState(clue)));
				} else {
					getTrueState(clue); // a state that was named and doesn't exist stops the run here
				}
			}
			if (!guessedTrueStates.isEmpty() && guessConfirmation != null
					&& !guessConfirmation.test(getGuessedTrueStates())) {
				cancelled = true;
				return;
			}

			clueSums = new double[headerNodes.length][classVarAbsoluteFrequency.length];
			clueCounts = new int[headerNodes.length][classVarAbsoluteFrequency.length];

			for (CSVRecord record : csvParser) {
				// Process this row.
				processRecord(algorithm, record, headerNodes, classVarAbsoluteFrequency);
			}

			// only now, so that a row that fails leaves the network as it was
			updateTables(headerNodes, classVarAbsoluteFrequency);

			// the header's names, in the order of the columns
			List<String> columns = new ArrayList<String>(headerMap.keySet());
			columns.sort(Comparator.comparing(headerMap::get));
			noteLearnedFromFile(net, columns);

		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}

		if (!guessedTrueStates.isEmpty() && guessConfirmation == null) {
			System.err.println("[WARNING] " + getClass().getSimpleName()
					+ ": no state of these clues clearly means true; their numbers were counted for the state shown."
					+ " setTrueState(clue, state) names another one: " + guessedTrueStates);
		}
		if (!skippedCells.isEmpty()) {
			// Debug.println is off by default: tell the user which cells were ignored (issue #374)
			System.err.println("[WARNING] " + getClass().getSimpleName() + ": " + skippedCells.size()
					+ " cell(s) of the training data were skipped:");
			for (String cell : skippedCells) {
				System.err.println("  " + cell);
			}
		}
		if (!classStatesWithoutRecords.isEmpty()) {
			System.err.println("[WARNING] " + getClass().getSimpleName() + ": no record of the training data has these states of the class: "
					+ String.join(", ", classStatesWithoutRecords));
		}
	}

	/**
	 * Called before the first record. Learning needs the class variable (the first column) among the parents of each clue.
	 * 
	 * @param headerNodes : the nodes of the columns
	 * @throws IllegalArgumentException if a clue isn't a child of the class variable
	 */
	protected void checkHeader(ProbabilisticNode[] headerNodes) {
		for (int column = 1; column < headerNodes.length; column++) {
			if (headerNodes[column].getProbabilityFunction().getVariableIndex(headerNodes[0]) < 1) {
				throw new IllegalArgumentException(MessageFormat.format(LearningWindows.text("clueIsNoChildOfClass"),
						headerNodes[column].getName(), headerNodes[0].getName()));
			}
		}
	}

	/**
	 * Called after the last record: writes the tables of the clues and, if {@link #isUpdateClassVarCPT()}, of the class variable.
	 * Then it compiles the network again, so that {@link #getAlgorithm()} answers from the new tables.
	 * 
	 * @param headerNodes               : the nodes of the columns
	 * @param classVarAbsoluteFrequency : how many records each state of the class variable had
	 */
	protected void updateTables(ProbabilisticNode[] headerNodes, int[] classVarAbsoluteFrequency) {
		double prior = getDirichletDefaultPrior();
		for (int state = 0; state < classVarAbsoluteFrequency.length; state++) {
			if (classVarAbsoluteFrequency[state] == 0) {
				classStatesWithoutRecords.add(headerNodes[0].getStateAt(state));
			}
		}

		for (int column = 1; column < headerNodes.length; column++) {
			ProbabilisticNode clue = headerNodes[column];
			PotentialTable table = clue.getProbabilityFunction();
			int classIndex = table.getVariableIndex(headerNodes[0]);
			int trueState = getTrueState(clue);
			int states = clue.getStatesSize();
			for (int cell = 0; cell < table.tableSize(); cell++) {
				int[] coord = table.getMultidimensionalCoord(cell);
				double sum = clueSums[column][coord[classIndex]];
				int count = clueCounts[column][coord[classIndex]];
				double cases = (coord[0] == trueState) ? sum : (count - sum) / (states - 1);
				table.setValue(cell, average(cases, count, states, prior));
			}
		}

		if (isUpdateClassVarCPT()) {
			int records = 0;
			for (int frequency : classVarAbsoluteFrequency) {
				records += frequency;
			}
			// the file says nothing about the parents that the class may have, so each column is the same
			PotentialTable table = headerNodes[0].getProbabilityFunction();
			for (int cell = 0; cell < table.tableSize(); cell++) {
				int state = table.getMultidimensionalCoord(cell)[0];
				table.setValue(cell, average(classVarAbsoluteFrequency[state], records, classVarAbsoluteFrequency.length, prior));
			}
		}

		// compile again: the algorithm still has the tables from before, and its next propagate() would write them back
		getAlgorithm().run();
	}

	/** (prior + cases) / (states * prior + count), or the same for each state if there is neither a case nor a prior. */
	private static float average(double cases, int count, int states, double prior) {
		double total = states * prior + count;
		return (float) ((total > 0) ? (prior + cases) / total : 1d / states);
	}

	/**
	 * Adds the note <i>learned from a file</i> to the network, once its tables have numbers from the data.
	 * @param net     : the network
	 * @param columns : the names of the columns, in their order
	 */
	protected void noteLearnedFromFile(ProbabilisticNetwork net, List<String> columns) {
		LearnedFromFileNote.write(net, columns);
	}

	/**
	 * Records a cell that could not be used as a likelihood, e.g. a non-numeric value or a
	 * number outside [0, 1]. The rest of its row is still used.
	 * 
	 * @param record : the row of the cell.
	 * @param column : the column of the cell, counted from 0 (the class variable).
	 * @param node   : the node of the column (named after its header), or null.
	 * @param cause  : why the cell was skipped.
	 * @see #getSkippedCells()
	 */
	protected void skipCell(CSVRecord record, int column, ProbabilisticNode node, Exception cause) {
		String value = (column < record.size()) ? record.get(column) : null;
		String message = MessageFormat.format(LearningWindows.text("skippedCell"), Long.toString(record.getRecordNumber()),
				Integer.toString(column + 1), (node == null) ? "" : " (" + node.getName() + ")",
				(value == null) ? "" : value, reason(value, cause));
		skippedCells.add(message);
		Debug.println(getClass(), "Skipped " + message);
	}

	/** Why a cell was skipped, in the language of the interface. */
	private static String reason(String value, Exception cause) {
		if (value == null || value.trim().isEmpty()) {
			return LearningWindows.text("cellIsEmpty");
		}
		try {
			float chance = Float.parseFloat(value);
			if (!(chance >= 0f && chance <= 1f)) {
				return LearningWindows.text("cellOutOfRange");
			}
		} catch (NumberFormatException e) {
			return LearningWindows.text("cellIsNoNumber");
		}
		return (cause.getMessage() == null) ? cause.toString() : cause.getMessage();
	}

	/**
	 * @return the cells of the training data that the last {@link #run()} skipped, one message per
	 *         cell naming its row (the data row number, the header not counted), its column
	 *         (counted from 1) and value, and why it was skipped. Empty if every cell was used.
	 */
	public List<String> getSkippedCells() {
		return Collections.unmodifiableList(skippedCells);
	}

	/**
	 * @return the states of the class variable that no record of the last {@link #run()} had. Each clue gets the same
	 *         probability for all of its states there.
	 */
	public List<String> getClassStatesWithoutRecords() {
		return Collections.unmodifiableList(classStatesWithoutRecords);
	}

	/**
	 * @param record : a row of the file
	 * @return how many cases the row stands for: 1, unless a subclass knows better
	 */
	protected int getRecordWeight(CSVRecord record) {
		return 1;
	}

	/**
	 * Process a single row in the input CSV data. Here it only adds the numbers of the row to the sums; the tables
	 * change after the last row, in {@link #updateTables(ProbabilisticNode[], int[])}.
	 * 
	 * @param algorithm                 : the inference algorithm, already
	 *                                  compiled for {@link #getNet()}. Learning
	 *                                  doesn't use it; {@link CSVLikelihoodEvidenceTesting} does.
	 * @param record                    : the row to process
	 * @param headerNodes               : array representing the header
	 * @param classVarAbsoluteFrequency : this array will be filled with absolute
	 *                                  frequency (counts) of how many occurrences
	 *                                  of each of the states in the class variable
	 *                                  (i.e., the 1st header) were found in the
	 *                                  data.
	 * 
	 * @see #run()
	 */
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
		if (classVarAbsoluteFrequency == null) {
			classVarAbsoluteFrequency = new int[headerNodes[0].getStatesSize()];
		} else if (classVarAbsoluteFrequency.length != headerNodes[0].getStatesSize()) {
			throw new IllegalArgumentException(
					"Class variable " + headerNodes[0] + " had " + headerNodes[0].getStatesSize()
							+ " states, but the frequency counter only supports " + classVarAbsoluteFrequency.length);
		}

		Debug.println(getClass(), "Processing record " + record.getRecordNumber());

		// extract the state (a.k.a. value) of the class variable
		String classVarValue = record.get(headerNodes[0].getName());

		// find index of this state in the class variable
		int classVarValueIndex = headerNodes[0].getStateIndex(classVarValue);
		if (classVarValueIndex < 0) {
			throw new IllegalArgumentException(
					"The state " + classVarValue + " was not found in the class variable " + headerNodes[0]);
		}
		// increment the counter of this class var's value
		int weight = getRecordWeight(record);
		classVarAbsoluteFrequency[classVarValueIndex] += weight;

		// iterate on other columns
		// (assuming that the class variable was in the column 0)
		for (int column = 1; column < record.size(); column++) {
			try {
				// this will throw if the cell is empty or not a number
				float chance = Float.parseFloat(record.get(column));
				// NaN is neither
				if (!(chance >= 0f && chance <= 1f)) {
					throw new IllegalArgumentException("Not a number from 0 to 1: " + chance);
				}
				clueSums[column][classVarValueIndex] += (double) chance * weight;
				clueCounts[column][classVarValueIndex] += weight;
			} catch (Exception e) {
				// the other columns are still used
				skipCell(record, column, headerNodes[column], e);
			}
		}

	}

	/**
	 * Inserts a likelihood evidence to the specified node given its condition.
	 * 
	 * @param node           : node to add likelihood evidence
	 * @param likelihood     : the value of likelihood.
	 * @param condition      : condition node in conditional likelihood evidence
	 * @param conditionState : value/state of the condition node in conditional
	 *                       likelihood evidence
	 * 
	 * @see #getAlgorithm()
	 */
	protected void addVirtualEvidence(ProbabilisticNode node, float likelihood, ProbabilisticNode condition,
			String conditionState) {

		// basic assertions
		basicAssertionAddVirtualEvidence(node, likelihood, condition, conditionState);

		// extract the index of the state
		int conditionStateIndex = -1;
		if (condition != null) {
			conditionStateIndex = condition.getStateIndex(conditionState);
			if (conditionStateIndex < 0) {
				throw new IllegalArgumentException("State " + conditionState + " was not found in node " + condition);
			}
		}

		// extract the state that represent the "true" state
		int trueState = getTrueState(node);

		// set up array of likelihood by populating a table
		ProbabilisticTable table = new ProbabilisticTable();

		// add node and condition so that table represents
		// the likelihood of P(node|condition)
		table.addVariable(node);
		if (condition != null) {
			table.addVariable(condition);
		}

		// iterate on the table: base will point to the 1st cell in the column.
		for (int base = 0; base < table.tableSize();
				// increment the number of states so that we always point to
				// the beginning of next column
				base += node.getStatesSize()) {
			// check what's the state of the condition in current cell.
			// the condition is the node in index 1
			if (condition == null || table.getMultidimensionalCoord(base)[1] == conditionStateIndex) {
				// This is a cell related to the condition.

				// distribute (1f - likelihood) uniformly across non-true states
				table.fillTable((1f - likelihood) / (node.getStatesSize() - 1f),
						// fill from current base to next base (exclusive)
						base, base + node.getStatesSize());

				// Make sure to fill the true state with likelihood
				table.setValue(base + trueState, likelihood);
			} else {
				// all cells not related to condition will have
				// uniform distribution by default
				table.fillTable(1f / node.getStatesSize(),
						// fill from current base to next base (exclusive)
						base, base + node.getStatesSize());
			}
		}

		// we need to normalize the table before setting it as likelihood evidence
		getLikelihoodTableNormalizer().applyFunction(table);

		// insert the conditional likelihood finding
		node.addLikeliHood(table.getValues(),
				// If there is a condition, generate a singleton list and pass it.
				// Otherwise (if condition is null), just use null.
				((condition != null) ? Collections.singletonList(condition) : null));
	}

	private void basicAssertionAddVirtualEvidence(ProbabilisticNode node, float likelihood, ProbabilisticNode condition,
			String conditionState) {
		Debug.println(getClass(), "Adding likelihood evidence '" + likelihood + "' to " + node + "; given " + condition
				+ " = " + conditionState);

		if (!(likelihood >= 0f && likelihood <= 1f)) { // NaN is neither
			throw new IllegalArgumentException("Invalid likelihood: " + likelihood);
		}
		if (node == null) {
			throw new NullPointerException("Cannot add likelihood evidence to null node.");
		}
//		if (condition == null || conditionState == null) {
//			throw new NullPointerException("Invalid condition: " + condition + " = " + conditionState);
//		}
	}

	/**
	 * @param node : a clue
	 * @return the index of the state that the numbers of this clue count for: the one that
	 *         {@link #setTrueState(String, String)} named, else {@link #getSureTrueState(ProbabilisticNode)}, else a
	 *         guess (the first state with <i>true</i> in its name, or <i>T</i> or <i>yes</i>, else the last state).
	 * @throws IllegalArgumentException if the node has no state with the name that was given for it
	 * 
	 * @see #addVirtualEvidence(ProbabilisticNode, float, ProbabilisticNode, String)
	 */
	protected int getTrueState(ProbabilisticNode node) {
		String named = namedTrueStates.get(node.getName().toLowerCase(Locale.ROOT));
		if (named != null) {
			int state = node.getStateIndex(named);
			if (state < 0) {
				throw new IllegalArgumentException("State " + named + " was not found in node " + node);
			}
			return state;
		}
		int sure = getSureTrueState(node);
		if (sure >= 0) {
			return sure;
		}
		for (int state = 0; state < node.getStatesSize(); state++) {
			String name = node.getStateAt(state);
			if (name.toLowerCase(Locale.ROOT).contains("true") || name.equalsIgnoreCase("T")
					|| name.equalsIgnoreCase("yes")) {
				return state;
			}
		}
		// e.g. assume that false = 0 and true = 1
		return node.getStatesSize() - 1;
	}

	/**
	 * @param node : a clue
	 * @return the index of the only state whose whole name is one of {@link #TRUE_STATE_NAMES}, or -1 if no state or
	 *         more than one has such a name. <i>1</i> and <i>t</i> count only in a node with the two states
	 *         <i>1</i> and <i>0</i>, or <i>t</i> and <i>f</i>.
	 */
	public static int getSureTrueState(ProbabilisticNode node) {
		int found = -1;
		for (int state = 0; state < node.getStatesSize(); state++) {
			if (isTrueName(node, state)) {
				if (found >= 0) {
					return -1;
				}
				found = state;
			}
		}
		return found;
	}

	/** @return whether the whole name of this state says that it is the true one */
	private static boolean isTrueName(ProbabilisticNode node, int state) {
		String name = node.getStateAt(state).trim().toLowerCase(Locale.ROOT);
		if (!TRUE_STATE_NAMES.contains(name)) {
			return false;
		}
		String opposite = name.equals("1") ? "0" : name.equals("t") ? "f" : null;
		return opposite == null || node.getStatesSize() == 2
				&& node.getStateAt(1 - state).trim().equalsIgnoreCase(opposite);
	}

	/**
	 * Says which state of a clue counts as true, so that {@link #run()} doesn't have to guess it.
	 * 
	 * @param clueName  : the name of the clue's node (capitals don't matter)
	 * @param stateName : the name of its state, or null to forget what was said before
	 */
	public void setTrueState(String clueName, String stateName) {
		if (stateName == null) {
			namedTrueStates.remove(clueName.toLowerCase(Locale.ROOT));
		} else {
			namedTrueStates.put(clueName.toLowerCase(Locale.ROOT), stateName);
		}
	}

	/**
	 * @return the clues of the last {@link #run()} that had no state that is surely the true one, each with the state
	 *         that its numbers count for, in the order of the columns. Empty if nothing was guessed.
	 */
	public Map<String, String> getGuessedTrueStates() {
		return Collections.unmodifiableMap(guessedTrueStates);
	}

	/**
	 * @param confirmation : asked by {@link #run()}, before any table changes, if it has to guess the true state of a
	 *                     clue; it gets {@link #getGuessedTrueStates()}. If it answers false, the run ends, nothing
	 *                     changes and {@link #isCancelled()} is true. Null (the default): the run goes on and prints a
	 *                     warning instead.
	 */
	public void setGuessConfirmation(Predicate<Map<String, String>> confirmation) {
		this.guessConfirmation = confirmation;
	}

	/** @return whether the confirmation of {@link #setGuessConfirmation(Predicate)} ended the last {@link #run()} */
	public boolean isCancelled() {
		return cancelled;
	}

	/**
	 * @return the algorithm to generate and propagate the virtual evidence. If
	 *         null, a {@link JunctionTreeAlgorithm} will be instantiated.
	 * 
	 * @see #run()
	 * @see #addVirtualEvidence(INode, float, INode, String)
	 */
	public synchronized IInferenceAlgorithm getAlgorithm() {
		if (virtualEvidencePropagationAlgorithm == null) {
			JunctionTreeAlgorithm alg = new JunctionTreeAlgorithm();
			// use likelihood evidence as the default method of virtual evidence
			alg.setLikelihoodExtractor(LikelihoodExtractor.newInstance(
			// conditional likelihood evidence won't change parent's marginal probability
//					true
			));
			// the default listeners only: a finding is never written into the tables, so the learned ones stay (#4282)
			virtualEvidencePropagationAlgorithm = alg;
		}
		return virtualEvidencePropagationAlgorithm;
	}

	/**
	 * @param algorithm : the algorithm to generate and propagate the virtual
	 *                  evidence. If null, a {@link JunctionTreeAlgorithm} will be
	 *                  instantiated.
	 * 
	 * @see #run()
	 * @see #addVirtualEvidence(INode, float, INode, String)
	 */
	public synchronized void setAlgorithm(IInferenceAlgorithm algorithm) {
		this.virtualEvidencePropagationAlgorithm = algorithm;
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
	 * @return the likelihoodTableNormalizer : object to normalize the table of
	 *         likelihood evidence at
	 *         {@link #addVirtualEvidence(ProbabilisticNode, float, ProbabilisticNode, String)}.
	 */
	public ITableFunction getLikelihoodTableNormalizer() {
		return likelihoodTableNormalizer;
	}

	/**
	 * @param likelihoodTableNormalizer : object to normalize the table of
	 *                                  likelihood evidence at
	 *                                  {@link #addVirtualEvidence(ProbabilisticNode, float, ProbabilisticNode, String)}.
	 */
	public void setLikelihoodTableNormalizer(ITableFunction likelihoodTableNormalizer) {
		this.likelihoodTableNormalizer = likelihoodTableNormalizer;
	}

	/**
	 * @return the dirichletDefaultPrior : this value is added to the alpha
	 *         parameters of a Dirichlet distribution to learn the parameters of a
	 *         discrete node (so that states with 0 frequency in data won't be
	 *         considered as impossible). This value is 1 by default.
	 */
	public float getDirichletDefaultPrior() {
		return dirichletDefaultPrior;
	}

	/**
	 * @param dirichletDefaultPrior : this value is added to the alpha parameters of
	 *                              a Dirichlet distribution to learn the parameters
	 *                              of a discrete node (so that states with 0
	 *                              frequency in data won't be considered as
	 *                              impossible). This value is 1 by default.
	 */
	public void setDirichletDefaultPrior(float dirichletDefaultPrior) {
		this.dirichletDefaultPrior = dirichletDefaultPrior;
	}

	/**
	 * Loads the network to train with {@link #getIoDelegator()} and keeps it as {@link #getNet()}.
	 * <p>
	 * It trains only if the data was given before, with {@link #setData(InputStream)}. Without data it only loads the
	 * network, as the Tools menu asks for the network first and for the data file afterwards (issue #4521).
	 */
	@Override
	public Graph load(File input) throws LoadException, IOException {

		Graph graph = getIoDelegator().load(input);

		this.setNet(graph);

		if (getData() != null) {
			this.run();
		}

		return getNet();
	}

	@Override
	public void save(File output, Graph net) throws IOException {
		getIoDelegator().save(output, net);
	}

	@Override
	public boolean supports(File file, boolean isLoadOnly) {
		return getIoDelegator().supports(file, isLoadOnly);
	}

	@Override
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		return getIoDelegator().getSupportedFileExtensions(isLoadOnly);
	}

	@Override
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		return getIoDelegator().getSupportedFilesDescription(isLoadOnly);
	}

	@Override
	public void setName(String name) {
		this.name = name;
	}

	@Override
	public String getName() {
		return this.name;
	}

	/**
	 * @return the ioDelegator
	 * @see FileExtensionIODelegator
	 */
	public BaseIO getIoDelegator() {
		return ioDelegator;
	}

	/**
	 * @param ioDelegator the ioDelegator to set
	 */
	public void setIoDelegator(BaseIO ioDelegator) {
		this.ioDelegator = ioDelegator;
	}

	@Override
	public BaseIO getNetworkIO() {
		return this;
	}

	/**
	 * @return if true, {@link #run()} will update the CPT of the class variable at
	 *         the end of the process. Default is true.
	 */
	public boolean isUpdateClassVarCPT() {
		return isUpdateClassVarCPT;
	}

	/**
	 * @param isUpdateClassVarCPT : if true, {@link #run()} will update the CPT of
	 *                            the class variable at the end of the process.
	 *                            Default is true.
	 */
	public void setUpdateClassVarCPT(boolean isUpdateClassVarCPT) {
		this.isUpdateClassVarCPT = isUpdateClassVarCPT;
	}

}
