package unbbayes.util;

import java.net.URI;
import java.util.Locale;

/**
 * Addresses of the UnBBayes documentation site, which replaced the old JavaHelp help
 * (issue #449, decision 5 in the LLM plan #444).
 * <p>
 * Help → User guide, F1, the help toolbar button and the Help buttons of the plug-ins
 * all open a page from here. The choice depends only on the UI language and on which
 * window asked, so this class has no Swing code and is easy to test.
 * <ul>
 * <li>Portuguese UIs get the Portuguese home page ({@code pt/}); every other language
 * gets the English one. The site has no other translations yet.</li>
 * <li>The data-mining windows (UnBMiner) get the algorithms reference, the closest page
 * the site has for them (#422 tracks a page of their own). It is English only.</li>
 * </ul>
 * The system property {@value #BASE_PROPERTY} replaces the site's address, for example
 * with a local copy of the docs ({@code mkdocs serve}) or an offline mirror.
 */
public final class DocsLinks {

	/** Address of the documentation site, as {@code site_url} in {@code mkdocs.yml}. */
	public static final String SITE = "https://unbbayes.org/unbbayes/";

	/** System property that replaces {@link #SITE}, e.g. {@code http://127.0.0.1:8000/}. */
	public static final String BASE_PROPERTY = "unbbayes.docs.url";

	/** Package prefix of the data-mining plug-in's windows. */
	private static final String DATA_MINING_PACKAGE = "unbbayes.datamining.";

	private DocsLinks() {
		// static helpers only
	}

	/**
	 * The site's address: {@link #SITE}, or the value of {@value #BASE_PROPERTY} when it
	 * is set and not blank. The result always ends with a slash, so pages can be appended.
	 *
	 * @return the base address of the docs
	 */
	public static String base() {
		String override = System.getProperty(BASE_PROPERTY);
		String base = (override == null || override.trim().isEmpty()) ? SITE : override.trim();
		return base.endsWith("/") ? base : base + "/";
	}

	/**
	 * The user guide's home page in the language of the UI.
	 *
	 * @param locale the UI's locale; {@code null} means English
	 * @return the Portuguese home page for Portuguese, the English one otherwise
	 */
	public static URI userGuide(Locale locale) {
		return URI.create(base() + (isPortuguese(locale) ? "pt/" : ""));
	}

	/**
	 * The page to open when the window of the given class asks for help.
	 *
	 * @param windowClassName fully qualified name of the window's class (may be {@code null})
	 * @param locale the UI's locale; {@code null} means English
	 * @return the algorithms reference for data-mining windows, else {@link #userGuide(Locale)}
	 */
	public static URI forWindow(String windowClassName, Locale locale) {
		if (windowClassName != null && windowClassName.startsWith(DATA_MINING_PACKAGE)) {
			return URI.create(base() + "reference/algorithms/");
		}
		return userGuide(locale);
	}

	/**
	 * The install page, whose step 3 says how to add a plug-in ZIP to the plug-ins folder (#2377).
	 *
	 * @param locale the UI's locale; {@code null} means English
	 * @return the Portuguese install page for Portuguese, the English one otherwise
	 */
	public static URI installPlugins(Locale locale) {
		return URI.create(base() + (isPortuguese(locale) ? "pt/instalar/" : "get-started/install/"));
	}

	/**
	 * Where a newer UnBBayes can be downloaded, for the plug-in manager (#4070).
	 *
	 * @param locale the UI's locale; {@code null} means English
	 * @return the Portuguese install page, which has the downloads, for Portuguese; the English downloads page otherwise
	 */
	public static URI downloads(Locale locale) {
		return URI.create(base() + (isPortuguese(locale) ? "pt/instalar/" : "get-started/downloads/"));
	}

	/**
	 * The tutorial on making a first network (#2992).
	 *
	 * @param locale the UI's locale; {@code null} means English
	 * @return the Portuguese page for Portuguese, the English one otherwise
	 */
	public static URI firstNetwork(Locale locale) {
		return URI.create(base() + (isPortuguese(locale) ? "pt/primeira-rede/" : "get-started/first-network/"));
	}

	/**
	 * What each release brought, the latest first (#2992).
	 *
	 * @param locale the UI's locale; {@code null} means English
	 * @return the Portuguese page for Portuguese, the English one otherwise
	 */
	public static URI whatsNew(Locale locale) {
		return URI.create(base() + (isPortuguese(locale) ? "pt/novidades/" : "project/whats-new/"));
	}

	/**
	 * The page on using the assistant with a hosted model: the key, what is sent, and the
	 * service's own rules (#1062, #2906).
	 *
	 * @param locale the UI's locale; {@code null} means English
	 * @return the Portuguese page for Portuguese, the English one otherwise
	 */
	public static URI hostedModel(Locale locale) {
		return URI.create(base() + (isPortuguese(locale) ? "pt/assistente-modelo-hospedado/" : "user-guide/assistant-hosted/"));
	}

	/** @return whether the locale's language is Portuguese (any country) */
	private static boolean isPortuguese(Locale locale) {
		return locale != null && "pt".equals(locale.getLanguage());
	}
}
