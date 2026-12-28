package unbbayes.gui.mebn;

import java.awt.Dimension;
import java.math.BigDecimal;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JComponent;
import javax.swing.JTextArea;
import javax.swing.UIManager;

import unbbayes.actions.CaseLines;
import unbbayes.draw.CanvasPalette;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.NumberFindings;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.util.ResourceController;

/** What the editor says about a node that is a number (#2595). The words that the core has too are the core's. */
public final class NumberWords {

	private static final ResourceBundle RESOURCE = ResourceController.newInstance().getBundle(
			unbbayes.gui.mebn.resources.Resources.class.getName());

	/** A long list shows this many, and how many more there are. */
	private static final int SHOWN = 5;

	private NumberWords() {
	}

	static String text(String key, Object... values) {
		return MessageFormat.format(RESOURCE.getString(key), values);
	}

	static String core(String key) {
		return ResourceController.RS_GUI.getString(key);
	}

	public static String write(double value) {
		return CaseLines.write(value, Locale.getDefault());
	}

	private static String unit(NumericType type) {
		return type.getUnit() == null ? "" : " " + type.getUnit();
	}

	/** @return such as <i>-50 to 150 °C</i> or <i>0 or more</i>; empty without limits */
	public static String limits(NumericType type) {
		boolean low = !Double.isInfinite(type.getLow());
		boolean high = !Double.isInfinite(type.getHigh());
		return low && high ? MessageFormat.format(core("numberFromTo"), write(type.getLow()), write(type.getHigh()) + unit(type))
				: low ? MessageFormat.format(core("numberOrMore"), write(type.getLow()) + unit(type))
				: high ? MessageFormat.format(core("numberOrLess"), write(type.getHigh()) + unit(type)) : "";
	}

	/** @return what is wrong with a number that was typed, or null */
	static String problem(String typed, boolean whole) {
		CaseLines.Problem problem = CaseLines.problemOf(typed, whole, Locale.getDefault());
		return problem == null ? null : core("numberProblem." + problem);
	}

	/** @return why this can't be a finding of the node, or null; as {@link NumberFindings#fits} decides it */
	public static String refusal(ResidentNode node, String typed) {
		NumericType type = node.getNumber() == null ? NumericType.REAL : node.getNumber().getType();
		String problem = problem(typed, type.isWhole());
		if (problem != null) {
			return problem;
		}
		double value = CaseLines.read(typed, Locale.getDefault());
		if (NumberFindings.fits(node, value)) {
			return null;
		}
		boolean both = !Double.isInfinite(type.getLow()) && !Double.isInfinite(type.getHigh());
		return both ? text("numberGoesFromTo", node.getName(), write(type.getLow()), write(type.getHigh()) + unit(type))
				: value < type.getLow() ? text("numberNoneBelow", node.getName(), write(type.getLow()) + unit(type))
				: text("numberNoneAbove", node.getName(), write(type.getHigh()) + unit(type));
	}

	/** What the user is asked before something of a node goes away. */
	static final class Question {
		final String title;
		final List<String> lines = new ArrayList<String>();
		final String change;
		final String keep;

		Question(String title, String change, String keep) {
			this.title = title;
			this.change = change;
			this.keep = keep;
		}
	}

	/** @return the lines of a question, for a dialog */
	static JComponent body(Question question) {
		JTextArea area = new JTextArea(String.join("\n", question.lines));
		area.setName("numberQuestion");
		area.setEditable(false);
		area.setFocusable(false);
		area.setOpaque(false);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setFont(UIManager.getFont("Label.font"));
		area.setSize(WIDTH, Short.MAX_VALUE); // so that its height is right for this width
		area.setPreferredSize(new Dimension(WIDTH, area.getPreferredSize().height));
		return area;
	}

	/** of the text of a question */
	private static final int WIDTH = 380;

	/** @return what to ask before the node becomes this number; null if nothing goes away */
	static Question beforeNumber(ResidentNode node, NodeNumber number) {
		List<RandomVariableFinding> findings = NumberFindings.thatDoNotFit(node, number);
		if (node.getNumber() != null) {
			if (findings.isEmpty()) {
				return null;
			}
			Question question = new Question(text("numberChangeTitle", node.getName()),
					text(findings.size() == 1 ? "numberChangeAndRemoveOne" : "numberChangeAndRemove"), text("numberKeepAsItIs"));
			question.lines.add(findings(findings, false));
			question.lines.add(text("numberNoWayBack"));
			return question;
		}
		List<StateLink> states = node.getPossibleValueLinkList();
		if (findings.isEmpty() && (states.isEmpty() || isNew(node))) {
			return null;
		}
		Question question = new Question(text("numberMakeTitle", node.getName()), text("numberMake"), text("numberKeepStates"));
		if (!states.isEmpty()) {
			List<String> names = new ArrayList<String>();
			for (StateLink state : states) {
				names.add(state.getState().getName());
			}
			question.lines.add(text(states.size() == 1 ? "numberStateGoes" : "numberStatesGo", states.size(), list(names, ", ")));
		}
		if (!findings.isEmpty()) {
			question.lines.add(findings(findings, !states.isEmpty()));
		}
		end(question, node, "numberTableStays", "numberTablesOfOthers");
		return question;
	}

	/** Whether it has only what every new node has, the states of a Boolean one, so that nothing of the user would go away. */
	private static boolean isNew(ResidentNode node) {
		List<String> states = new ArrayList<String>();
		for (StateLink link : node.getPossibleValueLinkList()) {
			states.add(link.getState().getName());
		}
		return node.getTypeOfStates() == IResidentNode.BOOLEAN_RV_STATES && states.size() == 3
				&& states.containsAll(Arrays.asList("true", "false", "absurd")) && !hasTable(node) && children(node).isEmpty();
	}

	private static boolean hasTable(ResidentNode node) {
		return node.getTableFunction() != null && !node.getTableFunction().trim().isEmpty();
	}

	/** @return the names of the nodes whose tables can use this one */
	private static List<String> children(ResidentNode node) {
		List<String> children = new ArrayList<String>();
		for (ResidentNode child : node.getResidentNodeChildList()) {
			addOnce(children, child, node);
		}
		for (InputNode input : node.getInputInstanceFromList()) {
			for (ResidentNode child : input.getResidentNodeChildList()) {
				addOnce(children, child, node);
			}
		}
		return children;
	}

	/** @return what to ask before a number gets states again */
	static Question beforeStates(ResidentNode node) {
		Question question = new Question(text("numberStatesTitle", node.getName()), text("numberGiveStates"), text("numberKeep"));
		List<RandomVariableFinding> findings = NumberFindings.thatDoNotFit(node, null);
		if (!findings.isEmpty()) {
			question.lines.add(findings(findings, false));
		}
		end(question, node, "numberTableStaysForStates", "numberTablesOfOthersForStates");
		return question;
	}

	private static void end(Question question, ResidentNode node, String table, String others) {
		if (hasTable(node)) {
			question.lines.add(text(table));
		}
		List<String> children = children(node);
		if (!children.isEmpty()) {
			question.lines.add(text(others, list(children, ", ")));
		}
		question.lines.add(text("numberNoWayBack"));
	}

	private static void addOnce(List<String> names, ResidentNode child, ResidentNode node) {
		if (child != node && !names.contains(child.getName())) {
			names.add(child.getName());
		}
	}

	private static String findings(List<RandomVariableFinding> findings, boolean too) {
		List<String> names = new ArrayList<String>();
		for (RandomVariableFinding finding : findings) {
			List<String> arguments = new ArrayList<String>();
			for (ObjectEntityInstance argument : finding.getArguments()) {
				arguments.add(argument.getName());
			}
			String value = finding.getState() instanceof NumberEntity ? write(((NumberEntity) finding.getState()).getValue())
					: String.valueOf(finding.getState().getName());
			names.add(finding.getNode().getName() + (arguments.isEmpty() ? "" : "(" + String.join(", ", arguments) + ")") + " = " + value);
		}
		return text((findings.size() == 1 ? "numberFindingGoes" : "numberFindingsGo") + (too ? "Too" : ""), findings.size(),
				list(names, "; "));
	}

	/** @return the first five, and how many more there are */
	static String list(List<String> names, String between) {
		if (names.size() <= SHOWN) {
			return String.join(between, names);
		}
		return text("numberAndMore", String.join(between, names.subList(0, SHOWN)), names.size() - SHOWN);
	}

	/** @return a number of steps that was typed, or 0 if it isn't one from 1 to {@link #MOST_STEPS} */
	static int steps(String typed) {
		if (CaseLines.problemOf(typed, true, Locale.getDefault()) != null) {
			return 0;
		}
		BigDecimal steps = new BigDecimal(CaseLines.read(typed, Locale.getDefault()));
		return steps.signum() > 0 && steps.compareTo(BigDecimal.valueOf(MOST_STEPS)) <= 0 ? steps.intValue() : 0;
	}

	static final int MOST_STEPS = 1000;

	/** Gives a line of text the core's colour for a mistake, which can be read on both themes, or its usual one. */
	public static void showAsWrong(JComponent line, boolean wrong) {
		line.setForeground(wrong ? CanvasPalette.current().warning() : UIManager.getColor("Label.foreground"));
	}
}
