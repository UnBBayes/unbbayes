package unbbayes.learning;

import java.awt.Cursor;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JOptionPane;

import unbbayes.learning.io.CsvDataSet;

import unbbayes.controller.MainController;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.ResourceController;

/**
 * @author Danilo
 * 
 * This class reads the file and constructs the matrix of indexes, the array of
 * repeated instances and initializes the learning process
 */

public class ConstructionController {

	
	private ArrayList<Node> variablesVector;	// TODO use interface java.util.List instead
	private ArrayList<Node> variables;	// TODO use interface java.util.List instead
	private int[] vector;
	private int[][] matrix;
	private long caseNumber;
	private boolean compacted;
	
	/** Default symbol to be used to represent a missing value in the data. */
	public static final String DEFAULT_MISSING_VALUE_TOKEN = "?";
	private String missingValueToken = DEFAULT_MISSING_VALUE_TOKEN;

	private static final Logger LOGGER = Logger.getLogger(ConstructionController.class.getName());

	/** True when the data set was read; false when reading it failed (the error was already reported). */
	private boolean loaded = false;

	/**
	 * Starts the process of read the file, construct and fill the structres
	 * 
	 * @param file -
	 *            The file that contains the data base of cases.
	 * 
	 * @param controller -
	 *            The controller that will be called to continue the process of
	 *            propagate evidences
	 * 
	 * @see MainController
	 * 
	 * @see ChooseVariablesWindow
	 * 
	 * @see CompactFileWindow
	 * 
	 * @see OrdenationWindow
	 * 
	 * @see OrdenationInterarionController
	 * 
	 * @see AlgorithmController
	 * 
	 * @see ProbabilisticController
	 */
	@Deprecated
	public ConstructionController(File file, ProbabilisticNetwork pn) {
		try {
			InputStreamReader isr = new InputStreamReader(openDataSet(file));
			BufferedReader br = new BufferedReader(isr);
			int rows = getRowCount(br);
			br.close();
			isr.close();
			isr = new InputStreamReader(openDataSet(file));
			br = new BufferedReader(isr);
			StreamTokenizer cols = new StreamTokenizer(br);
			setColsConstraints(cols);
			variablesVector = new ArrayList<Node>(); 
			variables = new ArrayList<Node>();
			makeVariablesVector(cols);
			chooseColumns(false);
			filterVariablesVector(rows);
			verificarConsistencia(pn);
			matrix = new int[rows][variables.size()];
			makeMatrix(cols, rows);
			br.close();
			isr.close();
		} catch (Exception e) {
			reportLoadError(file, e);
			return;
		}
		loaded = true;
	}

	@Deprecated
	public ConstructionController(File file) {
		try {
			InputStreamReader isr = new InputStreamReader(openDataSet(file));
			BufferedReader br = new BufferedReader(isr);
			int rows = getRowCount(br);
			br.close();
			isr.close();
			isr = new InputStreamReader(openDataSet(file));
			br = new BufferedReader(isr);
			StreamTokenizer cols = new StreamTokenizer(br);
			setColsConstraints(cols);
			variablesVector = new ArrayList<Node>();
			variables = new ArrayList<Node>();
			makeVariablesVector(cols);
			filterVariablesVector(rows);
			matrix = new int[rows][variables.size()];

			setFrameCursor(Cursor.WAIT_CURSOR);
			// ordenatevector();
			makeMatrix(cols, rows);
			setFrameCursor(Cursor.DEFAULT_CURSOR);
			br.close();
			isr.close();
		} catch (Exception e) {
			reportLoadError(file, e);
			return;
		}
		loaded = true;
	}

	/**
	 * Asks the user which columns the learning uses, in this order (#1857): whether the file is compacted and,
	 * if so, which column counts the rows ({@link CompactFileWindow}, {@link CompactChooseWindow}); then the
	 * class variable, for TAN and BAN; then the variables ({@link ChooseVariablesWindow}). The count column is
	 * chosen first so the next windows do not offer it as a variable. It used to come last, after the
	 * variables window had listed it (contact-lenses3.txt's {@code tot}), and a user who unchecked it there
	 * could not choose it as the count any more. The class variable can't be left out (#3432).
	 *
	 * @param askClass whether to ask for the class variable
	 * @return the class variable; null if none was chosen or {@code askClass} is false. Its index among the columns is not
	 *         its index among the variables learned from, when a column before it is left out (#3432).
	 */
	private Node chooseColumns(boolean askClass) {
		new CompactFileWindow(variablesVector);
		Node classVariable = null;
		if (askClass) {
			int chosen = new ChooseVariablesWindow(variablesVector, 0).classei;
			classVariable = chosen < 0 ? null : variablesVector.get(chosen);
		}
		new ChooseVariablesWindow(variablesVector, classVariable);
		return classVariable;
	}

	private void verificarConsistencia(ProbabilisticNetwork pn) {
		for (int i = 0; i < variables.size(); i++) {
			LearningNode variavel = (LearningNode) variables.get(i);
			Node no = pn.getNode(variavel.getName());
			for (int j = 0; j < no.getStatesSize(); j++) {
				String estado = no.getStateAt(j);
				variavel.adicionaEstado(estado);
			}
		}
	}

	/**
	 * Construction controller for general structure learning
	 * @param file
	 * @param controller
	 */
	public ConstructionController(File file, MainController controller) {
		try {
			InputStreamReader isr = new InputStreamReader(openDataSet(file));
			BufferedReader br = new BufferedReader(isr);
			int rows = getRowCount(br);
			br.close();
			isr.close();
			isr = new InputStreamReader(openDataSet(file));
			br = new BufferedReader(isr);
			StreamTokenizer cols = new StreamTokenizer(br);
			setColsConstraints(cols);
			variablesVector = new ArrayList<Node>();
			variables = new ArrayList<Node>();
			makeVariablesVector(cols);
			chooseColumns(false);
			filterVariablesVector(rows);
			matrix = new int[rows][variables.size()];
			setFrameCursor(Cursor.WAIT_CURSOR);
			makeMatrix(cols, rows);
			setFrameCursor(Cursor.DEFAULT_CURSOR);
			br.close();
			isr.close();
		} catch (Exception e) {
			reportLoadError(file, e);
			return;
		}
		loaded = true;
		List<String> columns = getLearnedColumns(file);
		// with the data, so the window can offer bootstrap averaging (#1863)
		OrdenationWindow ordenationWindow = new OrdenationWindow(variables, matrix, vector, caseNumber, compacted);
		OrdenationInterationController ordenationController = ordenationWindow
				.getController();
		String[] pamp = ordenationController.getPamp();
		variables = ordenationController.getVariables();
		/* Constructs the topology of the net */
//		Date d = new Date();
//		long time = d.getTime();
		boolean learned = learnStructure(() -> {
			if (ordenationController.getBootstrapNetwork() != null) {
				// bootstrap averaging (#1863): the window already learned the averaged network; it becomes the
				// parents, and the rest of the flow (structure step, parameters) is the same
				BootstrapStructureRunner.applyTo(ordenationController.getBootstrapNetwork(), variables);
			} else {
				new AlgorithmController(variables, matrix, vector, caseNumber, pamp, compacted);
			}
		});
		if (!learned) {
			return;
		}
//		Date d2 = new Date();
//		long time1 = d2.getTime();
//		long resul = time1 - time;
		/* Efeito de debug */
//		System.out.println("Resultado = " + resul);
		/* Gives the probability of each node */
		ProbabilisticController probabilisticController = new ProbabilisticController(
				variables, matrix, vector, caseNumber, controller, compacted, columns);
	}

	/**
	 * {@link ConstructionController} used by the
	 * Bayes net augmented naive bayes learning module
	 * @version 1.0
	 * @author Gabriel Guimarães - aluno de IC 2005-2006
	 * @author Marcelo Ladeira - Orientador
	 * @author Patricia Marinho
	 * @throws InvalidParentException 
	 */
	public ConstructionController(File file, MainController controller,
			int classei, boolean cbg) throws InvalidParentException {
		Node classVariable = null;
		try {
			InputStreamReader isr = new InputStreamReader(openDataSet(file));
			BufferedReader br = new BufferedReader(isr);
			int rows = getRowCount(br);
			br.close();
			isr.close();
			isr = new InputStreamReader(openDataSet(file));
			br = new BufferedReader(isr);
			StreamTokenizer cols = new StreamTokenizer(br);
			setColsConstraints(cols);
			variablesVector = new ArrayList<Node>();
			variables = new ArrayList<Node>();
			makeVariablesVector(cols);
			classVariable = chooseColumns(true);
			filterVariablesVector(rows);
			matrix = new int[rows][variables.size()];
			makeMatrix(cols, rows);

			br.close();
			isr.close();
		} catch (Exception e) {
			reportLoadError(file, e);
			return;
		}
		loaded = true;
		List<String> columns = getLearnedColumns(file);
		OrdenationWindow ordenationWindow = new OrdenationWindow(variables);
		OrdenationInterationController ordenationController = ordenationWindow
				.getController();
		String[] pamp = ordenationController.getPamp();
		variables = ordenationController.getVariables();
		int classex = variables.indexOf(classVariable); // after the user may have reordered them (#3432)
		if (!learnStructure(() -> new AlgorithmController(variables, matrix, vector, caseNumber, pamp, compacted,
				classex))) {
			return;
		}
		
		// following commented code was migrated to above AlgorithmController

//		int i, j;
//		j = variables.size();
//		ArrayList<Node> variaveis = new ArrayList<Node>();
//		variaveis.ensureCapacity(j + 1);
//
//		for (i = 0; i < classex; i++)
//			variaveis.add(variables.get(i));
//		for (i = classex; i < j; i++)
//			variaveis.add(variables.get(i));
//
//		for (i = 0; i < j; i++) {
//			// se alguma variavel não é filha da classe então passa a ser!
//			if ((i != classex)
//					&& (!(variaveis.get(classex).isParentOf(variaveis.get(i)))))
//				//variaveis.AddChildTo(classex, variaveis.get(i));
//				variaveis.get(classex).addChild(variaveis.get(i));
//			// se alguma variavel tem como filho a classe--> retirar!
//			if ((variaveis.get(i).isParentOf(variaveis.get(classex))))
//				//variaveis.RemoveParentFrom(classex, i);
//				variaveis.get(i).removeParent(variaveis.get(classex));
//			// se alguma variavel nao tem a classe como pai entao passa a ter
//			if ((!(variaveis.get(i).isChildOf(variaveis.get(classex)))))
//				//variaveis.AddParentTo(i, variaveis.get(classex));
//				variaveis.get(i).addParent(variaveis.get(classex));
//		}
////		variaveis.ClearParentsFrom(classex);
//		variaveis.get(classex).getParents().clear();

		new ProbabilisticController(variables, matrix, vector, caseNumber,
				controller, compacted, columns);
	}

	/**
	 * For TAN
	 * 
	 * @param file
	 * @param controller
	 * @param classe
	 * @author Gabriel Guimarães
	 * @author Patricia
	 * @throws InvalidParentException 
	 */
	public ConstructionController(File file, MainController controller,
			int classei) throws InvalidParentException {
		int classex = 0;
		try {
			InputStreamReader isr = new InputStreamReader(openDataSet(file));
			BufferedReader br = new BufferedReader(isr);
			int rows = getRowCount(br);
			br.close();
			isr.close();
			isr = new InputStreamReader(openDataSet(file));
			br = new BufferedReader(isr);
			StreamTokenizer cols = new StreamTokenizer(br);
			setColsConstraints(cols);
			variablesVector = new ArrayList<Node>();
			variables = new ArrayList<Node>();
			makeVariablesVector(cols);
			Node classVariable = chooseColumns(true);
			filterVariablesVector(rows);
			classex = variables.indexOf(classVariable);
			matrix = new int[rows][variables.size()];
			makeMatrix(cols, rows);

			br.close();
			isr.close();
		} catch (Exception e) {
			reportLoadError(file, e);
			return;
		}
		loaded = true;
		List<String> columns = getLearnedColumns(file);
		
//		new B(variables, matrix, vector, caseNumber, "MDL", "", compacted);
//		CL chowliu = new CL();
//		chowliu.preparar(variables, classex, (int) caseNumber, vector,
//				compacted, matrix);
//		variables = new ArrayList(chowliu.variaveis); // TODO use interface java.util.List instead
//		int i, j;
//		j = variables.size();
//
//		// Adicionar a variavel de classe como pai de todas
//
//		for (i = 0; i < j; i++) {
//			// se alguma variavel não é filha da classe então passa a ser!
//			if ((i != classex)
//					&& (!(variables.get(classex).isParentOf(variables.get(i)))))
//				//variables.AddChildTo(classex, variables.get(i));
//				variables.get(classex).addChild(variables.get(i));
//			// se alguma variavel tem como filho a classe--> retirar!
//			if ((variables.get(i).isParentOf(variables.get(classex))))
//				//variables.RemoveParentFrom(classex, i);
//				variables.get(i).removeParent(variables.get(classex));
//			// se alguma variavel nao tem a classe como pai entao passa a ter
//			if ((!(variables.get(i).isChildOf(variables.get(classex)))))
//				//variables.AddParentTo(i, variables.get(classex));
//				variables.get(i).addParent(variables.get(classex));
//		}
//		//variables.ClearParentsFrom(classex);
//		variables.get(classex).getParents().clear();
		
		// AlgorithmController with following param substitutes the above commented code
		String[] pamp = {
				AlgorithmController.PARADIGMS.TreeAugmented.name(),	// required parameter
				AlgorithmController.SCORING_ALGORITHMS.B.name(),	// optional. Can be empty
				AlgorithmController.METRICS.MDL.name(),				// optional. Can be empty
				""													// optional. Can be empty
			};
		new AlgorithmController(variables, matrix, vector, caseNumber, pamp, compacted, classex);
		

		new ProbabilisticController(variables, matrix, vector, caseNumber,
				controller, compacted, columns);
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

	/**
	 * Opens a data set for reading: a whitespace {@code .txt} as it is, or a CSV file with a header row
	 * converted to that table (#1084). An empty CSV field becomes {@link #DEFAULT_MISSING_VALUE_TOKEN}.
	 *
	 * @param file the data set
	 * @return its whitespace table
	 * @throws IOException if it can't be read
	 * @see CsvDataSet
	 */
	static InputStream openDataSet(File file) throws IOException {
		return CsvDataSet.open(file, DEFAULT_MISSING_VALUE_TOKEN);
	}

	/**
	 * Sets the constraints of the StreamTokenizer. These constraint separates
	 * the tokens
	 * 
	 * @param cols -
	 *            A streamTokenizer object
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
	 * @param cols -
	 *            A streamTokenizer object.
	 */
	private void makeVariablesVector(StreamTokenizer cols) throws IOException {
		int position = 0;
		try {
			while (cols.nextToken() != StreamTokenizer.TT_EOL
					&& cols.ttype != StreamTokenizer.TT_EOF) {
				if (cols.sval != null) {
					variablesVector.add(new LearningNode(cols.sval, position));
					((LearningNode) variablesVector
							.get(variablesVector.size() - 1))
							.setDescription(cols.sval);
					((LearningNode) variablesVector
							.get(variablesVector.size() - 1))
							.setParticipa(true);
				} else {
					variablesVector.add(new LearningNode(
							String.valueOf(cols.nval), position));
					((LearningNode) variablesVector
							.get(variablesVector.size() - 1))
							.setDescription(String.valueOf(cols.nval));
					((LearningNode) variablesVector
							.get(variablesVector.size() - 1))
							.setParticipa(true);
				}
				position++;
			}
		} catch (IOException e) {
			throw e;
		} catch (Exception e) {
			throw new IOException(MessageFormat.format(getResource().getString("dataSetLineError"),
					cols.lineno(), String.valueOf(e.getMessage())), e);
		}
		if (variablesVector.isEmpty()) {
			throw new IOException(getResource().getString("dataSetNoVariables"));
		}
	}

	/**
	 * Gets the number of rows in the file. This information is relevant because
	 * of the size of the matrix of indexes and the vector of repeated
	 * instances.
	 * 
	 * @param br -
	 *            A bufferedReader object
	 * 
	 * @return int - The numbers of rows in the file
	 */
	private int getRowCount(BufferedReader br) throws IOException {
		int rows = 0;
		String line = br.readLine();
		while (line != null) {
			line = br.readLine();
			rows++;
		}
		return rows;
	}

	/**
	 * Filtes the variables that will participate of the learning process. This
	 * variables are choose by the user of the program. Remember that the
	 * compacted variable will not participate of the leaning process.
	 * 
	 * @param rows -
	 *            The number of rows of the file.
	 */
	private void filterVariablesVector(int rows) {
		int nCols = 0;
		for (int i = 0; i < variablesVector.size(); i++) {
			LearningNode aux = (LearningNode) variablesVector.get(i);
			if (aux.getParticipa()) {
				if (!aux.getRep()) {
					aux.setPos(nCols);
					variables.add(aux);
					nCols++;
				} else {
					vector = new int[rows];
					compacted = true;
				}
			}
		}
	}

	/**
	 * @return the names of the columns the variables were read from, as the file writes them and in its order, for
	 *         {@link LearnedFromFileNote} (#3409). A variable from a CSV file can have another name, because the
	 *         reader puts {@code _} for spaces, commas and quotes.
	 */
	List<String> getLearnedColumns(File file) {
		List<String> header = null;
		try {
			header = CsvDataSet.readColumns(file);
		} catch (IOException e) {
			LOGGER.log(Level.WARNING, "Could not read the column names again; the variables' names are used", e);
		}
		boolean sameColumns = header != null && header.size() == variablesVector.size();
		List<String> names = new ArrayList<String>();
		for (int i = 0; i < variablesVector.size(); i++) {
			LearningNode column = (LearningNode) variablesVector.get(i);
			if (column.getParticipa() && !column.getRep()) { // not left out, and not the count of the rows
				names.add(sameColumns ? header.get(i) : column.getName());
			}
		}
		return names;
	}

	/**
	 * Constructs the matrix of indexes. This matrix is composed by bytes
	 * primitive types occupy fewer memory.
	 * 
	 * @param cols -
	 *            A StreamTokenizer object
	 * 
	 * @param rows -
	 *            The number of rows in the file that constains the database.
	 */
	private void makeMatrix(StreamTokenizer cols, int rows) throws IOException {
		boolean missing = false;
		int position = 0;
		String stateName = "";
		LearningNode aux;
		try {
			if (cols.ttype == StreamTokenizer.TT_EOL) {
				cols.nextToken();
			}
			while (cols.ttype != StreamTokenizer.TT_EOF && caseNumber <= rows) {
				while (cols.ttype != StreamTokenizer.TT_EOL
						&& position < variablesVector.size()
						&& caseNumber <= rows) {
					aux = (LearningNode) variablesVector.get(position);
					if (aux.getRep()) {
						// the tokenizer reads every value as a word (issue #891), so the count is in sval
						vector[(int) caseNumber] = parseCount(cols);
					} else if (aux.getParticipa()) {
						if (cols.sval != null) {
							stateName = cols.sval;
							if (!aux.existeEstado(stateName)) {
								if (!stateName.equals(missingValueToken)) {
									aux.adicionaEstado(stateName);
									missing = false;
								} else {
									missing = true;
								}
							} else {
								missing = false;
							}
						} else {
							stateName = String.valueOf(cols.nval);
							if (!aux.existeEstado(stateName)) {
								aux.adicionaEstado(stateName);
								missing = false;
							}
						}
						if (!missing) {
							matrix[(int) caseNumber][aux.getPos()] = (int) aux
									.getEstadoPosicao(stateName);

						} else {
							matrix[(int) caseNumber][aux.getPos()] = -1;
						}
					}
					cols.nextToken();
					position++;
				}
				caseNumber++;
				while (cols.ttype != StreamTokenizer.TT_EOL
						&& caseNumber < rows) {
					cols.nextToken();
				}
				position = 0;
				cols.nextToken();
			}
		} catch (IOException e) {
			throw e;
		} catch (Exception e) {
			throw new IOException(MessageFormat.format(getResource().getString("dataSetLineError"),
					cols.lineno(), String.valueOf(e.getMessage())), e);
		}
		/* Tirar isso. So pra debug */
//		System.out.println("NumeroCasos " + caseNumber);
	}

	/**
	 * @return true if the data set was read. False if reading it failed: the error was then
	 * reported with {@link #reportLoadError(File, Exception)} and no learning was started, so
	 * {@link #getMatrix()}, {@link #getVariables()} and {@link #getVector()} must not be used.
	 */
	public boolean isLoaded() {
		return loaded;
	}

	/**
	 * Reports that the data set could not be read: logs the stack trace and shows the cause to the
	 * user, in the UI language. Called instead of starting the learning algorithm.
	 * Subclasses (and tests) may override it to report the error elsewhere.
	 * @param file the data set file
	 * @param e the cause
	 */
	protected void reportLoadError(File file, Exception e) {
		LOGGER.log(Level.WARNING, "Could not read the learning data set " + file, e);
		setFrameCursor(Cursor.DEFAULT_CURSOR);
		ResourceBundle resource = getResource();
		JOptionPane.showMessageDialog(null, getLoadErrorMessage(file, e),
				resource.getString("dataSetLoadErrorTitle"), JOptionPane.ERROR_MESSAGE);
	}

	/**
	 * @return the message {@link #reportLoadError(File, Exception)} shows: the file name and the
	 * cause, in the UI language.
	 */
	protected String getLoadErrorMessage(File file, Exception e) {
		String cause = e.getMessage();
		if (cause == null || cause.trim().isEmpty()) {
			cause = e.getClass().getSimpleName();
		}
		return MessageFormat.format(getResource().getString("dataSetLoadError"),
				(file == null) ? "" : file.getName(), cause);
	}

	/**
	 * Runs a structure search under the wait cursor. A search that refuses the data, like one that would have to count
	 * more combinations of states than an int holds (#5087), is reported with {@link #reportLearningError(Exception)}.
	 *
	 * @param search the search
	 * @return false if it was refused: the variables then have no structure to go on with
	 */
	protected boolean learnStructure(Runnable search) {
		setFrameCursor(Cursor.WAIT_CURSOR);
		try {
			search.run();
			return true;
		} catch (IllegalStateException e) {
			reportLearningError(e);
			return false;
		} finally {
			setFrameCursor(Cursor.DEFAULT_CURSOR);
		}
	}

	/**
	 * Reports that no network could be learned: logs the stack trace and shows the cause to the user. Subclasses (and
	 * tests) may override it to report the error elsewhere.
	 *
	 * @param e the cause
	 */
	protected void reportLearningError(Exception e) {
		LOGGER.log(Level.WARNING, "Could not learn the network", e);
		setFrameCursor(Cursor.DEFAULT_CURSOR);
		ResourceBundle resource = getResource();
		JOptionPane.showMessageDialog(null, MessageFormat.format(resource.getString("learningError"), e.getMessage()),
				resource.getString("learningErrorTitle"), JOptionPane.ERROR_MESSAGE);
	}

	/** Sets the cursor of the main window, if there is one (there is none in tests and batch use). */
	private static void setFrameCursor(int cursorType) {
		if (UnBBayesFrame.getIUnBBayes() != null) {
			UnBBayesFrame.getIUnBBayes().setCursor(new Cursor(cursorType));
		}
	}

	private static ResourceBundle getResource() {
		return ResourceController.newInstance().getBundle(
				unbbayes.learning.resources.Resources.class.getName());
	}

	public int[][] getMatrix() {
		return this.matrix;
	}

	public ArrayList<Node> getVariables() {
		// TODO use interface java.util.List instead
		return this.variables;
	}

	public int[] getVector() {
		return this.vector;
	}

	public long getCaseNumber() {
		return caseNumber;
	}

	public boolean isCompacted() {
		return compacted;
	}

	public ArrayList<Node> getVariablesVector() {
		// TODO use interface java.util.List instead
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
}
