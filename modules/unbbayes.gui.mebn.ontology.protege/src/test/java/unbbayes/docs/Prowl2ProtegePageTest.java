package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

/**
 * Tutorial test for the Protégé section of "A PR-OWL 2 ontology in the MEBN editor"
 * ({@code docs/tutorials/prowl2.md}, in Portuguese {@code docs/pt/prowl2.md}), issues #421 and #443.
 * <p>
 * The section's table gives, for the "Protégé reasoners (for PR-OWL 2)" knowledge base, the number of nodes of the
 * SSBN of ObjectType(Obj1) and P(ObjectType__Obj1 = Tracked), two decimals of a percentage. The query itself,
 * which loads the ontology and starts HermiT, is run once, by the API tutorial {@code docs/tutorials/prowl2-api.md}:
 * {@code tools/plugin-check/run-api-tutorials.sh} compiles its {@code ProtegeQuery} program, runs it on the
 * installed Protégé ZIP and fails unless it prints exactly the output block of that page (#443). This test checks
 * that the section's row says what that output block says, so the number is computed once and never
 * written by hand in two places (#2688: running the query here too took 80 s of the plug-ins job).
 * <p>
 * The main table of the pages, with the text-mode plug-in's knowledge base, is checked by {@code Prowl2PageTest}
 * in the text-mode module. <b>If this test fails, the page and the API tutorial's output disagree.</b> Fix the
 * page, or update both if the new result is right (run the API tutorial first).
 */
@RunWith(Parameterized.class)
public class Prowl2ProtegePageTest {

	/** The knowledge base of the row this test checks, as MEBN Options names it. */
	static final String KNOWLEDGE_BASE = "Protégé reasoners (for PR-OWL 2)";

	/** The example the page opens: the Protégé zip ships it as {@code examples/VehicleIdentification/}. */
	static final String UBF = "modules/unbbayes.gui.mebn.ontology.protege/examples/VehicleIdentification/VehicleIdentification.ubf";

	/** @return each page with the headers of its table: knowledge base, SSBN nodes, P(Tracked) */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
				{ "docs/tutorials/prowl2.md", "Knowledge base", "SSBN nodes" },
				{ "docs/pt/prowl2.md", "Base de conhecimento", "Nós da SSBN" } });
	}

	/** The header of the probability column, the same in both languages. */
	static final String PROBABILITY = "P(ObjectType__Obj1 = Tracked)";

	/** The API tutorial whose output block holds the query's result, for both languages. */
	static final String API_PAGE = "docs/tutorials/prowl2-api.md";

	private final String pagePath;
	private final TutorialPage page;
	private final String knowledgeBaseHeader, nodesHeader;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param knowledgeBaseHeader the header of the column of knowledge bases
	 * @param nodesHeader the header of the column of SSBN sizes
	 */
	public Prowl2ProtegePageTest(String pagePath, String knowledgeBaseHeader, String nodesHeader) throws Exception {
		this.pagePath = pagePath;
		this.page = TutorialPage.read(pagePath);
		this.knowledgeBaseHeader = knowledgeBaseHeader;
		this.nodesHeader = nodesHeader;
	}

	/** The lines of the output block that follows the {@code ProtegeQuery.java} program on the API page. */
	static List<String> protegeQueryOutput() throws Exception {
		List<String> lines = TutorialPage.read(API_PAGE).lines();
		int program = -1;
		for (int i = 0; i < lines.size() && program < 0; i++) {
			if (lines.get(i).startsWith("```java title=\"ProtegeQuery.java\"")) {
				program = i;
			}
		}
		assertTrue(API_PAGE + ": the program ProtegeQuery.java", program >= 0);
		int start = -1;
		for (int i = program; i < lines.size() && start < 0; i++) {
			if (lines.get(i).startsWith("```text title=\"Output\"")) {
				start = i + 1;
			}
		}
		assertTrue(API_PAGE + ": the output block after ProtegeQuery.java", start >= 0);
		List<String> output = new ArrayList<String>();
		for (int i = start; i < lines.size() && !lines.get(i).startsWith("```"); i++) {
			output.add(lines.get(i));
		}
		return output;
	}

	/** The row of the Protégé knowledge base: the SSBN's size and P(Tracked). */
	@Test
	public void protegeRow() throws Exception {
		TutorialPage.Table table = page.tableWithColumn(nodesHeader);
		int knowledgeBaseColumn = table.column(knowledgeBaseHeader), nodesColumn = table.column(nodesHeader),
				probabilityColumn = table.column(PROBABILITY);
		List<String> row = null;
		for (List<String> r : table.rows()) {
			if (KNOWLEDGE_BASE.equals(r.get(knowledgeBaseColumn))) {
				row = r;
			}
		}
		assertNotNull(table.where() + ": a row for " + KNOWLEDGE_BASE, row);
		// what the program prints: "An SSBN of 7 nodes:" and "  ObjectType__Obj1  Tracked  96.84 %"
		long nodes = -1, tracked = -1;
		for (String line : protegeQueryOutput()) {
			Matcher size = Pattern.compile("^An SSBN of (\\d+) nodes:").matcher(line);
			if (size.find()) {
				nodes = Long.parseLong(size.group(1));
			}
			Matcher query = Pattern.compile("^\\s*ObjectType__Obj1\\s+Tracked\\s+(\\d+)\\.(\\d\\d) %").matcher(line);
			if (query.find()) {
				tracked = Long.parseLong(query.group(1) + query.group(2));
			}
		}
		assertTrue(API_PAGE + ": the output says how many nodes the SSBN has", nodes >= 0);
		assertTrue(API_PAGE + ": the output says ObjectType__Obj1 is Tracked, as a percentage", tracked >= 0);
		assertEquals(table.where() + ": nodes of the SSBN", Math.round(table.number(row, nodesColumn)), nodes);
		assertEquals(table.where() + ": P(Tracked) (the API page says " + tracked / 100.0 + " %)",
				Math.round(table.number(row, probabilityColumn) * 100), tracked);
	}
}
