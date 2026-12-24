package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.BaseIO;
import unbbayes.io.DneIO;
import unbbayes.io.GZIPNetIO;
import unbbayes.io.LoadWarning;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Edge;
import unbbayes.prs.LearnedFromFile;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Checks "File formats" ({@code docs/reference/file-formats.md}, #1938) and its Portuguese version: every cell of the
 * table "What each format keeps", by saving an example that has the thing, opening the saved file and comparing; and
 * the warning the page quotes.
 * <p>
 * <b>If this test fails, a reader or writer changed</b>: if a format keeps more now, correct the page.
 */
@RunWith(Parameterized.class)
public class FileFormatsReferencePageTest {

	private static final String BN = "examples/bn/";
	private static final String SSBN = "examples/mebn/CGU/FraudInPublicProcurement-SSBN.net";

	/** The rows of the table, in the page's order. */
	private enum Kept {
		STRUCTURE(BN + "net/asia.net") {
			@Override
			boolean same(ProbabilisticNetwork a, ProbabilisticNetwork b) {
				if (a.getNodeCount() != b.getNodeCount() || !arcs(a).equals(arcs(b))) {
					return false;
				}
				for (Node node : a.getNodes()) {
					Node other = b.getNode(node.getName());
					if (other == null || !states(node).equals(states(other)) || !sameTable(node, other)) {
						return false;
					}
				}
				return true;
			}
		},
		INFLUENCE_DIAGRAM(BN + "net/car_buyer.net") {
			@Override
			boolean same(ProbabilisticNetwork a, ProbabilisticNetwork b) {
				return everyNode(a, b, (n, m) -> n.getType() == m.getType()) && arcs(a).equals(arcs(b));
			}
		},
		CONTINUOUS(BN + "xml-bif/CN.xml") {
			@Override
			boolean same(ProbabilisticNetwork a, ProbabilisticNetwork b) {
				return everyNode(a, b, (n, m) -> n.getClass() == m.getClass());
			}
		},
		DESCRIPTIONS(BN + "dne/01 - ChestClinic.dne") {
			@Override
			boolean same(ProbabilisticNetwork a, ProbabilisticNetwork b) {
				boolean lineBreak = false;
				for (Node node : a.getNodes()) {
					lineBreak |= node.getDescription().indexOf('\n') >= 0;
				}
				assertTrue("the example must have a description with a line break", lineBreak);
				return everyNode(a, b, (n, m) -> n.getDescription().equals(m.getDescription()));
			}
		},
		NAMES_WITH_PARENTHESES(SSBN) {
			@Override
			boolean same(ProbabilisticNetwork a, ProbabilisticNetwork b) {
				assertTrue(a.getNodeAt(0).getName().contains("("));
				return everyNode(a, b, (n, m) -> true);
			}
		},
		NETWORK_NAME(BN + "net/oil-wildcatter.net") {
			@Override
			boolean same(ProbabilisticNetwork a, ProbabilisticNetwork b) {
				assertTrue(a.getName().contains(" "));
				return a.getName().equals(b.getName());
			}
		},
		POSITIONS(BN + "net/asia.net") {
			@Override
			boolean same(ProbabilisticNetwork a, ProbabilisticNetwork b) {
				return everyNode(a, b, (n, m) -> n.getPosition().distance(m.getPosition()) <= 1.5);
			}
		},
		COLOURS(BN + "net/asia.net") {
			@Override
			void change(ProbabilisticNetwork network) {
				network.getNodeAt(0).setColor(new Color(12, 34, 56));
			}

			@Override
			boolean same(ProbabilisticNetwork a, ProbabilisticNetwork b) {
				return everyNode(a, b, (n, m) -> n.getColor().equals(m.getColor()));
			}
		},
		NODE_SIZE(BN + "xml-bif/WetGrass_XMLBIF6.xml") {
			@Override
			boolean same(ProbabilisticNetwork a, ProbabilisticNetwork b) {
				assertEquals("the page's 101 x 60", 101, (int) a.getNode("Sprinkler").getWidth());
				return everyNode(a, b, (n, m) -> Math.abs(n.getWidth() - m.getWidth()) < 1);
			}
		},
		LEARNED_FROM_A_FILE(BN + "net/asia.net") {
			@Override
			void change(ProbabilisticNetwork network) {
				LearnedFromFile.add(network, Arrays.asList("Asia", "Smoking"));
			}

			@Override
			boolean same(ProbabilisticNetwork a, ProbabilisticNetwork b) {
				return LearnedFromFile.textOf(a).equals(LearnedFromFile.textOf(b));
			}
		};

		private final String example;

		private Kept(String example) {
			this.example = example;
		}

		/** Prepares the network, when no example has the thing. */
		void change(ProbabilisticNetwork network) {
		}

		abstract boolean same(ProbabilisticNetwork saved, ProbabilisticNetwork opened);
	}

	private interface NodeCheck {
		boolean same(Node node, Node opened);
	}

	/** @return each page, its words for yes and no, its locale and the header of the table's first column */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/reference/file-formats.md", "yes", "no", Locale.ENGLISH, "What" },
			{ "docs/pt/referencia-formatos.md", "sim", "não", new Locale("pt"), "O quê" },
		});
	}

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final String pagePath, yes, no, what;
	private final Locale locale;
	private TutorialPage page;

	public FileFormatsReferencePageTest(String pagePath, String yes, String no, Locale locale, String what) {
		this.pagePath = pagePath;
		this.yes = yes;
		this.no = no;
		this.locale = locale;
		this.what = what;
	}

	@Before
	public void readPage() throws Exception {
		page = TutorialPage.read(pagePath);
	}

	@Test
	public void pageNamesThisTest() {
		assertEquals(getClass().getName(), page.testClassName());
	}

	@Test
	public void whatEachFormatKeeps() throws Exception {
		TutorialPage.Table table = page.tableWithColumn(what);
		assertEquals(table.where(), Kept.values().length, table.rows().size());
		for (Kept kept : Kept.values()) {
			List<String> row = table.rows().get(kept.ordinal());
			for (String format : new String[] { ".net", ".xml", ".dne" }) {
				assertEquals(table.where() + ": " + row.get(0) + ", " + format, keeps(kept, format) ? yes : no,
						row.get(table.column(format)));
			}
			assertEquals(kept + ": .net.gz is the same as .net", keeps(kept, ".net"), keeps(kept, ".net.gz"));
		}
	}

	@Test
	public void theWarningThePageQuotes() throws Exception {
		BaseIO io = new NetIO();
		io.load(TutorialPage.projectFile(SSBN));
		assertEquals(1, io.getLoadWarnings().size());
		LoadWarning warning = io.getLoadWarnings().get(0);
		assertEquals(LoadWarning.NET_HIERARCHY_LABELS_REPAIRED, warning.getCode());
		String quote = null;
		for (String line : page.lines()) {
			if (line.startsWith("> ")) {
				quote = line.substring(2);
			}
		}
		String message = warning.getMessage(locale);
		assertTrue(pagePath + " quotes \"" + quote + "\"; the program says \"" + message + "\"",
				quote != null && message.startsWith(quote));
	}

	/** Saves the example, opens it again and compares. A format that refuses to save the network does not keep it. */
	private boolean keeps(Kept kept, String format) throws Exception {
		File example = TutorialPage.projectFile(kept.example);
		ProbabilisticNetwork network = load(example);
		kept.change(network);
		File saved = new File(folder.getRoot(), kept + format);
		try {
			io(format).save(saved, network);
		} catch (IllegalArgumentException refused) {
			assertEquals("only continuous nodes are refused: " + refused, Kept.CONTINUOUS, kept);
			return false;
		}
		return kept.same(network, load(saved));
	}

	private static ProbabilisticNetwork load(File file) throws Exception {
		return (ProbabilisticNetwork) io(file.getName()).load(file);
	}

	private static BaseIO io(String name) {
		return name.endsWith(".net.gz") ? new GZIPNetIO() : name.endsWith(".net") ? new NetIO()
				: name.endsWith(".xml") ? new XMLBIFIO() : new DneIO();
	}

	private static boolean everyNode(ProbabilisticNetwork a, ProbabilisticNetwork b, NodeCheck check) {
		for (Node node : a.getNodes()) {
			Node opened = b.getNode(node.getName());
			if (opened == null || !check.same(node, opened)) {
				return false;
			}
		}
		return a.getNodeCount() == b.getNodeCount();
	}

	private static List<String> arcs(ProbabilisticNetwork network) {
		List<String> arcs = new ArrayList<String>();
		for (Edge edge : network.getEdges()) {
			arcs.add(edge.getOriginNode().getName() + " -> " + edge.getDestinationNode().getName());
		}
		Collections.sort(arcs);
		return arcs;
	}

	private static List<String> states(Node node) {
		List<String> states = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			states.add(node.getStateAt(i));
		}
		return states;
	}

	/** The same numbers for the same states of the same parents, in whatever order each table lists its variables. */
	private static boolean sameTable(Node node, Node opened) {
		PotentialTable a = ((ProbabilisticNode) node).getProbabilityFunction();
		PotentialTable b = ((ProbabilisticNode) opened).getProbabilityFunction();
		if (a.tableSize() != b.tableSize()) {
			return false;
		}
		for (int i = 0; i < a.tableSize(); i++) {
			int[] inA = a.getMultidimensionalCoord(i);
			int[] inB = new int[inA.length];
			for (int v = 0; v < inA.length; v++) {
				for (int w = 0; w < inB.length; w++) {
					if (b.getVariableAt(w).getName().equals(a.getVariableAt(v).getName())) {
						inB[w] = inA[v];
					}
				}
			}
			if (Math.abs(a.getValue(i) - b.getValue(inB)) > 1e-5) {
				return false;
			}
		}
		return true;
	}
}
