package unbbayes.learning.gui.extension.virtualevidence;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.MessageFormat;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import unbbayes.controller.FileHistoryController;
import unbbayes.gui.SimpleFileFilter;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.FileExtensionIODelegator.MoreThanOneCompatibleIOException;
import unbbayes.io.OwnerAwareFileExtensionIODelegator;
import unbbayes.learning.LearningWindows;
import unbbayes.learning.virtualevidence.CSVLikelihoodEvidenceParameterLearning;
import unbbayes.learning.virtualevidence.VirtualEvidenceParameterLearning;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.Debug;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.UnBBayesModuleBuilder;

/**
 * This class converts the likelihood evidence parameter Learning tool to a
 * UnBBayes module
 * 
 * @author Shou Matsumoto
 * 
 */
public class LikelihoodParameterLearningModule extends UnBBayesModule implements UnBBayesModuleBuilder {

	private static final long serialVersionUID = -125226590208040072L;

	/** Load resource file from this package */
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());

	private BaseIO io;

	private ProbabilisticNetwork pn;

	private File netFileFromUnBBayesFrame = null;

	private VirtualEvidenceParameterLearning learningComponent = null;

	/**
	 * Default constructor
	 */
	public LikelihoodParameterLearningModule() {
		super();

		this.setName(LearningWindows.text("likelihoodParameterLearningName"));

		// This module is a wizard started from the Tools menu: it asks for the network and the
		// data itself (see #runWizard(File)). It must not claim any file type, or File > Open
		// asks every Learning user to choose between it and the Bayesian network editor for each
		// .net file (issue #565). So its I/O delegates to nothing.
		this.io = new OwnerAwareFileExtensionIODelegator(this);
		((OwnerAwareFileExtensionIODelegator) this.io).getDelegators().clear();

		this.setVisible(false); // this module should not be visible
	}

	/**
	 * @param title
	 */
	public LikelihoodParameterLearningModule(String title) {
		this();
		this.setTitle(title);
		this.setName(title);
	}

	@Override
	public String getModuleName() {
		return this.getName();
	}

	@Override
	public UnBBayesModule openFile(File file) throws IOException {
		this.setNetFileFromUnBBayesFrame(file);
		// after some time, #setUnBBayesFrame will be called and file choosers
		// will be triggered.
		return this;
	}

	@Override
	public UnBBayesModule buildUnBBayesModule() {
		return this;
	}

	/**
	 * @return an I/O that supports no file, so that File &gt; Open never routes a file to this
	 *         module (issue #565). The wizard loads networks with
	 *         {@link VirtualEvidenceParameterLearning#getNetworkIO()} instead.
	 */
	@Override
	public BaseIO getIO() {
		return this.io;
	}

	@Override
	public Graph getPersistingGraph() {
		return this.pn;
	}

	@Override
	public void setUnbbayesFrame(UnBBayesFrame unbbayesFrame) {
		super.setUnbbayesFrame(unbbayesFrame);
		try {
			// this is a workaround to trigger file choosers only when we know
			// UnBBayesFrame is available.
			if (this.getUnbbayesFrame() != null) {
				// if openFile was called once, getNetFileFromUnBBayesFrame will
				// return non-null value.
				Graph trainedNet = runWizard(this.getNetFileFromUnBBayesFrame());

				// open the trained network in the GUI
				if (trainedNet instanceof ProbabilisticNetwork) {
					getUnbbayesFrame().getController().showProbabilisticNetwork((ProbabilisticNetwork) trainedNet);
				} else {
					Debug.println(getClass(),
							"Skipping the visualization of the trained network in the GUI. The resulting network was: "
									+ trainedNet);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
			JOptionPane.showMessageDialog(getUnbbayesFrame(), e.getMessage(), resource.getString("error"),
					JOptionPane.ERROR_MESSAGE);
		}

		// free
		unbbayesFrame.getDesktop().remove(this);
		this.dispose();
	}

	/**
	 * It just triggers a series of file choosers in order to collect the necessary
	 * files to start learning. Please, note that at this point
	 * {@link #getUnbbayesFrame()} must return a non-null value;
	 * 
	 * @param netFile : the network to perform parameter learning. If set to null, a
	 *                filechooser will be used to collect it from user.
	 * 
	 * @return the trained network
	 */
	protected Graph runWizard(File netFile) throws IOException {

		// retrieve/store file history
		FileHistoryController fileHistoryController = FileHistoryController.getInstance();

		// extract the learning component and the I/O class to use for loading BN
		VirtualEvidenceParameterLearning learning = getLearningComponent();
		BaseIO io = learning.getNetworkIO();

		// load network file
		if (netFile == null) {
			Debug.println(getClass(), "Choosing the net file to train.");

			// choose the net file
			String[] nets = io.getSupportedFileExtensions(true);
			JFileChooser chooser = new JFileChooser(fileHistoryController.getCurrentDirectory());
			chooser.setDialogTitle(LearningWindows.text("openNetworkToTrain"));
			chooser.setDialogType(JFileChooser.OPEN_DIALOG);
			chooser.setMultiSelectionEnabled(false);
			SimpleFileFilter filter = new SimpleFileFilter(nets, io.getSupportedFilesDescription(true));
			chooser.addChoosableFileFilter(filter);
			chooser.setFileFilter(filter);

			int option = chooser.showOpenDialog(getUnbbayesFrame());
			if (option == JFileChooser.APPROVE_OPTION) {
				// user has chosen a data set
				netFile = chooser.getSelectedFile();
				// store file history
				fileHistoryController.setCurrentDirectory(chooser.getCurrentDirectory());
			} else {
				// user has cancelled
				Debug.println(getClass(), "User has cancelled operation to choose the network to train.");
				return null;
			}

		}

		// use the learning component to load the network
		Debug.println(getClass(), "Loading the net file: " + netFile);
		Graph graph = null;
		try {
			graph = learning.getNetworkIO().load(netFile);
		} catch (MoreThanOneCompatibleIOException e) {
			// More than one I/O was found to be compatible. Ask user to select one.
			String[] possibleValues = FileExtensionIODelegator.getNamesFromIOs(e.getIOs());
			String selectedValue = (String) JOptionPane.showInputDialog(this, resource.getString("IOConflictMessage"),
					resource.getString("IOConflictTitle"), JOptionPane.INFORMATION_MESSAGE, null, possibleValues,
					possibleValues[0]);
			if (selectedValue != null) {
				graph = FileExtensionIODelegator.findIOByName(e.getIOs(), selectedValue).load(netFile);
			} else {
				Debug.println(getClass(), "User has cancelled operation to choose the component to load the network.");
				return null;
			}
		}
		if (graph == null) {
			throw new IOException("Could not load network from file " + netFile);
		}

		// choose the data file
		File dataFile = chooseTrainingData(fileHistoryController);
		if (dataFile == null) {
			return null;
		}

		// read the training data and perform parameter learning
		Debug.println(getClass(), "Reading data file: " + dataFile);
		try (InputStream stream = new BufferedInputStream(new FileInputStream(dataFile))) {
			learning.setNet(graph);
			learning.setData(stream);
			if (learning instanceof CSVLikelihoodEvidenceParameterLearning) {
				((CSVLikelihoodEvidenceParameterLearning) learning).setGuessConfirmation(this::confirmGuessedStates);
			}
			learning.run();
		}
		if (learning instanceof CSVLikelihoodEvidenceParameterLearning
				&& ((CSVLikelihoodEvidenceParameterLearning) learning).isCancelled()) {
			return null;
		}
		showWarnings(learning);

		return learning.getNet();
	}

	/**
	 * Asks, before any table changes, whether the guessed true states are right (#4532).
	 * 
	 * @param guesses : each clue with the state that its numbers will count for
	 * @return true if the user chose <i>Continue</i>; false for <i>Cancel</i> or a closed question
	 */
	protected boolean confirmGuessedStates(Map<String, String> guesses) {
		Object[] buttons = { LearningWindows.text("guessedStatesContinue"), LearningWindows.text("guessedStatesCancel") };
		JTextArea text = new JTextArea(guessedStatesQuestion(guesses));
		text.setEditable(false);
		text.setOpaque(false);
		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setColumns(50);
		// with many clues the question scrolls instead of leaving the screen
		text.setRows(Math.min(guesses.size() + 7, 18));
		text.setCaretPosition(0);
		JScrollPane scroll = new JScrollPane(text);
		scroll.setBorder(null);
		return JOptionPane.showOptionDialog(getUnbbayesFrame(), scroll, LearningWindows.text("guessedStatesTitle"),
				JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, buttons, buttons[0]) == 0;
	}

	/** @return the text of {@link #confirmGuessedStates(Map)} */
	static String guessedStatesQuestion(Map<String, String> guesses) {
		StringBuilder clues = new StringBuilder();
		for (Map.Entry<String, String> guess : guesses.entrySet()) {
			clues.append('\n').append(guess.getKey()).append(": ").append(guess.getValue());
		}
		return MessageFormat.format(LearningWindows.text("guessedStatesMessage"), clues.toString());
	}

	/**
	 * Asks for the CSV file with the training data.
	 *
	 * @param fileHistoryController : remembers the folder of the file chooser
	 * @return the chosen file, or null if the user cancelled
	 */
	protected File chooseTrainingData(FileHistoryController fileHistoryController) {
		// choose the data file
		Debug.println(getClass(), "Choosing the training data file.");
		File dataFile = null;
		String[] nets = new String[] { "csv" };
		JFileChooser chooser = new JFileChooser(fileHistoryController.getCurrentDirectory());
		chooser.setDialogTitle(LearningWindows.text("openTrainingData"));
		chooser.setDialogType(JFileChooser.OPEN_DIALOG);
		chooser.setMultiSelectionEnabled(false);
		SimpleFileFilter filter = new SimpleFileFilter(nets, "CSV data files");
		chooser.addChoosableFileFilter(filter);
		chooser.setFileFilter(filter);

		int option = chooser.showOpenDialog(getUnbbayesFrame());
		if (option == JFileChooser.APPROVE_OPTION) {
			// user has chosen a data set
			dataFile = chooser.getSelectedFile();
			// store file history
			fileHistoryController.setCurrentDirectory(chooser.getCurrentDirectory());
		} else {
			// user has cancelled
			Debug.println(getClass(), "User has cancelled operation to choose the training data.");
		}

		return dataFile;
	}

	/**
	 * Tells the user which cells of the training data were not used (issue #374), and which states of the class had no
	 * record (#4238).
	 */
	private void showWarnings(VirtualEvidenceParameterLearning learning) {
		String message = warnings(learning);
		if (message != null) {
			JOptionPane.showMessageDialog(getUnbbayesFrame(), message, LearningWindows.text("skippedCellsTitle"),
					JOptionPane.WARNING_MESSAGE);
		}
	}

	/** @return the text of {@link #showWarnings}, or null if there is nothing to say */
	static String warnings(VirtualEvidenceParameterLearning learning) {
		if (!(learning instanceof CSVLikelihoodEvidenceParameterLearning)) {
			return null;
		}
		CSVLikelihoodEvidenceParameterLearning learner = (CSVLikelihoodEvidenceParameterLearning) learning;
		StringBuilder message = new StringBuilder();
		java.util.List<String> states = learner.getClassStatesWithoutRecords();
		if (!states.isEmpty()) {
			message.append(MessageFormat.format(LearningWindows.text("classStatesWithoutRecords"), String.join(", ", states)));
		}
		java.util.List<String> skipped = learner.getSkippedCells();
		if (!skipped.isEmpty()) {
			if (message.length() > 0) {
				message.append("\n\n");
			}
			message.append(MessageFormat.format(LearningWindows.text("skippedCellsMessage"), skipped.size()));
			int shown = Math.min(skipped.size(), 10);
			for (int i = 0; i < shown; i++) {
				message.append("\n").append(skipped.get(i));
			}
			if (shown < skipped.size()) {
				message.append("\n")
						.append(MessageFormat.format(LearningWindows.text("skippedCellsAndMore"), skipped.size() - shown));
			}
		}
		return (message.length() == 0) ? null : message.toString();
	}

	/**
	 * This is allays invisible.
	 */
	@Override
	public void setVisible(boolean flag) {
		super.setVisible(false);
	}

	/**
	 * @return the netFileFromUnBBayesFrame
	 */
	public File getNetFileFromUnBBayesFrame() {
		return netFileFromUnBBayesFrame;
	}

	/**
	 * @param netFileFromUnBBayesFrame the netFileFromUnBBayesFrame to set
	 */
	public void setNetFileFromUnBBayesFrame(File netFileFromUnBBayesFrame) {
		this.netFileFromUnBBayesFrame = netFileFromUnBBayesFrame;
	}

	/**
	 * @return the learningComponent
	 */
	public VirtualEvidenceParameterLearning getLearningComponent() {
		if (learningComponent == null) {
			learningComponent = CSVLikelihoodEvidenceParameterLearning.getInstance();
		}
		return learningComponent;
	}

	/**
	 * @param learningComponent the learningComponent to set
	 */
	public void setLearningComponent(VirtualEvidenceParameterLearning learningComponent) {
		this.learningComponent = learningComponent;
	}

}
