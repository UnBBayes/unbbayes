package unbbayes.gui.mebn.editor;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JTree;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.controller.mebn.ModelController;
import unbbayes.gui.GraphPane;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.prs.mebn.ssbn.EngineLock;

/**
 * The options (#2884), and saving a picture. They need the classic window and its controller, so this makes one, the first time a
 * view is asked for. That window is never shown. It has the new editor's {@link ModelController}, so an algorithm or a
 * knowledge base chosen in the options is the new editor's too.
 */
class ClassicViews {

	private final ModelController commands;
	private final Supplier<Window> owner;
	private Hidden window;
	private OptionsWindow options;
	/** What the options were made with. */
	private EditorPlugins optionPlugins;

	/**
	 * @param owner gives the window that the options dialog belongs to; it may give null
	 */
	ClassicViews(ModelController commands, Supplier<Window> owner) {
		this.commands = commands;
		this.owner = owner;
	}

	private MEBNNetworkWindow window() {
		if (window == null) {
			window = new Hidden(commands);
		}
		return window;
	}

	/** @return the classic controller */
	MEBNController controller() {
		return (MEBNController) window().getController();
	}

	/** @return whether the options allow uncertain evidence (#3319). It is off until the options were opened */
	boolean allowsUncertainEvidence() {
		return window != null && controller().isToIncludeSoftEvidences();
	}

	/** @return whether the options allow aliases of resident nodes for other types */
	boolean allowsAliases() {
		return window != null && controller().isPolymorphismEnabled();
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
	 * Closes the options, and lets go of the classic window, so that it can be freed. Don't use the views after it.
	 */
	void close() {
		if (options != null) {
			options.dispose();
			options = null;
			optionPlugins = null;
		}
		if (window != null) {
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

	/** Asks for a file and saves what a component paints in it, as large as the component is. */
	void savePicture(JComponent picture) {
		controller().saveImage(picture, picture.getSize());
	}

	/** @return whether the classic window was made; a test asks */
	boolean isMade() {
		return window != null;
	}

	/** The classic window, which only a subclass can make with the new editor's commands. */
	private static class Hidden extends MEBNNetworkWindow {

		private static final long serialVersionUID = 1L;

		Hidden(ModelController commands) {
			super(commands);
		}
	}
}
