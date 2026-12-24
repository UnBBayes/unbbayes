package unbbayes.gui.mebn.editor;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.JTextComponent;
import javax.swing.text.View;
import javax.swing.tree.DefaultMutableTreeNode;

import com.formdev.flatlaf.icons.FlatSearchIcon;
import com.formdev.flatlaf.ui.FlatLineBorder;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;

/**
 * <b>Condition</b> in the inspector of a context node (#2878): a field that is checked while one types, and what can be put into
 * it with a click: operators, the MFrag's variables, states, nodes and entities. The model gets each condition that has no problem
 * at once. While there is a problem it keeps the one before, and a line says so.
 */
class ConditionPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	/** So many nodes and entities show at once. */
	private static final int ROWS = 6;

	private final transient ContextNode node;
	private final Words words;
	private final transient Conditions conditions;
	private final transient NodeEdits edits;
	private final transient PartHost host;
	private final JTextArea field = new JTextArea();
	private final JTextArea answer = Look.wrapped("");
	private final JTextArea kept = Look.wrapped("");
	private final WrapRow variables = new WrapRow();
	private final JPanel stateTitle = PartPanel.column();
	private final WrapRow states = new WrapRow();
	private final JTextField filter = new JTextField();
	private final Tree tree = new Tree();
	private final JScrollPane scroll = new JScrollPane(tree);
	private final JTextArea nothing = PartPanel.note("conditionNothing", "");
	/** What the model has, as the field shows it. */
	private String shown = "";
	/** The node whose states are offered. */
	private transient ResidentNode offered;
	/** On while the field is filled from the model, so that it doesn't answer itself. */
	private boolean quiet;

	ConditionPanel(ContextNode node, Words words, NodeEdits edits, Conditions conditions, PartHost host) {
		this.node = node;
		this.words = words;
		this.edits = edits;
		this.conditions = conditions;
		this.host = host;
		setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS));
		setOpaque(false);
		setName("conditionPanel");
		field.setName("condition");
		field.getAccessibleContext().setAccessibleName(words.get("condition"));
		field.setLineWrap(true);
		field.setWrapStyleWord(true);
		// Tab goes on, and Enter ends the typing: a condition has no lines of its own
		field.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
		field.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
		onKey(field, KeyEvent.VK_ENTER, "tidy", this::tidy);
		field.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				typed();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				typed();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only a style
			}
		});
		field.addCaretListener(e -> offerStates());
		field.addFocusListener(new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				boolean inserting = e.getOppositeComponent() != null
						&& SwingUtilities.isDescendingFrom(e.getOppositeComponent(), ConditionPanel.this);
				if (!e.isTemporary() && !inserting) { // the cursor's place is where the next click puts something
					tidy();
				}
			}
		});
		answer.setName("conditionAnswer");
		kept.setName("conditionKept");
		PartPanel.addTo(this, 0, PartPanel.title(words.get("condition"), null));
		PartPanel.addTo(this, 6, field);
		PartPanel.addTo(this, 6, answer);
		PartPanel.addTo(this, 2, kept);
		PartPanel.addTo(this, 14, PartPanel.note(null, words.get("insertOperator")));
		WrapRow operators = new WrapRow(2); // all eight in a line
		for (Conditions.Operator operator : Conditions.Operator.values()) {
			String name = words.get("operator" + operator);
			JButton chip = chip("insertOperator", operator.sign, () -> insert(operator));
			chip.setToolTipText(name);
			chip.getAccessibleContext().setAccessibleName(name);
			operators.add(chip);
		}
		PartPanel.addTo(this, 6, operators);
		PartPanel.addTo(this, 14, PartPanel.note(null, words.get("insertVariable")));
		PartPanel.addTo(this, 6, variables);
		PartPanel.addTo(this, 0, stateTitle);
		PartPanel.addTo(this, 0, states);
		PartPanel.addTo(this, 14, PartPanel.note(null, words.get("insertNode")));
		filter.setName("filterInsert");
		filter.putClientProperty("JTextField.placeholderText", words.get("insertFilter"));
		filter.putClientProperty("JTextField.showClearButton", true);
		filter.putClientProperty("JTextField.leadingIcon", new FlatSearchIcon());
		filter.getAccessibleContext().setAccessibleName(words.get("insertFilter"));
		filter.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				fillTree();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				fillTree();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only a style
			}
		});
		onKey(filter, KeyEvent.VK_DOWN, "toTree", tree::requestFocusInWindow);
		PartPanel.addTo(this, 6, filter);
		tree.setName("insertNodes");
		tree.getAccessibleContext().setAccessibleName(words.get("insertNode"));
		tree.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				// a double click is for one node too
				if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 1 && tree.rowForMenu(e.getX(), e.getY()) != null) {
					insert(RowTree.elementOf(tree.rowForMenu(e.getX(), e.getY())));
				}
			}
		});
		PartPanel.addTo(this, 6, scroll);
		PartPanel.addTo(this, 0, nothing);
		applyTheme();
		if (conditions.draftOf(node) != null) {
			show(conditions.draftOf(node));
		}
		refresh();
		field.setCaretPosition(field.getDocument().getLength());
	}

	private static void onKey(JComponent on, int key, String name, Runnable action) {
		on.getInputMap().put(KeyStroke.getKeyStroke(key, 0), name);
		on.getActionMap().put(name, new AbstractAction() {

			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				action.run();
			}
		});
	}

	private static JButton chip(String name, String text, Runnable action) {
		JButton chip = Look.chip(name, text);
		chip.putClientProperty("JComponent.minimumWidth", 0); // most are one sign
		chip.addActionListener(e -> action.run());
		return chip;
	}

	// ---- the field ----

	/**
	 * Reads the model again. What was typed and has a problem stays. If it has none any more, because the
	 * model was changed, it becomes the condition.
	 */
	final void refresh() {
		String now = conditions.textOf(node);
		if (!now.equals(shown)) {
			shown = now;
			if (conditions.draftOf(node) == null) {
				show(now);
			}
		}
		variables.removeAll();
		List<OrdinaryVariable> all = new ArrayList<OrdinaryVariable>(node.getMFrag().getOrdinaryVariableList());
		all.sort((one, other) -> Entities.BY_NAME.compare(one.getName(), other.getName()));
		for (OrdinaryVariable variable : all) {
			JButton chip = chip("insertVariable", variable.getName(), () -> insert(variable.getName(), 0));
			chip.setToolTipText(Part.label(variable, words));
			variables.add(chip);
		}
		if (all.isEmpty()) {
			variables.add(PartPanel.note("noVariables", words.get("noVariables")));
		}
		offered = null;
		offerStates();
		fillTree();
		if (check().isCondition() && conditions.draftOf(node) != null) {
			SwingUtilities.invokeLater(this::typed); // after whoever told about the change is done
		}
		revalidate();
		repaint();
	}

	/** Puts a text in the field that the model has already. */
	private void show(String text) {
		quiet = true;
		field.setText(text);
		quiet = false;
	}

	/** Shows the condition as the canvas does, when it has no problem. */
	private void tidy() {
		if (check().isCondition() && conditions.draftOf(node) == null && !field.getText().equals(shown)) {
			show(shown);
			check();
		}
	}

	private void typed() {
		if (quiet) {
			return;
		}
		Conditions.Checked checked = check();
		conditions.keepDraft(node, field.getText()); // until the model has it: editing may be paused, and then it goes in later
		if (checked.isCondition() && conditions.isSame(node, checked)) {
			conditions.keepDraft(node, null);
		} else if (checked.isCondition()) {
			host.edit(null, null, () -> {
				conditions.set(node, checked);
				conditions.keepDraft(node, null);
				shown = conditions.textOf(node); // before the editor asks this panel to read the model again
			}, words.get("conditionNow", conditions.textOfChecked(checked)));
		}
		check();
	}

	/** Says what is wrong, or that nothing is, and marks the part. */
	private Conditions.Checked check() {
		Conditions.Checked checked = conditions.check(field.getText(), node.getMFrag());
		boolean empty = field.getText().trim().isEmpty(), wrong = checked.problem != null && !empty;
		CanvasPalette palette = CanvasPalette.current();
		answer.setText(checked.problem == null ? "\u2713 " + words.get("noProblems") : checked.problem);
		answer.setForeground(wrong ? palette.warning() : empty ? palette.mutedText() : NodeLook.line(Part.CONTEXT, palette));
		boolean keeps = checked.problem != null && !shown.isEmpty() && !field.getText().equals(shown);
		kept.setText(keeps ? words.get("conditionKept", shown) : "");
		kept.setVisible(keeps);
		field.getAccessibleContext().setAccessibleDescription(answer.getText());
		field.setBorder(new FlatLineBorder(new Insets(6, 9, 6, 9), wrong ? palette.warning() : palette.controlOutline(), 1, 8));
		field.getHighlighter().removeAllHighlights();
		if (wrong && checked.end > checked.start) {
			try {
				field.getHighlighter().addHighlight(checked.start, checked.end,
						new Underline(palette.warningFill(), palette.warning()));
			} catch (BadLocationException e) {
				throw new IllegalStateException(e); // the text was read just now
			}
		}
		revalidate();
		return checked;
	}

	// ---- what a click puts in ----

	private void insert(Conditions.Operator operator) {
		String selected = field.getSelectedText();
		if (operator == Conditions.Operator.NOT && selected != null) {
			insert(operator.sign + " (" + selected + ")", 0);
		} else if (operator.isQuantifier()) {
			insert(operator.sign + "()", 1); // the variables come between the parentheses
		} else {
			insert(operator.sign, 0);
		}
	}

	private void insert(Object element) {
		if (!field.isEnabled()) {
			return; // editing is paused; the list can still be looked at
		}
		if (element instanceof ResidentNode) {
			String call = conditions.callOf((ResidentNode) element, node.getMFrag());
			int gap = gap(call);
			insert(call, gap < 0 ? 0 : call.length() - gap);
		} else {
			insert(((Entity) element).getName(), 0);
		}
	}

	/** @return where the first argument is missing, or -1 */
	private static int gap(String call) {
		for (int i = call.indexOf('('); i < call.length() - 1; i++) {
			boolean begins = call.charAt(i) == '(' || call.charAt(i) == ' ';
			if (begins && (call.charAt(i + 1) == ',' || call.charAt(i + 1) == ')')) {
				return i + 1;
			}
		}
		return -1;
	}

	/** Puts a text in the place of what is selected, with a space where it would touch a word, and the cursor so far before its end. */
	private void insert(String text, int back) {
		String now = field.getText();
		int start = field.getSelectionStart(), end = field.getSelectionEnd();
		String before = start > 0 && !Character.isWhitespace(now.charAt(start - 1)) && now.charAt(start - 1) != '(' ? " " : "";
		String after = end < now.length() && !Character.isWhitespace(now.charAt(end)) && "),".indexOf(now.charAt(end)) < 0 ? " " : "";
		field.replaceSelection(before + text + after);
		field.setCaretPosition(start + before.length() + text.length() - back);
		field.requestFocusInWindow();
	}

	private void insertState(String state) {
		Conditions.Change change = conditions.compareWith(field.getText(), field.getCaretPosition(), state);
		field.replaceRange(change.text, change.start, change.end);
		field.setCaretPosition(change.start + change.text.length());
		field.requestFocusInWindow();
	}

	/** Offers the states of the last node before the cursor, which a comparison needs. */
	private void offerStates() {
		ResidentNode of = conditions.nodeBefore(field.getText(), field.getCaretPosition());
		if (of != null && NodeEdits.valuesOf(of) != NodeEdits.Values.LIST) {
			of = null; // true or false needs no comparison, and entities are in the list below
		}
		if (of == offered && stateTitle.isVisible() == (of != null)) {
			return;
		}
		offered = of;
		stateTitle.removeAll();
		states.removeAll();
		if (of != null) {
			PartPanel.addTo(stateTitle, 14, PartPanel.note(null, words.get("insertState", of.getName())));
			PartPanel.addTo(stateTitle, 6, PartPanel.column());
			for (StateLink state : of.getPossibleValueLinkList()) {
				String name = state.getState().getName();
				states.add(chip("insertState", name, () -> insertState(name)));
			}
		}
		stateTitle.setVisible(of != null);
		states.setVisible(of != null);
		revalidate();
		repaint();
	}

	private void fillTree() {
		String wanted = filter.getText().trim().toLowerCase(Locale.ROOT);
		DefaultMutableTreeNode root = new DefaultMutableTreeNode();
		List<Object> all = new ArrayList<Object>(edits.residents());
		all.addAll(conditions.entities());
		for (Object one : all) {
			if (tree.label(one).toLowerCase(Locale.ROOT).contains(wanted)) {
				root.add(new DefaultMutableTreeNode(one));
			}
		}
		tree.setModel(new RowTree.Rows(root));
		boolean none = root.getChildCount() == 0;
		nothing.setText(words.get("insertNothing", filter.getText().trim()));
		nothing.setVisible(none && !wanted.isEmpty());
		scroll.setVisible(!none);
		int high = Math.min(ROWS, Math.max(1, all.size())) * tree.getRowHeight(); // it doesn't jump while one filters
		scroll.setPreferredSize(new Dimension(UIScale.scale(120), high));
		scroll.setMinimumSize(new Dimension(0, high));
		scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, high));
		revalidate();
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (nothing != null) { // null while JPanel's constructor calls this
			applyTheme();
			check();
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		Look.theme(field, Font.PLAIN, 0, false);
		field.setBackground(palette.canvas());
		field.setCaretColor(palette.text());
		field.setOpaque(true);
		Look.theme(answer, Font.PLAIN, 0, false);
		Look.theme(kept, Font.PLAIN, -1, true);
		filter.setMargin(new Insets(2, 4, 2, 4));
		filter.setMaximumSize(new Dimension(Integer.MAX_VALUE, filter.getPreferredSize().height));
		tree.applyTheme(palette);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getViewport().setBackground(palette.nodeFill());
	}

	/** Marks the wrong part with a line below it, because a background alone is too faint for one letter. */
	private static class Underline extends DefaultHighlighter.DefaultHighlightPainter {

		private final Color line;

		Underline(Color fill, Color line) {
			super(fill);
			this.line = line;
		}

		@Override
		public Shape paintLayer(Graphics g, int from, int to, Shape bounds, JTextComponent text, View view) {
			Shape painted = super.paintLayer(g, from, to, bounds, text, view);
			if (painted != null) {
				Rectangle part = painted.getBounds();
				int thick = UIScale.scale(2);
				g.setColor(line);
				g.fillRect(part.x, part.y + part.height - thick, part.width, thick);
			}
			return painted;
		}
	}

	/** The rows: the model's resident nodes and its entities. */
	private class Tree extends RowTree {

		private static final long serialVersionUID = 1L;

		Tree() {
			setRootVisible(false);
			setShowsRootHandles(false);
		}

		@Override
		String label(Object element) {
			return element instanceof ResidentNode ? Part.label((ResidentNode) element, words) : ((Entity) element).getName();
		}

		@Override
		Icon icon(Object element) {
			return new PartIcon(Part.of(element));
		}

		@Override
		String count(Object element) {
			return element instanceof ObjectEntityInstance ? String.valueOf(((ObjectEntityInstance) element).getType()) : null;
		}

		@Override
		String spoken(Object element) {
			return label(element) + ", " + words.get(Part.of(element).key);
		}

		@Override
		boolean canRename(Object element) {
			return false;
		}

		@Override
		void rename(Object element) {
			// see canRename
		}

		/** Enter. */
		@Override
		void inspect() {
			insert(selected());
		}

		@Override
		JPopupMenu menuOf(Object element) {
			JPopupMenu menu = new JPopupMenu();
			menu.setName("insertMenu");
			JMenuItem item = new JMenuItem(words.get("insertThis"));
			item.setName("insertThis");
			item.addActionListener(e -> insert(element));
			menu.add(item);
			return menu;
		}
	}
}
