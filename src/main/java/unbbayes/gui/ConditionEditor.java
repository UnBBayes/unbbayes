package unbbayes.gui;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.ActionEvent;
import java.awt.event.HierarchyBoundsListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import unbbayes.actions.CaseLines;
import unbbayes.actions.CaseLines.Condition;
import unbbayes.actions.CaseLines.Parent;
import unbbayes.draw.CanvasPalette;
import unbbayes.prs.bn.numeric.DistributionLine.Relation;

/**
 * The small list that <i>When</i> opens: one row for each condition of a line, with a node, a test, and a state or numbers (issue
 * #2804, docs/design/numeric-nodes.md). It lies above the window's content, so that its own lists can open too. It applies with
 * <i>Done</i>, when the focus or a click goes elsewhere, and when the place it belongs to moves; Esc keeps what was there.
 */
class ConditionEditor extends JPanel {

	private static final long serialVersionUID = 1L;

	private final transient CaseLines lines;
	private final transient Consumer<List<Condition>> result;
	private final transient Runnable unchanged;
	private final transient List<Condition> before;
	private final transient List<Condition> conditions;
	private final transient PropertyChangeListener focus = e -> SwingUtilities.invokeLater(this::focusMoved);
	private final transient AWTEventListener presses = e -> pressed((MouseEvent) e);
	private final transient HierarchyBoundsListener moves = new HierarchyBoundsListener() {
		@Override
		public void ancestorMoved(HierarchyEvent e) {
			closeIfMoved();
		}

		@Override
		public void ancestorResized(HierarchyEvent e) {
			closeIfMoved();
		}
	};
	private final JPanel rows = new JPanel();
	/** Where the opener was, and how large the window. */
	private Rectangle opened;
	private Component opener;
	private boolean closed;

	/**
	 * @param when the conditions as they are
	 * @param result hears the conditions once, when they are changed and the list closes
	 * @param unchanged hears that the list closes without a change
	 */
	ConditionEditor(CaseLines lines, List<Condition> when, Consumer<List<Condition>> result, Runnable unchanged) {
		this.lines = lines;
		this.result = result;
		this.unchanged = unchanged;
		this.before = new ArrayList<Condition>(when);
		for (int i = 0; i < before.size(); i++) {
			before.set(i, withValuesOfNow(before.get(i)));
		}
		this.conditions = new ArrayList<Condition>(before);
		setName("conditions");
		setFocusCycleRoot(true); // when a row with the focus is built again, the focus stays in here
		setLayout(new BoxLayout(this, BoxLayout.PAGE_AXIS));
		setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")),
				BorderFactory.createEmptyBorder(6, 8, 6, 8)));
		rows.setLayout(new BoxLayout(rows, BoxLayout.PAGE_AXIS));
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 2));
		JButton and = DistributionPanel.link("conditionAnd", "conditionAdd");
		and.addActionListener(e -> {
			read();
			conditions.add(lines.firstCondition(unusedParent()));
			fill(conditions.size() - 1);
		});
		JButton done = new JButton(DistributionPanel.word("conditionDone"));
		done.setName("conditionDone");
		done.addActionListener(e -> close(true));
		buttons.add(and);
		buttons.add(done);
		for (JComponent each : new JComponent[] { rows, buttons }) {
			each.setAlignmentX(LEFT_ALIGNMENT);
			add(each);
		}
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
		getActionMap().put("cancel", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				close(false);
			}
		});
		fill(-1);
	}

	/** Lies down under this button, inside its window. */
	void open(JComponent button) {
		opener = button;
		JLayeredPane pane = button.getRootPane().getLayeredPane();
		button.getRootPane().validate(); // a sentence that has just changed may still move the button
		pane.add(this, JLayeredPane.POPUP_LAYER);
		opened = where();
		place();
		focusRow(0);
		KeyboardFocusManager.getCurrentKeyboardFocusManager().addPropertyChangeListener("permanentFocusOwner", focus);
		Toolkit.getDefaultToolkit().addAWTEventListener(presses, AWTEvent.MOUSE_EVENT_MASK);
		button.addHierarchyBoundsListener(moves);
	}

	private Rectangle where() {
		return new Rectangle(SwingUtilities.convertPoint(opener, 0, 0, getParent()), getParent().getSize());
	}

	/** The lines were scrolled, or the window has another size: this list would not move along. */
	private void closeIfMoved() {
		if (!closed && getParent() != null && !where().equals(opened)) {
			SwingUtilities.invokeLater(() -> close(true)); // not in the middle of a layout
		}
	}

	/** A label or an empty place doesn't take the focus, so a click there is heard here. */
	private void pressed(MouseEvent event) {
		if (event.getID() != MouseEvent.MOUSE_PRESSED) {
			return;
		}
		Component at = event.getComponent();
		for (Component each = at; each != null; each = each.getParent()) {
			if (each == this || each == opener) { // the button that opened this closes it itself
				return;
			}
			if (each instanceof JPopupMenu && ((JPopupMenu) each).getInvoker() != null
					&& SwingUtilities.isDescendingFrom(((JPopupMenu) each).getInvoker(), this)) {
				return; // one of the lists in here
			}
		}
		SwingUtilities.invokeLater(() -> close(true));
	}

	private void place() {
		if (getParent() == null) {
			return;
		}
		Dimension size = getPreferredSize();
		Point at = SwingUtilities.convertPoint(opener, 0, opener.getHeight() + 2, getParent());
		int x = Math.max(0, Math.min(at.x, getParent().getWidth() - size.width));
		int y = Math.max(0, Math.min(at.y, getParent().getHeight() - size.height));
		setBounds(x, y, size.width, size.height);
		revalidate();
		getParent().repaint();
	}

	private void focusMoved() {
		Component now = KeyboardFocusManager.getCurrentKeyboardFocusManager().getPermanentFocusOwner();
		// null is another program; the lists of a JComboBox keep the focus in the box; the button that opened this closes it itself
		if (now != null && now != opener && !SwingUtilities.isDescendingFrom(now, this)) {
			close(true);
		}
	}

	/** @param apply whether to use what was chosen */
	void close(boolean apply) {
		if (closed) {
			return;
		}
		closed = true;
		KeyboardFocusManager.getCurrentKeyboardFocusManager().removePropertyChangeListener("permanentFocusOwner", focus);
		Toolkit.getDefaultToolkit().removeAWTEventListener(presses);
		if (opener != null) {
			opener.removeHierarchyBoundsListener(moves);
		}
		read();
		Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		boolean focused = owner != null && SwingUtilities.isDescendingFrom(owner, this);
		JComponent pane = (JComponent) getParent();
		if (pane != null) {
			pane.remove(this);
			pane.repaint();
		}
		if (focused && opener != null) {
			opener.requestFocusInWindow();
		}
		if (apply && !conditions.equals(before)) {
			result.accept(conditions);
		} else {
			unchanged.run();
		}
	}

	/** A node that had states may be a number now, or the other way round; then its value is empty here. */
	private Condition withValuesOfNow(Condition old) {
		for (Parent parent : lines.getParents()) {
			if (parent.getName().equals(old.getParent()) && parent.isNumber() == old.isState()) {
				return parent.isNumber() ? Condition.number(old.getParent(), Relation.BELOW, "", "")
						: Condition.state(old.getParent(), Relation.IS, "");
			}
		}
		return old;
	}

	/** The outline of what the user has to choose or type again; it goes when they do. */
	private static void outline(JComponent part, boolean wrong) {
		part.putClientProperty("JComponent.outline", wrong ? CanvasPalette.current().warning() : null);
	}

	private Parent unusedParent() {
		for (Parent parent : lines.getParents()) {
			if (conditions.stream().noneMatch(each -> each.getParent().equals(parent.getName()))) {
				return parent;
			}
		}
		return lines.getParents().get(0);
	}

	/** Takes over the numbers that are typed. */
	private void read() {
		for (int i = 0; i < rows.getComponentCount() && i < conditions.size(); i++) {
			Condition old = conditions.get(i);
			JTextField low = (JTextField) find(i, "conditionLow");
			JTextField high = (JTextField) find(i, "conditionHigh");
			if (low != null || high != null) {
				conditions.set(i, Condition.number(old.getParent(), old.getRelation(), low == null ? "" : low.getText(),
						high == null ? "" : high.getText()));
			}
		}
	}

	private Component find(int row, String name) {
		for (Component each : ((JPanel) rows.getComponent(row)).getComponents()) {
			if ((name + row).equals(each.getName())) {
				return each;
			}
		}
		return null;
	}

	private void focusRow(int row) {
		Component first = find(row, "conditionNode");
		if (first != null) {
			first.requestFocusInWindow();
		}
	}

	/** @param focused the row that gets the focus, or -1 */
	private void fill(int focused) {
		rows.removeAll();
		for (int i = 0; i < conditions.size(); i++) {
			JPanel row = row(i);
			row.setAlignmentX(LEFT_ALIGNMENT);
			rows.add(row);
		}
		place();
		if (focused >= 0) {
			focusRow(focused);
		}
	}

	private void set(int row, Condition condition, String focused) {
		conditions.set(row, condition);
		fill(-1);
		find(row, focused).requestFocusInWindow();
	}

	private JPanel row(int i) {
		Condition condition = conditions.get(i);
		JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 2));
		JLabel and = new JLabel(i == 0 ? "" : DistributionPanel.word("conditionAnd"));
		and.setPreferredSize(new Dimension(new JLabel(DistributionPanel.word("conditionAnd")).getPreferredSize().width,
				and.getPreferredSize().height));
		row.add(and);

		List<String> names = new ArrayList<String>();
		lines.getParents().forEach(each -> names.add(each.getName()));
		Parent parent = lines.getParents().stream().filter(each -> each.getName().equals(condition.getParent())).findFirst().orElse(null);
		JComboBox<String> node = list("conditionNode" + i, "conditionNodeName", names, condition.getParent());
		node.addActionListener(e -> {
			int at = node.getSelectedIndex();
			if (at < 0 || lines.getParents().get(at) == parent) {
				return; // nothing is chosen yet
			}
			read();
			set(i, lines.firstCondition(lines.getParents().get(at)), "conditionNode");
		});
		row.add(node);
		if (parent == null) { // it went away: the user chooses another one
			node.setSelectedIndex(-1);
			outline(node, true);
			addRemove(row, i);
			return row;
		}

		Relation[] tests = parent.isNumber() ? new Relation[] { Relation.BELOW, Relation.FROM, Relation.BETWEEN }
				: new Relation[] { Relation.IS, Relation.IS_NOT };
		JComboBox<Relation> test = new JComboBox<Relation>(tests);
		test.setName("conditionTest" + i);
		test.getAccessibleContext().setAccessibleName(DistributionPanel.word("conditionTestName"));
		test.setSelectedItem(condition.getRelation());
		test.setRenderer(new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
				return super.getListCellRendererComponent(list, value == null ? "" : DistributionPanel.word("conditionTest." + value),
						index, selected, focus);
			}
		});
		test.addActionListener(e -> {
			read();
			Condition now = conditions.get(i);
			Relation chosen = (Relation) test.getSelectedItem();
			if (chosen != now.getRelation()) {
				String known = now.getLow().isEmpty() ? now.getHigh() : now.getLow(); // the number that is there goes along
				set(i, parent.isNumber()
						? Condition.number(now.getParent(), chosen,
								chosen == Relation.BETWEEN && now.getRelation() == Relation.BELOW ? "" : known,
								chosen == Relation.BETWEEN && now.getRelation() == Relation.FROM ? "" : known)
						: Condition.state(now.getParent(), chosen, now.getState()), "conditionTest");
			}
		});
		row.add(test);

		if (!parent.isNumber()) {
			JComboBox<String> state = list("conditionState" + i, "conditionStateName", parent.getStates(), condition.getState());
			outline(state, state.getSelectedItem() == null);
			state.addActionListener(e -> {
				if (state.getSelectedItem() != null) {
					outline(state, false);
					conditions.set(i, Condition.state(condition.getParent(), condition.getRelation(), (String) state.getSelectedItem()));
				}
			});
			row.add(state);
		} else {
			if (condition.getRelation() != Relation.BELOW) {
				row.add(number("conditionLow" + i, "conditionLowName", condition.getLow()));
			}
			if (condition.getRelation() != Relation.FROM) {
				if (condition.getRelation() == Relation.BETWEEN) {
					row.add(new JLabel(DistributionPanel.word("conditionBetweenAnd")));
				}
				JTextField high = number("conditionHigh" + i, "conditionHighName", condition.getHigh());
				boolean counts = condition.getRelation() == Relation.BETWEEN && parent.isWhole();
				high.setToolTipText(DistributionPanel.word(counts ? "conditionLastToolTip" : "conditionHighToolTip"));
				row.add(high);
			}
			String after = (parent.getUnit() + " " + (condition.getRelation() == Relation.FROM ? DistributionPanel.word("conditionUp") : "")).trim();
			if (!after.isEmpty()) {
				row.add(new JLabel(after));
			}
		}
		addRemove(row, i);
		return row;
	}

	private void addRemove(JPanel row, int i) {
		if (conditions.size() > 1) {
			JButton remove = DistributionPanel.cross("conditionRemove" + i, "conditionRemove");
			remove.addActionListener(e -> {
				read();
				conditions.remove(i);
				fill(Math.min(i, conditions.size() - 1));
			});
			row.add(remove);
		}
	}

	private static JComboBox<String> list(String name, String accessible, List<String> values, String chosen) {
		JComboBox<String> list = new JComboBox<String>(values.toArray(new String[0]));
		list.setName(name);
		list.getAccessibleContext().setAccessibleName(DistributionPanel.word(accessible));
		list.setSelectedIndex(values.indexOf(chosen)); // nothing, if it went away
		return list;
	}

	private JTextField number(String name, String accessible, String text) {
		JTextField field = new JTextField(text, 6);
		field.setName(name);
		field.getAccessibleContext().setAccessibleName(DistributionPanel.word(accessible));
		field.addActionListener(e -> close(true));
		outline(field, text.isEmpty());
		field.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				outline(field, false);
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				outline(field, field.getText().isEmpty());
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// its style, which it hasn't
			}
		});
		return field;
	}
}
