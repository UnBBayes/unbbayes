package unbbayes.learning.gui.extension;

import java.awt.Desktop;
import java.awt.Dimension;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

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
import unbbayes.learning.gui.page.LearnStep;
import unbbayes.learning.gui.page.ReviewStep;
import unbbayes.learning.gui.page.LearnedFrom;
import unbbayes.learning.gui.page.LearningPage;
import unbbayes.learning.gui.page.PageResources;
import unbbayes.learning.gui.page.VariablesStep;
import unbbayes.learning.gui.page.StartTask;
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
	/** Takes away the <i>Learn again…</i> of each open network that still has one. */
	private final List<Runnable> links = new ArrayList<Runnable>();
	private final List<Runnable> watches = new ArrayList<Runnable>();
	private final List<Runnable> settingsLinks = new ArrayList<Runnable>();

	LearningPageModule(String name) {
		setName(name);
	}

	@Override
	public void setUnbbayesFrame(UnBBayesFrame unbbayesFrame) {
		super.setUnbbayesFrame(unbbayesFrame);
		StartTask network = new StartTask("network", words.getString("learnNetworkTitle"),
				words.getString("learnNetworkText"), words.getString("chooseData"), LearningPage.networkPicture(), () -> {
					try {
						chooseData();
					} catch (Throwable t) {
						showError(t);
					}
				});
		page = new LearningPage(words, Collections.singletonList(network), () -> browse(words.getString("helpAddress")));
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

	/** Asks for a data file and starts <i>Learn a network</i> with it. */
	private void chooseData() {
		if (!mayLeaveTask(null)) {
			return;
		}
		FileHistoryController history = FileHistoryController.getInstance();
		JFileChooser chooser = new JFileChooser(history.getCurrentDirectory());
		chooser.addChoosableFileFilter(new FileNameExtensionFilter(words.getString("chooseFilter"), "txt", "csv"));
		if (chooser.showOpenDialog(getUnbbayesFrame()) == JFileChooser.APPROVE_OPTION) {
			history.setCurrentDirectory(chooser.getCurrentDirectory());
			open(chooser.getSelectedFile());
		}
	}

	/** Starts with a data file that was opened or dropped, after the question of <i>Choose a data file…</i>. */
	void openData(File data) {
		if (mayLeaveTask(data)) {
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

	/** Starts <i>Learn a network</i> with a data file. */
	public void open(File data) {
		fileName = data.getName();
		DataStep[] made = new DataStep[1];
		DataStep.waiting(getUnbbayesFrame(), () -> made[0] = new DataStep(words, data, this::chooseData));
		DataStep read = made[0];
		VariablesStep variables = new VariablesStep(words, read::data, read::request);
		LearnStep learn = new LearnStep(words, variables::request);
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
				from.onSave(words.getString("saveSettings"), () -> saveSettings(request, data));
				window.setPanelSection(from);
				page.kept();
				lastOpened = window;
				Runnable forget = () -> {
					from.settingsGone(); // the link holds the data
					window.setPanelSection(from);
				};
				List<Runnable> gone = new ArrayList<Runnable>(2);
				InternalFrameListener closed = new InternalFrameAdapter() {
					@Override
					public void internalFrameClosed(InternalFrameEvent e) {
						links.remove(gone.get(0)); // or the closed network would be kept
						watches.remove(gone.get(1));
						if (settingsLinks.remove(forget)) {
							forget.run();
						}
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
				settingsLinks.add(forget);
				links.add(gone.get(0));
				watches.add(gone.get(1));
				window.addInternalFrameListener(closed);
			} catch (Throwable t) {
				showError(t);
			}
		});
		page.start(words.getString("learnNetworkTitle"), Arrays.asList(read, variables, learn, new ReviewStep(words, learn)),
				data.getName());
	}

	/** The network that was opened last from this tab. */
	private NetworkWindow lastOpened;

	/** <i>Save the settings…</i>: asks where, beside the data file, and writes the choices. */
	private void saveSettings(LearningRequest request, File data) {
		File suggested = new File(data.getAbsoluteFile().getParentFile(),
				data.getName().replaceFirst("(?<=.)\\.[^.]*$", "") + LearningSettings.EXTENSION);
		JFileChooser chooser = new JFileChooser(suggested.getParentFile());
		chooser.setSelectedFile(suggested);
		if (chooser.showSaveDialog(getUnbbayesFrame()) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		File file = chooser.getSelectedFile();
		if (!file.getName().endsWith(LearningSettings.EXTENSION)) {
			file = new File(file.getParentFile(), file.getName() + LearningSettings.EXTENSION);
		}
		if (file.exists() && JOptionPane.showConfirmDialog(getUnbbayesFrame(),
				MessageFormat.format(words.getString("replaceSettings"), file.getName()),
				words.getString("saveSettings"), JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
			return;
		}
		try {
			LearningSettings.write(file, request, data.getName(), LearningSettings.currentVersion());
		} catch (Throwable t) {
			showError(t);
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
						MessageFormat.format(words.getString("leaveTitle"), words.getString("learnNetworkTitle")),
						words.getString("leaveText"), words.getString("leave"))
				: null;
	}

	@Override
	public void dispose() {
		if (page != null) {
			page.close();
		}
		endLinks();
		settingsLinks.forEach(Runnable::run); // the link stays while its tab is open, also after other runs
		settingsLinks.clear();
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
