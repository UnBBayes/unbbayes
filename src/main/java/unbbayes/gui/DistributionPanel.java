package unbbayes.gui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;

import unbbayes.actions.CaseLines;
import unbbayes.actions.CaseLines.Field;
import unbbayes.actions.CaseLines.Problem;
import unbbayes.actions.CaseLines.Shape;
import unbbayes.draw.CanvasPalette;

/**
 * The fields of a node that is a number: its scale and its distribution (issue #2804, docs/design/numeric-nodes.md). It shows
 * {@link CaseLines} and tells its owner what the user changed, when they leave a field or press Enter. It knows no network and no
 * window.
 */
class DistributionPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final ResourceBundle resource = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());

	/** Hears what the user changed. */
	interface Listener {
		/** @param field what was typed in, or null for the shape or <i>Whole numbers only</i> */
		void changed(CaseLines lines, Field field);
	}

	private final transient Listener listener;
	private final Map<Field, JTextField> fields = new EnumMap<Field, JTextField>(Field.class);
	private final Map<Field, JLabel> labels = new EnumMap<Field, JLabel>(Field.class);
	private final JCheckBox whole = new JCheckBox(resource.getString("numberWhole"));
	private final JComboBox<Shape> shape = new JComboBox<Shape>(Shape.values());
	private final JLabel title = quiet("distributionTitle");
	private final JLabel sentence = quiet("distributionSentence");
	private final JLabel starting = quiet("distributionStarting");
	private transient CaseLines lines;
	private boolean following;
	private String refusal;
	private boolean filling;
	private boolean closed;

	DistributionPanel(Listener listener) {
		super(new GridBagLayout());
		this.listener = listener;
		for (Field field : Field.values()) {
			JTextField text = new JTextField(field == Field.LOWEST || field == Field.HIGHEST || field == Field.UNIT ? 6 : 8);
			text.setName(field.name());
			text.setMinimumSize(text.getPreferredSize());
			text.addActionListener(e -> commit());
			text.addFocusListener(new FocusAdapter() {
				@Override
				public void focusLost(FocusEvent e) {
					if (!e.isTemporary()) { // another program came to the front
						commit();
					}
				}
			});
			JLabel label = new JLabel();
			label.setLabelFor(text);
			fields.put(field, text);
			labels.put(field, label);
		}
		labels.get(Field.LOWEST).setText(resource.getString("numberLowest"));
		labels.get(Field.HIGHEST).setText(resource.getString("numberHighest"));
		labels.get(Field.UNIT).setText(resource.getString("numberUnit"));
		JLabel shapeLabel = new JLabel(resource.getString("distributionShape"));
		shapeLabel.setLabelFor(shape);
		shape.setName("distributionShape");
		whole.setName("numberWhole");
		shape.setRenderer(new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
				super.getListCellRendererComponent(list, resource.getString(value == Shape.UNIFORM ? "shapeUniform" : "shapeNormal"),
						index, selected, focus);
				if (index >= 0 && !isPossible((Shape) value)) {
					setEnabled(false);
					setToolTipText(resource.getString("normalNotWhole"));
				} else {
					setToolTipText(null);
				}
				return this;
			}
		});
		shape.addActionListener(e -> shapeChosen());
		whole.addActionListener(e -> {
			if (!filling) {
				commit();
				changed(lines.withWhole(whole.isSelected()), null);
			}
		});

		put(title, 0, 0, 6);
		int column = 0;
		for (Field field : new Field[] { Field.LOWEST, Field.HIGHEST, Field.UNIT }) {
			put(labels.get(field), column, 1, 1);
			put(fields.get(field), column++, 2, 1);
		}
		put(shapeLabel, column, 1, 1);
		put(shape, column++, 2, 1);
		for (Field field : new Field[] { Field.FIRST, Field.SECOND }) {
			put(labels.get(field), column, 1, 1);
			put(fields.get(field), column++, 2, 1);
		}
		JLabel empty = quiet("numberEmptyEnds");
		empty.setText(resource.getString("numberEmptyEnds"));
		JPanel scale = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
		scale.add(whole);
		put(empty, 0, 3, 3);
		put(scale, 0, 4, 3);
		put(sentence, 3, 3, 3);
		put(starting, 3, 4, 3);
		GridBagConstraints rest = new GridBagConstraints(); // everything else stays at the top and at the start
		rest.gridx = 6;
		rest.gridy = 5;
		rest.weightx = 1;
		rest.weighty = 1;
		add(new JLabel(), rest);
	}

	private static JLabel quiet(String name) {
		JLabel label = new JLabel(" ");
		label.setName(name);
		return label;
	}

	private void put(Component component, int x, int y, int width) {
		GridBagConstraints place = new GridBagConstraints();
		place.gridx = x;
		place.gridy = y;
		place.gridwidth = width;
		place.anchor = GridBagConstraints.LINE_START;
		place.insets = new Insets(y == 2 ? 1 : 3, x == 3 ? 28 : 8, 1, 4); // the scale and the distribution stand apart
		add(component, place);
	}

	private boolean isPossible(Shape value) {
		return value != Shape.NORMAL || lines == null || !lines.isWhole();
	}

	private void shapeChosen() {
		Shape chosen = (Shape) shape.getSelectedItem();
		if (filling || chosen == lines.getShape()) {
			return;
		}
		if (!isPossible(chosen)) {
			fill();
			return;
		}
		commit();
		changed(lines.withShape(chosen), null);
	}

	private void changed(CaseLines now, Field field) {
		lines = now;
		listener.changed(now, field);
	}

	/** Tells the owner about text that was typed and not applied yet, as when the field is left. */
	void commit() {
		if (closed || filling) {
			return;
		}
		for (Map.Entry<Field, JTextField> each : fields.entrySet()) {
			if (!each.getValue().getText().trim().equals(lines.getText(each.getKey()))) {
				changed(lines.with(each.getKey(), each.getValue().getText()), each.getKey());
			}
		}
	}

	/** Applies what was typed, and then nothing more: another node is shown. */
	void close() {
		commit();
		closed = true;
	}

	/**
	 * Shows these lines.
	 * @param following whether the average and the standard deviation follow the ends
	 * @param refusal why the table can't be calculated, or null
	 */
	void show(CaseLines now, boolean following, String refusal) {
		this.lines = now;
		this.following = following;
		this.refusal = refusal;
		fill();
		Map<Field, Problem> problems = lines.getProblems();
		for (Map.Entry<Field, JTextField> each : fields.entrySet()) {
			Problem problem = problems.get(each.getKey());
			boolean wrong = problem != null || each.getKey() == Field.LOWEST && problems.get(Field.HIGHEST) == Problem.ENDS_ORDER
					|| each.getKey() == Field.FIRST && problems.get(Field.SECOND) == Problem.UNIFORM_ORDER;
			each.getValue().putClientProperty("JComponent.outline", wrong ? CanvasPalette.current().warning() : null);
			each.getValue().setToolTipText(problem == null ? null : text(problem));
		}
		boolean wrong = !problems.isEmpty() || refusal != null;
		title.setText(!problems.isEmpty() ? "! " + text(problems.values().iterator().next()) : refusal != null ? "! " + refusal : kept());
		title.getAccessibleContext().setAccessibleName(title.getText().replaceFirst("^[!\u2713] ", ""));
		title.setForeground(wrong ? CanvasPalette.current().warning() : null); // null is the colour of the panel
		title.setFont(getFont().deriveFont(wrong ? Font.BOLD : Font.PLAIN));
		String[] most = lines.getTwoInThree();
		sentence.setText(most == null ? " " : GraphPane.text("distributionTwoInThree", lines.getText(Field.SECOND), most[0], most[1]));
		starting.setText(wrong ? resource.getString("distributionUnused") : following ? resource.getString("distributionStarting") : " ");
	}

	/** @return the field to correct first */
	JTextField getWrongField() {
		Map<Field, Problem> problems = lines.getProblems();
		return fields.get(problems.isEmpty() ? Field.FIRST : problems.keySet().iterator().next());
	}

	/** The colours of a mistake belong to the theme. */
	@Override
	public void updateUI() {
		super.updateUI();
		if (lines != null) {
			show(lines, following, refusal);
		}
	}

	private void fill() {
		filling = true;
		try {
			for (Map.Entry<Field, JTextField> each : fields.entrySet()) {
				if (!each.getValue().getText().equals(lines.getText(each.getKey()))) {
					each.getValue().setText(lines.getText(each.getKey()));
				}
			}
			boolean normal = lines.getShape() == Shape.NORMAL;
			labels.get(Field.FIRST).setText(resource.getString(normal ? "distributionAverage" : "distributionFrom"));
			labels.get(Field.SECOND).setText(resource.getString(normal ? "distributionDeviation" : "distributionTo"));
			labels.get(Field.SECOND).setToolTipText(normal ? resource.getString("distributionDeviationToolTip") : null);
			shape.setSelectedItem(lines.getShape());
			whole.setSelected(lines.isWhole());
			whole.setEnabled(!normal);
			whole.setToolTipText(normal ? resource.getString("normalNotWhole") : null);
		} finally {
			filling = false;
		}
	}

	private static String text(Problem problem) {
		return resource.getString("numberProblem." + problem);
	}

	/** @return that the values are kept between the ends, if there are two */
	private String kept() {
		String low = lines.getText(Field.LOWEST);
		String high = lines.getText(Field.HIGHEST);
		if (low.isEmpty() || high.isEmpty()) {
			return " ";
		}
		String unit = lines.getText(Field.UNIT);
		String end = unit.isEmpty() ? high : high + " " + unit;
		String average = lines.getMovedAverage();
		return average == null ? GraphPane.text("numberKept", low, end) : GraphPane.text("numberKeptMoved", low, end, average);
	}

	/** The fields never get narrower than what they need; a small window scrolls. */
	@Override
	public Dimension getMinimumSize() {
		return getPreferredSize();
	}
}
