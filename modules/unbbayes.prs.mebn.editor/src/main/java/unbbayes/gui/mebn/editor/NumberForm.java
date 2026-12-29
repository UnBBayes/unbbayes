package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.mebn.editor.PartPanel.Text;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.ResidentNode;

/**
 * The part of <b>Values</b> about a number (#4151): its lowest and highest value, its unit, and whether it has only whole numbers. A field
 * counts when the user leaves it or presses Enter. Text that can't be used stays, with the reason below, while the model keeps its value.
 * A number whose type isn't in the file starts with empty fields, and takes all of them with <b>Use these</b>.
 */
class NumberForm extends JPanel {

	private static final long serialVersionUID = 1L;

	private final transient ResidentNode node;
	private final Words words;
	private final transient NumberEdits numbers;
	private final transient PartHost host;
	private final NameField lowest, highest, unit;
	private final JTextArea reason = Look.wrapped(""), missing, whyNotWhole;
	private final JCheckBox whole;
	private final JButton useThese;
	private String lowestReason, highestReason;

	NumberForm(ResidentNode node, Words words, NumberEdits numbers, PartHost host) {
		this.node = node;
		this.words = words;
		this.numbers = numbers;
		this.host = host;
		setOpaque(false);
		setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS));
		missing = PartPanel.note("numberMissing", words.get("numberMissing", node.getName()));
		lowest = new NameField("lowest", words.get("lowest"), typed -> useLimit(typed, true)).tellTo(text -> {
			lowestReason = text;
			showReason();
		}).commitWhenLeft();
		highest = new NameField("highest", words.get("highest"), typed -> useLimit(typed, false)).tellTo(text -> {
			highestReason = text;
			showReason();
		}).commitWhenLeft();
		unit = new NameField("unit", words.get("unit"), this::useUnit).commitWhenLeft();
		JPanel fields = new JPanel(new GridLayout(1, 3, UIScale.scale(8), 0)) {

			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		fields.setOpaque(false);
		fields.add(named(words.get("lowest"), lowest));
		fields.add(named(words.get("highest"), highest));
		fields.add(named(words.get("unit"), unit));
		reason.setName("limitReason");
		whole = new JCheckBox(words.get("whole"));
		whole.setName("whole");
		whole.setOpaque(false);
		whole.addActionListener(e -> useWhole());
		whyNotWhole = PartPanel.note("whyNotWhole", "");
		useThese = Look.button("useThese", words.get("useThese"), null);
		useThese.addActionListener(e -> useThese());
		PartPanel.addTo(this, 0, missing);
		PartPanel.addTo(this, 6, fields);
		PartPanel.addTo(this, 2, reason);
		PartPanel.addTo(this, 4, PartPanel.note("emptyLimit", words.get("emptyLimit")));
		PartPanel.addTo(this, 6, whole);
		PartPanel.addTo(this, 2, whyNotWhole);
		PartPanel.addTo(this, 8, useThese);
		showReason();
	}

	private static JPanel named(String name, NameField field) {
		JPanel column = new JPanel(new BorderLayout(0, UIScale.scale(2)));
		column.setOpaque(false);
		Text label = new Text(name, Font.PLAIN, -1, true);
		label.setLabelFor(field.getField());
		column.add(label, BorderLayout.NORTH);
		column.add(field, BorderLayout.CENTER);
		return column;
	}

	/** Reads the node again; what is being typed stays. */
	void refresh() {
		if (!NodeEdits.isNumber(node)) {
			return; // the page hides this part
		}
		boolean known = node.getNumber() != null;
		missing.setVisible(!known);
		useThese.setVisible(!known);
		NumericType type = known ? node.getNumber().getType() : null;
		lowest.refresh(known ? words.decimal(type.getLow()) : "");
		highest.refresh(known ? words.decimal(type.getHigh()) : "");
		unit.refresh(known && type.getUnit() != null ? type.getUnit() : "");
		if (known) {
			whole.setSelected(type.isWhole());
		}
		String why = numbers.whyNotWhole(node);
		whole.setEnabled(why == null);
		whole.getAccessibleContext().setAccessibleDescription(why);
		whyNotWhole.setText(why);
		whyNotWhole.setVisible(why != null);
	}

	private void showReason() {
		String both = lowestReason == null ? highestReason : highestReason == null ? lowestReason : lowestReason + " " + highestReason;
		reason.setText(both);
		reason.setVisible(both != null);
		reason.setForeground(CanvasPalette.current().warning());
		revalidate();
		repaint();
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (reason != null) { // null while JPanel's constructor calls this
			Look.theme(reason, Font.PLAIN, -1, false);
			reason.setForeground(CanvasPalette.current().warning());
		}
	}

	/** @return why a limit can't be used, and what stays until then; null if the node has it now, or if the user kept what was there */
	private String useLimit(String typed, boolean low) {
		boolean known = node.getNumber() != null;
		NumericType type = known ? node.getNumber().getType() : NumericType.REAL;
		String problem = typed.isEmpty() ? null : numbers.problemOf(typed, known ? type.isWhole() : whole.isSelected());
		if (!known) {
			return problem; // Use these takes it
		}
		double value = typed.isEmpty() ? low ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY : numbers.read(typed);
		NumericType wanted = null;
		if (problem == null) {
			double from = low ? value : type.getLow(), to = low ? type.getHigh() : value;
			wanted = from < to ? NumberEdits.typeOf(type.isWhole(), from, to, type.getUnit()) : null;
			problem = wanted != null ? null : words.get(from < to ? "typeNumber" : "limitsOrder");
		}
		if (problem != null) {
			double stays = low ? type.getLow() : type.getHigh();
			return words.get(Double.isInfinite(stays) ? "untilThenNone" : low ? "untilThenLowest" : "untilThenHighest", problem, words.decimal(stays));
		}
		NameField field = low ? lowest : highest, other = low ? highest : lowest;
		if (wanted.equals(type)) {
			field.setShown(words.decimal(value)); // the same number in another way, such as 5.0
			return null;
		}
		String range = NumberEdits.rangeOf(wanted, words);
		boolean closed = !Double.isInfinite(wanted.getLow()) && !Double.isInfinite(wanted.getHigh());
		String said = closed ? words.get("limitsNow", node.getName(), words.decimal(wanted.getLow()), NumberEdits.withUnit(wanted.getHigh(), wanted, words))
				: words.get("rangeNow", node.getName(), range);
		NumericType now = wanted;
		boolean changed = host.editNode(node, words.get("stepValues", node.getName()), numbers.questionBeforeChanging(node, wanted),
				() -> numbers.change(node, NumberEdits.with(node, now)), said);
		field.setShown(words.decimal(changed ? value : low ? type.getLow() : type.getHigh()));
		if (changed && other.isRefused()) {
			other.commit(); // it may fit now
		}
		return null;
	}

	private String useUnit(String typed) {
		if (node.getNumber() != null) {
			NumericType type = node.getNumber().getType().withUnit(typed);
			host.editNode(node, words.get("stepUnit", node.getName()), null, () -> numbers.change(node, NumberEdits.with(node, type)),
					typed.isEmpty() ? words.get("unitGone", node.getName()) : words.get("unitNow", node.getName(), typed));
			unit.setShown(typed);
		}
		return null;
	}

	private void useWhole() {
		if (node.getNumber() == null) {
			return; // Use these takes it
		}
		NumericType type = node.getNumber().getType();
		boolean on = whole.isSelected();
		// the whole numbers between the same limits: 0.5 to 9.5 becomes 1 to 9
		NumericType wanted = on ? NumberEdits.typeOf(true, Math.ceil(type.getLow()), Math.floor(type.getHigh()), type.getUnit())
				: NumberEdits.typeOf(false, type.getLow(), type.getHigh(), type.getUnit());
		if (wanted == null || !(wanted.getLow() < wanted.getHigh()) || !host.editNode(node, words.get("stepValues", node.getName()),
				numbers.questionBeforeChanging(node, wanted), () -> numbers.change(node, NumberEdits.with(node, wanted)),
				words.get(on ? "wholeNow" : "decimalsNow", node.getName()))) {
			refresh();
		}
	}

	/** Gives a number without a type the one that the fields say. */
	private void useThese() {
		lowest.commit();
		highest.commit();
		if (lowest.isRefused() || highest.isRefused()) {
			return;
		}
		String from = lowest.getField().getText().trim(), to = highest.getField().getText().trim();
		double low = from.isEmpty() ? Double.NEGATIVE_INFINITY : numbers.read(from), high = to.isEmpty() ? Double.POSITIVE_INFINITY : numbers.read(to);
		NumericType wanted = low < high ? NumberEdits.typeOf(whole.isSelected(), low, high, unit.getField().getText()) : null;
		if (wanted == null) {
			highest.refuse(words.get(low < high ? "typeNumber" : "limitsOrder"));
			return;
		}
		host.editNode(node, words.get("stepValues", node.getName()), numbers.questionBeforeChanging(node, wanted),
				() -> numbers.change(node, NumberEdits.with(node, wanted)), words.get("rangeNow", node.getName(), NumberEdits.rangeOf(wanted, words)));
	}
}
