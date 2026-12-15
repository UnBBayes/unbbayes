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

	/** Design notes, research, project records, the old wiki and developer pages are not searched (#1727). */
	@Test
	public void onlyUserPagesAreSearched() throws IOException {
		String index = "{\"docs\": ["
				+ "{\"location\": \"project/sourceforge/support-requests/#7\", \"title\": \"Joint probability\", \"text\": \"joint probability joint probability\"},"
				+ "{\"location\": \"design/versioning/#decisions-for-rommel\", \"title\": \"Joint probability\", \"text\": \"joint probability\"},"
				+ "{\"location\": \"research/joint/\", \"title\": \"Joint probability\", \"text\": \"joint probability\"},"
				+ "{\"location\": \"wiki/compatibility-issue/\", \"title\": \"Joint probability\", \"text\": \"joint probability\"},"
				+ "{\"location\": \"developer/assistant-evaluation/\", \"title\": \"Joint probability\", \"text\": \"joint probability\"},"
				+ "{\"location\": \"project/why-your-numbers-changed/\", \"title\": \"Why your numbers changed\", \"text\": \"joint probability\"},"
				+ "{\"location\": \"user-guide/inference/\", \"title\": \"Inference\", \"text\": \"the joint probability of all nodes\"}]}";
		DocsSearch docs = new DocsSearch("https://example.org/docs/", new FakeTransport().reply(200, index));
		List<DocsSearch.Hit> hits = docs.search("What is a joint probability?", 10);
		assertEquals(2, hits.size());
		for (DocsSearch.Hit hit : hits) {
			assertTrue(hit.getUrl(), hit.getUrl().contains("user-guide/") || hit.getUrl().contains("why-your-numbers"));
		}
		assertFalse(DocsSearch.searchable("project/llm-plan/"));
		assertFalse(DocsSearch.searchable("developer/agent-team/"));
		assertFalse(DocsSearch.searchable("developer/mcp-server/"));
		assertTrue(DocsSearch.searchable("user-guide/mcp/"));
		assertFalse(DocsSearch.searchable("pt/seguranca-lista-redes-web/"));
		assertTrue(DocsSearch.searchable("project/whats-new/v4-49/"));
		assertTrue(DocsSearch.searchable("tutorials/first-network/"));
	}

	/** A section must contain at least half of the question's words (#1727). */
	@Test
	public void weakMatchesAreDropped() throws IOException {
		String index = "{\"docs\": ["
				+ "{\"location\": \"user-guide/evidence/\", \"title\": \"Evidence\", \"text\": \"Set evidence on a node; likelihood evidence is soft.\"},"
				+ "{\"location\": \"user-guide/files/\", \"title\": \"Files\", \"text\": \"A node is saved with its table.\"}]}";
		DocsSearch docs = new DocsSearch("https://example.org/docs/", new FakeTransport().reply(200, index));
		// "node" alone is one word of three: the files page is no answer to this
		List<DocsSearch.Hit> hits = docs.search("likelihood evidence node", 5);
		assertEquals(1, hits.size());
		assertEquals("https://example.org/docs/user-guide/evidence/", hits.get(0).getUrl());
		assertTrue(docs.search("sprinkler weather", 5).isEmpty());
	}

	/** An answer used a section if it names its page, its title's words, or its subject's words (#1727). */
	@Test
	public void usedByTheAnswer() {
		DocsSearch.Hit learning = new DocsSearch.Hit("Learning plug-in", "https://example.org/docs/plugins/learning/",
				"The learning plug-in learns a network from data with K2 or incremental algorithms.", 5);
		assertTrue(DocsSearch.usedBy("See the learning page.", learning));
		assertTrue(DocsSearch.usedBy("Details: https://example.org/docs/plugins/learning/", learning));
		assertTrue(DocsSearch.usedBy("Use incremental algorithms on your network.", learning));
		assertFalse(DocsSearch.usedBy("A joint probability multiplies the tables.", learning));
		assertFalse(DocsSearch.usedBy("", learning));
	}
}
