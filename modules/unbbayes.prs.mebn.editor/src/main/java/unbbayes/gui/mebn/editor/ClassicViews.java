package unbbayes.gui.mebn.editor;

import java.awt.Frame;
import java.awt.Window;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JFrame;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.controller.mebn.ModelController;
import unbbayes.gui.GraphPane;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.gui.mebn.MTheoryViewPane;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.EngineLock;

/**
 * The classic editor's views that the new editor opens until it has its own (#2882, #2883): the MTheory view and the table
 * windows; and the new options (#2884). They need the classic window and its controller, so this makes one, the first time a
 * view is asked for. That window is never shown. It has the new editor's {@link ModelController}, so an algorithm or a
 * knowledge base chosen in the options is the new editor's too.
 */
class ClassicViews {

	private final ModelController commands;
	private final Supplier<Window> owner;
	private final Runnable backToModel;
	private Hidden window;
	private OptionsWindow options;
	/** What the options were made with. */
	private EditorPlugins optionPlugins;

	/**
	 * @param owner       gives the window that the options dialog belongs to; it may give null
	 * @param backToModel what the MTheory view's <i>Edit</i> button does
	 */
	ClassicViews(ModelController commands, Supplier<Window> owner, Runnable backToModel) {
		this.commands = commands;
		this.owner = owner;
		this.backToModel = backToModel;
	}

	private MEBNNetworkWindow window() {
		if (window == null) {
			window = new Hidden(commands, backToModel);
		}
		return window;
	}

	/** @return the classic controller, which also keeps the table windows that are open */
	MEBNController controller() {
		return (MEBNController) window().getController();
	}

	/** @return the MTheory view of the model as it is now, taken out of its window */
	JComponent mtheory() {
		window().changeToMTheoryPane();
		MTheoryViewPane view = window().getMtheoryViewPane();
		view.setStatusVisible(false); // the editor has a status line
		if (view.getParent() != null) {
			view.getParent().remove(view); // the window's card layout hides what is taken out of it
		}
		view.setVisible(true);
		return view;
	}

	/** Opens the window with a resident node's table. One that is open comes to the front and keeps what was typed. */
	void openTable(ResidentNode node) {
		JFrame open = controller().getCPTEditionFrame(node);
		if (open == null) {
			controller().openCPTDialog(node);
		} else {
			open.setExtendedState(open.getExtendedState() & ~Frame.ICONIFIED);
			open.toFront();
		}
	}

	/** Closes the table's window, if it is open, because the node is gone. */
	void closeTable(ResidentNode node) {
		if (window != null) {
			controller().closeCPTDialog(node);
		}
	}

	/** Puts a node's new name in the title of its table's window, if it is open. What was typed there stays. */
	void renameTable(ResidentNode node) {
		JFrame table = window == null ? null : controller().getCPTEditionFrame(node);
		if (table != null) {
			table.setTitle(node.getName());
		}
	}

	/**
	 * The options need the classic controller, which has some of them and which the plug-ins' knowledge bases ask for the model.
	 *
	 * @param plugins the plug-ins that are installed now; after a reload, the window is made again with the new ones
	 * @return the options, not shown yet, with what is in use
	 * @throws unbbayes.prs.mebn.ssbn.EngineBusyException if a question is being answered: the window makes a knowledge base for each one it offers
	 */
	OptionsWindow options(Words words, EditorPlugins plugins) {
		if (options != null && optionPlugins == plugins) {
			options.showInUse();
			return options;
		}
		MEBNController controller = controller();
		try (EngineLock.Hold hold = commands.holdForKnowledgeBase()) {
			OptionsWindow made = new OptionsWindow(owner.get(), words, plugins, controller);
			if (options != null) {
				options.dispose();
			}
			options = made;
			optionPlugins = plugins;
		}
		return options;
	}

	/** Asks for a file and saves what a canvas shows as a picture. */
	void savePicture(GraphPane canvas) {
		controller().saveNetImage(canvas);
	}

	/** @return whether the classic window was made; a test asks */
	boolean isMade() {
		return window != null;
	}

	/** The classic window. Its <i>Edit</i> button goes back to the new editor's own view. */
	private static class Hidden extends MEBNNetworkWindow {

		private static final long serialVersionUID = 1L;

		private final transient Runnable backToModel;

		Hidden(ModelController commands, Runnable backToModel) {
			super(commands);
			this.backToModel = backToModel;
		}

		@Override
		public void changeToMEBNEditionPane() {
			backToModel.run();
		}
	}
}
