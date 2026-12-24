package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.io.File;
import java.io.IOException;

import javax.swing.JInternalFrame;
import javax.swing.plaf.basic.BasicHTML;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.GraphPane;
import unbbayes.gui.EditableCanvasWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.gui.mebn.IncompleteConditionsMessage;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.io.BaseIO;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Graph;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.util.extension.UnBBayesModule;

/**
 * The window of the new MEBN editor in UnBBayes' main window. The editor itself is {@link MEBNEditor}.
 * <p>
 * <b>Not in the program yet (#2206):</b> the module that holds it is in no release before MEBN 2.0.
 */
public class MEBNEditorWindow extends UnBBayesModule implements EditableCanvasWindow {

	private static final long serialVersionUID = 1L;

	private final transient Words words = new Words();
	private final transient BaseIO io = new WindowIO();
	private final MEBNEditor editor;

	/** A window with a new model, which has no MFrag. */
	public MEBNEditorWindow() {
		this(new MultiEntityBayesianNetwork(new Words().get("newModel")));
	}

	/** @param model the model to edit */
	public MEBNEditorWindow(MultiEntityBayesianNetwork model) {
		super(asText(model.getName()));
		editor = new MEBNEditor(model, this::openExample, this::openInClassicEditor);
		editor.setOpenAnswer(this::openAnswer);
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
	private class WindowIO extends UbfIO {

		@Override
		public void save(File output, Graph net) throws IOException {
			if (!editor.savesNow()) {
				throw new IOException(words.get("saveWaits")); // the main window shows it
			}
			if (!editor.isPaused()) { // else nothing is typed that isn't in the model: that was asked before the question
				editor.applyTables();
			}
			Runnable undo = editor.writeShownPlaces();
			boolean saved = false;
			try {
				super.save(output, net);
				saved = true;
			} finally {
				if (!saved) {
					undo.run();
				}
			}
		}

		@Override
		protected boolean claimsUbfVersion(double declared) {
			return super.claimsUbfVersion(declared); // a subclass that doesn't say so is taken for one that reads every version
		}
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
		if (main == null || !editor.mayLeave()) {
			return;
		}
		MEBNNetworkWindow classic = classicWindow();
		main.addWindow(classic);
		classic.setBounds(getBounds());
		classic.setVisible(true);
		dispose();
	}

	/**
	 * @return a window of the classic editor with this model and file. Only close this window after it. The model knows its
	 *         unsaved changes, so closing that window asks about them
	 */
	MEBNNetworkWindow classicWindow() {
		MEBNNetworkWindow classic = new MEBNNetworkWindow(editor.getModel());
		ClassicViews views = editor.getClassicViews();
		OptionsWindow.handOver(editor.getController().getModelController(), views.isMade() ? views.controller() : null,
				(MEBNController) classic.getController());
		editor.leaveModel(); // when nothing failed: until then this window keeps working
		if (getFile() != null) {
			classic.setFile(getFile()); // which also puts its name in the title
		}
		return classic;
	}

	/** @return a new window with the file's model. This window is disposed of */
	@Override
	public UnBBayesModule openFile(File file) throws IOException {
		Graph graph = io.load(file);
		if (!(graph instanceof MultiEntityBayesianNetwork)) {
			throw new IOException(words.get("notAModel", file.getName()));
		}
		MEBNEditorWindow window = new MEBNEditorWindow((MultiEntityBayesianNetwork) graph);
		window.setTitle(((MultiEntityBayesianNetwork) graph).getName() + " \u2014 " + file.getName());
		window.setFile(file);
		window.editor.sayOpened(file.getName());
		dispose();
		IncompleteConditionsMessage.showFor(window, (MultiEntityBayesianNetwork) graph);
		return window;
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
}
