package unbbayes.controller.mebn;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.math.BigDecimal;
import java.math.MathContext;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import javax.swing.tree.TreePath;

import unbbayes.io.BaseIO;
import unbbayes.prs.Graph;
import unbbayes.actions.CaseLines;
import unbbayes.actions.NumberAnswer;
import unbbayes.controller.SENController;
import unbbayes.controller.WindowAnswer;
import unbbayes.gui.EvidenceTree;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.NumberTexts;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.AnswerPrecision;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.ssbn.NumberNetwork;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNNode;

/**
 * The answer to a question whose network has numbers, for the MEBN window (#2595). The core's cards and list of nodes show the curve, the average and
 * the sign \u2248 of a number. They take them from the {@link SENController} of their window, so such a network gets one.
 */
final class NumbersInWindow {

	/** More observed numbers than this are only counted. */
	private static final int MOST_NAMES = 5;

	private final SSBN ssbn;
	private final SENController controller;
	private final NetworkWindow window;
	/** the last text of {@link #say}, and what the status line said before it */
	private String said, before = "";

	private NumbersInWindow(SSBN ssbn, NetworkWindow window) {
		this.ssbn = ssbn;
		this.window = window;
		this.controller = new SENController((ProbabilisticNetwork) ssbn.getNetwork(), window);
		this.controller.setInferenceAlgorithm(ssbn.getAlgorithm());
	}

	/**
	 * Calculates the network without its findings, for the picture of a number before them, and then with them again.
	 * @return null for a network without a number
	 */
	static NumbersInWindow of(SSBN ssbn, NetworkWindow window) {
		if (ssbn == null || ssbn.getNumbers() == null || !(ssbn.getAlgorithm() instanceof JunctionTreeAlgorithm)) {
			return null;
		}
		NumbersInWindow numbers = new NumbersInWindow(ssbn, window);
		try {
			numbers.controller.runCompilation();
			numbers.nameStates(); // afterwards, because the scripts of the helper nodes have the old names
			ssbn.reinitializeSSBN();
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException(e); // the same calculation has just worked
		}
		numbers.nameHelpers();
		return numbers;
	}

	/** Gives the helper nodes a name that can be read, on the cards and in the list. Call it before the network is shown. */
	private void nameHelpers() {
		Map<Node, Integer> count = new IdentityHashMap<Node, Integer>();
		for (Node helper : ssbn.getNumbers().getHelperRanges().keySet()) {
			Node number = ssbn.getNumbers().getNumberOf(helper);
			int each = count.merge(number, 1, Integer::sum);
			String name = NumberNetwork.text("ByLimits", number.getName()) + (each == 1 ? "" : " (" + each + ")");
			helper.setLabel(name);
			helper.setDescription(name);
		}
	}

	/** Call it when the network is shown, because each answer has a new list of nodes. */
	void listen() {
		EvidenceTree tree = window.getEvidenceTree();
		Node[] pressed = new Node[1];
		MouseListener[] others = tree.getMouseListeners();
		for (MouseListener other : others) {
			tree.removeMouseListener(other);
		}
		tree.addMouseListener(new MouseAdapter() { // before the others, because a node with evidence can move to another row
			@Override
			public void mousePressed(MouseEvent e) {
				pressed[0] = nodeAt(tree.getPathForLocation(e.getX(), e.getY()));
			}
		});
		for (MouseListener other : others) {
			tree.addMouseListener(other);
		}
		tree.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				pressed(pressed[0], e.getClickCount());
			}
		});
	}

	/** @return the node of a row of the list, or of the row that it is in */
	private Node nodeAt(TreePath path) {
		for (TreePath at = path; at != null; at = at.getParentPath()) {
			Object row = at.getLastPathComponent();
			for (Node node : ssbn.getNetwork().getNodes()) {
				if (String.valueOf(row).equals(node.getLabel())) {
					return node;
				}
			}
		}
		return null;
	}

	/** A row of a node was pressed in the list. */
	void pressed(Node node, int clicks) {
		if (node == null) {
			return;
		}
		String changed = keepObserved(); // the list has entered the state of the row already
		if (changed != null) {
			window.getEvidenceTree().updateTree(false);
		}
		say(changed != null ? changed : clicks == 2 && ssbn.getNumbers().isNumber(node) && !ssbn.getNumbers().isObserved(node)
				? NumberNetwork.text("ObserveInModel") : reason(node));
	}

	/** Says in the status line why the answer about this node has a sign, or that its number was observed. */
	void selected(Node node) {
		say(reason(node));
	}

	private void say(String text) {
		String now = window.getStatus().getText();
		if (text != null) {
			before = now.equals(said) ? before : now;
			said = text;
			window.setStatus(text);
		} else if (now.equals(said)) {
			window.setStatus(before);
		}
	}

	private String reason(Node node) {
		NumberNetwork numbers = ssbn.getNumbers();
		if (numbers.isObserved(node)) {
			return stays((ProbabilisticNode) node);
		}
		WindowAnswer answer = controller.getAnswer();
		NumberAnswer number = answer == null ? null : answer.getNumber(node);
		if (number != null && number.getWideStep() != null) {
			return NumberNetwork.text("FarOff", step(number), numbers.getNodeOfModel(node).getResident().getName());
		}
		if (answer == null || !answer.isApproximate(node)) {
			return null;
		}
		AnswerPrecision precision = withFormulas(() -> answer.getPrecision(node));
		SSBNNode child = precision.isExact() ? null : numbers.getNodeOfModel(precision.getChild());
		SSBNNode parent = precision.isExact() ? null : numbers.getNodeOfModel(precision.getParent());
		return child == null || parent == null ? null
				: NumberNetwork.text("CloseNotExact", numbers.getNameInModel(precision.getChild()), numbers.getNameInModel(precision.getParent()), precision.getParent().getStatesSize());
	}

	/** @return the step that holds most of the answer, as the core writes it, with four digits */
	private static String step(NumberAnswer number) {
		double[] ends = new double[2];
		for (int i = 0; i < 2; i++) {
			double end = number.getWideStep()[i];
			ends[i] = Double.isInfinite(end) ? end : new BigDecimal(end).round(new MathContext(4)).doubleValue();
		}
		return NumberTexts.observed(NumericFinding.range(ends[0], ends[1]), number.getType());
	}

	private static String stays(ProbabilisticNode observed) {
		return NumberNetwork.text("ObservedNumberStays", observed.getStateAt(0));
	}

	/**
	 * Saves the network of the question. One table of it can hold what several observed numbers say, and the tables of the others nothing, so for the
	 * file each of these nodes gets a table of its own (#4212). Where that can't make the file right, the file is right only with the number entered:
	 * those nodes say so in the file, if the format keeps the explanation of a node.
	 * @return what to tell the user, or null if the file is right with any of its observed numbers
	 */
	String save(BaseIO io, File file, Graph network) throws IOException {
		Map<ProbabilisticNode, float[]> used = new IdentityHashMap<ProbabilisticNode, float[]>();
		List<ProbabilisticNode> needed = new ArrayList<ProbabilisticNode>();
		List<String> names = new ArrayList<String>();
		Map<ProbabilisticNode, String> texts = new IdentityHashMap<ProbabilisticNode, String>();
		Map<ProbabilisticNode, Integer> types = new IdentityHashMap<ProbabilisticNode, Integer>();
		try {
			Map<ProbabilisticNode, float[]> tables = ssbn.getNumbers().getOwnTables();
			Set<Node> inTables = ssbn.getNumbers().getUsedInTables();
			for (ProbabilisticNode node : ssbn.getNumbers().getObservedNumbers().keySet()) {
				float[] own = tables.get(node);
				if (own == null || inTables.contains(node)) {
					needed.add(node);
					names.add(node.getDescription() + " = " + node.getStateAt(0));
				}
				if (own != null) {
					PotentialTable table = node.getProbabilityFunction();
					used.put(node, new float[table.tableSize()]);
					for (int i = 0; i < own.length; i++) {
						used.get(node)[i] = table.getValue(i);
						table.setValue(i, own[i]);
					}
				}
			}
			if (needed.isEmpty()) {
				io.save(file, network);
				return null;
			}
			Collections.sort(names);
			String all = String.join(", ", names.subList(0, Math.min(MOST_NAMES, names.size())));
			if (names.size() > MOST_NAMES) {
				all = NumberNetwork.text("AndMore", all, names.size() - MOST_NAMES);
			}
			for (ProbabilisticNode node : needed) {
				texts.put(node, node.getExplanationDescription());
				types.put(node, node.getInformationType());
				node.setExplanationDescription(NumberNetwork.text("SavedWithObservedNumbers", all, " "));
				node.setInformationType(Node.EXPLANATION_TYPE); // a .net file keeps the text of such nodes only
			}
			io.save(file, network);
			return NumberNetwork.text("SavedWithObservedNumbers", all, "\n");
		} finally {
			texts.forEach(ProbabilisticNode::setExplanationDescription);
			types.forEach(ProbabilisticNode::setInformationType);
			used.forEach((node, cells) -> {
				for (int i = 0; i < cells.length; i++) {
					node.getProbabilityFunction().setValue(i, cells[i]);
				}
			});
		}
	}

	/** @return what to say after all evidence was taken back: the observed numbers are still there. Null if there is none */
	String whatStays() {
		for (ProbabilisticNode node : ssbn.getNumbers().getObservedNumbers().keySet()) {
			return stays(node);
		}
		return null;
	}

	boolean isAbout(Network network) {
		return ssbn.getNetwork() == network;
	}

	SENController getController() {
		return controller;
	}

	/** @param counts false if the nodes show the probabilities without any finding */
	void show(boolean counts) {
		withFormulas(() -> {
			controller.showFindings(counts);
			return null;
		});
	}

	/**
	 * The core finds out from the formulas whether an answer is exact. An observed number says something about its parents, and its formula may use their
	 * values, but in this network it is only a node with two states. So it gets a formula for the time of the work, and not for longer, because the
	 * formula doesn't belong to the table of such a node: it would be saved with the network.
	 */
	private <T> T withFormulas(Supplier<T> work) {
		Set<ProbabilisticNode> observed = ssbn.getNumbers().getObservedNumbers().keySet();
		try {
			for (ProbabilisticNode node : observed) {
				node.setNumericPart(ssbn.getNumbers().getUsedValues(node));
			}
			return work.get();
		} finally {
			for (ProbabilisticNode node : observed) {
				node.setNumericPart(null);
			}
		}
	}

	/** @return whether a number was observed. Then the network has no probability of its findings, because a number has a density */
	boolean isAnyObserved() {
		return ssbn.getNumbers().hasObservedNumber();
	}

	/**
	 * Enters the observed numbers again if somebody took one back or chose another state of it in the window. The formulas of its children have its
	 * value already, so without it the answer would be wrong.
	 * @return what to tell the user, or null if nobody did that
	 */
	String keepObserved() {
		String changed = null;
		for (Map.Entry<ProbabilisticNode, NumericType> each : ssbn.getNumbers().getObservedNumbers().entrySet()) {
			ProbabilisticNode node = each.getKey();
			if (!node.hasEvidence() || node.getEvidence() != 0 || node.isNegativeFinding() || node.hasLikelihood()) {
				node.resetLikelihood();
				node.resetEvidence();
				node.addFinding(0);
				changed = changed == null ? stays(node) : changed;
			}
		}
		return changed;
	}

	/** The states that the core and {@link NumberNetwork} gave to an observed number and to a helper node, in words. */
	private void nameStates() {
		for (Map.Entry<ProbabilisticNode, NumericType> each : ssbn.getNumbers().getObservedNumbers().entrySet()) {
			Node node = each.getKey();
			node.setStateAt(write(Double.parseDouble(node.getStateAt(0))) + unit(each.getValue()), 0);
			node.setStateAt(NumberNetwork.text("AnyOtherValue"), 1);
		}
		for (Map.Entry<Node, BinEdges> each : ssbn.getNumbers().getHelperRanges().entrySet()) {
			for (int i = 0; i < each.getKey().getStatesSize(); i++) {
				each.getKey().setStateAt(range(each.getValue(), i), i);
			}
		}
	}

	/**
	 * @return such as "30 or less", "above 20 to 30" or "above 30", without the unit, which is at the number above. For real numbers it doesn't matter to which side 30 itself belongs, because it alone
	 * has no probability, and the core doesn't keep it apart
	 */
	static String range(BinEdges edges, int range) {
		NumericType type = edges.getType();
		boolean whole = type.isWhole();
		double from = edges.getEdge(range);
		double to = whole ? edges.getEdge(range + 1) - 1 : edges.getEdge(range + 1);
		if (range == 0) {
			return NumberNetwork.text("OrLess", write(to));
		}
		if (range == edges.getBinCount() - 1) {
			return NumberNetwork.text(whole ? "OrMore" : "Above", write(from));
		}
		return whole && from == to ? write(from) : NumberNetwork.text(whole ? "FromTo" : "AboveTo", write(from), write(to));
	}

	private static String write(double value) {
		return CaseLines.write(value, Locale.getDefault());
	}

	private static String unit(NumericType type) {
		return type.getUnit() == null ? "" : " " + type.getUnit();
	}
}
