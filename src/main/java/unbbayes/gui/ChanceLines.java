package unbbayes.gui;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.Border;


import unbbayes.actions.CaseLines;
import unbbayes.actions.CaseLines.Field;
import unbbayes.actions.CaseLines.Mistake;
import unbbayes.actions.CaseLines.Parent;
import unbbayes.actions.CaseLines.Use;

/**
 * The lines of a node with states below a number (issue #2804, docs/design/numeric-nodes.md): one for each step between two limits,
 * with the chance of each state. With other nodes above, the steps of one case stand together under its conditions. It belongs to
 * {@link DistributionPanel}, which has the title, the links and the picture.
 */
class ChanceLines extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What the panel does for the lines. */
	interface Owner {
		/** Applies what is typed. */
		void commit();

		void changed(CaseLines lines, Field field);

		/** The user has typed another name for a state. */
		void renamed(int state, String name);

		/** The user is in another line now. */
		void entered(Component part);

		/** Opens the conditions of the case of this line, under the button. */
		void openEditor(int line, JComponent opener);
	}

	/** The parts of one line. Those of a case are only shown in its first line. */
	private static final class Row {
		final JLabel handle = new JLabel(new DistributionPanel.HandleIcon());
		final JButton when = new DistributionPanel.WhenButton();
		final JLabel otherwise = new JLabel(DistributionPanel.word("distributionOtherwise"));
		final JButton removeCase = DistributionPanel.cross("removeCase", "limitsRemoveCase");
		final JLabel before = new JLabel();
		final JTextField limit;
		final JLabel after = new JLabel();
		final List<JTextField> chances = new ArrayList<JTextField>();
		final JButton removeLimit = DistributionPanel.cross("removeLimit", "limitsRemove");
		final JLabel used = new JLabel();

		Row(JTextField limit) {
			this.limit = limit;
		}
	}

	private static final int COLUMNS = 6;

	private final JLabel usedHeader = new JLabel();
	private final transient Owner owner;
	private final transient List<Row> rows = new ArrayList<Row>();
	private final transient List<JTextField> states = new ArrayList<JTextField>();
	private transient CaseLines lines;
	/** what the rows were built for */
	private String built = "";
	private boolean filling;
	/** the first line of the case where a dragged one would go, or -1 */
	private int target = -1;
	private int current = -1;

	ChanceLines(Owner owner) {
		super(new GridBagLayout());
		this.owner = owner;
		usedHeader.setName("usedHeader");
	}

	/** @return the line that the user is in or was in last, or -1 */
	int getCurrent() {
		return current;
	}

	/** Shows these lines. The fields stay while the lines have the same parts, with the focus. */
	void show(CaseLines now) {
		lines = now;
		current = Math.min(current, lines.getLineCount() - 1);
		StringBuilder parts = new StringBuilder().append(lines.getOwnStates().size()).append(lines.getLimited() != null);
		for (int i = 0; i < lines.getLineCount(); i++) {
			parts.append(lines.getCaseStart(i)).append(lines.getStepEnd(i) == null ? ' ' : ',');
		}
		if (!built.equals(parts.toString())) {
			built = parts.toString();
			build();
		}
		fill();
	}

	private boolean hasCases() {
		return lines.getCaseStart(lines.getLineCount() - 1) > 0;
	}

	private void build() {
		removeAll();
		rows.clear();
		states.clear();
		boolean cases = hasCases();
		if (cases) {
			put(new JLabel(DistributionPanel.word("distributionWhen")), 1, 0, 4);
			put(usedHeader, 100, 0, 12);
		}
		if (lines.getLimited() != null) {
			JLabel number = new JLabel();
			number.setName("limited");
			put(number, 3, 0, 8);
		}
		for (int state = 0; state < lines.getOwnStates().size(); state++) {
			states.add(stateName(state));
			put(states.get(state), 4 + state, 0, 8);
		}
		for (int i = 0; i < lines.getLineCount(); i++) {
			Row row = row(i);
			rows.add(row);
			boolean start = lines.getCaseStart(i) == i;
			if (start && lines.getCaseEnd(i) < lines.getLineCount() - 1) {
				put(row.handle, 0, i + 1, 4);
				put(row.when, 1, i + 1, 4);
				put(row.removeCase, 2, i + 1, 0);
			} else if (start && cases) {
				put(row.otherwise, 1, i + 1, 6);
			}
			if (lines.getLimited() != null) {
				JPanel step = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
				step.add(row.before);
				if (lines.getStepEnd(i) != null) {
					step.add(row.limit);
					step.add(row.after);
					put(row.removeLimit, 99, i + 1, 2);
				}
				put(step, 3, i + 1, 8);
			}
			for (int state = 0; state < row.chances.size(); state++) {
				put(row.chances.get(state), 4 + state, i + 1, 8);
			}
			if (start && cases) {
				put(row.used, 100, i + 1, 12);
			}
		}
		revalidate();
		repaint();
	}

	private void put(JComponent part, int x, int y, int before) {
		GridBagConstraints place = new GridBagConstraints();
		place.gridx = x;
		place.gridy = y;
		place.anchor = GridBagConstraints.LINE_START;
		place.fill = part instanceof JButton && x == 1 ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
		place.insets = new Insets(2, before, 1, 4);
		add(part, place);
	}

	/** The name of a state looks like a heading, and can be typed over as in the first column of a table. */
	private JTextField stateName(int state) {
		JTextField name = field("stateName" + state, new HeadingField());
		name.setToolTipText(DistributionPanel.word("limitsStateToolTip"));
		return name;
	}

	/** It looks like a field only under the mouse and with the focus, in the same space. */
	private static final class HeadingField extends JTextField {
		private static final long serialVersionUID = 1L;
		private boolean isUnderMouse;

		HeadingField() {
			super(COLUMNS);
			addMouseListener(new MouseAdapter() {
				@Override
				public void mouseEntered(MouseEvent e) {
					isUnderMouse = true;
					dress();
				}

				@Override
				public void mouseExited(MouseEvent e) {
					isUnderMouse = false;
					dress();
				}
			});
			addFocusListener(new FocusAdapter() {
				@Override
				public void focusGained(FocusEvent e) {
					dress(true);
				}

				@Override
				public void focusLost(FocusEvent e) {
					dress(false);
				}
			});
			dress();
		}

		private void dress() {
			dress(isFocusOwner());
		}

		private void dress(boolean focused) {
			Border full = UIManager.getBorder("TextField.border");
			Insets space = full.getBorderInsets(this);
			setBorder(focused || isUnderMouse ? full : BorderFactory.createEmptyBorder(space.top, space.left, space.bottom, space.right));
			setOpaque(focused || isUnderMouse);
		}

		@Override
		public void updateUI() {
			super.updateUI();
			dress(); // the border has the colours of the theme
		}
	}

	private JTextField field(String name, JTextField field) {
		field.setName(name);
		field.setMinimumSize(field.getPreferredSize());
		field.addActionListener(e -> owner.commit());
		field.addFocusListener(new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				if (!e.isTemporary()) {
					field.selectAll(); // a number is mostly typed anew
				}
			}

			@Override
			public void focusLost(FocusEvent e) {
				if (!e.isTemporary()) { // another program came to the front
					owner.commit();
				}
			}
		});
		return field;
	}

	private Row row(int line) {
		Row row = new Row(field("limit" + line, new JTextField(COLUMNS)));
		for (int state = 0; state < lines.getOwnStates().size(); state++) {
			row.chances.add(field("chance" + line + "." + state, new JTextField(COLUMNS)));
		}
		row.handle.setName("caseHandle" + line);
		row.handle.setToolTipText(DistributionPanel.word("distributionMoveToolTip"));
		row.handle.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
		MouseAdapter drag = new MouseAdapter() {
			@Override
			public void mouseDragged(MouseEvent e) {
				target = target(e, line);
				repaint();
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				target = -1;
				repaint();
				moveTo(line, target(e, line));
			}
		};
		row.handle.addMouseListener(drag);
		row.handle.addMouseMotionListener(drag);
		row.when.setName("caseWhen" + line);
		row.when.addActionListener(e -> owner.openEditor(line, row.when));
		row.removeCase.setName("removeCase" + line);
		row.removeCase.addActionListener(e -> {
			owner.commit();
			owner.changed(lines.withoutCase(line), null);
			focusChance(Math.min(line, rows.size() - 1));
		});
		row.removeLimit.setName("removeLimit" + line);
		row.removeLimit.addActionListener(e -> {
			owner.commit();
			owner.changed(lines.withoutLimit(line), null);
			focusChance(Math.min(line, rows.size() - 1));
		});
		row.used.setName("caseUsed" + line);
		FocusAdapter focus = new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				current = line;
				owner.entered(e.getComponent());
			}
		};
		row.chances.forEach(each -> each.addFocusListener(focus));
		for (JComponent each : new JComponent[] { row.when, row.removeCase, row.limit, row.removeLimit }) {
			each.addFocusListener(focus);
		}
		return row;
	}

	private void fill() {
		filling = true;
		try {
			Parent number = lines.getLimited();
			String unit = number == null || number.getUnit().isEmpty() ? "" : " " + number.getUnit();
			for (Component each : getComponents()) {
				if ("limited".equals(each.getName())) {
					((JLabel) each).setText(number.getName());
				}
			}
			for (int state = 0; state < states.size(); state++) {
				String name = lines.getOwnStates().get(state);
				put(states.get(state), name);
				states.get(state).getAccessibleContext().setAccessibleName(DistributionPanel.word("limitsStateToolTip"));
			}
			List<Use> uses = hasCases() ? lines.getUsesOfCases() : null;
			for (int i = 0; i < rows.size(); i++) {
				Row row = rows.get(i);
				String start = lines.getStepStart(i);
				String end = lines.getStepEnd(i);
				row.before.setText(end != null ? (start == null ? DistributionPanel.word("limitsBelow") : GraphPane.text("limitsTo", start)) + " "
						: step(lines, i));
				row.after.setText(unit);
				if (end != null) {
					put(row.limit, end);
				}
				String when = when(lines, i);
				row.limit.getAccessibleContext().setAccessibleName(
						when + (number == null ? "" : number.getName() + ", ") + row.before.getText().trim());
				for (int state = 0; state < row.chances.size(); state++) {
					put(row.chances.get(state), shown(lines.getChance(i, state)));
					row.chances.get(state).getAccessibleContext().setAccessibleName(
							lines.getOwnStates().get(state) + ", " + when + step(lines, i));
				}
				if (lines.getCaseStart(i) == i && lines.getCaseEnd(i) < lines.getLineCount() - 1) {
					DistributionPanel.showWhen(row.when, DistributionPanel.words(lines, lines.getWhenOfCase(i)));
				}
				DistributionPanel.showUse(row.used, uses == null ? null : uses.get(i));
			}
			DistributionPanel.showUsedHeader(usedHeader, uses);
		} finally {
			filling = false;
		}
	}

	private static void put(JTextField field, String text) {
		if (!field.getText().equals(text)) {
			field.setText(text);
			field.setCaretPosition(0);
		}
	}

	/** @return the chance as the user reads it; what isn't a number stays as it was typed */
	private static String shown(String chance) {
		return !chance.isEmpty() && Character.isDigit(chance.charAt(chance.length() - 1)) ? chance + "%" : chance;
	}

	private static String typed(JTextField field) {
		String text = field.getText().trim();
		return text.endsWith("%") ? text.substring(0, text.length() - 1).trim() : text;
	}

	/** @return which values of the number above a line is for: below 80 °C, 80 to 90 °C, from 90 °C up, or any value */
	static String step(CaseLines lines, int line) {
		Parent number = lines.getLimited();
		if (number == null) {
			return DistributionPanel.word("limitsAny");
		}
		String unit = number.getUnit().isEmpty() ? "" : " " + number.getUnit();
		String start = lines.getStepStart(line);
		String end = lines.getStepEnd(line);
		return end == null ? start == null ? DistributionPanel.word("limitsAny") : GraphPane.text("limitsFrom", start + unit)
				: (start == null ? DistributionPanel.word("limitsBelow") : GraphPane.text("limitsTo", start)) + " " + end + unit;
	}

	/**
	 * @return the case and the step of a line, and the most likely state there if it is one: from 90 °C up: on is most likely. Or that
	 *         the number has no value there
	 */
	static String mostLikely(CaseLines lines, int line) {
		String place = when(lines, line) + step(lines, line);
		if (lines.getLimited() != null && !lines.isStepPossible(line)) {
			return GraphPane.text("limitsNever", place, lines.getLimited().getName());
		}
		int most = lines.getMostLikely(line);
		return most < 0 ? place : GraphPane.text("limitsMostLikely", place, lines.getOwnStates().get(most));
	}

	/** @return the conditions of a line's case and a comma, if there are several cases */
	private static String when(CaseLines of, int line) {
		return of.getCaseStart(of.getLineCount() - 1) == 0 ? "" : (of.getCaseEnd(line) == of.getLineCount() - 1 ? DistributionPanel.word("distributionOtherwise")
				: DistributionPanel.words(of, of.getWhenOfCase(line))) + ", ";
	}

	/** Tells the owner about what was typed and isn't applied yet. */
	void commit() {
		if (filling || lines == null || lines.isText()) {
			return;
		}
		for (int state = 0; state < states.size(); state++) {
			String name = states.get(state).getText().trim();
			if (!name.equals(lines.getOwnStates().get(state))) {
				put(states.get(state), lines.getOwnStates().get(state)); // so that a refused name isn't applied again when the panel closes
				owner.renamed(state, name);
				return; // the owner has shown the new name
			}
		}
		for (int i = 0; i < rows.size(); i++) {
			Row row = rows.get(i);
			if (lines.getStepEnd(i) != null && !row.limit.getText().trim().equals(lines.getStepEnd(i))) {
				owner.changed(lines.withStepEnd(i, row.limit.getText()), Field.LIMIT);
			}
			for (int state = 0; state < row.chances.size(); state++) {
				if (!typed(row.chances.get(state)).equals(lines.getChance(i, state))) {
					owner.changed(lines.withChance(i, state, typed(row.chances.get(state))), Field.CHANCE);
				}
			}
		}
		fill(); // 100 is written as 100%, also where it was 100% already
	}

	/** @return whether there is a value left for one more limit in the case that {@link #addLimit} would change */
	boolean hasRoomForLimit() {
		return lines.withNewLimit(lineForLimit()) != lines;
	}

	private int lineForLimit() {
		return lines.getCaseEnd(current < 0 || current >= lines.getLineCount() ? lines.getLineCount() - 1 : current);
	}

	/** Adds a limit to the case that the user is in, or else to the last one. */
	void addLimit() {
		if (!hasRoomForLimit()) {
			return;
		}
		int line = lineForLimit();
		owner.changed(lines.withNewLimit(line), null);
		rows.get(line).limit.requestFocusInWindow();
	}

	void addCase() {
		int line = lines.getCaseStart(lines.getLineCount() - 1);
		owner.changed(lines.withNewCase(), null);
		rows.get(line).when.requestFocusInWindow();
	}

	void goToState(int state) {
		states.get(state).requestFocusInWindow();
	}

	private void focusChance(int line) {
		rows.get(line).chances.get(0).requestFocusInWindow();
	}

	/** Moves the case of the line that the user is in to the place of the one before or after it. */
	void moveCase(int by) {
		if (current >= 0) {
			moveTo(current, by < 0 ? lines.getCaseStart(current) - 1 : lines.getCaseEnd(current) + 1);
		}
	}

	private void moveTo(int from, int to) {
		owner.commit();
		CaseLines moved = lines.withCaseMoved(from, to);
		if (moved != lines) {
			int size = lines.getCaseEnd(from) - lines.getCaseStart(from);
			int at = to < from ? lines.getCaseStart(to) : lines.getCaseEnd(to) - size;
			owner.changed(moved, null);
			rows.get(at).when.requestFocusInWindow();
		}
	}

	/** @return the first line of the case nearest to the mouse, which isn't the last case */
	private int target(MouseEvent e, int from) {
		Point at = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), this);
		int nearest = from;
		for (int i = 0; lines.getCaseEnd(i) < lines.getLineCount() - 1; i = lines.getCaseEnd(i) + 1) {
			if (Math.abs(centre(i) - at.y) < Math.abs(centre(nearest) - at.y)) {
				nearest = i;
			}
		}
		return nearest;
	}

	private int centre(int line) {
		return rows.get(line).when.getY() + rows.get(line).when.getHeight() / 2;
	}

	@Override
	protected void paintChildren(Graphics g) {
		super.paintChildren(g);
		if (target >= 0) {
			Rectangle place = rows.get(target).when.getBounds()
					.union(rows.get(lines.getCaseEnd(target)).chances.get(lines.getOwnStates().size() - 1).getBounds());
			g.setColor(UIManager.getColor("Component.focusColor"));
			g.drawRoundRect(place.x - 2, place.y - 2, place.width + 3, place.height + 3, 6, 6);
		}
	}

	/** @return the part of a mistake that gets the focus */
	JComponent part(Mistake mistake) {
		Row row = rows.get(mistake.getLine());
		return mistake.getField() == Field.WHEN ? rows.get(lines.getCaseStart(mistake.getLine())).when
				: mistake.getField() == Field.LIMIT ? row.limit : row.chances.get(Math.max(0, mistake.getState()));
	}

	/** @return all parts that a mistake is about: a whole line, if its chances don't add up */
	List<JComponent> parts(Mistake mistake) {
		return mistake.getField() == Field.CHANCE && mistake.getState() < 0
				? new ArrayList<JComponent>(rows.get(mistake.getLine()).chances) : Arrays.asList(part(mistake));
	}

	/** @return all parts that can have a mark */
	List<JComponent> parts() {
		List<JComponent> parts = new ArrayList<JComponent>();
		for (Row row : rows) {
			parts.add(row.when);
			parts.add(row.limit);
			parts.addAll(row.chances);
		}
		return parts;
	}

	JComponent getFirst() {
		return rows.get(0).chances.get(0);
	}
}
