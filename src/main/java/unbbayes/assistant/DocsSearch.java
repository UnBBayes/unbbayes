package unbbayes.assistant;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Searches the UnBBayes docs site, so the assistant answers from the docs and links the pages
 * it used (issue #488; section 4.3 of the LLM plan). It reads the search index that the site
 * already publishes ({@code search/search_index.json}, made by MkDocs) once, and ranks its
 * sections by the words of the question. No embedding model and no extra service.
 */
public class DocsSearch {

	/** One section of a page. */
	public static final class Hit {
		private final String title;
		private final String url;
		private final String text;
		private final double score;

		Hit(String title, String url, String text, double score) {
			this.title = title;
			this.url = url;
			this.text = text;
			this.score = score;
		}

		public String getTitle() {
			return title;
		}

		/** The section's address on the site. */
		public String getUrl() {
			return url;
		}

		/** The section's text, without HTML, cut to a few hundred words. */
		public String getText() {
			return text;
		}

		public double getScore() {
			return score;
		}
	}

	/** Longest text returned per section, in characters. */
	static final int MAX_TEXT = 1500;

	private static final Set<String> STOP_WORDS = new HashSet<String>(java.util.Arrays.asList("a", "an", "the", "of",
			"to", "in", "on", "and", "or", "is", "are", "do", "does", "how", "what", "i", "my", "it", "for", "with",
			"can", "be", "this", "that", "o", "a", "de", "do", "da", "em", "um", "uma", "e", "como", "que", "para",
			// #1727: words that matched everything and made weak hits look relevant
			"from", "about", "you", "your", "me", "there", "why", "which", "when", "will", "would", "should", "use",
			"using", "get", "not", "but", "has", "have", "was", "were", "por", "meu", "minha", "não",
			"mais", "qual", "quais", "isso", "esta", "este", "nos", "das", "dos"));

	/**
	 * Parts of the site that are not about using UnBBayes: design notes, research, project
	 * records (old SourceForge requests among them), the old wiki and the developer pages (the
	 * team's process, evaluations and release steps; the MCP server's user page is
	 * {@code user-guide/mcp/}). #1727 found basic modelling answers citing such pages.
	 */
	private static final String[] NOT_SEARCHED = { "design/", "research/", "project/", "wiki/", "developer/",
			"pt/seguranca-" };
	/** Pages under {@link #NOT_SEARCHED} that are written for users after all. */
	private static final String[] SEARCHED_ANYWAY = { "project/whats-new/", "project/why-your-numbers-changed" };

	/**
	 * The share of the question's words a section must contain to count as a hit (#1727): with
	 * no floor, one common word was enough, and off-topic paragraphs reached the answer.
	 */
	static final double MIN_COVERAGE = 0.5;

	private final String site;
	private final Transport transport;
	private List<JSONObject> sections;

	/**
	 * @param site      the docs site, ending in '/', e.g. {@code https://unbbayes.org/unbbayes/}
	 * @param transport how to fetch the index
	 */
	public DocsSearch(String site, Transport transport) {
		this.site = site.endsWith("/") ? site : site + "/";
		this.transport = transport;
	}

	/**
	 * The sections that best match {@code query}, best first.
	 *
	 * @param limit the most sections to return
	 * @throws IOException if the index cannot be fetched (it is fetched on the first search)
	 */
	public List<Hit> search(String query, int limit) throws IOException {
		return search(query, limit, null);
	}

	/**
	 * True if a page at {@code location} may answer a user's question: not a design note, research
	 * page, project record or old wiki page (#1727).
	 */
	static boolean searchable(String location) {
		for (String allowed : SEARCHED_ANYWAY) {
			if (location.startsWith(allowed)) {
				return true;
			}
		}
		for (String prefix : NOT_SEARCHED) {
			if (location.startsWith(prefix)) {
				return false;
			}
		}
		return true;
	}

	/** Portuguese pages live under {@code pt/}; the other pages are in English. */
	static boolean isPortuguese(String location) {
		return location.startsWith("pt/");
	}

	/**
	 * As {@link #search(String, int)}, but pages in {@code language}'s language come first: the
	 * score of a page in the other language is halved. The evaluation of #661 found an English
	 * question answered with the Portuguese copy of the page.
	 *
	 * @param language the reader's language; null to rank both alike
	 */
	public synchronized List<Hit> search(String query, int limit, Locale language) throws IOException {
		if (sections == null) {
			sections = load();
		}
		List<String> words = words(query);
		if (words.isEmpty()) {
			return Collections.emptyList();
		}
		List<Hit> hits = new ArrayList<Hit>();
		// at least half the words, and at least one: "learning plug-in" needs both, "joint" alone its one
		int needed = Math.max(1, (int) Math.ceil(words.size() * MIN_COVERAGE));
		for (JSONObject section : sections) {
			if (!searchable(section.optString("location", ""))) {
				continue;
			}
			String title = section.optString("title", "");
			String text = plain(section.optString("text", ""));
			String titleLower = title.toLowerCase(Locale.ROOT);
			String textLower = text.toLowerCase(Locale.ROOT);
			double score = 0;
			int matched = 0;
			for (String word : words) {
				// a word in the title counts more than one in the text
				boolean inTitle = titleLower.contains(word);
				if (inTitle) {
					score += 3;
				}
				int count = 0;
				for (int at = textLower.indexOf(word); at >= 0 && count < 5; at = textLower.indexOf(word, at + 1)) {
					count++;
				}
				score += count;
				if (inTitle || count > 0) {
					matched++;
				}
			}
			if (matched >= needed && !text.isEmpty()) {
				String location = section.optString("location", "");
				if (language != null && isPortuguese(location) != "pt".equals(language.getLanguage())) {
					score /= 2;
				}
				hits.add(new Hit(title, site + location,
						text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) + "…" : text, score));
			}
		}
		Collections.sort(hits, (a, b) -> Double.compare(b.score, a.score));
		return hits.subList(0, Math.min(limit, hits.size()));
	}

	/**
	 * True if {@code answer} used {@code hit}: it gives the page's address, most of its title's
	 * words, or at least {@link #DISTINCT_USED} of its long words (7 letters or more, as a sign of
	 * the section's own subject). Sources list only such pages (#1727): a search result the answer
	 * ignored is no source of it.
	 */
	static boolean usedBy(String answer, Hit hit) {
		if (answer == null || answer.isEmpty()) {
			return false;
		}
		String lower = answer.toLowerCase(Locale.ROOT);
		if (lower.contains(hit.getUrl().toLowerCase(Locale.ROOT))) {
			return true;
		}
		List<String> title = words(hit.getTitle());
		int inTitle = 0;
		for (String word : title) {
			if (lower.contains(word)) {
				inTitle++;
			}
		}
		if (!title.isEmpty() && inTitle >= Math.max(1, (int) Math.ceil(title.size() * MIN_COVERAGE))) {
			return true;
		}
		int distinct = 0;
		for (String word : words(hit.getText())) {
			if (word.length() >= 7 && lower.contains(word) && ++distinct >= DISTINCT_USED) {
				return true;
			}
		}
		return false;
	}

	/** How many of a section's long words an answer must share to count as using it. */
	static final int DISTINCT_USED = 3;

	/** Fetches and parses the index. */
	private List<JSONObject> load() throws IOException {
		Transport.Response response = transport.send("GET", site + "search/search_index.json",
				Collections.<String, String>emptyMap(), null, 15000);
		if (response.getStatus() != 200) {
			throw new IOException("the docs search index answered " + response.getStatus());
		}
		try {
			JSONArray docs = new JSONObject(response.getBody()).getJSONArray("docs");
			List<JSONObject> ret = new ArrayList<JSONObject>();
			for (int i = 0; i < docs.length(); i++) {
				ret.add(docs.getJSONObject(i));
			}
			return ret;
		} catch (JSONException e) {
			throw new IOException("cannot read the docs search index: " + e.getMessage(), e);
		}
	}

	/** The query's words, lower case, without stop words and very short words. */
	static List<String> words(String query) {
		List<String> ret = new ArrayList<String>();
		for (String word : query.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
			if (word.length() > 2 && !STOP_WORDS.contains(word) && !ret.contains(word)) {
				ret.add(word);
			}
		}
		return ret;
	}

	/** HTML to plain text, with entities for &lt; &gt; &amp; and quotes. */
	static String plain(String html) {
		return html.replaceAll("<[^>]+>", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
				.replace("&#39;", "'").replace("&amp;", "&").replaceAll("\\s+", " ").trim();
	}
}
