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

import unbbayes.io.oobn.impl.DefaultOOBNIO;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;
import unbbayes.prs.oobn.IOOBNClass;
import unbbayes.prs.oobn.IOOBNNode;
import unbbayes.prs.oobn.IObjectOrientedBayesianNetwork;
import unbbayes.prs.oobn.compiler.impl.OOBNToSingleAgentMSBNCompiler;
import unbbayes.prs.oobn.impl.ObjectOrientedBayesianNetwork;

/**
 * Tutorial test for "Object-oriented networks" ({@code docs/tutorials/oobn.md}) and its Portuguese version
 * ({@code docs/pt/redes-orientadas-a-objetos.md}), issues #417 and #443.
 * <p>
 * It opens the same file as the page and reads four tables <em>from the page</em>: the classes with their
 * input and output nodes, the instances of the top class, the links between instances, and the probabilities
 * of the StarShip0 section before and after the evidence. Each is compared with what UnBBayes gives, doing
 * what the GUI does: compile the top class into an MSBN, compile the MSBN, shift attention to Zone8, enter
 * Zone8_ZoneEShips = C2, shift attention to StarShip0. Probabilities are checked to the two decimals of a
 * percentage the page shows.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the plug-in changed a result (fix the
 * code, or update the page and its screenshots if the new result is right), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class OOBNPageTest {

	/** The file the page opens, from the repository folder. */
	static final String FILE = "modules/unbbayes.prs.oobn/examples/oobn/StarTrek/HarmPotentialST4T3.oobn";

	/** The class the page compiles: it is made of instances of the other three. */
	static final String TOP = "HarmPotentialST4T3";

	/**
	 * @return each page with the headers of its tables: classes (class, inputs, outputs), instances
	 *         (instance, class), links (output, input) and probabilities (node, state, before, after)
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/oobn.md", new String[] { "Class", "Input nodes", "Output nodes", "Instance",
					"Of class", "Output of an instance", "Input it feeds", "Node", "State", "Before",
					"Given Zone8_ZoneEShips = C2" } },
			{ "docs/pt/redes-orientadas-a-objetos.md", new String[] { "Classe", "Nós de entrada", "Nós de saída",
					"Instância", "Da classe", "Saída de uma instância", "Entrada que ela alimenta", "Nó", "Estado",
					"Antes", "Dado Zone8_ZoneEShips = C2" } },
		});
	}

	private final String pagePath;
	private final String[] h;
	private TutorialPage page;
	private IObjectOrientedBayesianNetwork oobn;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param headers the column headers of its tables, in the order of {@link #pages()}
	 */
	public OOBNPageTest(String pagePath, String[] headers) {
		this.pagePath = pagePath;
		this.h = headers;
	}

	/** Opens the file as File &gt; Open does: the classes it names are read from the same folder. */
	@Before
	public void open() throws Exception {
		page = TutorialPage.read(pagePath);
		File file = TutorialPage.projectFile(FILE);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		oobn = (IObjectOrientedBayesianNetwork) DefaultOOBNIO
				.newInstance(ObjectOrientedBayesianNetwork.newInstance("")).load(file);
		assertNotNull(oobn);
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/** Section 1: each class with its input and output nodes; every class but the top one is listed. */
	@Test
	public void classesWithTheirInputsAndOutputs() {
		TutorialPage.Table table = page.tableWithColumn(h[1]);
		Set<String> onPage = new TreeSet<String>();
		for (List<String> row : table.rows()) {
			String name = row.get(table.column(h[0]));
			onPage.add(name);
			IOOBNClass oobnClass = oobnClass(name);
			assertEquals(table.where() + ", " + name + ": input nodes", names(oobnClass.getInputNodes()),
					cellSet(row.get(table.column(h[1]))));
			assertEquals(table.where() + ", " + name + ": output nodes", names(oobnClass.getOutputNodes()),
					cellSet(row.get(table.column(h[2]))));
		}
		Set<String> classes = new TreeSet<String>();
		for (IOOBNClass c : oobn.getOOBNClassList()) {
			classes.add(c.getClassName());
		}
		classes.remove(TOP);
		assertEquals(table.where() + ": the classes", classes, onPage);
	}

	/** Section 2: the instances of the top class, each with its class. */
	@Test
	public void instancesOfTheTopClass() {
		TutorialPage.Table table = page.tableWithColumn(h[4]);
		Set<String> onPage = new TreeSet<String>();
		for (List<String> row : table.rows()) {
			onPage.add(row.get(table.column(h[3])) + " : " + row.get(table.column(h[4])));
		}
		Set<String> instances = new TreeSet<String>();
		for (IOOBNNode node : oobnClass(TOP).getAllNodes()) {
			if (node.getType() == IOOBNNode.TYPE_INSTANCE) {
				instances.add(node.getName() + " : " + node.getParentClass().getClassName());
			}
		}
		assertEquals(table.where() + ": the instances", instances, onPage);
	}

	/** Section 2: which output of an instance feeds which input of another. */
	@Test
	public void linksBetweenInstances() {
		TutorialPage.Table table = page.tableWithColumn(h[6]);
		Set<String> onPage = new TreeSet<String>();
		for (List<String> row : table.rows()) {
			onPage.add(row.get(table.column(h[5])) + " -> " + row.get(table.column(h[6])));
		}
		Set<String> links = new TreeSet<String>();
		for (IOOBNNode node : oobnClass(TOP).getAllNodes()) {
			if (node.getType() == IOOBNNode.TYPE_INSTANCE_OUTPUT) {
				for (IOOBNNode child : node.getOOBNChildren()) {
					links.add(node.getName() + " -> " + child.getName());
				}
			}
		}
		assertEquals(table.where() + ": the links", links, onPage);
	}

	/**
	 * Sections 3 and 4: compile the top class and the MSBN, then the probabilities in StarShip0 before any
	 * evidence and after Zone8_ZoneEShips = C2 is entered in Zone8 and attention shifts back to StarShip0.
	 */
	@Test
	public void starshipBeforeAndAfterTwoEnemyShips() throws Exception {
		TutorialPage.Table table = page.tableWithColumn(h[10]);
		SingleAgentMSBN msbn = (SingleAgentMSBN) OOBNToSingleAgentMSBNCompiler.newInstance().compile(oobn,
				oobnClass(TOP));
		assertEquals(table.where() + ": one section per instance", 5, msbn.getNetCount());
		msbn.compile();
		SubNetwork starship = section(msbn, "StarShip0");
		SubNetwork zone = section(msbn, "Zone8");
		// the GUI shows a section's probabilities once attention is on it
		msbn.shiftAttention(starship);
		assertColumn(table, table.column(h[9]), starship);

		msbn.shiftAttention(zone);
		ProbabilisticNode ships = (ProbabilisticNode) zone.getNode("Zone8_ZoneEShips");
		ships.addFinding(stateIndex(ships, "C2"));
		zone.updateEvidences();
		msbn.shiftAttention(starship);
		assertColumn(table, table.column(h[10]), starship);
	}

	/** Checks P(row's node = row's state) in one section, in percent with two decimals, for every row. */
	private void assertColumn(TutorialPage.Table table, int column, SubNetwork section) {
		assertTrue(table + ": no such column", column > 0);
		int nodeColumn = table.column(h[7]), stateColumn = table.column(h[8]);
		for (List<String> row : table.rows()) {
			ProbabilisticNode n = (ProbabilisticNode) section.getNode(row.get(nodeColumn));
			assertNotNull(table.where() + ": node " + row.get(nodeColumn) + " in section " + section.getId(), n);
			double computed = n.getMarginalAt(stateIndex(n, row.get(stateColumn)));
			assertEquals(table.where() + ", column \"" + table.header().get(column) + "\", " + n.getName() + " = "
					+ row.get(stateColumn) + " (computed: " + computed + ")",
					Math.round(table.number(row, column) * 100), Math.round(computed * 10000));
		}
	}

	private IOOBNClass oobnClass(String name) {
		for (IOOBNClass c : oobn.getOOBNClassList()) {
			if (c.getClassName().equals(name)) {
				return c;
			}
		}
		throw new AssertionError("Class " + name + " in " + FILE + " (from " + pagePath + ")");
	}

	private static SubNetwork section(SingleAgentMSBN msbn, String id) {
		for (int i = 0; i < msbn.getNetCount(); i++) {
			if (msbn.getNetAt(i).getId().equals(id)) {
				return msbn.getNetAt(i);
			}
		}
		throw new AssertionError("Section " + id);
	}

	private static Set<String> names(Collection<IOOBNNode> nodes) {
		Set<String> names = new TreeSet<String>();
		for (IOOBNNode node : nodes) {
			names.add(node.getName());
		}
		return names;
	}

	/** A cell listing names separated by commas, e.g. {@code CloakMode, ZoneMDPrev}. */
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
