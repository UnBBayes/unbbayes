package unbbayes.gui.mebn.editor;

import java.awt.Component;
import java.awt.Container;
import java.awt.Frame;
import java.awt.Window;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JTree;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.controller.mebn.ModelController;
import unbbayes.gui.GraphPane;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.gui.mebn.MTheoryViewPane;
import unbbayes.prs.mebn.MFrag;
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

	/** @return whether the options allow uncertain evidence (#3319). It is off until the options were opened */
	boolean allowsUncertainEvidence() {
		return window != null && controller().isToIncludeSoftEvidences();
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

	/**
	 * @return the open tables whose text isn't the one in the model, each with that text. A window without a text the user can
	 *         change has nothing to lose
	 */
	Map<ResidentNode, String> typedInTables() {
		Map<ResidentNode, String> typed = new IdentityHashMap<ResidentNode, String>(); // equal nodes only have the same name
		for (Map.Entry<ResidentNode, JFrame> table : openTables().entrySet()) {
			JTextComponent text = textIn(table.getValue().getContentPane());
			String inModel = table.getKey().getTableFunction();
			if (text != null && !sameText(textOf(text), inModel == null ? "" : inModel)) {
				typed.put(table.getKey(), textOf(text));
			}
		}
		return typed;
	}

	/** Turns off what is in the open table windows. @param why the tooltip; null turns it on */
	void pauseTables(String why) {
		for (JFrame table : openTables().values()) {
			Pause.apply(table.getRootPane(), why);
		}
	}

	/** Puts what was typed in a table's window in the model, as the window's own button does. */
	void keepTable(ResidentNode node, String text) {
		controller().saveCPT(node, text);
	}

	private Map<ResidentNode, JFrame> openTables() {
		Map<ResidentNode, JFrame> open = new IdentityHashMap<ResidentNode, JFrame>();
		if (window != null) {
			for (MFrag mfrag : commands.getModel().getDomainMFragList()) {
				for (ResidentNode node : mfrag.getResidentNodeList()) {
					JFrame table = controller().getCPTEditionFrame(node);
					if (table != null) {
						open.put(node, table);
					}
				}
			}
		}
		return open;
	}

	/** The text the user types in; the classic editor has two kinds of table window, and a plug-in can bring its own. */
	private static JTextComponent textIn(Container parent) {
		for (Component child : parent.getComponents()) {
			if (child instanceof JTextComponent && ((JTextComponent) child).isEditable()) {
				return (JTextComponent) child;
			}
			JTextComponent inside = child instanceof Container ? textIn((Container) child) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	/** From the document: a styled text's own method writes the line ends of the operating system. */
	private static String textOf(JTextComponent text) {
		try {
			return text.getDocument().getText(0, text.getDocument().getLength());
		} catch (BadLocationException e) {
			throw new IllegalStateException(e); // the whole document is always there
		}
	}

	private static boolean sameText(String one, String other) {
		return one.replace("\r\n", "\n").trim().equals(other.replace("\r\n", "\n").trim());
	}

	/**
	 * Closes the table windows and the options, and lets go of the classic window, so that it can be freed. What is typed in
	 * a table is lost: see {@link #typedInTables}. Don't use the views after it.
	 */
	void close() {
		if (options != null) {
			options.dispose();
			options = null;
			optionPlugins = null;
		}
		if (window != null) {
			controller().closeAllCPTDialogs();
			forgetModel(window); // the model can live on, in another editor
			window.dispose();
			window = null;
		}
	}

	/** The classic trees listen to the model's own list of entities, which would keep them, and the window, in memory. */
	private static void forgetModel(Container parent) {
		for (Component child : parent.getComponents()) {
			if (child instanceof JTree) {
				((JTree) child).setModel(null);
			} else if (child instanceof Container) {
				forgetModel((Container) child);
			}
		}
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
