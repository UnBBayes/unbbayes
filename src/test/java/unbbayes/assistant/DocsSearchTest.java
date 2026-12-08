package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.util.List;

import org.junit.Test;

/** Tests {@link DocsSearch} on a small MkDocs search index (issue #488). */
public class DocsSearchTest {

	/** Three sections in the form the site's {@code search/search_index.json} has. */
	static final String INDEX = "{\"config\": {}, \"docs\": ["
			+ "{\"location\": \"plugins/learning/\", \"title\": \"Learning plug-in\","
			+ " \"text\": \"<p>The <strong>learning</strong> plug-in learns a network from data (K2, B&amp;B).</p>\"},"
			+ "{\"location\": \"user/evidence/#likelihood\", \"title\": \"Likelihood evidence\","
			+ " \"text\": \"<p>Soft evidence on a node; see learning for data.</p>\"},"
			+ "{\"location\": \"\", \"title\": \"Home\", \"text\": \"\"}]}";

	@Test
	public void ranksTitleMatchesFirstAndStripsHtml() throws IOException {
		FakeTransport transport = new FakeTransport().reply(200, INDEX);
		DocsSearch docs = new DocsSearch("https://example.org/docs", transport);
		List<DocsSearch.Hit> hits = docs.search("How do I use the learning plug-in?", 5);

		assertEquals(2, hits.size());
		assertEquals("Learning plug-in", hits.get(0).getTitle());
		assertEquals("https://example.org/docs/plugins/learning/", hits.get(0).getUrl());
		assertEquals("The learning plug-in learns a network from data (K2, B&B).", hits.get(0).getText());
		assertTrue(hits.get(0).getScore() > hits.get(1).getScore());
		assertEquals("https://example.org/docs/search/search_index.json", transport.requests.get(0).url);

		// the index is fetched once
		docs.search("likelihood", 5);
		assertEquals(1, transport.requests.size());
		assertEquals("Likelihood evidence", docs.search("likelihood", 1).get(0).getTitle());
	}

	@Test
	public void stopWordsAloneFindNothing() throws IOException {
		DocsSearch docs = new DocsSearch("https://example.org/docs/", new FakeTransport().reply(200, INDEX));
		assertTrue(docs.search("how do I do it?", 5).isEmpty());
		assertEquals(java.util.Arrays.asList("evidência", "probabilidade"),
				DocsSearch.words("Como uso a evidência de probabilidade?").subList(1, 3));
	}

	@Test
	public void unavailableIndexIsAnError() {
		try {
			new DocsSearch("https://example.org/docs/", new FakeTransport().reply(404, "")).search("learning", 3);
			fail();
		} catch (IOException e) {
			assertTrue(e.getMessage().contains("404"));
		}
	}

	/** An English reader gets the English page first, a Portuguese one the pt/ copy (#661). */
	@Test
	public void pagesInTheReadersLanguageComeFirst() throws IOException {
		String index = "{\"docs\": ["
				+ "{\"location\": \"pt/tabela-noisy-max/\", \"title\": \"Noisy-MAX noisy-max\", \"text\": \"noisy-max noisy-max noisy-max\"},"
				+ "{\"location\": \"tutorials/noisy-max/\", \"title\": \"Noisy-MAX\", \"text\": \"noisy-max\"}]}";
		DocsSearch docs = new DocsSearch("https://example.org/docs/", new FakeTransport().reply(200, index));
		// without a language the Portuguese page, with more matches, wins
		assertEquals("https://example.org/docs/pt/tabela-noisy-max/", docs.search("noisy-max", 2).get(0).getUrl());
		assertEquals("https://example.org/docs/tutorials/noisy-max/",
				docs.search("noisy-max", 2, java.util.Locale.ENGLISH).get(0).getUrl());
		assertEquals("https://example.org/docs/pt/tabela-noisy-max/",
				docs.search("noisy-max", 2, new java.util.Locale("pt", "BR")).get(0).getUrl());
		assertTrue(DocsSearch.isPortuguese("pt/mebn/"));
		assertFalse(DocsSearch.isPortuguese("tutorials/mebn/"));
	}
}
