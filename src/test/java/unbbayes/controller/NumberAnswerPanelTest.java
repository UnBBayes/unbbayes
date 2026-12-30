package unbbayes.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.JLabel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.junit.Test;

import unbbayes.gui.NumberAnswerPanel;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** The panel about a number, as another program uses it, to look only (#4203). It is in another package than the panel. */
public class NumberAnswerPanelTest {

	private final ProbabilisticNetwork network = new ProbabilisticNetwork("machine");

	private ProbabilisticNode node(String name, List<String> states, Node... parents) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setDescription(name);
		states.forEach(node::appendState);
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		for (Node parent : parents) {
			network.addEdge(new Edge(parent, node));
		}
		return node;
	}

	private static Component find(Container in, String name) {
		for (Component each : in.getComponents()) {
			Component found = name.equals(each.getName()) ? each : each instanceof Container ? find((Container) each, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static boolean hasQuestion(Container in) {
		return Arrays.stream(in.getComponents()).anyMatch(each -> each instanceof JRadioButton
				|| each instanceof Container && hasQuestion((Container) each));
	}

	/** More combinations than are calculated at once: the number appears when the other thread is done. */
	@Test
	public void aSlowNumberAppearsByItself() throws Exception {
		ProbabilisticNode first = number("A", "normal(0, 1)", 50);
		ProbabilisticNode second = number("B", "normal(0, 1)", 50);
		ProbabilisticNode sum = number("Sum", "normal(A + B + 10, 1)", 32, first, second);
		NumericTables.compute(network);
		new JunctionTreeAlgorithm(network).run();
		SENController controller = new SENController(network, null);
		List<Runnable> waiting = new ArrayList<Runnable>();
		controller.getAnswer().setThread(waiting::add);
		controller.getAnswer().compiled(network);

		NumberAnswerPanel[] panel = new NumberAnswerPanel[1];
		SwingUtilities.invokeAndWait(() -> {
			panel[0] = new NumberAnswerPanel(controller);
			assertTrue(panel[0].showNumber(sum));
		});
		assertNull("not calculated yet", controller.getAnswer().getNumber(sum));
		String before = sentence(panel[0]);
		waiting.forEach(Runnable::run);
		SwingUtilities.invokeAndWait(() -> { });
		String after = sentence(panel[0]);
		assertFalse(before + " / " + after, before.equals(after));
		assertTrue(after, after.contains("10"));
	}

	private static String sentence(Container panel) throws Exception {
		String[] text = new String[1];
		SwingUtilities.invokeAndWait(() -> text[0] = ((JTextComponent) find(panel, "knownSentence")).getText());
		return text[0];
	}

	private ProbabilisticNode number(String name, String text, int steps, ProbabilisticNode... parents) throws Exception {
		ProbabilisticNode node = node(name, Arrays.asList("not computed"), parents);
		Map<String, NumericType> types = new HashMap<String, NumericType>();
		for (ProbabilisticNode parent : parents) {
			types.put(parent.getName(), NumericType.REAL);
		}
		node.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric(text, NumericType.REAL,
				ParentTypes.of(types, Collections.<String, List<String>>emptyMap())), Collections.<Double>emptyList(), steps));
		return node;
	}

	@Test
	public void itShowsTheAnswerAndAsksNothing() throws Exception {
		Locale before = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
		try {
			ProbabilisticNode heat = node("Temperature", Arrays.asList("not computed"));
			heat.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric("normal(70, 10)", NumericType.REAL,
					ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.<String, List<String>>emptyMap())),
					Arrays.asList(90.0), 32));
			Map<String, NumericType> types = Collections.singletonMap("Temperature", NumericType.REAL);
			ProbabilisticNode alarm = node("Alarm", Arrays.asList("yes", "no"), heat);
			alarm.setNumericPart(NumericPart.discrete(NumericParser.discrete("case { Temperature >= 90 -> yes; else -> no }",
					Arrays.asList("yes", "no"), ParentTypes.of(types, Collections.<String, List<String>>emptyMap()))));
			NumericTables.compute(network);
			new JunctionTreeAlgorithm(network).run();
			SENController controller = new SENController(network, null);
			controller.getAnswer().setThread(Runnable::run);
			controller.getAnswer().compiled(network);

			SwingUtilities.invokeAndWait(() -> assertFalse("the controller didn't compile it",
					new NumberAnswerPanel(new SENController(network, null)).showNumber(heat)));

			SwingUtilities.invokeAndWait(() -> {
				NumberAnswerPanel panel = new NumberAnswerPanel(controller);
				assertFalse("a node with states isn't a number", panel.showNumber(alarm));
				panel.refresh(); // nothing is shown yet
				assertTrue(panel.showNumber(heat));
				assertEquals("Temperature", ((JLabel) find(panel, "knownTitle")).getText());
				assertFalse("no choice of what the user knows", hasQuestion(panel));
				assertNull(find(panel, "knownIs"));
				assertNull(find(panel, "knownFrom"));
				assertNotNull(find(panel, "knownSentence"));
				JTextField limit = (JTextField) find(panel, "knownLimit");
				limit.setText("90");
				limit.postActionEvent();
				double asNode = alarm.getMarginalAt(0);
				String shown = ((JLabel) find(panel, "knownChanceIs")).getText();
				assertEquals("as a node that asks the same", 100 * asNode, Double.parseDouble(shown.replace("%", "").trim()), 0.05);
				panel.refresh();

				// a caller may hold a node of a network that it built before
				ProbabilisticNode other = (ProbabilisticNode) heat.clone(1);
				other.setName("Temperature");
				assertFalse("a number of another network", panel.showNumber(other));
				assertEquals("Temperature", ((JLabel) find(panel, "knownTitle")).getText());
				ProbabilisticNode late = new ProbabilisticNode();
				late.setName("Late");
				late.appendState("not computed");
				late.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric("normal(0, 1)", NumericType.REAL,
						ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.<String, List<String>>emptyMap())),
						Collections.<Double>emptyList(), 8));
				network.addNode(late);
				assertFalse("its steps aren't calculated", panel.showNumber(late));

				network.removeNode(alarm);
				network.removeNode(heat);
				panel.refresh();
				assertFalse("the number is gone", find(panel, "knownTitle").getParent().getParent().isVisible());
			});
		} finally {
			Locale.setDefault(before);
		}
	}
}
