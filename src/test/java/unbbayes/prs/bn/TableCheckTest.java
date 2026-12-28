package unbbayes.prs.bn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Arrays;
import java.util.Locale;

import javax.swing.undo.UndoManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.actions.ActionException;
import unbbayes.actions.NetworkSession;
import unbbayes.io.BaseIO;
import unbbayes.io.DneIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.TableCheck.Kind;

/** Compiling refuses a table that isn't a distribution, and keeps its numbers (#4250). */
public class TableCheckTest {

	private Locale before;

	@Before
	public void english() {
		before = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void back() {
		Locale.setDefault(before);
	}

	/** Rain and Sprinkler are the parents of Wet. */
	static ProbabilisticNetwork wet(float... wet) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("wet");
		ProbabilisticNode rain = node(net, "Rain", 0.2f, 0.8f);
		ProbabilisticNode sprinkler = node(net, "Sprinkler", 0.4f, 0.6f);
		ProbabilisticNode grass = node(net, "Wet", 0.5f, 0.5f);
		net.addEdge(new Edge(rain, grass));
		net.addEdge(new Edge(sprinkler, grass));
		grass.getProbabilityFunction().setValues(wet);
		return net;
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, float yes, float no) {
		ProbabilisticNode ret = new ProbabilisticNode();
		ret.setName(name);
		ret.appendState("yes");
		ret.appendState("no");
		ret.getProbabilityFunction().addVariable(ret);
		ret.getProbabilityFunction().setValue(0, yes);
		ret.getProbabilityFunction().setValue(1, no);
		net.addNode(ret);
		return ret;
	}

	private static float[] table(ProbabilisticNetwork net, String node) {
		float[] all = ((ProbabilisticNode) net.getNode(node)).getProbabilityFunction().getValues();
		return Arrays.copyOf(all, ((ProbabilisticNode) net.getNode(node)).getProbabilityFunction().tableSize());
	}

	private static TablesRefusedException refused(ProbabilisticNetwork net) {
		float[] typed = table(net, "Wet");
		try {
			new JunctionTreeAlgorithm(net).run();
		} catch (TablesRefusedException e) {
			assertArrayEquals("the numbers stay as they were typed", typed, table(net, "Wet"), 0f);
			assertNull(net.getJunctionTree());
			return e;
		}
		fail("it was compiled");
		return null;
	}

	@Test
	public void whatRoundingIs() {
		assertNull(TableCheck.kindOf(0.333f, 0.333f, 0.333f));
		assertEquals(Kind.SUM, TableCheck.kindOf(0.33f, 0.33f, 0.33f));
		assertNull(TableCheck.kindOf(0.5f, 0.499f));
		assertEquals(Kind.SUM, TableCheck.kindOf(0.5f, 0.498f));
		float[] many = new float[100];
		Arrays.fill(many, 0.0099f);
		assertNull("0.99 is the most", TableCheck.kindOf(many));
		Arrays.fill(many, 0.0098f);
		assertEquals(Kind.SUM, TableCheck.kindOf(many));
		assertNull("float noise is a 0", TableCheck.kindOf(1f, -1.1920929E-7f));
		assertEquals(Kind.NEGATIVE, TableCheck.kindOf(1.1f, -0.1f));
		assertEquals(Kind.NOT_A_NUMBER, TableCheck.kindOf(Float.NaN, 1f));
		assertEquals(Kind.NOT_A_NUMBER, TableCheck.kindOf(Float.POSITIVE_INFINITY, 1f));
		assertEquals(Kind.ZEROS, TableCheck.kindOf(0f, 0f));
	}

	@Test
	public void theMessageNamesTheColumn() throws Exception {
		TablesRefusedException e = refused(wet(0.9f, 0.1f, 0.9f, 0.9f, 0.5f, 0.5f, 0f, 0f));
		assertEquals("Not compiled: 2 columns don't add up to 1. In the table of Wet, the column Rain = no, Sprinkler = yes adds up to 1.8.",
				e.getMessage());
		assertEquals(2, e.getColumns().size());
		assertEquals(1, e.getNodes().size());
		assertTrue(e.canBeScaled());
	}

	@Test
	public void theColumnThatOnlyTheUserCanCorrectIsNamed() throws Exception {
		TablesRefusedException e = refused(wet(0.9f, 0.9f, 1.2f, -0.2f, 0.5f, 0.5f, 0.5f, 0.5f));
		assertEquals("Not compiled: a table needs correcting. In the table of Wet, the column Rain = no, Sprinkler = yes has a negative number.",
				e.getMessage());
		assertFalse(e.canBeScaled());
	}

	@Test
	public void otherWords() throws Exception {
		ProbabilisticNetwork net = wet(0.9f, 0.1f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f);
		Node rain = net.getNode("Rain");
		rain.setLabel("It's {0} <b>rain");
		((ProbabilisticNode) rain).getProbabilityFunction().setValue(0, 0f);
		((ProbabilisticNode) rain).getProbabilityFunction().setValue(1, 0f);
		assertEquals("a name is only text", "Not compiled: a column doesn't add up to 1. The table of It's {0} <b>rain has only zeros.",
				refused(net).getMessage());
		Locale.setDefault(new Locale("pt", "BR"));
		assertEquals("Na tabela de Wet, a coluna Rain = yes, Sprinkler = yes soma 1,8.",
				refused(wet(0.9f, 0.9f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f)).getSentence("", ""));
	}

	@Test
	public void roundedColumnsAreScaled() throws Exception {
		ProbabilisticNetwork net = wet(0.9f, 0.0995f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f);
		new JunctionTreeAlgorithm(net).run();
		assertEquals(1f, table(net, "Wet")[0] + table(net, "Wet")[1], 1e-6f);
	}

	@Test
	@SuppressWarnings("deprecation")
	public void theNetworksOwnCompileGivesTheSameAnswer() throws Exception {
		try {
			wet(0.9f, 0.9f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f).compile();
			fail("it was compiled");
		} catch (Exception e) {
			assertTrue(e.getMessage(), e.getMessage().contains("the column Rain = yes, Sprinkler = yes adds up to 1.8."));
		}
		ProbabilisticNetwork rounded = wet(0.9f, 0.0995f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f);
		rounded.compile();
		assertEquals(1f, table(rounded, "Wet")[0] + table(rounded, "Wet")[1], 1e-6f);
	}

	@Test
	public void anActionRefusesTheSame() throws Exception {
		NetworkSession session = new NetworkSession(wet(0.9f, 0.9f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f), new UndoManager(), null);
		try {
			session.compile();
			fail("it was compiled");
		} catch (ActionException e) {
			assertEquals(ActionException.INVALID_TABLE, e.getCode());
		}
		assertEquals(0.9f, table(session.getNetwork(), "Wet")[1], 0f);
		new NetworkSession(wet(0.9f, 0.0995f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f), new UndoManager(), null).compile();
	}

	/** Likelihood evidence is a ratio, and its node stays in the network until the next compilation. That table isn't the user's. */
	@Test
	public void likelihoodIsNoTableOfTheUser() throws Exception {
		for (float[] ratio : new float[][] { { 3, 1 }, { 100, 50 }, { 0.75f, 0.25f } }) {
			for (int way = 0; way < 3; way++) {
				ProbabilisticNetwork net = wet(0.9f, 0.1f, 0.8f, 0.2f, 0.7f, 0.3f, 0.05f, 0.95f);
				JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
				algorithm.run();
				float before = ((TreeVariable) net.getNode("Wet")).getMarginalAt(0);
				((TreeVariable) net.getNode("Wet")).addLikeliHood(ratio.clone());
				algorithm.propagate();
				assertTrue("it has a node for the evidence", net.getNodeCount() > 3);
				if (way == 2) {
					net.compile();
				} else {
					(way == 0 ? algorithm : new JunctionTreeAlgorithm(net)).run();
					assertEquals(3, net.getNodeCount());
					assertEquals(before, ((TreeVariable) net.getNode("Wet")).getMarginalAt(0), 1e-6f);
				}
			}
		}
	}

	/** Every format keeps the numbers that were typed, also after they were refused. */
	@Test
	public void aFileKeepsThem() throws Exception {
		for (boolean compiled : new boolean[] { false, true }) {
			assertSaved(new NetIO(), ".net", compiled);
			assertSaved(new DneIO(), ".dne", compiled);
			assertSaved(new XMLBIFIO(), ".xml", compiled);
		}
	}

	private static void assertSaved(BaseIO io, String extension, boolean compiled) throws Exception {
		ProbabilisticNetwork net = wet(0.9f, 0.9f, 0.5f, 0.5f, 0.25f, 0.25f, 0.5f, 0.5f);
		if (compiled) {
			refused(net);
		}
		File file = File.createTempFile("wet", extension);
		try {
			io.save(file, net);
			String text = new String(java.nio.file.Files.readAllBytes(file.toPath()), "UTF-8").replaceAll("[\\s,()]+", " ");
			if (!".xml".equals(extension)) { // it has an element for each cell
				assertTrue(extension + "\n" + text, text.contains("0.9 0.9"));
				assertTrue(extension + "\n" + text, text.contains("0.25 0.25"));
			}
			assertArrayEquals(extension, table(net, "Wet"), table((ProbabilisticNetwork) io.load(file), "Wet"), 0f);
		} finally {
			file.delete();
		}
	}
}
