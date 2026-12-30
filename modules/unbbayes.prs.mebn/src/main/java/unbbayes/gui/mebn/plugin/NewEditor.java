package unbbayes.gui.mebn.plugin;

import unbbayes.util.extension.UnBBayesModule;

/**
 * The editor of MEBN 2.0, which is a plug-in of its own: what MEBN needs to open models in it. A plug-in adds it to the extension point
 * <code>NewEditor</code>.
 */
public interface NewEditor {

	/** @return a new window of the editor, with a new model; its {@link UnBBayesModule#openFile(java.io.File)} opens a file */
	UnBBayesModule newWindow();

	/**
	 * @return what <i>New</i> shows: a new window as {@link #newWindow()} gives, or a page from which a model is started; its
	 *         {@link UnBBayesModule#openFile(java.io.File)} opens a file (#4747)
	 */
	default UnBBayesModule newModel() {
		return newWindow();
	}
}
