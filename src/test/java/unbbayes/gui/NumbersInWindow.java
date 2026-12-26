package unbbayes.gui;

import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.tree.DefaultMutableTreeNode;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;

import unbbayes.controller.WindowAnswer;
import unbbayes.draw.UShape;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** Builds networks with numbers, and opens them in a compiled window (#4031). */
abstract class NumbersInWindow {

	static final List<String> YES_NO = Arrays.asList("yes", "no");

	Locale before;
	ProbabilisticNetwork network = new ProbabilisticNetwork("machine");
	NetworkWindow window;

	@Before
	public void setUp() {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		before = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void close() throws Throwable {
		if (window != null) {
			EdtTestSupport.disposeAndSettle(window);
		}
		if (before != null) {
			Locale.setDefault(before);
		}
	}

	ProbabilisticNode add(String name, List<String> states, Node... parents) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setDescription(name);
		states.forEach(node::appendState);
		node.getProbabilityFunction().addVariable(node);
		node.setPosition(100 + 300 * (network.getNodeCount() % 3), 60 + 160 * network.getNodeCount());
		network.addNode(node);
		for (Node parent : parents) {
			try {
				network.addEdge(new Edge(parent, node));
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		}
		return node;
	}

	ProbabilisticNode yesNo(String name, double yes) {
		ProbabilisticNode node = add(name, YES_NO);
		PotentialTable table = node.getProbabilityFunction();
		table.setValue(0, (float) yes);
		table.setValue(1, (float) (1 - yes));
		return node;
	}

	static ParentTypes types(Node... parents) {
		Map<String, NumericType> numbers = new HashMap<String, NumericType>();
		Map<String, List<String>> states = new HashMap<String, List<String>>();
		for (Node parent : parents) {
			NumericPart part = parent instanceof ProbabilisticNode ? ((ProbabilisticNode) parent).getNumericPart() : null;
			if (part != null && part.isNumeric()) {
				numbers.put(parent.getName(), part.getType());
			} else {
				states.put(parent.getName(), YES_NO);
			}
		}
		return ParentTypes.of(numbers, states);
	}

	ProbabilisticNode number(String name, NumericType type, String text, int steps, Node... parents) {
		ProbabilisticNode node = add(name, Arrays.asList("not computed"), parents);
		node.setNumericPart(NumericPart.numeric(type, NumericParser.numeric(text, type, types(parents)),
				Collections.<Double>emptyList(), steps));
		return node;
	}

	ProbabilisticNode child(String name, String text, Node... parents) {
		ProbabilisticNode node = add(name, YES_NO, parents);
		node.setNumericPart(NumericPart.discrete(NumericParser.discrete(text, YES_NO, types(parents))));
		return node;
	}

	void open() throws Throwable {
		NumericTables.compute(network);
		EdtTestSupport.runOnEdt(() -> {
			window = new NetworkWindow(network);
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
		});
	}

	void propagate() throws Throwable {
		EdtTestSupport.runOnEdt(() -> window.getController().propagate());
	}

	WindowAnswer answer() {
		return window.getController().getSENController().getAnswer();
	}

	/** What the list of nodes says under a node. */
	List<String> rows(String name) throws Throwable {
		List<String> rows = new ArrayList<String>();
		EdtTestSupport.runOnEdt(() -> {
			DefaultMutableTreeNode root = (DefaultMutableTreeNode) window.getEvidenceTree().getModel().getRoot();
			for (int i = 0; i < root.getChildCount(); i++) {
				DefaultMutableTreeNode row = (DefaultMutableTreeNode) root.getChildAt(i);
				for (int j = 0; row.toString().equals(name) && j < row.getChildCount(); j++) {
					rows.add(row.getChildAt(j).toString());
				}
			}
		});
		return rows;
	}

	UShape card(Node node) {
		for (Component each : window.getGraphPane().getComponents()) {
			if (each instanceof UShape && ((UShape) each).getNode() == node) {
				return (UShape) each;
			}
		}
		throw new AssertionError("no card");
	}
}
