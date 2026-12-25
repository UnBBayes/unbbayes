package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.awt.Component;
import java.awt.Container;

import javax.swing.JButton;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * The window's two buttons that add and remove a state or an option, with <i>Undo</i> and <i>Redo</i>: the tables of the children keep
 * the numbers of each column that still exists (#4015). Hot (chance) and Act (decision) are each the first of two parents of a chance
 * node and of a payoff, and Night is the second.
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class StateButtonsTest {

	/** The chance of "on", or the payoff: by the three states of the first parent, for each of Night's two. */
	private static final float[] BEFORE = { 0.9f, 0.8f, 0.7f, 0.3f, 0.2f, 0.1f };
	private static final float[] ONE_LESS = { 0.9f, 0.8f, 0.3f, 0.2f };
	private static final float[] ONE_MORE = { 0.9f, 0.8f, 0.7f, 0.8f, 0.3f, 0.2f, 0.1f, 0.2f };

	private NetworkWindow window;
	private GraphPane pane;
	private ProbabilisticNetwork net;

	@Before
	public void build() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				FlatLightLaf.setup();
				net = new ProbabilisticNetwork("Buttons");
				add(new ProbabilisticNode(), "Night", "yes", "no");
				for (Node first : new Node[] { add(new ProbabilisticNode(), "Hot", "a", "b", "c"),
						add(new DecisionNode(), "Act", "a", "b", "c") }) {
					child(first, add(new ProbabilisticNode(), first.getName() + "Chance", "on", "off"));
					child(first, add(new UtilityNode(), first.getName() + "Payoff"));
				}
				window = new NetworkWindow(net);
				pane = window.getGraphPane();
				pane.update();
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void close() throws Throwable {
		EdtTestSupport.disposeAndSettle(window);
	}

	@Test
	public void aStateOfAChanceNode() {
		check("Hot");
	}

	@Test
	public void anOptionOfADecision() {
		check("Act");
	}

	private void check(String name) {
		pane.selectNode(net.getNode(name));
		pane.showCPT(net.getNode(name));
		assertColumns(name, BEFORE);

		click("Remove state");
		assertColumns(name, ONE_LESS);
		pane.undo();
		assertColumns(name, BEFORE);
		pane.redo();
		assertColumns(name, ONE_LESS);
		pane.undo();

		pane.selectNode(net.getNode(name));
		click("Add state");
		assertColumns(name, ONE_MORE);
		pane.undo();
		assertColumns(name, BEFORE);
		pane.redo();
		assertColumns(name, ONE_MORE);
	}

	private void assertColumns(String name, float[] columns) {
		PotentialTable chance = table(net.getNode(name + "Chance"));
		PotentialTable payoff = table(net.getNode(name + "Payoff"));
		assertEquals(2 * columns.length, chance.tableSize());
		assertEquals(columns.length, payoff.tableSize());
		for (int i = 0; i < columns.length; i++) {
			assertEquals("on, column " + i, columns[i], chance.getValue(2 * i), 1e-6f);
			assertEquals("off, column " + i, 1 - columns[i], chance.getValue(2 * i + 1), 1e-6f);
			assertEquals("payoff, column " + i, 100 * columns[i], payoff.getValue(i), 1e-4f);
		}
	}

	private void click(String toolTip) {
		JButton button = button(window.getNetWindowEdition(), toolTip);
		assertNotNull(toolTip, button);
		button.doClick(0);
	}

	private static JButton button(Container parent, String toolTip) {
		for (Component each : parent.getComponents()) {
			if (each instanceof JButton && toolTip.equals(((JButton) each).getToolTipText())) {
				return (JButton) each;
			}
			JButton found = each instanceof Container ? button((Container) each, toolTip) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private void child(Node first, Node child) throws Exception {
		net.addEdge(new Edge(first, child));
		net.addEdge(new Edge(net.getNode("Night"), child));
		PotentialTable table = table(child);
		for (int i = 0; i < BEFORE.length; i++) {
			if (child instanceof UtilityNode) {
				table.setValue(i, 100 * BEFORE[i]);
			} else {
				table.setValue(2 * i, BEFORE[i]);
				table.setValue(2 * i + 1, 1 - BEFORE[i]);
			}
		}
	}

	private Node add(Node node, String name, String... states) {
		node.setName(name);
		node.setPosition(100 + 150 * net.getNodes().size(), 100);
		for (String state : states) {
			node.appendState(state);
		}
		if (node instanceof IRandomVariable) {
			table(node).addVariable(node);
			if (node instanceof ProbabilisticNode) {
				table(node).setValue(0, 1);
			}
		}
		net.addNode(node);
		return node;
	}

	private static PotentialTable table(Node node) {
		return (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
	}
}
