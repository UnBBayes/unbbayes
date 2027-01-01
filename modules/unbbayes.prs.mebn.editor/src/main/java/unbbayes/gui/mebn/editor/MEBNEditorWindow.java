package unbbayes.gui.mebn.editor;

import java.util.function.Predicate;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GraphicsEnvironment;
import javax.swing.SwingUtilities;
import unbbayes.gui.OpenAs;
import unbbayes.gui.mebn.plugin.EditorContextAware;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.extension.IMEBNPluginNode;
import java.io.File;
import java.io.IOException;

import javax.swing.JInternalFrame;
import javax.swing.JOptionPane;
import javax.swing.plaf.basic.BasicHTML;

import unbbayes.controller.ConfigurationsController;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.GraphPane;
import unbbayes.gui.EditableCanvasWindow;
import unbbayes.draw.UCanvas;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.gui.ZoomableWindow;
import unbbayes.gui.mebn.OpenedModelMessage;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.prs.Graph;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * The window of the new MEBN editor in UnBBayes' main window. The editor itself is {@link MEBNEditor}.
 * <p>
 * <b>Not in the program yet (#2206):</b> the module that holds it is in no release before MEBN 2.0.
 */
public class MEBNEditorWindow extends UnBBayesModule implements EditableCanvasWindow, ZoomableWindow {

	private static final long serialVersionUID = 1L;

	private final transient Words words = new Words();
	private final transient UnBBayesPluginContextHolder holder;
	private final transient ModelFormats io;
	private final MEBNEditor editor;
	/** The name of the file that the model was read from, until a save has worked; null for a new model. */
	private String readFrom;

	/** A window with a new model, which has no MFrag. */
	public MEBNEditorWindow() {
		this(new MultiEntityBayesianNetwork(new Words().get("newModel")));
	}

	/** @param model the model to edit */
	public MEBNEditorWindow(MultiEntityBayesianNetwork model) {
		this(model, UnBBayesPluginContextHolder.newInstance());
	}

	/** @param holder has the plug-ins; a test has its own */
	MEBNEditorWindow(MultiEntityBayesianNetwork model, UnBBayesPluginContextHolder holder) {
		super(asText(model.getName()));
		this.holder = holder;
		io = new ModelFormats(this::save, holder);
		editor = new MEBNEditor(model, this::openExample, this::openInClassicEditor,
				ResourceController.newInstance().getDefaultLocale(), holder);
		editor.setOpenAnswer(this::openAnswer);
		editor.setModelSaver(() -> getUnbbayesFrame() == null ? null : getUnbbayesFrame().save(this));
		setLayout(new BorderLayout());
		add(editor, BorderLayout.CENTER);
		setResizable(true);
		setClosable(true);
		setMaximizable(true);
		setIconifiable(true);
		setDefaultCloseOperation(JInternalFrame.DISPOSE_ON_CLOSE);
		addPropertyChangeListener(IS_CLOSED_PROPERTY, e -> {
			if (Boolean.TRUE.equals(e.getNewValue())) {
				editor.close(); // setClosed(true) doesn't dispose
			}
		});
		model.setSaveNotices(editor::warnLater);
		model.startTrackingChanges(); // last: from here on the changes are the user's
	}

	/**
	 * Writes the model as the user sees it: with the text that is typed in the table windows, and with the nodes where the canvas
	 * shows them.
	 */
	private void save(ModelFormats.Write write) throws IOException {
		if (!editor.savesNow()) {
			throw new IOException(words.get("saveWaits")); // the main window shows it
		}
		if (!editor.isPaused()) { // else nothing is typed that isn't in the model: that was asked before the question
			editor.applyTables();
		}
		Runnable undo = editor.writeShownPlaces();
		boolean saved = false;
		try {
			write.run();
			saved = true;
		} finally {
			if (!saved) {
				undo.run();
			}
		}
		editor.modelSaved();
		readFrom = null;
	}

	/** Saving over a file that was read with parts missing would lose them, so UnBBayes asks first (#2223, #5022). */
	@Override
	public String getSaveOverQuestion(BaseIO format) {
		return readFrom != null && editor.hasMissingParts() ? words.get("saveOverMissing", readFrom) : null;
	}

	@Override
	public boolean hasUnsavedEvidence() {
		return editor.hasUnsavedEvidence();
	}

	@Override
	public boolean canSaveEvidence() {
		return editor.canSaveEvidence();
	}

	@Override
	public boolean saveEvidence() {
		return editor.saveEvidence();
	}

	/**
	 * Tells the main window whether to ask before this window closes or UnBBayes quits (#3068). Text that is typed in a table
	 * window counts too, so that there is one question about everything.
	 */
	@Override
	public boolean hasUnsavedChanges() {
		return editor.hasTypedInTables() || editor.getModel().hasUnsavedChanges();
	}

	@Override
	public void dispose() {
		editor.close(); // first: a window that the program disposes of has nothing to ask
		super.dispose();
	}

	/**
	 * Sets the title, which is shown as it is, also when a model's name begins with &lt;html>. Swing reads such a text as a page
	 * in the title bar, in menus and in tooltips, but not with a space before it.
	 */
	@Override
	public void setTitle(String title) {
		super.setTitle(asText(title));
	}

	private static String asText(String title) {
		return BasicHTML.isHTMLString(title) ? " " + title : title;
	}

	/** The program's <i>Edit</i> menu works on the MFrag that shows. */
	@Override
	public GraphPane getEditableCanvas() {
		return editor.getEditableCanvas();
	}

	/** @return the editor in this window */
	public MEBNEditor getEditor() {
		return editor;
	}

	@Override
	public void setFile(File file) {
		super.setFile(file);
		editor.setFileName(file == null ? null : file.getName());
	}

	private void openAnswer(NetworkWindow answer) {
		UnBBayesFrame main = getUnbbayesFrame();
		if (main != null) {
			main.addWindow(answer);
			answer.setVisible(true);
		}
	}

	private void openExample() {
		UnBBayesFrame main = getUnbbayesFrame();
		if (main != null) {
			main.showExamples();
		}
	}

	/** Opens the model, as it is now, in a window of the classic editor, which takes this window's place. */
	private void openInClassicEditor() {
		UnBBayesFrame main = getUnbbayesFrame();
		if (main == null || !editor.mayLeave() || !mayLeaveEvidence(main::confirmEvidence)) {
			return;
		}
		MEBNNetworkWindow classic = classicWindow();
		main.addWindow(classic);
		classic.setBounds(getBounds());
		classic.setVisible(true);
		dispose();
	}

	/**
	 * The classic editor doesn't ask about observations, so it is asked here, before they go to it (#5022).
	 * @param ask asks about this window's evidence, and saves it if the user wants that
	 * @return whether the classic editor can take this window's place
	 */
	boolean mayLeaveEvidence(Predicate<UnBBayesModule> ask) {
		return ask.test(this);
	}

	/**
	 * @return a window of the classic editor with this model and file. Only close this window after it. The model knows its
	 *         unsaved changes, so closing that window asks about them
	 */
	MEBNNetworkWindow classicWindow() {
		// asked before the model is left: the classic window asks it too, as it writes over the same file
		MEBNNetworkWindow classic = newClassicWindow(editor.getModel(), getSaveOverQuestion(null));
		ClassicViews views = editor.getClassicViews();
		OptionsWindow.handOver(editor.getController().getModelController(), views.isMade() ? views.controller() : null,
				(MEBNController) classic.getController());
		editor.leaveModel(); // when nothing failed: until then this window keeps working
		if (getFile() != null) {
			classic.setFile(getFile()); // which also puts its name in the title
		}
		return classic;
	}

	/**
	 * @return a new window of the classic editor that saves in the format this window has for the model. The classic editor
	 *         alone would ask for one, and a plain one writes a plug-in's nodes, such as decisions, as ordinary nodes
	 */
	private MEBNNetworkWindow newClassicWindow(MultiEntityBayesianNetwork model, String saveOverQuestion) {
		String[] question = {saveOverQuestion}; // until a save has worked
		ModelFormats formats = new ModelFormats(write -> {
			write.run();
			question[0] = null;
		}, holder);
		formats.openedBy(io);
		return new MEBNNetworkWindow(model) {
			private static final long serialVersionUID = 1L;

			@Override
			public BaseIO getIO() {
				return formats;
			}

			@Override
			public String getSaveOverQuestion(BaseIO format) {
				return question[0];
			}
		};
	}

	/**
	 * @return a new window with the file's model. This window is disposed of. A model with nodes that this editor can't edit
	 *         (see {@link #needsClassicEditor(MultiEntityBayesianNetwork)}) opens in a window of the classic editor instead
	 */
	@Override
	public UnBBayesModule openFile(File file) throws IOException {
		Graph graph;
		try {
			graph = io.load(file);
		} catch (FileExtensionIODelegator.MoreThanOneCompatibleIOException several) {
			OpenAs.Read read = OpenAs.read(file, several, question());
			if (read == null) {
				dispose();
				return null; // the main window takes it that the user cancelled
			}
			graph = read.graph;
		}
		if (!(graph instanceof MultiEntityBayesianNetwork)) {
			throw new IOException(words.get("notAModel", file.getName()));
		}
		return open((MultiEntityBayesianNetwork) graph, file);
	}

	/**
	 * @return the window that shows the model that was read from the file: a new window of this editor, or one of the classic
	 *         editor if the model needs it. This window is disposed of
	 */
	UnBBayesModule open(MultiEntityBayesianNetwork model, File file) {
		// for a start page's, a drop's and a menu's opening, which don't add it themselves
		ConfigurationsController.getInstance().addFileToListRecentFiles(file);
		if (needsClassicEditor(model)) {
			MEBNNetworkWindow classic = newClassicWindow(model, null); // it shows its own warnings
			classic.setFile(file);
			dispose();
			sayWhyClassic(classic);
			OpenedModelMessage.showFor(classic, model);
			return classic;
		}
		MEBNEditorWindow window = new MEBNEditorWindow(model, holder);
		window.io.openedBy(io);
		window.setTitle(model.getName() + " \u2014 " + file.getName());
		window.setFile(file);
		window.readFrom = file.getName();
		window.editor.sayOpened(file.getName());
		window.editor.useKnowledgeBaseOfModel();
		window.editor.showModelNotes(file.getName());
		dispose();
		OpenedModelMessage.showFor(window, model);
		return window;
	}

	/**
	 * @return whether the model has a node of a plug-in that only the classic editor edits: one that isn't
	 *         {@link EditorContextAware}, such as MEDG's decision and utility nodes. The new editor must not open such a model
	 */
	static boolean needsClassicEditor(MultiEntityBayesianNetwork model) {
		for (MFrag mfrag : model.getMFragList()) {
			for (Node node : mfrag.getNodeList()) {
				if (node instanceof IMEBNPluginNode && !(node instanceof EditorContextAware)) {
					return true;
				}
			}
		}
		return false;
	}

	/** Says why the model is in the classic editor, once its window is on the screen. */
	private void sayWhyClassic(Component classic) {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		String message = words.get("openedInClassic");
		String title = words.get("moduleName");
		SwingUtilities.invokeLater(
				() -> JOptionPane.showMessageDialog(classic, message, title, JOptionPane.INFORMATION_MESSAGE));
	}

	/** How the window asks which format to read a file in, when more than one can. */
	OpenAs.Question question() {
		return OpenAs.dialog(this);
	}

	@Override
	public BaseIO getIO() {
		return io;
	}

	@Override
	public Graph getPersistingGraph() {
		return editor.getModel();
	}

	@Override
	public String getModuleName() {
		return words.get("moduleName");
	}

	@Override
	public String getSavingMessage() {
		return words.get("savingMessage");
	}

	@Override
	public UCanvas getZoomCanvas() {
		return editor.getZoomCanvas();
	}
}
