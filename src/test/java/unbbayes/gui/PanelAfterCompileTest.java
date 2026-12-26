package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.event.MouseEvent;

import javax.swing.JPanel;
import javax.swing.JTable;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.draw.UShape;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * Back in edit mode, the name, the description, <i>Values</i> and the table above the canvas belong to one node, also if another node
 * was clicked while the network was compiled (issue #4084). Rain (0.2, 0.8) is above Wet, and Umbrella and Comfort are a decision and
 * a utility.
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class PanelAfterCompileTest {

	private NetworkWindow window;
	private ProbabilisticNetwork net;

	@Before
	public void build() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			FlatLightLaf.setup();
			net = new ProbabilisticNetwork("Weather");
			Node rain = add(new ProbabilisticNode(), "Rain", 0.2f, 0.8f);
			Node wet = add(new ProbabilisticNode(), "Wet");
			net.addEdge(new Edge(rain, wet));
			fill(((ProbabilisticNode) wet).getProbabilityFunction(), 0.9f, 0.1f, 0.3f, 0.7f);
			Node umbrella = add(new DecisionNode(), "Umbrella");
			UtilityNode comfort = (UtilityNode) add(new UtilityNode(), "Comfort");
			net.addEdge(new Edge(umbrella, comfort));
			window = new NetworkWindow(net);
			window.setSize(1000, 700);
			window.getGraphPane().update();
		});
		EdtTestSupport.settle();
	}

	@After
	public void close() throws Throwable {
		EdtTestSupport.disposeAndSettle(window);
	}

	private Node add(Node node, String name, float... values) throws Exception {
		node.setName(name);
		node.setDescription("About " + name);
		node.setPosition(100 + 150 * net.getNodes().size(), 100);
		if (node instanceof UtilityNode) {
			((UtilityNode) node).getProbabilityFunction().addVariable(node);
		} else {
			node.appendState("yes");
			node.appendState("no");
		}
		if (node instanceof ProbabilisticNode) {
			((ProbabilisticNode) node).getProbabilityFunction().addVariable(node);
			fill(((ProbabilisticNode) node).getProbabilityFunction(), values);
		}
		net.addNode(node);
		return node;
	}

	private static void fill(PotentialTable table, float... values) {
		for (int i = 0; i < values.length; i++) {
			table.setValue(i, values[i]);
		}
	}

	private static void mouse(Component on, int x, int y) {
		for (int event : new int[] { MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED }) {
			on.dispatchEvent(new MouseEvent(on, event, System.currentTimeMillis(), 0, x, y, 1, false, MouseEvent.BUTTON1));
		}
	}

	private void click(String name) {
		UShape card = window.getGraphPane().getNodeUShape(net.getNode(name));
		mouse(card, card.getWidth() / 2, 12);
		assertSame(net.getNode(name), window.getController().getSelectedNode());
	}

	private void clickTheBackground() {
		mouse(window.getGraphPane(), 5, 400);
		assertNull(window.getController().getSelectedNode());
	}

	private void compile() {
		assertTrue(window.getController().compileNetwork());
		window.changeToPNCompilationPane();
	}

	private void assertPanelOf(String name) {
		assertSame(net.getNode(name), window.getTableOwner());
		assertEquals(name, window.getTxtName().getText());
		assertEquals("About " + name, window.getTxtDescription().getText());
		assertEquals(net.getNode(name) instanceof ProbabilisticNode, window.getNetWindowEdition().getNumbers().getValues().isVisible());
	}

	@Test
	public void anotherNodeClickedWhileCompiled() {
		click("Rain");
		compile();
		click("Wet");
		window.changeToPNEditionPane();
		assertPanelOf("Wet");
	}

	/** A click in the evidence tree selects a node without filling in its name. */
	@Test
	public void backToTheFirstNodeInTheEvidenceTree() {
		click("Rain");
		compile();
		click("Wet");
		window.getGraphPane().selectNode(net.getNode("Rain")); // as the tree does it
		window.changeToPNEditionPane();
		assertPanelOf("Rain");
	}

	@Test
	public void anotherNodeInTheEvidenceTree() {
		click("Rain");
		compile();
		window.getGraphPane().selectNode(net.getNode("Wet"));
		window.changeToPNEditionPane();
		assertPanelOf("Wet");
	}

	/** <i>Evaluate network</i> has an edit button of its own. */
	@Test
	public void backFromEvaluateNetwork() {
		click("Rain");
		compile();
		click("Wet");
		window.changeToPNEvaluationPane(new JPanel());
		window.changeToPNEditionPane();
		assertPanelOf("Wet");
	}

	/** It is the number that was typed into the wrong node before. */
	@Test
	public void whatIsTypedGoesIntoTheNodeWhoseNameIsShown() {
		click("Rain");
		compile();
		click("Wet");
		window.changeToPNEditionPane();
		JTable cells = window.getTable().getTable();
		cells.setValueAt("0.75", cells.getRowCount() - 2, cells.getColumnCount() - 1);
		assertEquals(0.2f, ((ProbabilisticNode) net.getNode("Rain")).getProbabilityFunction().getValue(0), 0);
		assertEquals(0.75f, ((ProbabilisticNode) net.getNode("Wet")).getProbabilityFunction().getValue(2), 1e-6);
	}

	@Test
	public void noNodeClickedBefore() {
		compile();
		click("Wet");
		window.changeToPNEditionPane();
		assertPanelOf("Wet");
	}

	/** Nothing is selected then, so the table from before stays, and it gets its own name back. */
	@Test
	public void theBackgroundClickedLast() {
		click("Rain");
		compile();
		click("Wet");
		clickTheBackground();
		window.changeToPNEditionPane();
		assertPanelOf("Rain");
	}

	@Test
	public void theBackgroundClickedLastAndNoTableBefore() {
		compile();
		click("Wet");
		clickTheBackground();
		window.changeToPNEditionPane();
		assertNull(window.getTableOwner());
		assertEquals("", window.getTxtName().getText());
		assertEquals("", window.getTxtDescription().getText());
	}

	@Test
	public void aDecisionAndAUtility() {
		for (String name : new String[] { "Umbrella", "Comfort" }) {
			click("Rain");
			compile();
			click(name);
			window.changeToPNEditionPane();
			assertPanelOf(name);
		}
	}

	/** The node still selected keeps its very table, with the place it was scrolled to and its marked cell. */
	@Test
	public void theSameNodeKeepsItsTable() {
		click("Wet");
		JTable cells = window.getTable().getTable();
		int divider = window.getNetWindowEdition().getCenterPanel().getDividerLocation();
		compile();
		click("Rain");
		click("Wet");
		window.changeToPNEditionPane();
		assertPanelOf("Wet");
		assertSame(cells, window.getTable().getTable());
		assertEquals(divider, window.getNetWindowEdition().getCenterPanel().getDividerLocation());
	}

	@Test
	public void undoAndRedoOfTheNodeThatIsShown() {
		GraphPane canvas = window.getGraphPane();
		canvas.setAction(GraphAction.CREATE_PROBABILISTIC_NODE);
		mouse(canvas, 300, 300);
		canvas.setAction(GraphAction.NONE);
		Node added = net.getNodes().get(net.getNodes().size() - 1);
		added.setDescription("About " + added.getName());
		click("Rain");
		compile();
		click(added.getName());
		window.changeToPNEditionPane();
		assertPanelOf(added.getName());
		canvas.undo();
		assertFalse(net.getNodes().contains(added));
		assertNull(window.getTableOwner());
		assertEquals("", window.getTxtName().getText());
		canvas.redo();
		click("Wet");
		assertPanelOf("Wet");
	}
}
