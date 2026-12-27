package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JCheckBox;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The nodes that likelihood evidence adds, in a real {@link NetworkWindow} (issue #3972): edit mode doesn't draw them and a saved
 * file doesn't have them, and in compiled mode they lie on free places.
 */
public class EvidenceNodesInWindowTest {

	private static final List<String> OWN = Arrays.asList("A", "B");

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private ProbabilisticNetwork net;
	private NetworkWindow window;

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		net = network();
		onEdt(() -> window = new NetworkWindow(net));
	}

	@After
	public void tearDown() throws Exception {
		if (window != null) {
			onEdt(() -> {
				window.dispose();
				return null;
			});
		}
	}

	/** A with B right below it, where the compiled cards leave little room. */
	private static ProbabilisticNetwork network() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("two");
		for (String name : OWN) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(name);
			node.setDescription(name);
			node.appendState("yes");
			node.appendState("no");
			node.getProbabilityFunction().addVariable(node);
			node.setPosition(100, name.equals("A") ? 60 : 260);
			net.addNode(node);
		}
		net.addEdge(new Edge(net.getNode("A"), net.getNode("B")));
		fill(net, "A", .3f, .7f);
		fill(net, "B", .8f, .2f, .1f, .9f);
		return net;
	}

	private static void fill(ProbabilisticNetwork net, String name, float... values) {
		PotentialTable table = ((ProbabilisticNode) net.getNode(name)).getProbabilityFunction();
		for (int i = 0; i < values.length; i++) {
			table.setValue(i, values[i]);
		}
	}

	private static <T> T onEdt(Callable<T> code) throws Exception {
		AtomicReference<T> result = new AtomicReference<T>();
		AtomicReference<Exception> failure = new AtomicReference<Exception>();
		SwingUtilities.invokeAndWait(() -> {
			try {
				result.set(code.call());
			} catch (Exception e) {
				failure.set(e);
			}
		});
		if (failure.get() != null) {
			throw failure.get();
		}
		return result.get();
	}

	private void compile() {
		assertTrue("compiles", window.getController().compileNetwork());
		window.changeToPNCompilationPane();
	}

	private void enterEvidence(String node, float... values) {
		((ProbabilisticNode) net.getNode(node)).addLikeliHood(values);
		window.getController().propagate();
	}

	private float[] answers() {
		return new float[] { ((ProbabilisticNode) net.getNode("A")).getMarginalAt(0),
				((ProbabilisticNode) net.getNode("B")).getMarginalAt(0) };
	}

	private static List<String> names(List<Node> nodes) {
		List<String> names = new ArrayList<String>();
		for (Node node : nodes) {
			names.add(node.getName());
		}
		return names;
	}

	/** The nodes on the canvas. */
	private List<UShape> cards() {
		List<UShape> cards = new ArrayList<UShape>();
		for (Component component : window.getGraphPane().getComponents()) {
			if (component instanceof UShape && !(component instanceof UShapeLine)) {
				cards.add((UShape) component);
			}
		}
		return cards;
	}

	private List<String> drawn() {
		List<Node> nodes = new ArrayList<Node>();
		for (UShape card : cards()) {
			nodes.add(card.getNode());
		}
		return names(nodes);
	}

	private void assertOnlyOwnNodes(String when) {
		assertEquals(when + ", in the network", OWN, names(net.getNodes()));
		assertEquals(when + ", on the canvas", OWN, drawn());
		assertEquals(when + ", arcs", 1, net.getEdges().size());
	}

	@Test
	public void editModeHasOnlyTheOwnNodes() throws Exception {
		onEdt(() -> {
			compile();
			enterEvidence("A", .9f, .3f);
			enterEvidence("B", .2f, .6f);
			assertEquals("compiled, with the evidence", 4, net.getNodeCount());
			window.changeToPNEditionPane();
			assertOnlyOwnNodes("in edit mode");
			return null;
		});
	}

	/** What the window's Save does ({@code MainController.saveNet}), in both modes. */
	@Test
	public void savedFilesHaveOnlyTheOwnNodes() throws Exception {
		for (String extension : new String[] { "net", "xml" }) {
			File compiled = new File(folder.getRoot(), "compiled." + extension);
			File edited = new File(folder.getRoot(), "edited." + extension);
			onEdt(() -> {
				compile();
				enterEvidence("A", .9f, .3f);
				float[] before = answers();
				window.getIO().save(compiled, window.getPersistingGraph());
				assertEquals("the open network keeps its evidence", 3, net.getNodeCount());
				window.getController().propagate();
				assertArrayEquals("and its answers", before, answers(), 1e-5f);
				window.changeToPNEditionPane();
				window.getIO().save(edited, window.getPersistingGraph());
				return null;
			});
			for (File file : new File[] { compiled, edited }) {
				ProbabilisticNetwork loaded = (ProbabilisticNetwork) window.getIO().load(file);
				assertEquals(file.getName(), OWN, names(loaded.getNodes()));
				assertEquals(file.getName(), 1, loaded.getEdges().size());
			}
		}
	}

	/** The node was chosen in compiled mode; in edit mode there is nothing left of it to delete or to bring back. */
	@Test
	public void deleteAndUndoAfterAnEvidenceNodeWasSelected() throws Exception {
		onEdt(() -> {
			compile();
			enterEvidence("A", .9f, .3f);
			Node evidenceNode = net.getNodes().get(2);
			assertTrue(evidenceNode.getName(), evidenceNode.getName().startsWith("V_A"));
			window.getGraphPane().selectNode(evidenceNode);
			window.changeToPNEditionPane();
			window.getGraphPane().deleteSelection();
			assertOnlyOwnNodes("after Delete");
			window.getGraphPane().undo();
			assertOnlyOwnNodes("after Undo");
			compile();
			enterEvidence("A", .9f, .3f);
			assertArrayEquals(new float[] { .5625f, .49375f }, answers(), 1e-5f);
			return null;
		});
	}

	/** A program, or a plug-in, takes the evidence node out of the network itself. */
	@Test
	public void evidenceNodeRemovedByHand() throws Exception {
		onEdt(() -> {
			compile();
			enterEvidence("A", .9f, .3f);
			net.removeNode(net.getNodes().get(2));
			window.changeToPNEditionPane();
			assertOnlyOwnNodes("in edit mode");
			compile();
			assertArrayEquals("no evidence", new float[] { .3f, .31f }, answers(), 1e-5f);
			enterEvidence("A", .9f, .3f);
			assertArrayEquals("new evidence", new float[] { .5625f, .49375f }, answers(), 1e-5f);
			return null;
		});
	}

	/** The algorithm places them at random, so it is tried many times. */
	@Test
	public void evidenceNodesLieOnFreePlaces() throws Exception {
		onEdt(() -> {
			for (int round = 0; round < 40; round++) {
				compile();
				enterEvidence("A", .9f, .3f);
				enterEvidence("B", .2f, .6f);
				List<UShape> cards = cards();
				assertEquals(4, cards.size());
				for (UShape one : cards) {
					for (UShape other : cards) {
						assertFalse("round " + round + ": " + one.getNode() + " " + one.getBounds() + " lies on " + other.getNode()
								+ " " + other.getBounds(), one != other && one.getBounds().intersects(other.getBounds()));
					}
				}
				for (String own : OWN) {
					assertEquals("the own nodes stay where they are", own.equals("A") ? 60 : 260, net.getNode(own).getPosition().y, 0);
				}
				// a node with a good place keeps it
				List<Object> places = new ArrayList<Object>();
				net.getNodes().forEach(node -> places.add(node.getPosition().toString()));
				window.getController().propagate();
				List<Object> later = new ArrayList<Object>();
				net.getNodes().forEach(node -> later.add(node.getPosition().toString()));
				assertEquals(places, later);
				window.changeToPNEditionPane();
			}
			return null;
		});
	}

	/** It said whether the nodes are deleted; they always are now. */
	@Test
	public void theOptionIsGone() throws Exception {
		onEdt(() -> {
			JunctionTreeOptionPanel panel = new JunctionTreeOptionPanel();
			for (Component component : panel.getComponents()) {
				assertFalse(component instanceof JCheckBox && ((JCheckBox) component).getText().contains("virtual nodes"));
			}
			assertNull(panel.getClearVirtualNodesAncestorListener());
			assertNotNull("plug-ins' panels ask for it", panel.getRemoveVirtualNodeCheckBox());
			panel.setMediator(window.getController());
			panel.commitChanges();
			panel.setMediator(null);
			return null;
		});
	}
}
