package unbbayes.prs.mebn.ontology.protege;

import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import java.util.regex.Pattern;

/**
 * Takes OntoGraf's views out of the view layouts that Protégé saved for the user (#4771).
 * The plug-in no longer ships OntoGraf (it can't draw on today's Java), and Protégé shows a
 * "Couldn't load view plugin" panel for every view that a layout names and no plug-in offers.
 */
final class SavedViewLayouts {

	/** A view of a layout ("Component" element) that is OntoGraf's */
	private static final Pattern ONTOGRAF_VIEW = Pattern.compile(
			"<Component\\b[^>]*(?<!/)>(?:(?!</Component>).)*?\"org\\.protege\\.ontograf\\.(?:(?!</Component>).)*</Component>",
			Pattern.DOTALL);

	/** A group of views ("CNode" element) with no view in it */
	private static final Pattern EMPTY_GROUP = Pattern.compile("<CNode\\b[^>]*/>|<CNode\\b[^>]*(?<!/)>\\s*</CNode>");

	private SavedViewLayouts() {
	}

	/**
	 * @param layout : a layout as Protégé saved it
	 * @return the same layout without OntoGraf's views; or null if it would be left with an empty group of views,
	 * in which case it is better to forget it and let Protégé use the default layout.
	 */
	static String withoutOntoGraf(String layout) {
		String ret = ONTOGRAF_VIEW.matcher(layout).replaceAll("");
		if (ret.equals(layout)) {
			return layout;
		}
		return EMPTY_GROUP.matcher(ret).find() ? null : ret;
	}

	/**
	 * Rewrites (or removes) the saved layouts that name an OntoGraf view. The other ones are not touched.
	 * @param layouts : the preferences node where Protégé keeps one layout per key
	 * @throws BackingStoreException if the preferences can't be read
	 */
	static void removeOntoGraf(Preferences layouts) throws BackingStoreException {
		for (String key : layouts.keys()) {
			String saved = layouts.get(key, "");
			String cleaned = withoutOntoGraf(saved);
			if (cleaned == null) {
				layouts.remove(key);
			} else if (!cleaned.equals(saved)) {
				layouts.put(key, cleaned);
			}
		}
	}

	/** Cleans the layouts of the current user. A failure is only logged: it must not stop Protégé from starting. */
	static void removeOntoGrafFromUserLayouts() {
		try {
			// the node that Protégé 4.1 (JavaBackedPreferencesImpl) uses for "ViewLayoutPreferences"
			removeOntoGraf(Preferences.userRoot().node("PROTEGE_PREFERENCES").node("application_preferences").node("ViewLayoutPreferences"));
		} catch (Exception e) {
			e.printStackTrace();
		}
	}
}
