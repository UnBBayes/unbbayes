package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.msbn.impl.DefaultMSBNIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;

/**
 * Tutorial test for "Multiply-sectioned networks" ({@code docs/tutorials/msbn.md}) and its Portuguese version
 * ({@code docs/pt/redes-multisseccionadas.md}), issues #418 and #443.
 * <p>
 * It opens the same folder as the page and reads three tables <em>from the page</em>: the sections with their
 * nodes, the nodes each pair of sections shares, and the probabilities of the StarShip0 section before any
 * evidence, after Zone8_ZoneEShips = C2 (entered in Zone8) and after DistanceTimeslice21_DistFromOwn =
 * OutOfRange (entered in DistanceTimeslice21). Each is compared with what UnBBayes gives, doing what the GUI
 * does: compile, shift attention to the section that gets the evidence, enter it, shift attention to StarShip0.
 * Probabilities are checked to the two decimals of a percentage the page shows.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the plug-in changed a result (fix the
 * code, or update the page and its screenshots if the new result is right), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class MSBNPageTest {

	/** The folder the page opens, from the repository folder: one section per {@code .net} file. */
	static final String FOLDER = "modules/unbbayes.prs.msbn/examples/msbn/starTrek";

	/**
	 * @return each page with the headers of its tables: sections (section, nodes), shared nodes (section,
	 *         other section, shared nodes) and probabilities (node, state, before, after the first evidence,
	 *         after the second)
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/msbn.md", new String[] { "Section", "Its nodes", "Sections", "Shared nodes", "Node",
					"State", "Before", "Two enemy ships", "And out of range at time 21" } },
			{ "docs/pt/redes-multisseccionadas.md", new String[] { "Seção", "Seus nós", "Seções",
					"Nós compartilhados", "Nó", "Estado", "Antes", "Duas naves inimigas",
					"E fora de alcance no instante 21" } },
		});
	}

	private final String pagePath;
	private final String[] h;
	private TutorialPage page;
	private SingleAgentMSBN msbn;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param headers the column headers of its tables, in the order of {@link #pages()}
	 */
	public MSBNPageTest(String pagePath, String[] headers) {
		this.pagePath = pagePath;
		this.h = headers;
	}

	/** Opens the folder as File &gt; Open does. */
	@Before
	public void open() throws Exception {
		page = TutorialPage.read(pagePath);
		File folder = TutorialPage.projectFile(FOLDER);
		assertTrue("Missing " + folder.getAbsolutePath(), folder.isDirectory());
		msbn = DefaultMSBNIO.newInstance().loadMSBN(folder);
		assertNotNull(msbn);
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/** Section 1: every section and its nodes, and no other section. */
	@Test
	public void sectionsWithTheirNodes() {
		TutorialPage.Table table = page.tableWithColumn(h[1]);
		Set<String> onPage = new TreeSet<String>();
		for (List<String> row : table.rows()) {
			String name = row.get(table.column(h[0]));
			onPage.add(name);
			assertEquals(table.where() + ", " + name + ": its nodes", nodes(section(name)),
					cellSet(row.get(table.column(h[1]))));
		}
		Set<String> sections = new TreeSet<String>();
		for (int i = 0; i < msbn.getNetCount(); i++) {
			sections.add(msbn.getNetAt(i).getId());
		}
		assertEquals(table.where() + ": the sections", sections, onPage);
	}

	/** Section 1: the nodes each pair of sections shares; pairs that share nothing are not listed. */
	@Test
	public void sharedNodes() {
		TutorialPage.Table table = page.tableWithColumn(h[3]);
		Set<String> onPage = new TreeSet<String>();
		for (List<String> row : table.rows()) {
			// "A and B" (or "A e B"): the pair, in alphabetical order
			String[] pair = row.get(table.column(h[2])).split(" (and|e) ");
			assertEquals(table.where() + ": a pair of sections in " + row, 2, pair.length);
			Set<String> sorted = new TreeSet<String>(Arrays.asList(pair[0].trim(), pair[1].trim()));
			onPage.add(sorted + " " + cellSet(row.get(table.column(h[3]))));
		}
		Set<String> shared = new TreeSet<String>();
		for (int i = 0; i < msbn.getNetCount(); i++) {
			for (int j = i + 1; j < msbn.getNetCount(); j++) {
				Set<String> common = nodes(msbn.getNetAt(i));
				common.retainAll(nodes(msbn.getNetAt(j)));
				if (!common.isEmpty()) {
					Set<String> sorted = new TreeSet<String>(
							Arrays.asList(msbn.getNetAt(i).getId(), msbn.getNetAt(j).getId()));
					shared.add(sorted + " " + common);
				}
			}
		}
		assertEquals(table.where() + ": the shared nodes", shared, onPage);
	}

	/**
	 * Sections 2 to 4: the probabilities in StarShip0 after compiling, after Zone8_ZoneEShips = C2 in Zone8,
	 * and after DistanceTimeslice21_DistFromOwn = OutOfRange in DistanceTimeslice21, each read once attention
	 * is back on StarShip0.
	 */
	@Test
	public void starshipAfterEachPieceOfEvidence() throws Exception {
		TutorialPage.Table table = page.tableWithColumn(h[8]);
		msbn.compile();
		SubNetwork starship = section("StarShip0");
		msbn.shiftAttention(starship);
		assertColumn(table, table.column(h[6]), starship);

		evidence("Zone8", "Zone8_ZoneEShips", "C2");
		msbn.shiftAttention(starship);
		assertColumn(table, table.column(h[7]), starship);

		evidence("DistanceTimeslice21", "DistanceTimeslice21_DistFromOwn", "OutOfRange");
		msbn.shiftAttention(starship);
		assertColumn(table, table.column(h[8]), starship);
	}

	/** Shifts attention to a section and enters a finding there, as the evidence tree and Propagate do. */
	private void evidence(String sectionName, String nodeName, String state) throws Exception {
		SubNetwork section = section(sectionName);
		msbn.shiftAttention(section);
		ProbabilisticNode node = (ProbabilisticNode) section.getNode(nodeName);
		node.addFinding(stateIndex(node, state));
		section.updateEvidences();
	}

	/** Checks P(row's node = row's state) in one section, in percent with two decimals, for every row. */
	private void assertColumn(TutorialPage.Table table, int column, SubNetwork section) {
		assertTrue(table + ": no such column", column > 0);
		int nodeColumn = table.column(h[4]), stateColumn = table.column(h[5]);
		for (List<String> row : table.rows()) {
			ProbabilisticNode n = (ProbabilisticNode) section.getNode(row.get(nodeColumn));
			assertNotNull(table.where() + ": node " + row.get(nodeColumn) + " in section " + section.getId(), n);
			double computed = n.getMarginalAt(stateIndex(n, row.get(stateColumn)));
			assertEquals(table.where() + ", column \"" + table.header().get(column) + "\", " + n.getName() + " = "
					+ row.get(stateColumn) + " (computed: " + computed + ")",
					Math.round(table.number(row, column) * 100), Math.round(computed * 10000));
		}
	}

	private SubNetwork section(String id) {
		for (int i = 0; i < msbn.getNetCount(); i++) {
			if (msbn.getNetAt(i).getId().equals(id)) {
				return msbn.getNetAt(i);
			}
		}
		throw new AssertionError("Section " + id + " in " + FOLDER + " (from " + pagePath + ")");
	}

	private static Set<String> nodes(SubNetwork section) {
		Set<String> names = new TreeSet<String>();
		for (Node node : section.getNodes()) {
			names.add(node.getName());
		}
		return names;
	}

	/** A cell listing names separated by commas, e.g. {@code Zone8_ZoneEShips, Zone8_ZoneFShips}. */
	private static Set<String> cellSet(String cell) {
		Set<String> names = new TreeSet<String>();
		for (String name : cell.split(",")) {
			if (name.trim().length() > 0) {
				names.add(name.trim());
			}
		}
		return names;
	}

	private static int stateIndex(ProbabilisticNode node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (state.equals(node.getStateAt(i))) {
				return i;
			}
		}
		throw new AssertionError("State " + state + " of node " + node.getName());
	}
}
