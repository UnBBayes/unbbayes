
package unbbayes.learning;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

import unbbayes.learning.io.CsvDataSet;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.Debug;

/**
 * This reimplements {@link ConstructionController}, but imports to GUI classes
 * are removed.
 * 
 * This class initializes attributes/inputs for {@link TextModeLearningToolkit}
 * 
 * @author Shou Matsumoto
 * @author Cheol Young Park
 * @author Bo Yu
 */
public class TextModeConstructionController {

	private List<LearningNode> variablesVector; 
	private List<LearningNode> variables;
	private int[] repeatingRows;
	private int[][] matrix;
	private boolean compacted = false;
	

	private String missingValueToken = ConstructionController.DEFAULT_MISSING_VALUE_TOKEN;
	
	private String countColumnName = "tot";

	/**
	 * Wrapper of
	 * {@link #TextModeConstructionController(InputStream, ProbabilisticNetwork)}
	 * with {@link FileInputStream}.
	 * 
	 * @param file : data file to read. This should be a tab-separated text. First
	 *             row should be the header.
	 * @param net  : template network that will be used to initialize the possible
	 *             states of learned nodes. This can be useful to force nodes to
	 *             have a determined set of possible states instead of having only
	 *             the states that are found in the data.
	 * @throws IOException
	 */
	public TextModeConstructionController(File file, ProbabilisticNetwork net) throws IOException {
		// a .csv file is read as CSV whatever its first line; another file is checked again below (#1084)
		this(CsvDataSet.open(file, ConstructionController.DEFAULT_MISSING_VALUE_TOKEN), net);
	}
	
	/**
	 * Initializes {@link #getMatrix()} (the data matrix), and the
	 * {@link #getVariables()}/ {@link #getVariablesVector()} (learned variables).
	 * 
	 * @param inputData : data stream to read. This should be a tab-separated text.
	 *                  First row should be the header. If
	 *                  {@link InputStream#markSupported()} is false, then this will
	 *                  be wrapped with a {@link BufferedInputStream} or
	 *                  {@link ByteArrayInputStream}.
	 * @param net       : template network that will be used to initialize the
	 *                  possible states of learned nodes. This can be useful to
	 *                  force nodes to have a determined set of possible states
	 *                  instead of having only the states that are found in the
	 *                  data.
	 * @throws IOException
	 */
	public TextModeConstructionController(InputStream inputData, ProbabilisticNetwork net) throws IOException {
		// CSV with a header row (#1084): converted to the whitespace table this reader parses. The stream
		// that comes back supports mark and reset, so the code below no longer needs to copy it.
		inputData = CsvDataSet.open(readAll(inputData), false, ConstructionController.DEFAULT_MISSING_VALUE_TOKEN);
		
		// make sure inputData can use mark and reset
		if (inputData.markSupported()) {
			// enable reset to arbitrary position
			inputData.mark(Integer.MAX_VALUE);
		} else {
			// convert to buffered reader
			Debug.println(getClass(), "Wrapping input data with BufferedInputStream");
			inputData = new BufferedInputStream(inputData);
			if (inputData.markSupported()) {
				// enable reset to arbitrary position
				inputData.mark(Integer.MAX_VALUE);
			} else {
				// convert to byte input stream
				Debug.println(getClass(), "Wrapping input data with ByteArrayInputStream");
				
				// write stream to byte array
				ByteArrayOutputStream byteArrayStream = new ByteArrayOutputStream();
				
				int read = -1;
				while ((read = inputData.read()) != -1) {
					byteArrayStream.write(read);
				}
				
				// convert byte array to input stream
				inputData = new ByteArrayInputStream(byteArrayStream.toByteArray());
				if (inputData.markSupported()) {
					// enable reset to arbitrary position
					inputData.mark(Integer.MAX_VALUE);
				}
			}
		}
		
		InputStreamReader isr = new InputStreamReader(inputData);
		BufferedReader br = new BufferedReader(isr);
		
		// access the data just to read number of rows
		int numRows = getRowCount(br);
		
		// reset stream/reader
		inputData.reset();
		
		isr = new InputStreamReader(inputData);
		br = new BufferedReader(isr);
		
		StreamTokenizer cols = new StreamTokenizer(br);
		setColsConstraints(cols);
		List<LearningNode> variablesVector = new ArrayList<LearningNode>();
		int actualNumCols = populateVariablesVector(cols, variablesVector);
		int[][] data = new int[numRows - 1][actualNumCols];
		
		// initialize attributes and learning nodes. Fit them to template net
		init(variablesVector, data, null, net);
		
		// fill the data matrix now that the variables are initialized.
		populateMatrix(getVariablesVectorAsList(), cols, getMatrix(), getRepeatingRows());
		
		br.close();
		isr.close();
		
		
	}
	
	/**
	 * Default constructor initializing variables.
	 * 
	 * @param variablesVector : learning nodes to be considered in training. These
	 *                        can include attributes/columns that represents
	 *                        repetitions of data (compressed data format).
	 * @param data            : training data matrix. Rows (data.length) are data
	 *                        entries, and columns (data[i].length) are
	 *                        attributes/columns. Columns must match the
	 *                        variablesVector entries that are not count columns
	 *                        ({@link LearningNode#getRep()} false).
	 * @param repetitions     : if data is compressed (i.e., variablesVector
	 *                        contains attributes that represent repetition of data
	 *                        rows), then this vector shall indicate how many times
	 *                        each row shall repeat. Use null if variablesVector
	 *                        does not contain repetition attribute.
	 * @param template        : template to be used for the Bayes net structure and
	 *                        random variables.
	 */
	public TextModeConstructionController(List<LearningNode> variablesVector, int[][] data, int[] repetitions,
			ProbabilisticNetwork template) {
		init(variablesVector, data, repetitions, template);
	}

	/**
	 * Initializes attributes.
	 * 
	 * @param variablesVector : learning nodes to be considered in training. These
	 *                        can include attributes/columns that represents
	 *                        repetitions of data (compressed data format).
	 * @param data            : training data matrix. Rows (data.length) are data
	 *                        entries, and columns (data[i].length) are
	 *                        attributes/columns. Columns must match the
	 *                        variablesVector entries whose
	 *                        {@link LearningNode#getRep()} is false, in order: a
	 *                        count column has no column in data.
	 * @param repetitions     : if data is compressed (i.e., variablesVector
	 *                        contains attributes that represent repetition of data
	 *                        rows), then this vector shall indicate how many times
	 *                        each row shall repeat. Use null if variablesVector
	 *                        does not contain repetition attribute.
	 * @param template        : template to be used for the Bayes net structure and
	 *                        random variables.
	 * @throws IllegalArgumentException if data is empty, or its width differs from
	 *                                  the number of non-count columns.
	 * @see #getVariablesVectorAsList()
	 * @see #getRepeatingRows()
	 * @see #getMatrix()
	 */
	protected void init(List<LearningNode> variablesVector, int[][] data, int[] repetitions,
			ProbabilisticNetwork template) {

		// basic assertions
		if (variablesVector == null) {
			throw new NullPointerException("variablesVector == null");
		}
		if (data == null) {
			throw new NullPointerException("data == null");
		}
		if (data.length <= 0) {
			throw new IllegalArgumentException("data.length == 0");
		}
		// The matrix holds one column per data attribute. A count column (compressed data,
		// LearningNode#getRep()) is not a matrix column: its values go to the repetitions
		// array instead, so it is left out of the expected width (issue #390).
		int dataColumns = 0;
		for (LearningNode node : variablesVector) {
			if (!node.getRep()) {
				dataColumns++;
			}
		}
		if (dataColumns != data[0].length) {
			throw new IllegalArgumentException("data[0].length is " + data[0].length + ", but variablesVector has "
					+ dataColumns + " data columns (count columns excluded)");
		}
		
		this.variablesVector = variablesVector;

		// initialize and separate actual nodes from columns representing repetitions
		variables = new ArrayList<LearningNode>(variablesVector.size()); 
		// variables shall contain actual nodes only
		for (LearningNode node : variablesVector) {
			if (node.getParticipa()) {
				if (!node.getRep()) {
					node.setPos(variables.size());
					variables.add(node);
				} else {
					// there are repetitions of rows (see isCompacted())
					compacted = true;
				}
			}
		}

		// array indicating which row (index) shall is repeating how many times (value)
		repeatingRows = repetitions;
		if (isCompacted() && (repeatingRows == null)) {
			repeatingRows = new int[data.length];
		}
		if (isCompacted() && (repeatingRows.length != data.length)) {
			// number of rows must match
			throw new IllegalArgumentException("vector.length != data.length");
		}
		
		// if there is an empty net, states are updated using the empty net.
		if (template != null) {
			for (Node n : variables) {
				Node original = template.getNode(n.getName());
				n.removeStates();
				for (int i = 0; i < original.getStatesSize(); i++) {
					String state = original.getStateAt(i);
					n.appendState(state);
				}
			}
		}

		this.matrix = data;
		
	}

	/**
	 * Reads the value of a count column (compressed data): how many times the current row repeats.
	 * The value is a word since issue #891; a number token is still accepted.
	 *
	 * @param cols : tokenizer positioned on the count value.
	 * @return the count; a value such as {@code 3.0} is read as 3.
	 * @throws NumberFormatException if the value is not a number.
	 */
	protected static int parseCount(StreamTokenizer cols) {
		if (cols.ttype == StreamTokenizer.TT_NUMBER) {
			return (int) cols.nval;
		}
		return (int) Double.parseDouble(cols.sval);
	}

	/** @return every byte of the stream; the caller's stream is read to its end, not closed. */
	private static byte[] readAll(InputStream in) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[8192];
		int n;
		while ((n = in.read(buffer)) != -1) {
			out.write(buffer, 0, n);
		}
		return out.toByteArray();
	}

	/**
	 * Sets the constraints of the StreamTokenizer. These constraint separates the
	 * tokens
	 * 
	 * @param cols
	 *            - A streamTokenizer object
	 */
	public void setColsConstraints(StreamTokenizer cols) {
		// StreamTokenizer parses numbers by default: '0'-'9', '.' and '-' carry a numeric flag that
		// wordChars() does not clear, so "5to12" was read as the number 5 and the word "to12" and
		// rows got extra columns (issue #891). Clear those flags first so that every value, numeric
		// or not, is read as one whole word (a number such as 1 is then the state "1", not "1.0").
		cols.ordinaryChars('0', '9');
		cols.ordinaryChar('.');
		cols.ordinaryChar('-');
		cols.wordChars('A', 'Z');
		cols.wordChars('a', '}');
		cols.wordChars('_', '_');
		cols.wordChars('-', '-');
		// '+' too, so that a signed value such as +1 is one word like -1 (issue #1539); without it '+' was
		// an ordinary character and +1 became the state "0.0" followed by a stray "1".
		cols.wordChars('+', '+');
		cols.wordChars('0', '9');
		cols.wordChars('.', '.');
		cols.wordChars('?', '?');
		cols.quoteChar('\t');
		cols.commentChar('%');
		cols.eolIsSignificant(true);
	}

	/**
	 * Makes the variables vector. The vector is composed by many LearningNode
	 * objects.
	 * 
	 * @param cols
	 *            - A streamTokenizer object.
	 * @param variablesVector 
	 * @return number of columns whose {@link LearningNode#getRep()} == false.
	 * @throws IOException
	 */
	private int populateVariablesVector(StreamTokenizer cols, List<LearningNode> variablesVector) throws IOException {
		int position = 0;

		int ret = 0;
		
		int token = cols.nextToken();
		while (token != StreamTokenizer.TT_EOL && token != StreamTokenizer.TT_EOF) {
			String val;
			if (cols.sval != null) {
				val = cols.sval;
			} else {
				val = String.valueOf(cols.nval);
			}
			LearningNode ln = new LearningNode(val, position);
			ln.setDescription(val);
			ln.setParticipa(true);
			if (val.equals(getCountColumnName())) {
				ln.isRep(true);
			} else {
				ret++;
			}
			variablesVector.add(ln);
			token = cols.nextToken();
			position++;
		}
		return ret;
	}

	/**
	 * Gets the number of rows in the file. This information is relevant because of
	 * the size of the matrix of indexes and the vector of repeated instances.
	 * 
	 * @param br
	 *            - A bufferedReader object
	 * 
	 * @return int - The numbers of rows in the file
	 */
	private int getRowCount(BufferedReader br) {
		int rows = 0;
		try {
			String line = br.readLine();
			while (line != null) {
				line = br.readLine();
				rows++;
				;
			}
		} catch (Exception e) {
		}
		return rows;
	}

	/**
	 * Filtes the variables that will participate of the learning process. This
	 * variables are choose by the user of the program. Remember that the compacted
	 * variable will not participate of the leaning process.
	 * 
	 * @param rows
	 *            - The number of rows of the file.
	 * @deprecated 
	 */
	protected void filterVariablesVector(int rows) {
		int nCols = 0;
		for (int i = 0; i < variablesVector.size(); i++) {
			LearningNode node = (LearningNode) variablesVector.get(i);
			if (node.getParticipa()) {
				if (!node.getRep()) {
					node.setPos(nCols);
					variables.add(node);
					nCols++;
				} else {
					repeatingRows = new int[rows];
					compacted = true;
				}
			}
		}
	
	}

	public boolean isAState(LearningNode node, String statName) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equalsIgnoreCase(statName)) {
				return true;
			}
		}
		return false;
	}

	public int getStatePosition(LearningNode node, String statName) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equalsIgnoreCase(statName)) {
//				if (i == 2) {
//					System.out.println();
//				}
				return i;
			}
		}

		return 0;
	}

	/**
	 * Constructs the matrix of indexes. This matrix is composed by bytes primitive
	 * types occupy fewer memory.
	 * 
	 * @param cols
	 *            - A StreamTokenizer object
	 * 
	 * @param rows
	 *            - The number of rows in the file that constains the database.
	 * @throws IOException
	 */
	private void populateMatrix(List<LearningNode> variablesVector, StreamTokenizer cols, int[][] matrix, int[] repeatingRows) throws IOException {
		boolean missing = false;
		int position = 0;
		String stateName = "";
		LearningNode node;
		if (cols.ttype == StreamTokenizer.TT_EOL) {
			cols.nextToken();
		}
		
		int caseNumber = 0;
		while (cols.ttype != StreamTokenizer.TT_EOF && caseNumber <= matrix.length) {
			while (cols.ttype != StreamTokenizer.TT_EOL && position < variablesVector.size() && caseNumber <= matrix.length) {
				node = (LearningNode) variablesVector.get(position);
				if (node.getRep()) { // <-- if getRep() == true, compressed data
					// the tokenizer reads every value as a word (issue #891), so the count is in sval
					repeatingRows[(int) caseNumber] = parseCount(cols);
				} else if (node.getParticipa()) {
					if (cols.sval != null) {
						stateName = cols.sval;
						if (!isAState(node, stateName)) {
							if (!stateName.equals(getMissingValueToken())) {
								node.adicionaEstado(stateName);
								missing = false;
							} else {
								missing = true;
							}
						} else {
							missing = false;
						}
					} else {
						stateName = String.valueOf(cols.nval);
						if (!isAState(node, stateName)) {
							node.adicionaEstado(stateName);
							missing = false;
						}
					}
					if (!missing) {
						// getEstadoPosicao() returns the number of a state value
						matrix[(int) caseNumber][node.getPos()] = (int) getStatePosition(node, stateName); 

					} else {
						matrix[(int) caseNumber][node.getPos()] = -1;
					}
				}
				cols.nextToken();
				position++;
			}
			caseNumber++;
			while (cols.ttype != StreamTokenizer.TT_EOL && caseNumber < matrix.length) {
				cols.nextToken();
			}
			position = 0;
			cols.nextToken();
		}
	}

	/**
	 * @return the data table.
	 */
	public int[][] getMatrix() {
		return this.matrix;
	}

	/**
	 * @deprecated use {@link #getVariablesList()} instead
	 */
	@Deprecated
	public ArrayList<LearningNode> getVariables() {
		if (this.variables instanceof ArrayList) {
			return (ArrayList<LearningNode>) this.variables;
		}
		return new ArrayList<>(this.variables);
	}

	/**
	 * @return variables/attributes in the training data, not including those
	 *         attributes/columns which represent the number of repetitions of data
	 *         entry in a compressed data format.
	 * @see #isCompacted()
	 * @see #getVariablesVectorAsList()
	 */
	public List<LearningNode> getVariablesList() {
		return this.variables;
	}

	/**
	 * @return {@link #getRepeatingRows()}
	 * @deprecated use {@link #getRepeatingRows()}
	 */
	public int[] getVector() {
		return this.getRepeatingRows();
	}
	
	/**
	 * @return array representing which rows in {@link #getMatrix()} repeats how
	 *         many times (this is used in compressed data). The index indicates the
	 *         row, and the value indicate the number of repetitions.
	 */
	public int[] getRepeatingRows() {
		return this.repeatingRows;
	}

	public long getCaseNumber() {
		return getMatrix().length;
	}

	public boolean isCompacted() {
		return compacted;
	}

	/**
	 * @deprecated use {@link #getVariablesVectorAsList()} instead.
	 */
	@Deprecated
	public ArrayList<LearningNode> getVariablesVector() {
		if (variablesVector instanceof ArrayList) {
			return (ArrayList<LearningNode>) variablesVector;
		}
		// return a copy instead
		return new ArrayList<>(variablesVector);
	}
	
	/**
	 * @return the list of {@link LearningNode} including those attributes that
	 *         represent the number of repetitions in the data in a compressed data
	 *         format.
	 * @see #isCompacted()
	 * @see #getVariablesList()
	 */
	public List<LearningNode> getVariablesVectorAsList() {
		return variablesVector;
	}
	
	/**
	 * @return token to be used to represent a missing value.
	 * @see #DEFAULT_MISSING_VALUE_TOKEN
	 */
	public String getMissingValueToken() {
		return missingValueToken;
	}

	/**
	 * @param missingValueToken :
	 * token to be used to represent a missing value.
	 * @see #DEFAULT_MISSING_VALUE_TOKEN
	 */
	public void setMissingValueToken(String missingValueToken) {
		this.missingValueToken = missingValueToken;
	}

	/**
	 * @return the countColumnName
	 */
	public String getCountColumnName() {
		return countColumnName;
	}

	/**
	 * @param countColumnName the countColumnName to set
	 */
	public void setCountColumnName(String countColumnName) {
		this.countColumnName = countColumnName;
	}
}
