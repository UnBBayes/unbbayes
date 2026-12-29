package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.function.Function;
import java.util.function.Supplier;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.actions.CaseLines;
import unbbayes.actions.CaseLines.Condition;
import unbbayes.actions.CaseLines.Field;
import unbbayes.actions.CaseLines.Mistake;
import unbbayes.actions.CaseLines.Parent;
import unbbayes.actions.CaseLines.Problem;
import unbbayes.actions.CaseLines.Shape;
import unbbayes.actions.CaseLines.Use;
import unbbayes.actions.LineCurves;
import unbbayes.actions.LineCurves.Curve;
import unbbayes.draw.CanvasPalette;
import unbbayes.prs.bn.numeric.DistributionLine.Relation;
import unbbayes.gui.util.Shortcuts;
import unbbayes.prs.bn.numeric.DistributionText;

/**
 * The fields of a node that is a number: its scale and the lines of its distribution (issue #2804,
 * docs/design/numeric-nodes.md). It shows {@link CaseLines} and tells its owner what the user changed, when they leave a field or
 * press Enter. It knows no network and no window. The line that says whether all is well stays in view while the rest scrolls.
 */
class DistributionPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	/** A sentence about a formula names this many nodes. */
	private static final int NAMED_NODES = 5;
	/** The conditions of a line get at most this wide; the tooltip has all of them. */
	private static final int WIDEST_WHEN = 240;
	/** As many lines of a text are seen without scrolling, at least and at most. */
	private static final int LEAST_TEXT_ROWS = 4;
	private static final int MOST_TEXT_ROWS = 10;
	/** So much of a text that can't be read is shown in the title line. */
	private static final int LONGEST_REST = 30;

	private static final ResourceBundle resource = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());

	/** Hears what the user changed. */
	interface Listener {
		/** @param field what was typed in, or null for anything else, such as the shape or a new line */
		void changed(CaseLines lines, Field field);

		/** @param lines the same distribution, now as a text or as lines */
		void shownAs(CaseLines lines);

		/** The user wants to see every case in a table. */
		void showCases();

		/** The user typed another name for a state. */
		void stateRenamed(int state, String name);

		/** The fields have other places now, or there are other lines or sentences, so the panel may need more room. */
		void arranged();
	}

	/** The parts of one line. */
	private static final class Row {
		final JLabel handle = new JLabel(new HandleIcon());
		final JButton when = new WhenButton();
		final JLabel otherwise = new JLabel(resource.getString("distributionOtherwise"));
		final JComboBox<Shape> shape = new JComboBox<Shape>(Shape.values());
		final Map<Field, JTextField> fields = new EnumMap<Field, JTextField>(Field.class);
		final JButton remove = cross("removeLine", "distributionRemove");
		final JLabel used = new JLabel();

		JComponent[] parts() {
			return new JComponent[] { handle, when, otherwise, shape, fields.get(Field.FIRST), fields.get(Field.SECOND), remove, used };
		}
	}

	private final transient Supplier<String> owner;
	private final transient Listener listener;
	private final Map<Field, JTextField> scale = new EnumMap<Field, JTextField>(Field.class);
	private final transient List<Row> rows = new ArrayList<Row>();
	private final JCheckBox whole = new JCheckBox(resource.getString("numberWhole"));
	private final JLabel title = quiet("distributionTitle");
	private final JButton correct = new JButton();
	private final JLabel hint = quiet("distributionHint");
	/** goes on in a next line where it has no room */
	private final JTextArea sentence = new JTextArea(" ");
	/** how many columns an average has; it stays while the panel is shown, so that a formula isn't cut when its node goes away */
	private int firstColumns;
	private final JLabel whenHeader = new JLabel(resource.getString("distributionWhen"));
	private final JLabel shapeHeader = new JLabel(resource.getString("distributionShape"));
	private final JLabel firstHeader = new JLabel();
	private final JLabel secondHeader = new JLabel();
	private final JLabel usedHeader = new JLabel();
	private final JButton add = link("addCase", "distributionAdd");
	private final JButton allCases = link("allCases", "casesShow");
	private final JButton asText = link("asText", "distributionAsText");
	private final JButton asLines = link("asLines", "distributionAsLines");
	private final JTextArea area = new JTextArea(LEAST_TEXT_ROWS, DistributionText.WIDTH);
	private final JScrollPane areaBox = new JScrollPane(area);
	private final CurvePicture curves = new CurvePicture();
	private final LimitPicture limits = new LimitPicture();
	/** the lines of a node with states; the rows are of a number */
	private final ChanceLines chances;
	private final JButton addLimit = link("addLimit", "limitsAdd");
	private final JLabel curvesAt = quiet("curvesAt");
	private final JLabel curvesSome = quiet("curvesSome");
	private final JLabel curvesPart = quiet("curvesPart");
	private final JPanel curvesBox = new JPanel();
	private final JPanel says;
	private final Grid grid = new Grid();
	/** what can be taken back in the text before it is used */
	private final transient TypingSteps steps;
	/** the line under what is wrong in the text, or null */
	private transient Object underline;
	/** how the text is applied */
	private final String applyTip;
	private transient ConditionEditor editor;
	private transient CaseLines lines;
	/** the line that the user is in, or -1 */
	private int current = -1;
	private boolean following;
	private String refusal;
	private boolean filling;
	private boolean closed;
	/** the curves of the lines that the network uses, or null */
	private transient LineCurves found;
	private transient CaseLines used;
	/** the width that the scale, the lines and the picture have */
	private int room;

	/**
	 * @param owner gives the name of the node, for the sentences; it can change
	 * @param width about how wide the panel will be
	 */
	DistributionPanel(Supplier<String> owner, int width, Listener listener) {
		super(new BorderLayout());
		this.room = width;
		this.owner = owner;
		this.listener = listener;
		this.chances = new ChanceLines(new ChanceLines.Owner() {
			@Override
			public void commit() {
				DistributionPanel.this.commit();
			}

			@Override
			public void changed(CaseLines lines, Field field) {
				DistributionPanel.this.changed(lines, field);
			}

			@Override
			public void renamed(int state, String name) {
				listener.stateRenamed(state, name);
			}

			@Override
			public void entered(Component part) {
				showPicture();
				showSentences();
				showWhole(part);
			}

			@Override
			public void openEditor(int line, JComponent opener) {
				DistributionPanel.this.openEditor(opener, () -> lines.getWhenOfCase(line), when -> lines.withWhenOfCase(line, when));
			}
		});
		for (Field field : new Field[] { Field.LOWEST, Field.HIGHEST, Field.UNIT }) {
			scale.put(field, field(field.name(), 6));
		}
		whole.setName("numberWhole");
		whole.addActionListener(e -> {
			if (!filling) {
				commit();
				changed(lines.withWhole(whole.isSelected()), null);
			}
		});
		correct.setName("distributionCorrect");
		correct.addActionListener(e -> correct());
		add.addActionListener(e -> {
			commit();
			if (isOfStates()) {
				chances.addCase();
				return;
			}
			changed(lines.withNewLine(), null);
			rows.get(rows.size() - 2).when.requestFocusInWindow();
		});
		addLimit.addActionListener(e -> {
			commit();
			chances.addLimit();
		});
		allCases.addActionListener(e -> {
			commit();
			listener.showCases();
		});
		asText.addActionListener(e -> {
			commit();
			if (lines.asText() != lines) {
				listener.shownAs(lines.asText());
				area.requestFocusInWindow();
			}
		});
		asLines.addActionListener(e -> {
			commit();
			if (lines.asLines() != null) {
				listener.shownAs(lines.asLines());
				getWrongField().requestFocusInWindow();
			}
		});
		area.setName("TEXT");
		area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, area.getFont().getSize()));
		area.setMargin(new Insets(3, 5, 3, 5));
		area.getAccessibleContext().setAccessibleName(word("distributionText"));
		area.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null); // Tab goes on, as in the other fields
		area.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
		KeyStroke apply = Shortcuts.menuKey(KeyEvent.VK_ENTER);
		area.getInputMap().put(apply, "apply");
		area.getActionMap().put("apply", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				commit();
			}
		});
		applyTip = GraphPane.text("distributionTextToolTip", KeyEvent.getKeyModifiersText(Shortcuts.isMac() ? InputEvent.META_MASK : InputEvent.CTRL_MASK));
		area.addFocusListener(leaving());
		area.addFocusListener(new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				followCaret();
			}
		});
		area.addCaretListener(e -> {
			if (!filling) {
				followCaret();
				SwingUtilities.invokeLater(this::followCaret); // a new line has its place only then
			}
		});
		steps = new TypingSteps(area, change -> {
			filling = true; // nobody is typing, so no names are offered
			try {
				change.run();
			} finally {
				filling = false;
			}
			followCaret();
		});
		offerNames(area, Field.TEXT);

		JPanel top = new JPanel(new GridBagLayout());
		put(top, title, 0, 0, 1, 8);
		put(top, correct, 1, 0, 1, 8);
		GridBagConstraints rest = new GridBagConstraints();
		rest.gridx = 2;
		rest.weightx = 1;
		top.add(new JLabel(), rest);
		says = new JPanel(new BorderLayout());
		says.add(top, BorderLayout.PAGE_START);
		says.add(sentence, BorderLayout.PAGE_END);
		add(says, BorderLayout.PAGE_START);
		sentence.setName("distributionSentence");
		sentence.setEditable(false);
		sentence.setFocusable(false);
		sentence.setOpaque(false);
		sentence.setLineWrap(true);
		sentence.setWrapStyleWord(true);
		sentence.setFont(title.getFont());
		sentence.setForeground(title.getForeground());
		sentence.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(8), 0, 0));
		sentence.setSize(width, Short.MAX_VALUE); // its height comes from its width
		sentence.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				says.revalidate();
				listener.arranged(); // it can have more lines now
			}
		});
		curves.setName("curves");
		curvesBox.setLayout(new BoxLayout(curvesBox, BoxLayout.PAGE_AXIS));
		limits.setName("limits");
		limits.setVisible(false);
		for (JComponent each : new JComponent[] { curves, limits, curvesAt, curvesSome, curvesPart }) {
			each.setAlignmentX(CENTER_ALIGNMENT);
			curvesBox.add(each);
		}
		JScrollPane scroll = new JScrollPane(grid);
		scroll.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				room = scroll.getWidth() - scroll.getVerticalScrollBar().getPreferredSize().width;
				grid.arrange(room);
			}
		});
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getVerticalScrollBar().setUnitIncrement(UIScale.scale(16));
		add(scroll, BorderLayout.CENTER);

		bind(KeyEvent.VK_UP, -1);
		bind(KeyEvent.VK_DOWN, 1);
	}

	/** Alt and an arrow move the line that has the focus. */
	private void bind(int key, int by) {
		InputMap keys = getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
		keys.put(KeyStroke.getKeyStroke(key, KeyEvent.ALT_DOWN_MASK), "move" + by);
		getActionMap().put("move" + by, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				if (isOfStates()) {
					chances.moveCase(by);
				} else {
					moveLine(current, current + by);
				}
			}
		});
	}

	/** Shows the choice between the ways to say the chances, under the title line. */
	void setWays(JComponent ways) {
		says.add(ways, BorderLayout.CENTER);
	}

	/** @return whether the lines have the chances of states, and not the values of a number */
	private boolean isOfStates() {
		return lines.getOwnStates() != null && !lines.isText();
	}

	static String word(String key) {
		return resource.getString(key);
	}

	static JButton link(String name, String key) {
		JButton link = new JButton(word(key));
		link.setName(name);
		link.putClientProperty("JButton.buttonType", "borderless");
		link.putClientProperty("FlatLaf.style", "foreground:$Component.linkColor;margin:1,2,1,2");
		link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		return link;
	}

	/** A small button with a cross. */
	static JButton cross(String name, String key) {
		JButton cross = new JButton("\u00d7");
		cross.setName(name);
		cross.putClientProperty("JButton.buttonType", "borderless");
		cross.setMargin(new Insets(1, 4, 1, 4));
		cross.setToolTipText(word(key));
		cross.getAccessibleContext().setAccessibleName(word(key));
		return cross;
	}

	private static JLabel quiet(String name) {
		JLabel label = new JLabel(" ");
		label.setName(name);
		return label;
	}

	private static void put(JPanel panel, Component component, int x, int y, int width, int before) {
		put(panel, component, x, y, width, before, GridBagConstraints.NONE);
	}

	private static void put(JPanel panel, Component component, int x, int y, int width, int before, int fill) {
		GridBagConstraints place = new GridBagConstraints();
		place.gridx = x;
		place.gridy = y;
		place.gridwidth = width;
		place.anchor = GridBagConstraints.LINE_START;
		place.insets = new Insets(2, before, 1, 4);
		place.fill = fill;
		panel.add(component, place);
	}

	private JTextField field(String name, int columns) {
		JTextField text = new JTextField(columns);
		text.setName(name);
		text.setMinimumSize(text.getPreferredSize());
		text.addActionListener(e -> commit());
		text.addFocusListener(leaving());
		return text;
	}

	/** Applies what was typed when the user goes to another field. */
	private FocusAdapter leaving() {
		return new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				if (!e.isTemporary()) { // another program came to the front
					commit();
				}
			}
		};
	}

	/** The text can be higher than the panel, and its own scroll pane knows nothing of that. */
	private void followCaret() {
		try {
			Rectangle caret = area.modelToView(area.getCaretPosition());
			if (caret == null || areaBox.getParent() == null) {
				return; // it isn't shown yet
			}
			area.scrollRectToVisible(caret);
			Rectangle seen = SwingUtilities.convertRectangle(area, caret, grid);
			seen.grow(0, caret.height / 2);
			grid.scrollRectToVisible(new Rectangle(0, seen.y, 1, seen.height));
		} catch (BadLocationException e) {
			throw new IllegalStateException(e); // the caret is always in the text
		}
	}

	/** Draws a line under a part of the text, in the colour of the outline. */
	private void underline(Mistake mistake) {
		if (underline != null) {
			area.getHighlighter().removeHighlight(underline);
			underline = null;
		}
		if (mistake == null || mistake.getStart() < 0) {
			return;
		}
		try {
			underline = area.getHighlighter().addHighlight(inArea(mistake.getStart()), inArea(mistake.getEnd()), (g, from, to, all, text) -> {
				try {
					Rectangle first = text.modelToView(from);
					Rectangle last = text.modelToView(to);
					g.setColor(CanvasPalette.current().warning());
					g.fillRect(first.x, first.y + first.height - UIScale.scale(2), last.x - first.x, UIScale.scale(2));
				} catch (BadLocationException e) {
					throw new IllegalStateException(e); // the marks move with the text
				}
			});
		} catch (BadLocationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** @return a place in the text as it stands in the window, where it may still begin with empty lines */
	private int inArea(int position) {
		String shown = area.getText();
		int before = 0;
		while (before < shown.length() && shown.charAt(before) <= ' ') { // as String.trim() does
			before++;
		}
		return Math.min(before + position, shown.length());
	}

	private void offerNames(JTextComponent text, Field field) {
		NamesList.offer(text, (typed, caret) -> filling || lines == null ? Collections.<CaseLines.Name>emptyList()
				: lines.getNames(field, typed, caret));
	}

	/** Scrolls to a part that got the focus. */
	private static void showWhole(Component part) {
		((JComponent) part).scrollRectToVisible(new Rectangle(part.getSize()));
	}

	/** Builds the rows again when there are more or fewer lines, and else keeps them, with the focus. */
	private void buildRows() {
		if (lines.isText()) {
			if (!rows.isEmpty() || areaBox.getParent() == null) {
				closeEditor(false);
				rows.clear();
				grid.build();
			}
			return;
		}
		if (isOfStates()) {
			boolean addBefore = add.isVisible();
			boolean limitBefore = addLimit.isVisible();
			chances.show(lines);
			add.setVisible(lines.withNewCase() != lines);
			addLimit.setVisible(lines.getLimited() != null);
			if (chances.getParent() == null || addBefore != add.isVisible() || limitBefore != addLimit.isVisible()) {
				grid.build();
			}
			return;
		}
		boolean cases = !lines.getParents().isEmpty() || lines.getLineCount() > 1;
		if (firstColumns == 0) {
			boolean formula = lines.getParents().stream().anyMatch(Parent::isNumber);
			for (int i = 0; i < lines.getLineCount(); i++) {
				formula |= lines.getText(i, Field.FIRST).chars().anyMatch(Character::isLetter); // also of a node that went away
			}
			firstColumns = formula ? 14 : 8;
		}
		int columns = firstColumns;
		if (!rows.isEmpty() && rows.size() == lines.getLineCount() && add.isVisible() == cases
				&& rows.get(0).fields.get(Field.FIRST).getColumns() == columns) {
			return;
		}
		closeEditor(false);
		rows.clear();
		for (int i = 0; i < lines.getLineCount(); i++) {
			rows.add(row(i, columns));
		}
		add.setVisible(cases);
		grid.build();
	}

	/** The first line has names without a number, as when it is the only one. */
	private static String name(String part, int line) {
		return line == 0 ? part : part + line;
	}

	private Row row(int line, int columns) {
		Row row = new Row();
		for (Field field : new Field[] { Field.FIRST, Field.SECOND }) {
			row.fields.put(field, field(name(field.name(), line), field == Field.FIRST ? columns : 8));
			offerNames(row.fields.get(field), field);
		}
		row.handle.setName(name("lineHandle", line));
		row.handle.setToolTipText(word("distributionMoveToolTip"));
		row.handle.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
		MouseAdapter drag = new MouseAdapter() {
			@Override
			public void mouseDragged(MouseEvent e) {
				grid.showTarget(target(e, line));
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				grid.showTarget(-1);
				moveLine(line, target(e, line));
			}
		};
		row.handle.addMouseListener(drag);
		row.handle.addMouseMotionListener(drag);
		row.when.setName(name("lineWhen", line));
		row.when.addActionListener(e -> openEditor(line));
		row.shape.setName(name("distributionShape", line));
		row.shape.setRenderer(new ShapeRenderer());
		row.shape.addActionListener(e -> shapeChosen(line));
		row.remove.setName(name("removeLine", line));
		row.remove.addActionListener(e -> {
			commit();
			changed(lines.withoutLine(line), null);
			rows.get(Math.min(line, rows.size() - 1)).shape.requestFocusInWindow();
		});
		row.used.setName(name("lineUsed", line));
		FocusAdapter focus = new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				if (current != line) {
					current = line;
					showPicture(); // the places stay, so that nothing moves under the mouse
				}
				showSentences();
				showWhole(e.getComponent());
			}
		};
		for (JComponent each : row.parts()) {
			each.addFocusListener(focus);
		}
		return row;
	}

	/** Names each shape, and greys the normal out while there are whole numbers only. */
	private final class ShapeRenderer extends DefaultListCellRenderer {

		private static final long serialVersionUID = 1L;

		@Override
		public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
			super.getListCellRendererComponent(list, word(value == Shape.UNIFORM ? "shapeUniform" : "shapeNormal"), index, selected, focus);
			boolean grey = index >= 0 && !isPossible((Shape) value);
			setEnabled(!grey);
			setToolTipText(grey ? word("normalNotWhole") : null);
			return this;
		}
	}

	/** Looks like a list that can be opened: the text at the start, and an arrow at the end. */
	static final class WhenButton extends JButton {

		private static final long serialVersionUID = 1L;

		WhenButton() {
			setHorizontalAlignment(LEADING);
			setMargin(new Insets(2, 6, 2, 22));
		}

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			paintArrow(g, this);
		}
	}

	/** Paints the arrow of a list at the end of this part. */
	static void paintArrow(Graphics g, Component on) {
		Graphics2D arrow = (Graphics2D) g.create();
		arrow.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		arrow.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		Color colour = UIManager.getColor("ComboBox.buttonArrowColor");
		arrow.setColor(colour == null ? on.getForeground() : colour);
		arrow.setStroke(new BasicStroke(UIScale.scale(1f)));
		float half = UIScale.scale(4f);
		float right = on.getWidth() - UIScale.scale(7f);
		float top = (on.getHeight() - half) / 2;
		Path2D.Float path = new Path2D.Float();
		path.moveTo(right - 2 * half, top);
		path.lineTo(right - half, top + half);
		path.lineTo(right, top);
		arrow.draw(path);
		arrow.dispose();
	}

	/** Six dots, where a line can be taken with the mouse. */
	static final class HandleIcon implements Icon {
		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			g.setColor(UIManager.getColor("Label.disabledForeground"));
			int dot = UIScale.scale(2);
			for (int i = 0; i < 6; i++) {
				g.fillRect(x + i % 2 * 2 * dot, y + i / 2 * 2 * dot, dot, dot);
			}
		}

		@Override
		public int getIconWidth() {
			return UIScale.scale(6);
		}

		@Override
		public int getIconHeight() {
			return UIScale.scale(10);
		}
	}

	/** The scale, and the lines beside it. */
	private final class Grid extends JPanel {

		private static final long serialVersionUID = 1L;

		/** where a dragged line would go, or -1 */
		private int target = -1;

		Grid() {
			super(new GridBagLayout());
		}

		/** Whether the scale is a row above the lines, and whether the picture is below them: what a narrow window needs. */
		private boolean stacked;
		private boolean pictureBelow;
		private JPanel right;
		/** how wide the scale is beside the lines */
		private int scaleWidth;
		/** how wide it is as a row above them */
		private int rowWidth;

		/** Finds the places for this width, and builds the grid again if they are others. */
		void arrange(int width) {
			boolean stackedBefore = stacked;
			boolean belowBefore = pictureBelow;
			find(width);
			if (stacked != stackedBefore || pictureBelow != belowBefore) {
				Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
				boolean here = focused != null && SwingUtilities.isDescendingFrom(focused, this);
				build();
				showTips();
				if (here) {
					focused.requestFocusInWindow();
				}
			}
		}

		private void find(int width) {
			setPictureBelow(false); // as it is measured
			int between = UIScale.scale(20);
			int picture = curves.isVisible() || limits.isVisible() ? curvesBox.getPreferredSize().width + between : 0;
			int middle = right.getPreferredSize().width;
			boolean beside = scaleWidth + between + middle <= width;
			boolean all = scaleWidth + between + middle + picture <= width;
			pictureBelow = !all && Math.max(rowWidth, middle) + picture > width;
			stacked = !all && !(pictureBelow && beside);
			setPictureBelow(pictureBelow);
		}

		/** Below the lines, the picture has its names to its right and its sentences under its start. */
		private void setPictureBelow(boolean below) {
			curves.setNamesBeside(below);
			for (Component each : curvesBox.getComponents()) {
				((JComponent) each).setAlignmentX(below ? LEFT_ALIGNMENT : CENTER_ALIGNMENT);
				if (each != curves && each != limits) {
					((JComponent) each).setBorder(below ? BorderFactory.createEmptyBorder(0, UIScale.scale(14), 0, 0) : null);
				}
			}
			curvesBox.invalidate();
		}

		private JPanel left(boolean row) {
			JPanel left = new JPanel(new GridBagLayout());
			if (lines.getOwnStates() != null) {
				return left; // it has no scale
			}
			int column = 0;
			for (Map.Entry<Field, JTextField> each : scale.entrySet()) {
				JLabel label = new JLabel(word(each.getKey() == Field.LOWEST ? "numberLowest"
						: each.getKey() == Field.HIGHEST ? "numberHighest" : "numberUnit"));
				label.setLabelFor(each.getValue());
				put(left, label, column, 0, 1, 8);
				column += row ? 1 : 0;
				put(left, each.getValue(), column++, row ? 0 : 1, 1, row ? 2 : 8);
			}
			JPanel box = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0)); // its text lines up with the fields
			box.add(whole);
			if (row) {
				put(left, box, column, 0, 1, 8);
			} else {
				put(left, new JLabel(word("numberEmptyEnds")), 0, 2, 3, 8);
				put(left, box, 0, 3, 3, 8);
			}
			return left;
		}

		void build() {
			removeAll();
			rowWidth = left(true).getPreferredSize().width;
			scaleWidth = left(false).getPreferredSize().width;
			right = right();
			find(room);
			JPanel left = left(stacked);
			GridBagConstraints place = new GridBagConstraints(); // everything stays at the top and at the start
			place.anchor = GridBagConstraints.FIRST_LINE_START;
			place.gridx = 0;
			place.gridy = 0;
			add(left, place);
			place.gridx = stacked ? 0 : 1;
			place.gridy = stacked ? 1 : 0;
			Insets apart = new Insets(0, UIScale.scale(20), 0, 0); // the scale, the lines and the picture stand apart
			place.insets = stacked || lines.getOwnStates() != null ? new Insets(0, 0, 0, 0) : apart;
			add(right, place);
			place.insets = pictureBelow ? place.insets : apart;
			place.gridx += pictureBelow ? 0 : 1;
			place.gridy = pictureBelow ? 2 : 0;
			place.gridheight = pictureBelow ? 1 : 2; // it starts beside the scale, also where that is a row of its own
			add(curvesBox, place);
			place.gridheight = 1;
			place.weightx = 1;
			place.weighty = 1;
			place.gridy = 3;
			place.gridx = 3;
			add(new JLabel(), place);
			revalidate();
			repaint();
			listener.arranged();
		}

		private JPanel right() {
			JPanel right = new JPanel(new GridBagLayout());
			if (lines.isText()) {
				JPanel above = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0)); // seen also when the text is long
				above.add(asLines);
				above.add(Box.createHorizontalStrut(UIScale.scale(12)));
				above.add(hint);
				put(right, above, 0, 0, 1, 4);
				put(right, areaBox, 0, 1, 1, 8);
				return right;
			}
			if (isOfStates()) {
				put(right, chances, 0, 0, 7, 0);
				putLinks(right, 1);
				return right;
			}
			boolean several = rows.size() > 1;
			if (several) {
				put(right, whenHeader, 1, 0, 1, 4);
				put(right, usedHeader, 6, 0, 1, 12);
			}
			put(right, shapeHeader, 2, 0, 1, 8);
			put(right, firstHeader, 3, 0, 1, 8);
			put(right, secondHeader, 4, 0, 1, 8);
			shapeHeader.setLabelFor(rows.get(0).shape);
			for (int i = 0; i < rows.size(); i++) {
				Row row = rows.get(i);
				boolean last = i == rows.size() - 1;
				if (!last) {
					put(right, row.handle, 0, i + 1, 1, 4);
					put(right, row.when, 1, i + 1, 1, 4, GridBagConstraints.HORIZONTAL); // all as wide as the widest
					put(right, row.remove, 5, i + 1, 1, 2);
				} else if (several) {
					put(right, row.otherwise, 1, i + 1, 1, 6);
				}
				put(right, row.shape, 2, i + 1, 1, 8);
				put(right, row.fields.get(Field.FIRST), 3, i + 1, 1, 8);
				put(right, row.fields.get(Field.SECOND), 4, i + 1, 1, 8);
				if (several) {
					put(right, row.used, 6, i + 1, 1, 12);
				}
			}
			putLinks(right, rows.size() + 1);
			return right;
		}

		private void putLinks(JPanel right, int y) {
			JPanel links = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
			for (JButton link : isOfStates() ? new JButton[] { addLimit, add, asText } : new JButton[] { add, allCases, asText }) {
				links.add(link);
				if (link != asText && (link == allCases || link.isVisible())) {
					links.add(Box.createHorizontalStrut(UIScale.scale(12)));
				}
			}
			put(right, links, 0, y, 7, 4);
			put(right, hint, 0, y + 1, 7, 8);
		}

		void showTarget(int line) {
			target = line;
			repaint();
		}

		@Override
		protected void paintChildren(Graphics g) {
			super.paintChildren(g);
			if (target >= 0) {
				Row row = rows.get(target);
				Rectangle place = SwingUtilities.convertRectangle(row.shape.getParent(),
						row.when.getBounds().union(row.remove.getBounds()), this);
				g.setColor(UIManager.getColor("Component.focusColor"));
				g.drawRoundRect(place.x - 2, place.y - 2, place.width + 3, place.height + 3, 6, 6);
			}
		}
	}

	/** @return the line at the place of the mouse, which isn't the last one */
	private int target(MouseEvent e, int from) {
		Component handle = rows.get(from).handle;
		Point at = SwingUtilities.convertPoint(handle, e.getPoint(), handle.getParent());
		int nearest = from;
		for (int i = 0; i < rows.size() - 1; i++) {
			if (Math.abs(centre(i) - at.y) < Math.abs(centre(nearest) - at.y)) {
				nearest = i;
			}
		}
		return nearest;
	}

	private int centre(int line) {
		Component when = rows.get(line).when;
		return when.getY() + when.getHeight() / 2;
	}

	/** Moves a line, with the focus. */
	private void moveLine(int from, int to) {
		commit();
		CaseLines moved = from < 0 ? lines : lines.withLineMoved(from, to);
		if (moved != lines) {
			changed(moved, null);
			current = to;
			showPicture();
			rows.get(to).when.requestFocusInWindow();
			showSentences();
		}
	}

	private void openEditor(int line) {
		openEditor(rows.get(line).when, () -> lines.getWhen(line), when -> lines.withWhen(line, when));
	}

	/**
	 * @param before gives the conditions, after what is typed was applied
	 * @param changing makes the lines with the conditions that the user has chosen
	 */
	private void openEditor(JComponent opener, Supplier<List<Condition>> before, Function<List<Condition>, CaseLines> changing) {
		if (editor != null) {
			closeEditor(true);
			return;
		}
		commit();
		editor = new ConditionEditor(lines, before.get(), when -> {
			editor = null;
			changed(changing.apply(when), null);
		}, () -> editor = null);
		editor.open(opener);
	}

	private void closeEditor(boolean apply) {
		if (editor != null) {
			editor.close(apply);
		}
	}

	private boolean isPossible(Shape value) {
		return value != Shape.NORMAL || lines == null || !lines.isWhole();
	}

	private void shapeChosen(int line) {
		Shape chosen = (Shape) rows.get(line).shape.getSelectedItem();
		if (filling || chosen == lines.getShape(line)) {
			return;
		}
		if (!isPossible(chosen)) {
			fill();
			return;
		}
		commit();
		changed(lines.withShape(line, chosen), null);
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
		closeEditor(true);
		for (Map.Entry<Field, JTextField> each : scale.entrySet()) {
			if (lines.getOwnStates() == null) {
				commit(0, each.getKey(), each.getValue());
			}
		}
		if (lines.isText() && !area.getText().trim().equals(lines.getText(Field.TEXT))) {
			changed(lines.with(Field.TEXT, area.getText()), Field.TEXT);
		}
		if (isOfStates()) {
			chances.commit();
		}
		for (int i = 0; i < rows.size(); i++) {
			for (Map.Entry<Field, JTextField> each : rows.get(i).fields.entrySet()) {
				commit(i, each.getKey(), each.getValue());
			}
		}
	}

	private void commit(int line, Field field, JTextField text) {
		if (!text.getText().trim().equals(lines.getText(line, field))) {
			changed(lines.with(line, field, text.getText()), field);
		}
	}

	/** Applies what was typed, and then nothing more: another node is shown. */
	void close() {
		commit();
		closed = true;
	}

	/** @return whether the line names something that went away, and can go too; the last one is always needed */
	private boolean canRemove(Mistake mistake) {
		return !lines.isText() && mistake.getProblem().isAboutNodesAbove() && mistake.getLine() < lines.getLineCount() - 1;
	}

	/** Puts in what the button of the title line says. */
	private void correct() {
		commit();
		List<Mistake> mistakes = lines.getMistakes();
		if (mistakes.isEmpty()) {
			return;
		}
		Mistake mistake = mistakes.get(0);
		if (mistake.getCorrected() == null && canRemove(mistake)) {
			changed(isOfStates() ? lines.withoutCase(mistake.getLine()) : lines.withoutLine(mistake.getLine()), null);
			getWrongField().requestFocusInWindow();
		} else if (mistake.getCorrected() != null) {
			changed(lines.with(mistake.getLine(), mistake.getField(), mistake.getCorrected()), mistake.getField());
			getWrongField(mistake).requestFocusInWindow();
		}
	}

	/**
	 * Shows these lines.
	 * @param following whether the average and the standard deviation follow the ends
	 * @param refusal why the table can't be calculated, and in a second line what to do; or null
	 */
	void show(CaseLines now, boolean following, String refusal) {
		this.lines = now;
		this.following = following;
		this.refusal = refusal;
		buildRows();
		current = Math.min(current, rows.size() - 1);
		fill();
		scale.values().forEach(field -> mark(field, null));
		mark(areaBox, null);
		underline(null);
		for (Row row : rows) {
			row.fields.values().forEach(field -> mark(field, null));
			mark(row.when, null);
		}
		List<Mistake> mistakes = lines.getMistakes();
		if (isOfStates()) {
			chances.parts().forEach(part -> mark(part, null));
		}
		for (Mistake mistake : mistakes) {
			if (isOfStates()) {
				chances.parts(mistake).forEach(part -> mark(part, text(mistake)));
				continue;
			}
			JComponent wrong = part(mistake.getLine(), mistake.getField());
			mark(wrong, text(mistake));
			if (mistake.getField() == Field.TEXT) {
				area.setToolTipText(text(mistake));
				underline(mistake);
			}
			if (mistake.getProblem() == Problem.ENDS_ORDER) {
				mark(scale.get(Field.LOWEST), text(mistake));
			} else if (mistake.getProblem() == Problem.UNIFORM_ORDER && mistake.getField() == Field.SECOND) {
				mark(part(mistake.getLine(), Field.FIRST), text(mistake));
			}
		}
		String use = mistakes.isEmpty() ? null : mistakes.get(0).getUse();
		boolean remove = use == null && !mistakes.isEmpty() && canRemove(mistakes.get(0));
		correct.setVisible(use != null || remove);
		correct.setText(remove ? word("distributionRemove") : use == null ? "" : GraphPane.text("distributionUse", use));
		boolean linesPossible = lines.asLines() != null;
		correct.setToolTipText(remove ? GraphPane.text("distributionRemoveToolTip", words(mistakes.get(0).getLine())) : null);
		asLines.setEnabled(linesPossible);
		asLines.setToolTipText(linesPossible || lines.getObstacle() != null ? null : word("distributionAsNeedsRight"));
		asText.setEnabled(mistakes.isEmpty());
		String noCases = lines.getOwnStates() != null ? null : mistakes.isEmpty() ? CasesWindow.whyNot(lines) : word("distributionAsNeedsRight");
		allCases.setVisible(lines.getOwnStates() == null && lines.getCaseCount() > 1);
		allCases.setText(GraphPane.text("casesShow", lines.getCaseCount()));
		allCases.setEnabled(noCases == null);
		allCases.setToolTipText(noCases);
		asText.setToolTipText(mistakes.isEmpty() ? word("distributionAsTextToolTip") : word("distributionAsNeedsRight"));
		showTips();
		showSentences();
	}

	/** Says that an end can be left empty where the row has no room for that sentence; a mistake comes first. */
	private void showTips() {
		String tip = word("numberEmptyEnds");
		for (Field field : new Field[] { Field.LOWEST, Field.HIGHEST }) {
			String now = scale.get(field).getToolTipText();
			if (now == null || now.equals(tip)) {
				scale.get(field).setToolTipText(grid.stacked ? tip : null);
			}
		}
	}

	private JComponent part(int line, Field field) {
		return field.isScale() ? scale.get(field) : field == Field.TEXT ? areaBox
				: field == Field.WHEN ? rows.get(line).when : rows.get(line).fields.get(field);
	}

	/** @param mistake what is wrong, or null for nothing */
	private static void mark(JComponent part, String mistake) {
		part.putClientProperty("JComponent.outline", mistake == null ? null : CanvasPalette.current().warning());
		if (mistake != null || !(part instanceof JButton)) { // the button's tooltip has the conditions
			part.setToolTipText(mistake);
		}
	}

	/** What is said about the line that the user is in, or else about the first one with plain numbers. */
	void showSentences() {
		List<Mistake> mistakes = lines.getMistakes();
		int about = current >= 0 ? current : 0;
		boolean states = lines.getOwnStates() != null;
		boolean unknown = states || lines.getLineCount() == 0; // there is only a text
		for (int i = 0; i < lines.getLineCount() && !states && current < 0 && !lines.hasPlainNumbers(about); i++) {
			about = i;
		}
		boolean wrong = !mistakes.isEmpty() || refusal != null;
		if (isOfStates()) {
			boolean room = chances.hasRoomForLimit();
			addLimit.setEnabled(room);
			addLimit.setToolTipText(room ? null : word("limitsNoRoom"));
		}
		title.setText(!mistakes.isEmpty() ? "! " + text(mistakes.get(0)) : refusal != null ? "! " + refusal.split("\n")[0]
				: !states ? kept(about) : lines.isText() ? " " : word("limitsFull"));
		title.getAccessibleContext().setAccessibleName(title.getText().replaceFirst("^[!\u2713] ", ""));
		title.setForeground(wrong ? CanvasPalette.current().warning() : null); // null is the colour of the panel
		title.setFont(getFont().deriveFont(wrong ? Font.BOLD : Font.PLAIN));
		String unused = aboutUnused();
		String first = rows.size() > 1 || isOfStates() && lines.getCaseStart(lines.getLineCount() - 1) > 0 ? word("distributionFirstMatch") : following ? word("distributionStarting")
				: lines.isText() ? aboutText() : " ";
		hint.setText((unused + " " + first).trim().isEmpty() ? " " : (unused + " " + first).trim());
		hint.setToolTipText(unused.isEmpty() ? null : hint.getText()); // it can be longer than a narrow window
		String names = mistakes.isEmpty() ? null : aboutNames(lines, owner.get(), mistakes.get(0));
		String[] most = unknown ? null : lines.getTwoInThree(about);
		sentence.setText(names != null ? names : goesOnWithoutMarked() ? word("distributionWithoutMarked")
				: wrong ? way() + word("distributionUnused") : states ? aboutLimits() : most == null ? " "
				: GraphPane.text("distributionTwoInThree", lines.getText(about, Field.SECOND), most[0], most[1]));
		listener.arranged();
	}

	/** @return what to do about the refusal, if it says that; the title line has no room for it */
	private String way() {
		int end = refusal == null || !lines.getMistakes().isEmpty() ? -1 : refusal.indexOf('\n');
		return end < 0 ? "" : refusal.substring(end + 1) + " ";
	}

	/** @return what lines with limits mean, or that one of them changes nothing: the one the user is in, or else the first */
	private String aboutLimits() {
		if (lines.isText() || lines.getLimited() == null) {
			return " ";
		}
		List<Mistake> outside = lines.getLimitsOutside();
		return outside.isEmpty() ? GraphPane.text("limitsSentence", lines.getLimited().getName())
				: text(outside.stream().filter(each -> each.getLine() == chances.getCurrent()).findFirst().orElse(outside.get(0)));
	}

	/** @return whether only lines are marked that name something that went away, and the network has all others */
	private boolean goesOnWithoutMarked() {
		return used != null && !lines.getMistakes().isEmpty() && !lines.isText() && used.endsLike(lines)
				&& used.equals(lines.withoutWhatIsGone());
	}

	/** @return that a node above isn't used yet, so that nobody wonders why its arc changes nothing; else an empty text */
	private String aboutUnused() {
		List<String> unused = lines.getUnused();
		return unused.isEmpty() ? "" : unused.size() == 1 ? GraphPane.text("distributionNotUsedYet", unused.get(0))
				: GraphPane.text("distributionSeveralNotUsedYet", String.join(", ", unused.subList(0, Math.min(NAMED_NODES, unused.size())))
						+ (unused.size() > NAMED_NODES ? " \u2026" : ""));
	}

	/** @return which name in a formula is wrong, and which ones it can use, if there are any; else null */
	static String aboutNames(CaseLines lines, String owner, Mistake mistake) {
		if (mistake.getProblem() != Problem.UNKNOWN_NAME) {
			return null;
		}
		List<String> names = new ArrayList<String>();
		lines.getParents().stream().filter(each -> lines.isText() || each.isNumber()).limit(NAMED_NODES)
				.forEach(each -> names.add(each.getName()));
		return names.isEmpty() ? GraphPane.text("distributionNamesNone", mistake.getAbout().get(0), owner)
				: GraphPane.text(lines.isText() ? "distributionNamesText" : "distributionNames",
				mistake.getAbout().get(0), owner, String.join(", ", names));
	}

	/** @return why there are no lines for the text, or how its numbers are written where that is another way than in the lines */
	private String aboutText() {
		if (lines.getObstacle() != null) {
			return GraphPane.text("distributionLinesOff", word("obstacle." + lines.getObstacle()));
		}
		return CaseLines.write(0.5, Locale.getDefault()).indexOf(',') > 0 ? word("distributionTextPoint") : " ";
	}

	/** The user can type the name of this state. */
	void goToState(int state) {
		if (isOfStates()) {
			chances.goToState(state);
		}
	}

	/** @return the field to correct first; in the text, the caret goes to the place */
	JComponent getWrongField() {
		List<Mistake> mistakes = lines.getMistakes();
		return !mistakes.isEmpty() ? getWrongField(mistakes.get(0)) : lines.isText() ? area : isOfStates() ? chances.getFirst() : rows.get(0).fields.get(Field.FIRST);
	}

	private JComponent getWrongField(Mistake mistake) {
		if (mistake.getField() != Field.TEXT) {
			return isOfStates() ? chances.part(mistake) : part(mistake.getLine(), mistake.getField());
		}
		if (mistake.getPosition() >= 0) {
			area.setCaretPosition(inArea(mistake.getPosition()));
			followCaret();
		}
		return area;
	}

	/** @param shown the curves of the lines that the network uses, or null if there are none */
	void showCurves(LineCurves shown, CaseLines used) {
		this.found = shown;
		this.used = used;
		showSentences(); // they say what the network goes on with
		showPicture();
		grid.arrange(room);
	}

	/** The line that the user is in has its curve. */
	private void showPicture() {
		if (used == null) {
			return;
		}
		if (used.getOwnStates() != null) {
			showLimits();
			return;
		}
		LineCurves shown = found == null ? null : found.at(used.getLineCount() == rows.size() ? current : -1);
		List<String> names = new ArrayList<String>();
		if (shown != null && used.getLineCount() > 1) {
			for (Curve each : shown.getCurves()) {
				String name = each.getLine() == used.getLineCount() - 1 ? word("distributionOtherwise") : words(used, each.getLine());
				names.add(each.getOtherValues().isEmpty() ? name : name + " (" + values(used, each.getOtherValues()) + ")");
			}
		}
		curves.show(shown, names, used.getLineCount() - 1, used::write);
		curvesBox.setVisible(shown != null);
		String at = shown == null || shown.getValues().isEmpty() ? " " : GraphPane.text("curveWhen", values(used, shown.getValues()));
		String unit = used.getText(Field.UNIT).isEmpty() ? "" : " " + used.getText(Field.UNIT);
		String some = shown != null && shown.getCurves().size() < used.getLineCount()
				? GraphPane.text("curveSome", shown.getCurves().size(), used.getLineCount()) : "";
		String part = shown == null || shown.isEverything() ? ""
				: GraphPane.text("curvePart", used.write(shown.getLow()), used.write(shown.getHigh()) + unit);
		curvesAt.setText(at);
		curvesAt.setVisible(!at.equals(" "));
		curvesSome.setText(some);
		curvesSome.setVisible(!some.isEmpty());
		curvesPart.setText(part);
		curvesPart.setVisible(!part.isEmpty());
		listener.arranged();
	}

	/** The limits of the case that the user is in, in the curves of the number above, which is what was found for this node. */
	private void showLimits() {
		boolean possible = found != null && lines.getMistakes().isEmpty() && lines.getLineCount() > 0 && lines.getLimited() != null;
		int current = chances.getCurrent();
		int line = !possible ? 0 : current < 0 || current >= lines.getLineCount() ? lines.getLineCount() - 1 : current;
		while (line != current && line > 0 && possible && !lines.isStepPossible(line)) {
			line--; // the user is in no line, so this is about the last one that can happen
		}
		List<Double> at = new ArrayList<Double>();
		List<String> names = new ArrayList<String>();
		for (int i = possible ? lines.getCaseStart(line) : 1; possible && i <= lines.getCaseEnd(line); i++) {
			int most = lines.getMostLikely(i);
			names.add(most < 0 ? "" : lines.getOwnStates().get(most));
			if (i < lines.getCaseEnd(line)) {
				at.add(lines.getLimitValue(i));
			}
		}
		curves.setVisible(false);
		String most = possible ? ChanceLines.mostLikely(lines, line) : " ";
		limits.show(possible ? found : null, at, names, possible ? line - lines.getCaseStart(line) : 0, used::write, most);
		curvesBox.setVisible(possible);
		curvesAt.setText(most);
		curvesAt.setVisible(possible);
		curvesSome.setVisible(false);
		String unit = !possible || lines.getLimited().getUnit().isEmpty() ? "" : " " + lines.getLimited().getUnit();
		curvesPart.setVisible(possible && !found.isEverything());
		curvesPart.setText(!curvesPart.isVisible() ? " "
				: GraphPane.text("curvePart", used.write(found.getLow()), used.write(found.getHigh()) + unit));
		listener.arranged();
	}

	static String values(CaseLines used, Map<String, Double> values) {
		List<String> texts = new ArrayList<String>();
		values.forEach((name, value) -> {
			String unit = used.getParents().stream().filter(each -> each.getName().equals(name)).map(Parent::getUnit).findFirst().orElse("");
			texts.add(GraphPane.text("curveIs", name, used.write(value) + (unit.isEmpty() ? "" : " " + unit)));
		});
		return String.join(", ", texts);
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
			if (lines.getOwnStates() == null) {
				scale.forEach((field, text) -> fill(text, lines.getText(field)));
			}
			if (lines.isText()) {
				boolean first = area.getText().isEmpty() && !steps.canUndo();
				if (!area.getText().trim().equals(lines.getText(Field.TEXT))) {
					fill(area, lines.getText(Field.TEXT));
				}
				if (first || refusal == null && lines.getMistakes().isEmpty()) {
					steps.discardAllEdits(); // it is used now, and Undo is the one of the network
				}
				area.setToolTipText(applyTip);
				area.setRows(Math.max(LEAST_TEXT_ROWS, Math.min(MOST_TEXT_ROWS, area.getLineCount())));
				areaBox.setMinimumSize(areaBox.getPreferredSize());
				areaBox.revalidate();
				if (lines.getOwnStates() == null) {
					fillWhole(lines.hasNormal());
				}
				return;
			}
			if (isOfStates()) {
				return; // they show themselves
			}
			boolean normal = false;
			boolean uniform = false;
			List<Use> uses = rows.size() > 1 ? lines.getUses() : null;
			for (int i = 0; i < rows.size(); i++) {
				Row row = rows.get(i);
				boolean isNormal = lines.getShape(i) == Shape.NORMAL;
				normal |= isNormal;
				uniform |= !isNormal;
				row.shape.setSelectedItem(lines.getShape(i));
				String place = rows.size() == 1 ? "" : ", " + (i == rows.size() - 1 ? word("distributionOtherwise") : words(i));
				row.shape.getAccessibleContext().setAccessibleName(word("distributionShape") + place);
				for (Map.Entry<Field, JTextField> each : row.fields.entrySet()) {
					fill(each.getValue(), lines.getText(i, each.getKey()));
					each.getValue().getAccessibleContext().setAccessibleName(header(each.getKey(), isNormal) + place);
				}
				if (i < rows.size() - 1) {
					showWhen(row.when, words(i));
				}
				showUse(row.used, uses == null ? null : uses.get(i));
				String heard = rows.size() == 1 ? null : place(i, uses == null ? null : uses.get(i));
				row.when.getAccessibleContext().setAccessibleDescription(heard);
				row.shape.getAccessibleContext().setAccessibleDescription(heard);
			}
			showUsedHeader(usedHeader, uses);
			for (Field field : new Field[] { Field.FIRST, Field.SECOND }) {
				JLabel header = field == Field.FIRST ? firstHeader : secondHeader;
				header.setText(normal && uniform ? header(field, true) + " / " + header(field, false) : header(field, normal));
				header.setLabelFor(rows.get(0).fields.get(field));
			}
			secondHeader.setToolTipText(normal ? word("distributionDeviationToolTip") : null);
			fillWhole(normal);
		} finally {
			filling = false;
		}
	}

	private void fillWhole(boolean normal) {
		whole.setSelected(lines.isWhole());
		whole.setEnabled(!normal || lines.isWhole()); // a text can have both, and then this is a way out
		whole.setToolTipText(normal ? word("normalNotWhole") : null);
	}

	private static void fill(JTextComponent field, String text) {
		if (!field.getText().equals(text)) {
			field.setText(text);
			field.setCaretPosition(0); // a long formula shows how it starts
		}
	}

	static String header(Field field, boolean normal) {
		return word(field == Field.FIRST ? normal ? "distributionAverage" : "distributionFrom"
				: normal ? "distributionDeviation" : "distributionTo");
	}

	static void showWhen(JButton when, String words) {
		when.setText(words);
		when.setPreferredSize(null);
		Dimension size = when.getPreferredSize();
		when.setPreferredSize(new Dimension(Math.max(UIScale.scale(130), Math.min(size.width, UIScale.scale(WIDEST_WHEN))), size.height));
		when.setMinimumSize(when.getPreferredSize());
		when.setToolTipText(words);
		when.getAccessibleContext().setAccessibleName(word("distributionWhen") + " " + words);
	}

	/** Nothing is counted while something is marked; then the heading is empty too, but keeps its place. */
	static void showUsedHeader(JLabel header, List<Use> uses) {
		header.setText(uses == null ? " " : word("distributionUsedFor"));
	}

	static void showUse(JLabel label, Use use) {
		boolean never = use != null && use.getCases() == 0;
		label.setText(use == null ? " " : never ? word("usedNever")
				: GraphPane.text((use.isPart() ? "usedPart" : "used") + (use.getCases() == 1 ? "One" : "Many"), use.getCases()));
		Color colour = never ? CanvasPalette.current().warning() : null;
		label.setForeground(colour);
	}

	/** @return what a screen reader says about a line: Line 2 of 4, used for 2 cases */
	private String place(int line, Use use) {
		String key = use == null ? "lineOf" : use.getCases() == 0 ? "lineOfNever" : "lineOfUsed";
		return GraphPane.text(key, line + 1, rows.size(), rows.get(line).used.getText());
	}

	/** @return the conditions of a line, in words: Type = press and Load below 50 kW */
	private String words(int line) {
		return words(lines, line);
	}

	private static String words(CaseLines lines, int line) {
		return words(lines, lines.getWhen(line));
	}

	static String words(CaseLines lines, List<Condition> when) {
		List<String> words = new ArrayList<String>();
		for (Condition each : when) {
			String unit = lines.getParents().stream().filter(parent -> parent.getName().equals(each.getParent())).map(Parent::getUnit)
					.findFirst().orElse("");
			String after = unit.isEmpty() ? "" : " " + unit;
			switch (each.getRelation()) {
			case IS:
			case IS_NOT:
				words.add(each.getParent() + (each.getRelation() == Relation.IS ? " = " : " \u2260 ")
						+ each.getState());
				break;
			case BELOW:
				words.add(GraphPane.text("conditionBelow", each.getParent(), each.getHigh() + after));
				break;
			case FROM:
				words.add(GraphPane.text("conditionFrom", each.getParent(), each.getLow() + after));
				break;
			default:
				words.add(GraphPane.text("conditionBetween", each.getParent(), each.getLow(), each.getHigh() + after));
			}
		}
		return String.join(" " + word("conditionAnd") + " ", words);
	}

	static String text(Mistake mistake) {
		String key = "numberProblem." + mistake.getProblem();
		List<String> about = mistake.getAbout();
		if (mistake.getProblem() == Problem.NOT_A_FORMULA) {
			key += about.get(0).isEmpty() ? ".END" : "";
			about = Collections.singletonList(beginning(about.get(0)));
		}
		if (mistake.getField() == Field.TEXT && resource.containsKey(key + ".TEXT")) {
			key += ".TEXT";
		}
		return about.isEmpty() ? word(key) : GraphPane.text(key, about.toArray());
	}

	/** @return the first words of a long text, in one line */
	private static String beginning(String text) {
		String line = text.replaceAll("\\s+", " ");
		return line.length() <= LONGEST_REST ? line : line.substring(0, LONGEST_REST).trim() + "\u2026";
	}

	/** @return that the values are kept between the ends, if there are two */
	private String kept(int line) {
		String low = lines.getText(Field.LOWEST);
		String high = lines.getText(Field.HIGHEST);
		if (low.isEmpty() || high.isEmpty()) {
			return " ";
		}
		String unit = lines.getText(Field.UNIT);
		String end = unit.isEmpty() ? high : high + " " + unit;
		String average = lines.getLineCount() == 0 ? null : lines.getMovedAverage(line);
		return average == null ? GraphPane.text("numberKept", low, end) : GraphPane.text("numberKeptMoved", low, end, average);
	}
}
