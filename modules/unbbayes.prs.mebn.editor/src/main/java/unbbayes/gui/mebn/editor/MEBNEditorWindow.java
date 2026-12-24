package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.io.File;
import java.io.IOException;

import javax.swing.JInternalFrame;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.UnBBayesFrame;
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
public class MEBNEditorWindow extends UnBBayesModule {

	private static final long serialVersionUID = 1L;

	private final transient Words words = new Words();
	private final transient BaseIO io = new UbfIO();
	private final MEBNEditor editor;

	/** A window with a new model, which has no MFrag. */
	public MEBNEditorWindow() {
		this(new MultiEntityBayesianNetwork(new Words().get("newModel")));
	}

	/** @param model the model to edit */
	public MEBNEditorWindow(MultiEntityBayesianNetwork model) {
		super(model.getName());
		editor = new MEBNEditor(model, this::openExample, this::openInClassicEditor);
		setLayout(new BorderLayout());
		add(editor, BorderLayout.CENTER);
		setResizable(true);
		setClosable(true);
		setMaximizable(true);
		setIconifiable(true);
		setDefaultCloseOperation(JInternalFrame.DISPOSE_ON_CLOSE);
	}

	/** @return the editor in this window */
	public MEBNEditor getEditor() {
		return editor;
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
		if (main == null) {
			return;
		}
		MEBNNetworkWindow classic = classicWindow();
		main.addWindow(classic);
		classic.setBounds(getBounds());
		classic.setVisible(true);
		dispose();
	}

	/** @return a window of the classic editor with this model and file. Only close this window after it */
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
