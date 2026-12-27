package unbbayes.gui.mebn;

import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import unbbayes.actions.CaseLines;
import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ResidentNode;

/** Makes a resident node a number, or changes its limits, unit and steps (#2595). Nothing changes in the model until the button is pressed. */
final class NumberForm extends JPanel {

	private static final long serialVersionUID = 1L;

	private final transient ResidentNode node;
	private final transient ModelController controller;
	private final transient Predicate<NumberWords.Question> ask;
	private final Runnable changed;
	private final Runnable higher;

	private final JTextField lowest = field("numberLowest");
	private final JTextField highest = field("numberHighest");
	private final JTextField unit = field("numberUnit");
	private final JTextField steps = field("numberSteps");
	private final JCheckBox whole = new JCheckBox(NumberWords.core("numberWhole"));
	private final JButton button = new JButton();
	private final JTextArea says = message("numberSays");
	/** what the fields have for the number that the node is now */
	private String shown;

	/**
	 * @param ask answers whether the user wants the change
	 * @param changed is run after the node has changed
	 * @param higher is run when the form has got a line more
	 */
	NumberForm(ResidentNode node, ModelController controller, Predicate<NumberWords.Question> ask, Runnable changed,
			Runnable higher) {
		super(new GridBagLayout());
		this.node = node;
		this.controller = controller;
		this.ask = ask;
		this.changed = changed;
		this.higher = higher;
		whole.setName("numberWhole");
		button.setName("numberButton");
		addRow(0, lowest, NumberWords.core("numberLowest"), highest, NumberWords.core("numberHighest"));
		addRow(2, unit, NumberWords.core("numberUnit"), steps, NumberWords.text("numberSteps"));
		add(whole, wide(4));
		add(says, wide(5));
		add(button, wide(6));
		lowest.setToolTipText(NumberWords.core("numberEmptyEnds"));
		highest.setToolTipText(NumberWords.core("numberEmptyEnds"));
		for (JTextField each : new JTextField[] {lowest, highest, unit, steps}) {
			each.addActionListener(e -> button.doClick());
			each.getDocument().addDocumentListener(new DocumentListener() {
				@Override
				public void insertUpdate(DocumentEvent e) {
					edited();
				}

				@Override
				public void removeUpdate(DocumentEvent e) {
					edited();
				}

				@Override
				public void changedUpdate(DocumentEvent e) {
					edited();
				}
			});
		}
		whole.addActionListener(e -> edited());
		button.addActionListener(e -> apply());
		showNumber();
	}

	private static JTextField field(String name) {
		JTextField field = new JTextField(5);
		field.setName(name);
		return field;
	}

	/** A line that is as wide as there is room for, in the colour for errors. */
	static JTextArea message(String name) {
		JTextArea area = new JTextArea();
		area.setName(name);
		area.setEditable(false);
		area.setFocusable(false);
		area.setOpaque(false);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setBorder(null);
		area.setFont(UIManager.getFont("Label.font"));
		java.awt.Color error = UIManager.getColor("Actions.Red");
		area.setForeground(error == null ? java.awt.Color.RED.darker() : error);
		area.setVisible(false);
		return area;
	}

	static void say(JTextArea area, String text) {
		area.setText(text == null ? "" : text);
		area.setVisible(text != null);
	}

	/** Gives a field the red outline of the theme, or takes it away. */
	static void mark(JComponent field, boolean wrong) {
		field.putClientProperty("JComponent.outline", wrong ? "error" : null);
		field.repaint();
	}

	private static GridBagConstraints at(int column, int row) {
		return new GridBagConstraints(column, row, 1, 1, 1, 0, GridBagConstraints.LINE_START, GridBagConstraints.HORIZONTAL, new Insets(1, 3, 1, 3), 0, 0);
	}

	private static GridBagConstraints wide(int row) {
		GridBagConstraints all = at(0, row);
		all.gridwidth = 2;
		return all;
	}

	private void addRow(int row, JTextField first, String firstName, JTextField second, String secondName) {
		add(label(first, firstName), at(0, row));
		add(label(second, secondName), at(1, row));
		add(first, at(0, row + 1));
		add(second, at(1, row + 1));
	}

	private static JLabel label(JTextField field, String text) {
		JLabel label = new JLabel(text);
		label.setLabelFor(field);
		return label;
	}

	/** Shows what the node is now; for one with states, what a new number starts with in the core. */
	void showNumber() {
		NodeNumber number = node.getNumber();
		NumericType type = number == null ? NumericType.real(0, 100) : number.getType();
		lowest.setText(Double.isInfinite(type.getLow()) ? "" : NumberWords.write(type.getLow()));
		highest.setText(Double.isInfinite(type.getHigh()) ? "" : NumberWords.write(type.getHigh()));
		unit.setText(type.getUnit() == null ? "" : type.getUnit());
		steps.setText(String.valueOf(number == null ? NumericPart.DEFAULT_BINS : number.getWantedBins()));
		whole.setSelected(type.isWhole());
		shown = content();
		button.setText(NumberWords.text(number == null ? "numberMake" : "numberChange"));
		edited();
	}

	private String content() {
		return String.join("\n", lowest.getText().trim(), highest.getText().trim(), unit.getText().trim(), steps.getText().trim(),
				String.valueOf(whole.isSelected()));
	}

	private void edited() {
		say(says, null);
		for (JTextField each : new JTextField[] {lowest, highest, steps}) {
			mark(each, false);
		}
		button.setEnabled(node.getNumber() == null || !content().equals(shown));
		revalidate();
	}

	private void refuse(JTextField field, String why) {
		mark(field, true);
		say(says, why);
		field.requestFocusInWindow();
		says.setSize(says.getWidth() > 0 ? says.getWidth() : getWidth(), Short.MAX_VALUE); // for the height of its lines
		revalidate();
		higher.run();
	}

	/** @return false if the field has something that isn't a number; empty is no limit */
	private boolean isLimit(JTextField field) {
		String problem = field.getText().trim().isEmpty() ? null : NumberWords.problem(field.getText(), whole.isSelected());
		if (problem != null) {
			refuse(field, problem);
		}
		return problem == null;
	}

	private static double read(JTextField field, double none) {
		return field.getText().trim().isEmpty() ? none : CaseLines.read(field.getText(), Locale.getDefault());
	}

	private void apply() {
		if (!isLimit(lowest) || !isLimit(highest)) {
			return;
		}
		double low = read(lowest, Double.NEGATIVE_INFINITY);
		double high = read(highest, Double.POSITIVE_INFINITY);
		if (low >= high) {
			refuse(highest, NumberWords.core("numberProblem.ENDS_ORDER"));
			return;
		}
		int wanted = NumberWords.steps(steps.getText());
		if (wanted == 0) {
			refuse(steps, NumberWords.text("numberStepsProblem", NumberWords.MOST_STEPS));
			return;
		}
		NodeNumber number;
		try {
			NumericType type = whole.isSelected() ? NumericType.whole(low, high) : NumericType.real(low, high);
			number = new NodeNumber(type.withUnit(unit.getText().trim().isEmpty() ? null : unit.getText().trim()), wanted, ownEdges(type));
		} catch (NumericModelException e) { // not one that a field can have
			refuse(highest, e.getMessage());
			return;
		}
		if (number.equals(node.getNumber())) { // typed in another way
			showNumber();
			return;
		}
		NumberWords.Question question = NumberWords.beforeNumber(node, number);
		if (question != null && !ask.test(question)) {
			return;
		}
		controller.makeNumber(node, number);
		showNumber();
		changed.run();
	}

	/** The ends of steps that the author asked for in the file stay, if the number can still have them. */
	private List<Double> ownEdges(NumericType type) {
		List<Double> out = new ArrayList<Double>();
		for (double edge : node.getNumber() == null ? new ArrayList<Double>() : node.getNumber().getOwnEdges()) {
			if (edge > type.getLow() && edge < type.getHigh() && (!type.isWhole() || edge == Math.rint(edge))) {
				out.add(edge);
			}
		}
		return out;
	}

	/** A small curve, for the button that shows this form. */
	static final class CurveIcon implements Icon {

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(unbbayes.gui.mebn.auxiliary.MebnToolkit.themeColor("Component.accentColor", "Label.foreground"));
			g2.setStroke(new java.awt.BasicStroke(1.75f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
			Path2D curve = new Path2D.Double();
			curve.moveTo(x + 1, y + 13);
			curve.curveTo(x + 6, y + 13, x + 5, y + 3, x + 8, y + 3);
			curve.curveTo(x + 11, y + 3, x + 10, y + 13, x + 15, y + 13);
			g2.draw(curve);
			g2.dispose();
		}

		@Override
		public int getIconWidth() {
			return 16;
		}

		@Override
		public int getIconHeight() {
			return 16;
		}
	}
}
