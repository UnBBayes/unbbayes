package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Test;

/**
 * The documentation's tutorials are each checked by a test (issue #410, release bar #408).
 * <ul>
 * <li>Every page with a {@code <!-- tutorial-test: a.b.C -->} marker names a test class that exists and has
 * at least one {@code @Test} method, and shows the reader a {@code !!! success} box that names that test.</li>
 * <li>Every tutorial that {@code docs/tutorials/index.md} lists as verified carries such a marker.</li>
 * <li>The site's left pane (the {@code Tutorials} and {@code Português} sections of {@code mkdocs.yml})
 * lists the tutorials in the order of the index's tables, under page titles that match the pages (#691).</li>
 * </ul>
 * The tutorial test itself (e.g. {@link FirstNetworkPageTest}) checks the page's numbers.
 */
public class TutorialPagesTest {

	/** The tutorials index: one row per tutorial, with its plug-in and status. */
	private static final String INDEX = "docs/tutorials/index.md";

	/** A Markdown link to a page: {@code [text](../get-started/first-network.md)}. */
	private static final Pattern LINK = Pattern.compile("\\]\\(([^)#]+\\.md)(#[^)]*)?\\)");

	@Test
	public void everyMarkedPageNamesARealTestAndSaysSo() throws IOException {
		List<String> marked = new ArrayList<String>();
		for (String path : docsPages()) {
			TutorialPage page = TutorialPage.read(path);
			String className = page.testClassName();
			if (className == null) {
				continue;
			}
			marked.add(path);
			String simpleName = className.substring(className.lastIndexOf('.') + 1);
			Class<?> testClass = null;
			try {
				testClass = Class.forName(className);
			} catch (ClassNotFoundException e) {
				// a plug-in tutorial's test lives in its module (#443), which the core can't load
			}
			if (testClass != null) {
				assertTrue(path + ": " + className + " has no @Test method", hasTestMethod(testClass));
			} else {
				File source = moduleTestSource(className);
				assertNotNull(path + " names " + className + " in its tutorial-test marker, but there is no such"
						+ " class in the core nor a modules/*/[*/]src/test/java/" + className.replace('.', '/') + ".java",
						source);
				assertTrue(path + ": " + source + " has no @Test method",
						new String(Files.readAllBytes(source.toPath()), StandardCharsets.UTF_8).contains("@Test"));
			}
			assertTrue(path + " must show a '!!! success' box that names " + simpleName,
					hasSuccessBoxNaming(page, simpleName));
		}
		assertFalse("No page carries a tutorial-test marker", marked.isEmpty());
	}

	@Test
	public void everyVerifiedTutorialInTheIndexIsMarked() throws IOException {
		TutorialPage index = TutorialPage.read(INDEX);
		TutorialPage.Table table = index.tableWithColumn("Status");
		int tutorial = table.column("Tutorial");
		int status = table.column("Status");
		assertTrue(INDEX + ": the table needs a Tutorial column", tutorial >= 0);
		int verified = 0;
		for (List<String> row : table.rows()) {
			if (!row.get(status).startsWith("Verified")) {
				continue;
			}
			verified++;
			Matcher link = LINK.matcher(row.get(tutorial));
			assertTrue(INDEX + ": a verified row must link to its page: " + row, link.find());
			String target = new File(new File(INDEX).getParentFile(), link.group(1)).toPath().normalize().toString();
			assertNotNull(INDEX + " lists " + target + " as verified, but the page has no tutorial-test marker",
					TutorialPage.read(target).testClassName());
		}
		assertTrue(INDEX + ": at least one tutorial is verified", verified > 0);
	}

	/** @return every Markdown page under {@code docs/}, relative to the project folder */
	private static List<String> docsPages() throws IOException {
		Path base = TutorialPage.projectFile(".").toPath();
		try (Stream<Path> files = Files.walk(base.resolve("docs"))) {
			return files.filter(p -> p.toString().endsWith(".md"))
					.map(p -> base.relativize(p).toString().replace(File.separatorChar, '/'))
					.sorted().collect(Collectors.toList());
		}
	}

	/**
	 * Finds the source of a test class in a plug-in module, for tutorials of plug-ins (#443).
	 *
	 * @param className the fully qualified class name
	 * @return {@code modules/<module>/src/test/java/<package path>/<Name>.java}, or the same under a
	 *         sub-module such as {@code modules/unbbayes.prs.sbn/plugin/} (#504), or null if no module has it
	 */
	static File moduleTestSource(String className) {
		File modules = TutorialPage.projectFile("modules");
		File[] folders = modules.listFiles(File::isDirectory);
		if (folders == null) {
			return null;
		}
		String relative = "src/test/java/" + className.replace('.', '/') + ".java";
		for (File module : folders) {
			File source = new File(module, relative);
			if (source.isFile()) {
				return source;
			}
			// some modules keep the plug-in one level down, next to a CLI or a server (SBN: plugin/, cli/)
			File[] subModules = module.listFiles(File::isDirectory);
			for (File subModule : subModules == null ? new File[0] : subModules) {
				File nested = new File(subModule, relative);
				if (nested.isFile()) {
					return nested;
				}
			}
		}
		return null;
	}

	/**
	 * Every API tutorial ({@code docs/tutorials/*-api.md}, #443) names the plug-in whose ZIP its program runs
	 * on, in an {@code api-tutorial} marker that {@code tools/plugin-check/run-api-tutorials.sh} reads, and
	 * shows the reader a {@code !!! success} box that names the script.
	 */
	@Test
	public void everyApiTutorialIsRunByTheScript() throws IOException {
		for (String path : docsPages()) {
			if (!path.startsWith("docs/tutorials/") || !path.endsWith("-api.md")) {
				continue;
			}
			TutorialPage page = TutorialPage.read(path);
			boolean marked = false;
			for (String line : page.lines()) {
				marked |= API_MARKER.matcher(line).find();
			}
			assertTrue(path + " must carry <!-- api-tutorial: plugin=<module> main=<Class> -->", marked);
			assertTrue(path + " must show a '!!! success' box that names run-api-tutorials.sh",
					hasSuccessBoxNaming(page, "run-api-tutorials.sh"));
		}
	}

	/**
	 * Every API tutorial has a Portuguese page (#2552, Rommel: "write tutorials in English and Portuguese"). The
	 * index row links it right after the English page, {@code [with the API](x-api.md) ([português](../pt/y-api.md))};
	 * the Portuguese page runs the same programs, so its code blocks and {@code api-tutorial} markers are the English
	 * page's, unchanged and in order (code stays in English, prose is in Portuguese), and the known-answer run of
	 * {@code run-api-tutorials.sh} on the English page covers both. The two pages link each other.
	 */
	@Test
	public void everyApiTutorialHasAPortuguesePageWithTheSamePrograms() throws IOException {
		String index = String.join("\n", TutorialPage.read(INDEX).lines());
		for (String path : docsPages()) {
			if (!path.startsWith("docs/tutorials/") || !path.endsWith("-api.md")) {
				continue;
			}
			String name = path.substring("docs/tutorials/".length());
			Matcher row = Pattern.compile("\\]\\(" + Pattern.quote(name) + "\\)\\s*\\(\\[português\\]\\(\\.\\./pt/([\\w-]+\\.md)\\)\\)")
					.matcher(index);
			assertTrue(INDEX + ": the row of " + name + " must link its Portuguese page right after it: [...](" + name
					+ ") ([português](../pt/<page>.md))", row.find());
			String ptPath = "docs/pt/" + row.group(1);
			assertTrue(ptPath + " (the Portuguese page of " + path + ") must exist", TutorialPage.projectFile(ptPath).isFile());
			TutorialPage english = TutorialPage.read(path);
			TutorialPage portuguese = TutorialPage.read(ptPath);
			assertEquals(ptPath + ": the code blocks must be those of " + path + ", unchanged and in order",
					fencedBlocks(english), fencedBlocks(portuguese));
			assertEquals(ptPath + ": the api-tutorial markers must be those of " + path,
					apiMarkers(english), apiMarkers(portuguese));
			assertTrue(ptPath + " must link back to ../tutorials/" + name,
					String.join("\n", portuguese.lines()).contains("](../tutorials/" + name));
			assertTrue(path + " must link its Portuguese page ../pt/" + row.group(1),
					String.join("\n", english.lines()).contains("](../pt/" + row.group(1)));
		}
	}

	/** The fenced blocks of a page (``` or ~~~, the opening line included), in order. */
	static List<String> fencedBlocks(TutorialPage page) {
		List<String> blocks = new ArrayList<String>();
		StringBuilder block = null;
		String fence = null;
		for (String line : page.lines()) {
			String trimmed = line.trim();
			if (block == null) {
				Matcher open = FENCE.matcher(trimmed);
				if (open.lookingAt()) {
					fence = open.group(1);
					block = new StringBuilder(line);
				}
			} else {
				block.append('\n').append(line);
				if (trimmed.equals(fence)) {
					blocks.add(block.toString());
					block = null;
				}
			}
		}
		return blocks;
	}

	/** The opening of a fenced block: three or more backticks or tildes. */
	private static final Pattern FENCE = Pattern.compile("(`{3,}|~{3,})");

	/** The {@code api-tutorial} marker lines of a page, trimmed, in order. */
	static List<String> apiMarkers(TutorialPage page) {
		List<String> markers = new ArrayList<String>();
		for (String line : page.lines()) {
			if (API_MARKER.matcher(line).find()) {
				markers.add(line.trim());
			}
		}
		return markers;
	}

	/** The block reader keeps a block's opening line and stops at its own fence, not at a shorter one inside. */
	@Test
	public void fencedBlocksKeepTheOpeningLine() throws IOException {
		// TutorialPage reads paths from the repository folder, so the sample page goes under target/
		String relative = "target/fenced-blocks-" + System.nanoTime() + ".md";
		Path file = TutorialPage.projectFile(relative).toPath();
		Files.createDirectories(file.getParent());
		try {
			Files.write(file, java.util.Arrays.asList("text", "````md title=\"A\"", "```", "inner", "```", "````", "after",
					"```text title=\"Output\"", "1", "```"), StandardCharsets.UTF_8);
			List<String> blocks = fencedBlocks(TutorialPage.read(relative));
			assertEquals(2, blocks.size());
			assertEquals("````md title=\"A\"\n```\ninner\n```\n````", blocks.get(0));
			assertEquals("```text title=\"Output\"\n1\n```", blocks.get(1));
		} finally {
			Files.delete(file);
		}
	}

	/** The marker of an API tutorial: {@code <!-- api-tutorial: plugin=unbbayes.learning main=LearnFromData -->}. */
	static final Pattern API_MARKER = Pattern.compile("<!--\\s*api-tutorial:\\s*plugin=\\S+\\s+main=\\w+.*-->");

	/** A plug-in test is found by its source file in its module. */
	@Test
	public void findsATestClassInAModule() {
		assertNull(moduleTestSource("unbbayes.docs.NoSuchTest"));
	}

	private static boolean hasTestMethod(Class<?> testClass) {
		for (Method method : testClass.getMethods()) {
			if (method.isAnnotationPresent(Test.class)) {
				return true;
			}
		}
		return false;
	}

	/** A {@code !!! success} admonition whose title or body (the indented lines after it) names the test. */
	private static boolean hasSuccessBoxNaming(TutorialPage page, String simpleName) {
		List<String> lines = page.lines();
		for (int i = 0; i < lines.size(); i++) {
			if (!lines.get(i).startsWith("!!! success")) {
				continue;
			}
			for (int j = i; j < lines.size() && (j == i || lines.get(j).startsWith("    ") || lines.get(j).isEmpty()); j++) {
				if (lines.get(j).contains(simpleName)) {
					return true;
				}
			}
		}
		return false;
	}

	/** The link pattern reads the target of a relative link, without its anchor. */
	@Test
	public void linkPatternReadsTheTarget() {
		Matcher m = LINK.matcher("[Your first network](../get-started/first-network.md#3-compile)");
		assertTrue(m.find());
		assertEquals("../get-started/first-network.md", m.group(1));
	}

	/** The site's configuration, whose {@code nav} is the left pane. */
	private static final String MKDOCS = "mkdocs.yml";

	/** A page in a {@code nav} list: {@code - Title: tutorials/page.md}, or {@code - tutorials/index.md}. */
	private static final Pattern NAV_PAGE = Pattern.compile("^(\\s*)- (?:(.+): )?(\\S+\\.md)$");

	/**
	 * The left pane lists the English tutorials in the order of the index's tables: the first table's pages
	 * under {@code Tutorials}, the experimental table's under its {@code Experimental} sub-section, each
	 * editor tutorial followed by its API tutorial, as the rows link them (#691). Add a tutorial to the table
	 * and to {@code mkdocs.yml} at the same place.
	 */
	@Test
	public void theLeftPaneListsTheTutorialsInTheOrderOfTheTables() throws IOException {
		List<TutorialPage.Table> tables = TutorialPage.read(INDEX).tables();
		assertEquals(INDEX + ": a table of tutorials and one of experimental plug-ins", 2, tables.size());
		List<String[]> nav = navSection("Tutorials");
		List<String> main = new ArrayList<String>();
		List<String> experimental = new ArrayList<String>();
		for (String[] entry : nav) {
			if (entry[2].equals("tutorials/index.md")) {
				continue;
			}
			(entry[0].equals("Experimental") ? experimental : main).add(entry[2].substring("tutorials/".length()));
		}
		assertEquals(MKDOCS + ": the Tutorials pages, in the order of the first table of " + INDEX,
				tablePages(tables.get(0), ""), main);
		assertEquals(MKDOCS + ": the Experimental pages, in the order of the experimental table of " + INDEX,
				tablePages(tables.get(1), ""), experimental);
	}

	/**
	 * The Portuguese section of the left pane lists the Portuguese tutorials (the rows' "português" links) in
	 * the order of the index's tables, too.
	 */
	@Test
	public void theLeftPaneListsThePortugueseTutorialsInTheOrderOfTheTables() throws IOException {
		List<String> expected = new ArrayList<String>();
		for (TutorialPage.Table table : TutorialPage.read(INDEX).tables()) {
			expected.addAll(tablePages(table, "../pt/"));
		}
		List<String> listed = new ArrayList<String>();
		for (String[] entry : navSection("Português")) {
			String page = entry[2].substring("pt/".length());
			if (expected.contains(page)) {
				listed.add(page);
			}
		}
		assertEquals(MKDOCS + ": the Português tutorials, in the order of the tables of " + INDEX, expected, listed);
	}

	/**
	 * Every title in the tutorial sections of the left pane is its page's short title: the page's heading up
	 * to a colon or a parenthesis, as in "Approximate inference" for "Approximate inference: logic sampling,
	 * ...". An API tutorial's title ends with "with the API" ("com a API" in Portuguese), so the pane pairs it with its
	 * editor tutorial.
	 */
	@Test
	public void theLeftPaneShowsEachTutorialUnderItsOwnTitle() throws IOException {
		List<String[]> entries = new ArrayList<String[]>(navSection("Tutorials"));
		entries.addAll(navSection("Português"));
		for (String[] entry : entries) {
			if (entry[1] == null) {
				continue;	// a section's index page: the pane shows its heading
			}
			String path = "docs/" + entry[2];
			assertEquals(MKDOCS + ": the title of " + entry[2] + " must be its page's short title",
					shortTitle(TutorialPage.read(path)), entry[1]);
			if (entry[2].endsWith("-api.md")) {
				// the Portuguese API tutorials (#2552) end with "com a API", next to their editor tutorial
				String suffix = entry[2].startsWith("pt/") ? "com a API" : "with the API";
				assertTrue(path + ": an API tutorial's title ends with '" + suffix + "': " + entry[1],
						entry[1].endsWith(suffix));
			}
		}
	}

	/**
	 * The pages a table's Tutorial column links to, in order and once each, that start with {@code prefix}
	 * and stay in that folder ({@code ""}: the tutorials' own folder; {@code "../pt/"}: the Portuguese pages).
	 */
	private static List<String> tablePages(TutorialPage.Table table, String prefix) {
		Set<String> pages = new LinkedHashSet<String>();
		int tutorial = table.column("Tutorial");
		for (List<String> row : table.rows()) {
			Matcher link = LINK.matcher(row.get(tutorial));
			while (link.find()) {
				String target = link.group(1);
				if (target.startsWith(prefix) && target.indexOf('/', prefix.length()) < 0) {
					pages.add(target.substring(prefix.length()));
				}
			}
		}
		return new ArrayList<String>(pages);
	}

	/**
	 * Reads one section of the {@code nav} in {@code mkdocs.yml}, wherever it is nested.
	 *
	 * @param name the section's title, e.g. {@code Tutorials}
	 * @return its pages, in order: {sub-section title or the section's own, page title or null, page path}
	 */
	static List<String[]> navSection(String name) throws IOException {
		List<String> lines = Files.readAllLines(TutorialPage.projectFile(MKDOCS).toPath(), StandardCharsets.UTF_8);
		List<String[]> pages = new ArrayList<String[]>();
		int indent = -1;
		String sub = name;
		int subIndent = -1;
		for (String line : lines) {
			int lead = line.length() - line.replaceAll("^\\s+", "").length();
			if (indent < 0) {
				if (line.trim().equals("- " + name + ":")) {
					indent = lead;
				}
				continue;
			}
			if (line.trim().isEmpty()) {
				continue;
			}
			if (lead <= indent) {
				break;	// the next section
			}
			if (subIndent >= 0 && lead <= subIndent) {
				sub = name;
				subIndent = -1;
			}
			Matcher page = NAV_PAGE.matcher(line);
			if (page.matches()) {
				pages.add(new String[] { sub, page.group(2), page.group(3) });
			} else if (line.trim().startsWith("- ") && line.trim().endsWith(":")) {
				sub = line.trim().substring(2, line.trim().length() - 1);
				subIndent = lead;
			}
		}
		assertFalse(MKDOCS + " has no nav section " + name, pages.isEmpty());
		return pages;
	}

	/** @return the page's heading ({@code # ...}) up to a colon or a parenthesis */
	static String shortTitle(TutorialPage page) {
		for (String line : page.lines()) {
			if (line.startsWith("# ")) {
				return line.substring(2).replaceAll("(:| \\().*$", "").trim();
			}
		}
		fail(page.path() + " has no '# ' heading");
		return null;
	}

	/** The nav reader finds a section's pages and its sub-sections. */
	@Test
	public void navSectionReadsPagesAndSubSections() throws IOException {
		List<String[]> tutorials = navSection("Tutorials");
		assertEquals("tutorials/index.md", tutorials.get(0)[2]);
		assertNull(tutorials.get(0)[1]);
		assertEquals("Experimental", tutorials.get(tutorials.size() - 1)[0]);
	}
}
