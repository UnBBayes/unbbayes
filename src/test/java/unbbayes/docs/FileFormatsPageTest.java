package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tutorial test for "Open and save other formats" ({@code docs/tutorials/file-formats-tutorial.md}) and its
 * Portuguese version ({@code docs/pt/formatos-de-arquivo.md}), issues #412 and #443.
 * <p>
 * It does what the page does in the editor: open the Netica file {@code Threat_Assessment.dne} that ships in the
 * download ({@code release-examples/}), compile it, save it as XMLBIF ({@code .xml}) and as NET in GZIP
 * ({@code .net.gz}), open each saved file and compile it again. Every number of the page's table is checked: the
 * column of each format against the network opened from that format, and the column "In Netica's file" against the
 * {@code belief} line Netica wrote into the {@code .dne}. It also checks the page's other claims: the editor takes
 * these formats from the plug-ins of the {@code plugins/} folder, and it does not offer {@code .dne} for saving.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either a reader or writer changed a result (fix the
 * code, or update the page and its screenshots if the new result is right), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class FileFormatsPageTest {

	/** The Netica file the page opens: the copy in the download's {@code examples/bn/dne/} folder. */
	static final String NETWORK = "release-examples/bn/dne/Threat_Assessment.dne";

	/** The plug-ins of the download's {@code plugins/} folder and the class each one names. */
	static final String[][] PLUGINS = { { "plugins/unbbayes.io.DneIO/plugin.xml", "unbbayes.io.DneIO" },
			{ "plugins/unbbayes.io.XMLBIFIO/plugin.xml", "unbbayes.io.XMLBIFIO" },
			{ "plugins/unbbayes.io.GZIPNetIO/plugin.xml", "unbbayes.io.GZIPNetIO" } };

	/**
	 * @return each page with the headers of its table: node, state, Netica's own number, and one column per format
	 *         the network was opened from
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/file-formats-tutorial.md", "State", "In Netica's file", "Opened from .dne",
				"Opened from .xml", "Opened from .net.gz" },
			{ "docs/pt/formatos-de-arquivo.md", "Estado", "No arquivo do Netica", "Aberto do .dne",
				"Aberto do .xml", "Aberto do .net.gz" },
		});
	}

	/** Saved files, deleted after each test. */
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final String pagePath;
	private final String state, netica, fromDne, fromXml, fromGz;
	private TutorialPage page;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param state header of the column of states
	 * @param netica header of the column of the probabilities Netica saved in the file
	 * @param fromDne header of the column of the probabilities after opening the .dne and compiling
	 * @param fromXml the same, after saving as .xml and opening that file
	 * @param fromGz the same, after saving as .net.gz and opening that file
	 */
	public FileFormatsPageTest(String pagePath, String state, String netica, String fromDne, String fromXml,
			String fromGz) {
		this.pagePath = pagePath;
		this.state = state;
		this.netica = netica;
		this.fromDne = fromDne;
		this.fromXml = fromXml;
		this.fromGz = fromGz;
	}

	/** Reads the page. */
	@Before
	public void readPage() throws Exception {
		page = TutorialPage.read(pagePath);
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/** Steps 1 and 2: the probabilities after opening the Netica file and compiling. */
	@Test
	public void openedFromDne() throws Exception {
		checkColumn(compile(load(new DneIO(), TutorialPage.projectFile(NETWORK))), fromDne);
	}

	/** Steps 3 and 4: Save as... {@code Threat_Assessment.xml}, open it, compile: the same probabilities. */
	@Test
	public void openedFromXml() throws Exception {
		checkColumn(compile(roundTrip(new XMLBIFIO(), "Threat_Assessment.xml")), fromXml);
	}

	/** Step 5: the same with {@code Threat_Assessment.net.gz}. */
	@Test
	public void openedFromNetGz() throws Exception {
		checkColumn(compile(roundTrip(new GZIPNetIO(), "Threat_Assessment.net.gz")), fromGz);
	}

	/**
	 * Step 6, "the tables, states and positions came through both formats": every node of the saved files has the
	 * states, position and table of the node opened from the Netica file.
	 */
	@Test
	public void sameNodesInEveryFormat() throws Exception {
		ProbabilisticNetwork original = load(new DneIO(), TutorialPage.projectFile(NETWORK));
		for (ProbabilisticNetwork saved : new ProbabilisticNetwork[] {
				roundTrip(new XMLBIFIO(), "Threat_Assessment.xml"),
				roundTrip(new GZIPNetIO(), "Threat_Assessment.net.gz") }) {
			assertEquals(saved.getName(), original.getNodeCount(), saved.getNodeCount());
			for (int i = 0; i < original.getNodeCount(); i++) {
				ProbabilisticNode n = (ProbabilisticNode) original.getNodeAt(i);
				ProbabilisticNode m = node(saved, n.getName());
				assertEquals(n.getName(), n.getStatesSize(), m.getStatesSize());
				for (int s = 0; s < n.getStatesSize(); s++) {
					assertEquals(n.getName(), n.getStateAt(s), m.getStateAt(s));
				}
				assertEquals(n.getName() + " x", n.getPosition().getX(), m.getPosition().getX(), 0.5);
				assertEquals(n.getName() + " y", n.getPosition().getY(), m.getPosition().getY(), 0.5);
				assertEquals(n.getName(), n.getProbabilityFunction().tableSize(),
						m.getProbabilityFunction().tableSize());
				for (int c = 0; c < n.getProbabilityFunction().tableSize(); c++) {
					assertEquals(n.getName() + " cell " + c, n.getProbabilityFunction().getValue(c),
							m.getProbabilityFunction().getValue(c), 1e-6);
				}
			}
		}
	}

	/**
	 * Step 2: the column "In Netica's file" is the {@code belief} line Netica wrote for the node, the probabilities
	 * Netica computed when it saved the file.
	 */
	@Test
	public void neticaBeliefs() throws Exception {
		String text = new String(Files.readAllBytes(TutorialPage.projectFile(NETWORK).toPath()),
				Charset.forName("windows-1252"));
		ProbabilisticNetwork net = load(new DneIO(), TutorialPage.projectFile(NETWORK));
		TutorialPage.Table table = table();
		int column = table.column(netica);
		for (List<String> row : table.rows()) {
			String name = TutorialPage.Table.key(row);
			Matcher block = Pattern.compile("(?s)\\nnode " + name + " \\{.*?\\n\\tbelief = \\(([^)]*)\\)").matcher(text);
			assertTrue(NETWORK + " has a belief line for " + name, block.find());
			String[] beliefs = block.group(1).split(",");
			double belief = Double.parseDouble(beliefs[stateIndex(node(net, name), row)].trim());
			assertEquals(table.where() + ", " + name + ", " + netica + " (in the file: " + belief + ")",
					Math.round(table.number(row, column) * 100), Math.round(belief * 10000));
		}
	}

	/**
	 * "UnBBayes reads these formats with the plug-ins in its plugins folder": each plug-in names the class the test
	 * uses, and each class reads its extension.
	 */
	@Test
	public void pluginsNameTheClasses() throws Exception {
		for (String[] plugin : PLUGINS) {
			String xml = new String(Files.readAllBytes(TutorialPage.projectFile(plugin[0]).toPath()), "UTF-8");
			assertTrue(plugin[0] + " names " + plugin[1], xml.contains("value=\"" + plugin[1] + "\""));
		}
		assertTrue(new DneIO().supports(new File("x.dne"), true));
		assertTrue(new XMLBIFIO().supports(new File("x.xml"), true));
		assertTrue(new GZIPNetIO().supports(new File("x.net.gz"), true));
	}

	/**
	 * "The editor opens .dne but does not save it": the Netica reader says it cannot save, so Save as with a
	 * {@code .dne} name ends in the error the page shows. If this fails, the editor saves .dne now: update the page.
	 */
	@Test
	public void editorDoesNotSaveDne() {
		assertFalse(new DneIO().supports(new File("Threat_Assessment_copy.dne"), false));
		assertTrue(new XMLBIFIO().supports(new File("Threat_Assessment.xml"), false));
		assertTrue(new GZIPNetIO().supports(new File("Threat_Assessment.net.gz"), false));
	}

	/** Opens the Netica file, saves it with a writer, and opens the saved file with the same class. */
	private ProbabilisticNetwork roundTrip(BaseIO io, String name) throws Exception {
		ProbabilisticNetwork net = load(new DneIO(), TutorialPage.projectFile(NETWORK));
		File saved = new File(folder.getRoot(), name);
		io.save(saved, net);
		assertTrue("Saved " + saved, saved.isFile());
		return load(io, saved);
	}

	private static ProbabilisticNetwork load(BaseIO io, File file) throws Exception {
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		ProbabilisticNetwork net = (ProbabilisticNetwork) io.load(file);
		assertNotNull(file.getName(), net);
		return net;
	}

	private static ProbabilisticNetwork compile(ProbabilisticNetwork net) {
		new JunctionTreeAlgorithm(net).run();
		return net;
	}

	/** @return the page's table of probabilities, the one with the column of the network opened from .dne */
	private TutorialPage.Table table() {
		TutorialPage.Table table = page.tableWithColumn(fromDne);
		assertTrue(table + ": no rows", table.rows().size() > 0);
		return table;
	}

	/** Checks P(node = state) for every row of a column, to the page's two decimals of a percentage. */
	private void checkColumn(ProbabilisticNetwork net, String header) {
		TutorialPage.Table table = table();
		int column = table.column(header);
		assertTrue(table.where() + ": a column " + header, column >= 0);
		for (List<String> row : table.rows()) {
			ProbabilisticNode n = node(net, TutorialPage.Table.key(row));
			double computed = n.getMarginalAt(stateIndex(n, row));
			assertEquals(table.where() + ", " + n.getName() + ", " + header + " (computed: " + computed + ")",
					Math.round(table.number(row, column) * 100), Math.round(computed * 10000));
		}
	}

	/** @return the index of the state named in the row's state column */
	private int stateIndex(ProbabilisticNode node, List<String> row) {
		TutorialPage.Table table = table();
		String name = row.get(table.column(state)).trim();
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (name.equals(node.getStateAt(i))) {
				return i;
			}
		}
		throw new AssertionError(table.where() + ": node " + node.getName() + " has no state " + name);
	}

	private ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode n = (ProbabilisticNode) net.getNode(name);
		assertNotNull("Node " + name + " of " + NETWORK + " (from " + pagePath + ")", n);
		return n;
	}
}
