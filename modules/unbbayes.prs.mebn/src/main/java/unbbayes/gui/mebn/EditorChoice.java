package unbbayes.gui.mebn;

import java.util.function.Supplier;
import java.util.prefs.Preferences;

import org.java.plugin.PluginManager;
import org.java.plugin.registry.Extension;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.PluginDescriptor;

import unbbayes.gui.mebn.plugin.NewEditor;
import unbbayes.util.Debug;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Which of the two editors models open in (#2967): the classic one, which is the default, or the editor of MEBN 2.0. The choice is kept from
 * one run of the program to the next, and counts for the models that are opened after it.
 */
public final class EditorChoice {

	private static final String PLUGIN = "unbbayes.prs.mebn";

	private static final String KEY = "openModelsInClassicEditor";

	/** A test has a node of its own, so that it leaves the user's choice alone. */
	static Preferences preferences = Preferences.userNodeForPackage(EditorChoice.class);

	/** How {@link #installed()} looks for the editor. A test has its own. */
	static Supplier<NewEditor> finder = EditorChoice::find;

	private EditorChoice() {
	}

	/** @return the editor that models open in if it isn't the classic one; null if it is the classic one */
	public static NewEditor chosen() {
		return isClassic() ? null : installed();
	}

	/** @return true if models open in the classic editor */
	public static boolean isClassic() {
		return preferences.getBoolean(KEY, true);
	}

	/** @param classic whether models open in the classic editor from now on */
	public static void setClassic(boolean classic) {
		preferences.putBoolean(KEY, classic);
	}

	/** @return the editor of MEBN 2.0; null if its plug-in isn't installed or doesn't load, and then there is nothing to choose */
	public static NewEditor installed() {
		return finder.get();
	}

	private static NewEditor find() {
		try {
			return installed(UnBBayesPluginContextHolder.newInstance().getPluginManager());
		} catch (Exception | LinkageError e) {
			Debug.println(EditorChoice.class, "The new editor doesn't load: " + e);
			return null;
		}
	}

	private static NewEditor installed(PluginManager manager) throws Exception {
		if (!manager.getRegistry().isPluginDescriptorAvailable(PLUGIN)) {
			return null;
		}
		for (ExtensionPoint point : manager.getRegistry().getPluginDescriptor(PLUGIN).getExtensionPoints()) {
			if (!point.getId().equals("NewEditor")) {
				continue;
			}
			for (Extension extension : point.getConnectedExtensions()) {
				PluginDescriptor plugin = extension.getDeclaringPluginDescriptor();
				if (manager.isBadPlugin(plugin)) {
					continue;
				}
				manager.activatePlugin(plugin.getId());
				return (NewEditor) manager.getPluginClassLoader(plugin)
						.loadClass(extension.getParameter("class").valueAsString()).getDeclaredConstructor().newInstance();
			}
		}
		return null;
	}
}
