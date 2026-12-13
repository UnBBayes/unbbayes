package unbbayes.prm.view.resources;

import unbbayes.util.ResourceController;

/**
 * Looks up the PRM - RU plug-in's texts in the user's language (#560). The bundle is read on each
 * call, so a language change while UnBBayes runs applies to the next window that opens.
 */
public final class Texts {

	private Texts() {
	}

	/**
	 * @param key a key of {@link PrmRuResources}
	 * @return the text in the current language, English when there is no bundle for it
	 */
	public static String get(String key) {
		return ResourceController.newInstance().getBundle(PrmRuResources.class.getName()).getString(key);
	}
}
