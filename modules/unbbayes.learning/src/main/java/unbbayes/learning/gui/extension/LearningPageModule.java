package unbbayes.learning.gui.extension;

import java.awt.Desktop;
import java.awt.Dimension;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.Consumer;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.event.InternalFrameAdapter;
import javax.swing.event.InternalFrameEvent;
import javax.swing.event.InternalFrameListener;
import javax.swing.filechooser.FileNameExtensionFilter;

import unbbayes.controller.FileHistoryController;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.PageWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.io.BaseIO;
import unbbayes.learning.api.LearningRequest;
import unbbayes.learning.api.LearningSettings;
import unbbayes.learning.gui.page.DataStep;
import unbbayes.learning.gui.page.LearnChoices;
import unbbayes.learning.gui.page.LearnStep;
import unbbayes.learning.gui.page.ReviewStep;
import unbbayes.learning.gui.page.LearnedFrom;
import unbbayes.learning.gui.page.LearningPage;
import unbbayes.learning.gui.page.PageResources;
import unbbayes.learning.gui.page.VariablesStep;
import unbbayes.learning.gui.page.StartTask;
import unbbayes.learning.gui.page.ClassifierStep;
import unbbayes.prs.Graph;
import unbbayes.util.extension.UnBBayesModule;

/**
 * The tab of the new window that has the Learning page (#1155). It is a {@link PageWindow}: there is nothing in it to
 * save, and only one is open.
 */
public class LearningPageModule extends UnBBayesModule implements PageWindow {

	private static final long serialVersionUID = 1L;

	private final ResourceBundle words = ResourceBundle.getBundle(PageResources.class.getName(), Locale.getDefault(),
			PageResources.class.getClassLoader());

	private LearningPage page;
	private String fileName;
	/** The title of the task in the tab, for the question before it is closed. */
	private String taskTitle;
	/** Takes away the <i>Learn again…</i> of each open network that still has one. */
	private final List<Runnable> links = new ArrayList<Runnable>();
	private final List<Runnable> watches = new ArrayList<Runnable>();

	LearningPageModule(String name) {
		setName(name);
	}

	@Override
	public void setUnbbayesFrame(UnBBayesFrame unbbayesFrame) {
		super.setUnbbayesFrame(unbbayesFrame);
		StartTask network = new StartTask("network", words.getString("learnNetworkTitle"),
				words.getString("learnNetworkText"), words.getString("chooseData"), LearningPage.networkPicture(), () -> {
					try {
						chooseData(this::open);
					} catch (Throwable t) {
						showError(t);
					}
				});
		StartTask classifier = new StartTask("classifier", words.getString("learnClassifierTitle"),
				words.getString("learnClassifierText"), words.getString("chooseData"), LearningPage.classifierPicture(), () -> {
					try {
						chooseData(this::openClassifier);
					} catch (Throwable t) {
						showError(t);
					}
				});
		page = new LearningPage(words, Arrays.asList(network, classifier), () -> browse(words.getString("helpAddress")));
		page.addPropertyChangeListener(LearningPage.TITLE, e -> setTitle(page.getTitle()));
		setTitle(page.getTitle());
		setContentPane(page);
		setResizable(true);
		setClosable(true);
		setMaximizable(true);
		Dimension room = unbbayesFrame.getDesktop().getSize();
		setSize(room.width > 0 ? room.width : 900, room.height > 0 ? room.height : 600);
		setVisible(true);
		moveToFront();
		try {
			setSelected(true);
		} catch (java.beans.PropertyVetoException e) {
			// another window keeps the focus
		}
		SwingUtilities.invokeLater(page::focusStart);
	}

	/** Asks for a data file and starts a task with it. */
	private void chooseData(Consumer<File> start) {
		if (!mayLeaveTask(null)) {
			return;
		}
		FileHistoryController history = FileHistoryController.getInstance();
		JFileChooser chooser = new JFileChooser(history.getCurrentDirectory());
		chooser.addChoosableFileFilter(new FileNameExtensionFilter(words.getString("chooseFilter"), "txt", "csv"));
		if (chooser.showOpenDialog(getUnbbayesFrame()) == JFileChooser.APPROVE_OPTION) {
			history.setCurrentDirectory(chooser.getCurrentDirectory());
			start.accept(chooser.getSelectedFile());
		}
	}

	/** Starts with a data file that was opened or dropped, after the question of <i>Choose a data file…</i>. */
	void openData(File data) {
		if (data.getName().toLowerCase(java.util.Locale.ROOT).endsWith(LearningSettings.EXTENSION)) {
			openSettings(data);
		} else if (mayLeaveTask(data)) {
			open(data);
		}
	}

	/**
	 * @param next the data file that was already chosen, or null when one is still to be chosen
	 * @return whether nothing would be lost by another file, or the person says so
	 */
	private boolean mayLeaveTask(File next) {
		if (page.hasChanges()) {
			String text = next == null ? MessageFormat.format(words.getString("otherFileText"), fileName)
					: MessageFormat.format(words.getString("openedFileText"), fileName, next.getName());
			Object[] answers = { words.getString(next == null ? "chooseAnother" : "useOpenedFile"),
					unbbayes.util.ResourceController.newInstance()
							.getBundle(unbbayes.gui.resources.GuiResources.class.getName()).getString("closeCancel") };
			if (JOptionPane.showOptionDialog(getUnbbayesFrame(),
					text, words.getString("otherFileTitle"),
					JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null, answers, answers[1]) != 0) {
				return false;
			}
		}
		return true;
	}

	/** Opens a settings file: reads the data beside it, or asks for them, and shows step 3 with every choice made. */
	private void openSettings(File file) {
		LearningSettings settings;
		try {
			settings = LearningSettings.read(file);
		} catch (java.io.IOException e) {
			JOptionPane.showMessageDialog(getUnbbayesFrame(), words.getString("notSettings"), file.getName(),
					JOptionPane.ERROR_MESSAGE);
			return;
		}
		File data = new File(file.getAbsoluteFile().getParentFile(), new File(settings.getDataName()).getName());
		if (!data.isFile()) {
			data = askForData(file.getAbsoluteFile().getParentFile(), settings.getDataName());
		}
		while (data != null) {
			String missing;
			try {
				missing = missingColumn(settings, data);
			} catch (java.io.IOException | RuntimeException e) {
				JOptionPane.showMessageDialog(getUnbbayesFrame(),
						MessageFormat.format(words.getString("cannotRead"), data.getName()), file.getName(),
						JOptionPane.ERROR_MESSAGE);
				return;
			}
			if (missing == null) {
				break;
			}
			Object[] answers = { words.getString("chooseTheData"), unbbayes.util.ResourceController.newInstance()
					.getBundle(unbbayes.gui.resources.GuiResources.class.getName()).getString("closeCancel") };
			if (JOptionPane.showOptionDialog(getUnbbayesFrame(),
					MessageFormat.format(words.getString("noColumnForSettings"), missing), file.getName(),
					JOptionPane.YES_NO_OPTION, JOptionPane.ERROR_MESSAGE, null, answers, answers[0]) != 0) {
				return;
			}
			data = askForData(data.getParentFile(), settings.getDataName());
		}
		if (data == null) {
			return;
		}
		// all of the file is checked against the data before the task is touched
		try {
			settings.on(settings.reader(data).read());
		} catch (java.io.IOException e) {
			JOptionPane.showMessageDialog(getUnbbayesFrame(),
					MessageFormat.format(words.getString("cannotRead"), data.getName()), file.getName(),
					JOptionPane.ERROR_MESSAGE);
			return;
		} catch (RuntimeException e) {
			JOptionPane.showMessageDialog(getUnbbayesFrame(), words.getString("notSettings"), file.getName(),
					JOptionPane.ERROR_MESSAGE);
			return;
		}
		if (mayLeaveTask(data)) {
			try {
				apply(settings, file, data);
			} catch (java.io.IOException | RuntimeException e) {
				showError(e);
			}
		}
	}

	static String missingColumn(LearningSettings settings, File data) throws java.io.IOException {
		List<String> names = settings.reader(data).countColumn(null).read().getNames();
		for (String name : settings.getColumns()) {
			if (!names.contains(name)) {
				return name;
			}
		}
		return null;
	}

	private File askForData(File folder, String wanted) {
		JFileChooser chooser = new JFileChooser(folder);
		chooser.setDialogTitle(wanted);
		chooser.addChoosableFileFilter(new FileNameExtensionFilter(words.getString("chooseFilter"), "txt", "csv"));
		return chooser.showOpenDialog(getUnbbayesFrame()) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
	}

	/** Fills the steps from the settings and shows step 3. The data must have the settings' columns. */
	void apply(LearningSettings settings, File file, File data) throws java.io.IOException {
		open(data);
		dataStep.use(settings.reader(data));
		variablesStep.choose(settings.getVariables());
		unbbayes.learning.api.LearningData read = dataStep.data();
		List<String> notes = new ArrayList<String>(2);
		if (!settings.hasRowsOf(read)) {
			notes.add(words.getString("otherRows"));
		}
		if (!settings.getVersion().equals(LearningSettings.currentVersion())) {
			notes.add(MessageFormat.format(words.getString("otherVersion"), settings.getVersion(),
					LearningSettings.currentVersion()));
		}
		LearningRequest asked = settings.on(read);
		// what the steps can't take is said, and then the line that says where the choices come from is not
		boolean whole = true;
		List<String> lost = new ArrayList<String>(asked.getVariables());
		lost.removeAll(variablesStep.getVariables());
		for (String column : lost) {
			notes.add(MessageFormat.format(words.getString("leftOut"), column));
			whole = false;
		}
		if (!LearnChoices.canShow(asked)) {
			notes.add(MessageFormat.format(words.getString("notAllShown"), file.getName()));
			whole = false;
		}
		learnStep.openSettings(asked,
				whole ? MessageFormat.format(words.getString("choicesFrom"), file.getName()) : "", notes);
		page.open(1);
		page.open(2);
	}

	private DataStep dataStep;
	private VariablesStep variablesStep;
	private LearnStep learnStep;

	/** Starts <i>Learn a network</i> with a data file. */
	public void open(File data) {
		fileName = data.getName();
		DataStep[] made = new DataStep[1];
		DataStep.waiting(getUnbbayesFrame(), () -> made[0] = new DataStep(words, data, () -> chooseData(this::open)));
		DataStep read = made[0];
		VariablesStep variables = new VariablesStep(words, read::data, read::request);
		LearnStep learn = new LearnStep(words, variables::request);
		dataStep = read;
		variablesStep = variables;
		learnStep = learn;
		String name = data.getName().replaceFirst("(?<=.)\\.[^.]*$", "");
		learn.whenLearned(() -> {
			endLinks(); // an earlier network's link would now lead to the choices of this one
			putClientProperty(PageWindow.READY, MessageFormat.format(words.getString("readyElsewhere"), name));
		});
		endLinks();
		lastOpened = null; // a network of the task before says nothing about this one
		learn.onOpen((network, request) -> {
			try {
				NetworkWindow window = getUnbbayesFrame().openUnsaved(network, name,
						data.getAbsoluteFile().getParentFile());
				LearnedFrom from = new LearnedFrom(words, data.getName(), request, () -> learnAgain(learn));
				// the link lives with the network's tab, so it holds neither this tab nor its page
				from.onSave(words.getString("saveSettings"), saving(getUnbbayesFrame(), words, request, data));
				window.setPanelSection(from);
				page.kept();
				lastOpened = window;
				List<Runnable> gone = new ArrayList<Runnable>(2);
				InternalFrameListener closed = new InternalFrameAdapter() {
					@Override
					public void internalFrameClosed(InternalFrameEvent e) {
						links.remove(gone.get(0)); // or the closed network would be kept
						watches.remove(gone.get(1));
						if (lastOpened == window) {
							lastOpened = null;
							if (window.getFile() == null) {
								page.lost(); // it was never saved
							}
						}
					}
				};
				gone.add(() -> {
					from.linkGone();
					window.setPanelSection(from);
				});
				// it outlives the link: also after another run, closing the network unsaved loses what it held
				gone.add(() -> window.removeInternalFrameListener(closed)); // or the network would keep this tab
				links.add(gone.get(0));
				watches.add(gone.get(1));
				window.addInternalFrameListener(closed);
			} catch (Throwable t) {
				showError(t);
			}
		});
		taskTitle = words.getString("learnNetworkTitle");
		page.start(taskTitle, Arrays.asList(read, variables, learn, new ReviewStep(words, learn)),
				data.getName());
	}

	/** Starts <i>Learn a classifier</i> with a data file. */
	public void openClassifier(File data) {
		fileName = data.getName();
		DataStep[] made = new DataStep[1];
		DataStep.waiting(getUnbbayesFrame(),
				() -> made[0] = new DataStep(words, data, () -> chooseData(this::openClassifier)));
		DataStep read = made[0];
		read.forClassifier();
		VariablesStep variables = new VariablesStep(words, read::data, read::request, true);
		String name = data.getName().replaceFirst("(?<=.)\\.[^.]*$", "");
		Runnable ready = () -> putClientProperty(PageWindow.READY,
				MessageFormat.format(words.getString("readyElsewhere"), name));
		ClassifierStep learn = new ClassifierStep(words, variables, ready, network -> {
			try {
				getUnbbayesFrame().openUnsaved(network, name, data.getAbsoluteFile().getParentFile());
				page.kept(); // the new network has its own question before it is lost
			} catch (Throwable t) {
				showError(t);
			}
		});
		endLinks();
		lastOpened = null;
		taskTitle = words.getString("learnClassifierTitle");
		page.start(taskTitle, Arrays.asList(read, variables, learn), data.getName());
	}

	/** The network that was opened last from this tab. */
	private NetworkWindow lastOpened;

	/** <i>Save the settings…</i>: asks where, beside the data file, and writes the choices. */
	private static Runnable saving(UnBBayesFrame frame, ResourceBundle words, LearningRequest request, File data) {
		return () -> saveSettings(frame, words, request, data);
	}

	private static void saveSettings(UnBBayesFrame frame, ResourceBundle words, LearningRequest request, File data) {
		File suggested = new File(data.getAbsoluteFile().getParentFile(),
				data.getName().replaceFirst("(?<=.)\\.[^.]*$", "") + LearningSettings.EXTENSION);
		JFileChooser chooser = new JFileChooser(suggested.getParentFile());
		chooser.setSelectedFile(suggested);
		if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		File file = chooser.getSelectedFile();
		if (!file.getName().endsWith(LearningSettings.EXTENSION)) {
			file = new File(file.getParentFile(), file.getName() + LearningSettings.EXTENSION);
		}
		if (file.exists() && JOptionPane.showConfirmDialog(frame,
				MessageFormat.format(words.getString("replaceSettings"), file.getName()),
				words.getString("saveSettings"), JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
			return;
		}
		try {
			LearningSettings.write(file, request, data.getName(), LearningSettings.currentVersion());
		} catch (Throwable t) {
			JOptionPane.showMessageDialog(frame, t.getMessage(), words.getString("saveSettings"), JOptionPane.ERROR_MESSAGE);
		}
	}

	/** Shows step 3 of the task in this tab, with its choices. */
	private void learnAgain(LearnStep learn) {
		try {
			setIcon(false);
			setSelected(true);
		} catch (java.beans.PropertyVetoException e) {
			// another window keeps the focus
		}
		moveToFront();
		page.open(2);
		learn.learnAgain();
	}

	private void endLinks() {
		links.forEach(Runnable::run);
		links.clear();
	}

	@Override
	public CloseQuestion getCloseQuestion() {
		return page != null && page.hasChanges()
				? new CloseQuestion(
						MessageFormat.format(words.getString("leaveTitle"), taskTitle),
						words.getString("leaveText"), words.getString("leave"))
				: null;
	}

	@Override
	public void dispose() {
		if (page != null) {
			page.close();
		}
		endLinks();
		watches.forEach(Runnable::run);
		watches.clear();
		super.dispose();
	}

	/** @return the page */
	public LearningPage getPage() {
		return page;
	}

	@Override
	public String getSaveOffReason() {
		return words.getString("saveOff");
	}

	@Override
	public String getModuleName() {
		return getName();
	}

	/** Files are opened by {@link LearningModule}, not by the page. */
	@Override
	public UnBBayesModule openFile(File file) throws IOException {
		return new LearningModule().openFile(file);
	}

	@Override
	public BaseIO getIO() {
		return null;
	}

	@Override
	public Graph getPersistingGraph() {
		return null;
	}

	private void browse(String address) {
		try {
			Desktop.getDesktop().browse(new URI(address));
		} catch (Exception e) {
			JOptionPane.showMessageDialog(getUnbbayesFrame(), address);
		}
	}

	private void showError(Throwable t) {
		t.printStackTrace();
		JOptionPane.showMessageDialog(getUnbbayesFrame(),
				t.getMessage() != null ? t.getMessage() : words.getString("stepFailed"),
				unbbayes.util.ResourceController.newInstance()
						.getBundle(unbbayes.gui.resources.GuiResources.class.getName()).getString("error"),
				JOptionPane.ERROR_MESSAGE);
	}
}
