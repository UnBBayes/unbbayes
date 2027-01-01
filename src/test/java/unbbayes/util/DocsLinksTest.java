package unbbayes.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.net.URI;
import java.util.Locale;

import org.junit.After;
import org.junit.Test;

/**
 * Tests {@link DocsLinks}: which docs page each window and language gets (#449).
 */
public class DocsLinksTest {

	/** Leaves the override property unset for the next test. */
	@After
	public void clearOverride() {
		System.clearProperty(DocsLinks.BASE_PROPERTY);
	}

	/** English and every language without a translation get the English home page. */
	@Test
	public void englishAndOtherLanguagesGetTheEnglishGuide() {
		URI english = URI.create(DocsLinks.SITE);
		assertEquals(english, DocsLinks.userGuide(Locale.ENGLISH));
		assertEquals(english, DocsLinks.userGuide(Locale.JAPANESE));
		assertEquals(english, DocsLinks.userGuide(new Locale("es", "ES")));
		assertEquals(english, DocsLinks.userGuide(null));
	}

	/** Portuguese gets the Portuguese pages, whatever the country. */
	@Test
	public void portugueseGetsThePortugueseGuide() {
		URI portuguese = URI.create(DocsLinks.SITE + "pt/");
		assertEquals(portuguese, DocsLinks.userGuide(new Locale("pt")));
		assertEquals(portuguese, DocsLinks.userGuide(new Locale("pt", "BR")));
		assertEquals(portuguese, DocsLinks.userGuide(new Locale("pt", "PT")));
	}

	/** Data-mining windows get the algorithms reference, in English even for Portuguese. */
	@Test
	public void dataMiningWindowsGetTheAlgorithmsReference() {
		URI algorithms = URI.create(DocsLinks.SITE + "reference/algorithms/");
		assertEquals(algorithms, DocsLinks.forWindow(
				"unbbayes.datamining.gui.c45.DecisionTreeMain", Locale.ENGLISH));
		assertEquals(algorithms, DocsLinks.forWindow(
				"unbbayes.datamining.gui.UnBMinerFrame", new Locale("pt", "BR")));
	}

	/** Other windows, and an unknown one, get the user guide in their language. */
	@Test
	public void otherWindowsGetTheUserGuide() {
		assertEquals(URI.create(DocsLinks.SITE + "pt/"),
				DocsLinks.forWindow("unbbayes.gui.UnBBayesFrame", new Locale("pt", "BR")));
		assertEquals(URI.create(DocsLinks.SITE), DocsLinks.forWindow(null, Locale.ENGLISH));
		// a class whose name only starts like the data-mining package is not one of its windows
		assertEquals(URI.create(DocsLinks.SITE),
				DocsLinks.forWindow("unbbayes.dataminingextra.Window", Locale.ENGLISH));
	}

	/** The property replaces the site, and a missing final slash is added. */
	@Test
	public void thePropertyReplacesTheSite() {
		System.setProperty(DocsLinks.BASE_PROPERTY, "http://127.0.0.1:8000");
		assertEquals(URI.create("http://127.0.0.1:8000/pt/"), DocsLinks.userGuide(new Locale("pt")));
		assertEquals(URI.create("http://127.0.0.1:8000/reference/algorithms/"),
				DocsLinks.forWindow("unbbayes.datamining.gui.id3.DecisionTreeMain", null));
	}

	/** A blank property is ignored. */
	@Test
	public void aBlankPropertyIsIgnored() {
		System.setProperty(DocsLinks.BASE_PROPERTY, "  ");
		assertEquals(DocsLinks.SITE, DocsLinks.base());
	}

	/** The start page's links (#2992). */
	@Test
	public void theStartPagesLinksFollowTheLanguage() {
		assertEquals(URI.create(DocsLinks.SITE + "get-started/first-network/"), DocsLinks.firstNetwork(Locale.ENGLISH));
		assertEquals(URI.create(DocsLinks.SITE + "pt/primeira-rede/"), DocsLinks.firstNetwork(new Locale("pt", "BR")));
	}

	@Test
	public void whatsNewOpensTheVersionsOwnPageOnlyForAFinalRelease() {
		Locale pt = new Locale("pt", "BR");
		assertEquals(URI.create(DocsLinks.SITE + "project/whats-new/5.0.0/"), DocsLinks.whatsNew(Locale.ENGLISH, "5.0.0"));
		assertEquals(URI.create(DocsLinks.SITE + "pt/novidades/5.1.0/"), DocsLinks.whatsNew(pt, "5.1.0"));
		for (String other : new String[] { "5.0.0-SNAPSHOT", "5.0.0-rc1", "5.0.1", null }) {
			assertEquals(other, URI.create(DocsLinks.SITE + "project/whats-new/"), DocsLinks.whatsNew(Locale.ENGLISH, other));
			assertEquals(other, URI.create(DocsLinks.SITE + "pt/novidades/"), DocsLinks.whatsNew(pt, other));
		}
	}

	/** A release can't go out without its page (#5135): this fails in the build of a final version that lacks one. */
	@Test
	public void theVersionBeingReleasedHasItsWhatsNewPages() {
		String version = ApplicationPropertyHolder.getProperty().getProperty("version");
		if (DocsLinks.hasOwnWhatsNew(version)) {
			for (String folder : new String[] { "docs/project/whats-new/", "docs/pt/novidades/" }) {
				String page = folder + version.trim() + ".md";
				assertTrue(page + " is missing", new File(page).isFile());
			}
		}
	}
}
