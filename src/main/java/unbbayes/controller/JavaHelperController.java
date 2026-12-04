package unbbayes.controller;

import java.awt.Component;

import unbbayes.gui.util.DocsBrowser;

/**
 * Opens help for a window. It used to show the JavaHelp help sets bundled in the core;
 * since issue #449 it opens the documentation site instead, and JavaHelp is gone.
 * <p>
 * The class stays so that plug-ins compiled against older cores (the data-mining tools
 * call {@link #openHelp(Component)} from their Help buttons) keep working unchanged.
 *
 * @deprecated use {@link DocsBrowser#openFor(Component)}.
 */
@Deprecated
public class JavaHelperController {

	private static JavaHelperController singleton;

	/** @return the shared instance */
	public static JavaHelperController getInstance() {
		if (singleton == null) {
			singleton = new JavaHelperController();
		}
		return singleton;
	}

	/**
	 * Opens the documentation page for the window that asked (see
	 * {@link unbbayes.util.DocsLinks#forWindow(String, java.util.Locale)}), or shows its
	 * address when no browser can be opened.
	 *
	 * @param component the window that asked for help
	 * @throws Exception never since #449; kept in the signature for callers' catch blocks
	 */
	public void openHelp(Component component) throws Exception {
		DocsBrowser.openFor(component);
	}
}
