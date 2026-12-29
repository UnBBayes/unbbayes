package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ResidentNode;

/** <b>Accuracy › Change…</b> in the inspector (#4151): in how many steps a number is calculated, and where a step always ends. */
class AccuracyPage extends PartPanel {

	private static final long serialVersionUID = 1L;

	private final transient ResidentNode node;
	private final transient NumberEdits numbers;
	private final transient PartHost host;
	private final transient Runnable back;
	private final NameField steps, end;
	private final Text usual, unit;
	private final JTextArea about;
	private final JPanel ends = column(), why = column();

	AccuracyPage(ResidentNode node, Words words, NodeEdits edits, PartHost host, Runnable back) {
		super(node, words);
		this.node = node;
		this.numbers = edits.getNumbers();
		this.host = host;
		this.back = back;
		setName("accuracyPage");
		add(0, back(back));
		steps = narrow(new NameField("steps", words.get("steps"), this::useSteps).commitWhenLeft());
		Text label = new Text(words.get("steps"), Font.PLAIN, -1, true);
		label.setLabelFor(steps.getField());
		add(12, label);
		usual = new Text(words.get("stepsUsual"), Font.PLAIN, 0, false);
		usual.setName("stepsUsual");
		add(2, row(steps, usual));
		about = note("stepsAbout", "");
		add(6, about);
		add(16, title(words.get("endsTitle"), null));
		add(6, ends);
		end = narrow(new NameField("newEnd", words.get("newEnd"), this::addEnd));
		unit = new Text("", Font.PLAIN, 0, false);
		JButton add = Look.button("addEnd", words.get("add"), null);
		add.addActionListener(e -> end.commit());
		add(8, row(end, unit, add));
		add(6, why);
		add(16, note("stepsOthers", words.get("stepsOthers")));
		refresh();
	}

	/** A field for a number, whose reason goes over the whole width. */
	private static NameField narrow(NameField field) {
		field.getField().setColumns(6);
		return field;
	}

	/** Parts side by side from the left; the first one is a field that keeps its reason below it. */
	private static JPanel row(JComponent... parts) {
		JPanel row = line();
		JPanel right = new JPanel(new FlowLayout(FlowLayout.LEADING, UIScale.scale(8), 0));
		right.setOpaque(false);
		for (int i = 1; i < parts.length; i++) {
			if (parts[i] instanceof Text) { // in the middle of the field's height, also when its reason is below it
				parts[i].setBorder(BorderFactory.createEmptyBorder(UIScale.scale(3), 0, 0, 0));
			}
			right.add(parts[i]);
		}
		JPanel first = new JPanel(new BorderLayout()) {

			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getPreferredSize() {
				return new Dimension(UIScale.scale(96), super.getPreferredSize().height);
			}
		};
		first.setOpaque(false);
		first.add(parts[0], BorderLayout.CENTER);
		row.add(first, BorderLayout.WEST);
		row.add(right, BorderLayout.CENTER);
		return row;
	}

	@Override
	String getTitleKey() {
		return "accuracy";
	}

	@Override
	final void refresh() {
		NodeNumber number = node.getNumber();
		if (number == null) {
			SwingUtilities.invokeLater(back); // it has states since then, for example after Undo
			return;
		}
		NumericType type = number.getType();
		boolean shares = NumberEdits.hasShares(node);
		steps.refresh(String.valueOf(number.getWantedBins()));
		steps.getField().setEnabled(!shares);
		usual.setVisible(!shares && number.getWantedBins() == NumericPart.DEFAULT_BINS);
		about.setText(shares ? words.get("stepsShares", node.getName()) : words.get("stepsAbout"));
		unit.setText(type.getUnit() == null ? "" : type.getUnit());

		Map<Double, List<ResidentNode>> needed = numbers.endsForTables(node);
		TreeSet<Double> all = new TreeSet<Double>(needed.keySet());
		all.addAll(number.getOwnEdges());
		ends.removeAll();
		why.removeAll();
		for (Double value : all) {
			List<ResidentNode> tables = needed.get(value);
			String shown = NumberEdits.withUnit(value, type, words);
			Box box = new Box(false);
			box.setName("end");
			Text text = new Text(shown, Font.BOLD, 0, false);
			box.add(text, BorderLayout.CENTER);
			if (tables == null) {
				JButton remove = Look.link("removeEnd", words.get("remove"));
				remove.getAccessibleContext().setAccessibleName(words.get("removeSpoken", shown));
				remove.addActionListener(e -> removeEnd(value));
				box.add(remove, BorderLayout.EAST);
			} else {
				String names = tables.stream().map(table -> Part.label(table, words)).collect(Collectors.joining(", "));
				Text user = new Text(words.get("endFor", names), Font.PLAIN, -1, true);
				user.setName("endFor");
				user.setToolTipText(user.getText());
				user.setPreferredSize(new Dimension(Math.min(user.getPreferredSize().width, UIScale.scale(150)),
						Look.link("removeEnd", words.get("remove")).getPreferredSize().height)); // all rows are as high as one with Remove
				box.add(user, BorderLayout.EAST);
				addTo(why, why.getComponentCount() == 0 ? 0 : 4, note("endStays", words.get("endStays", words.decimal(value), names)));
			}
			addTo(ends, ends.getComponentCount() == 0 ? 0 : 5, box);
		}
		if (all.isEmpty()) {
			addTo(ends, 0, note("endsNone", words.get("endsNone")));
		}
		revalidate();
		repaint();
	}

	private String useSteps(String typed) {
		int wanted = typed.matches("[0-9]{1,9}") ? Integer.parseInt(typed) : 0;
		NodeNumber number = node.getNumber();
		if (number == null) {
			return null; // Undo gave it states, and the field that goes away loses the focus
		}
		if (wanted < 1 || wanted > NumberEdits.MOST_STEPS && wanted != number.getWantedBins()) {
			return words.get("stepsType", NumberEdits.MOST_STEPS);
		}
		if (wanted != number.getWantedBins()) {
			change("stepSteps", new NodeNumber(number.getType(), wanted, number.getOwnEdges()), words.get("stepsNow", node.getName(), wanted));
		}
		steps.setShown(String.valueOf(node.getNumber().getWantedBins()));
		return null;
	}

	private String addEnd(String typed) {
		NodeNumber number = node.getNumber();
		if (number == null) {
			return null; // as in useSteps
		}
		String problem = numbers.problemOf(typed, number.getType().isWhole());
		if (problem != null) {
			return problem;
		}
		double value = numbers.read(typed);
		if (!NumberEdits.canEndAt(number.getType(), value)) {
			return words.get("endOutside", NumberEdits.rangeOf(number.getType(), words));
		}
		if (number.getOwnEdges().contains(value) || numbers.endsForTables(node).containsKey(value)) {
			return words.get("endThere", words.decimal(value));
		}
		List<Double> own = new ArrayList<Double>(number.getOwnEdges());
		own.add(value);
		if (change("stepEnds", new NodeNumber(number.getType(), number.getWantedBins(), own),
				words.get("endAdded", node.getName(), NumberEdits.withUnit(value, number.getType(), words)))) {
			end.setShown("");
		}
		return null;
	}

	private void removeEnd(double value) {
		NodeNumber number = node.getNumber();
		List<Double> own = new ArrayList<Double>(number.getOwnEdges());
		own.removeIf(one -> one == value);
		change("stepEnds", new NodeNumber(number.getType(), number.getWantedBins(), own),
				words.get("endRemoved", node.getName(), NumberEdits.withUnit(value, number.getType(), words)));
	}

	private boolean change(String step, NodeNumber number, String said) {
		return host.editNode(node, words.get(step, node.getName()), null, () -> numbers.change(node, number), said);
	}
}
