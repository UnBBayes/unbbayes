package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.FocusAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToolTip;

import com.formdev.flatlaf.ui.FlatUIUtils;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;
import unbbayes.prs.Node;

/**
 * A few nodes, each with a value: what was observed, or what a node depends on (MEBN editor 2.0, #2881; made so that
 * Core 5.0's list of evidence, #2989, can use it). The nodes can stand in groups with a title, such as the ones that the user added and
 * the ones that a file brought. A long group shows its first rows and <b>Show all</b>.
 * <p>
 * A click on a row chooses its node. The ✕ of a row that can be taken back takes it back. Every row and every ✕ is a
 * button, so Tab goes through them.
 * <p>
 * Use it on the interface thread, like every Swing component.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public class NodeValueList extends JPanel {

	private static final long serialVersionUID = 1L;

	/** How a row shows that its node is observed. */
	public enum Mark {
		/** It doesn't. */
		NONE,
		/** With the green check before the name, in a list of the evidence. */
		CHECK,
		/** With an empty circle before the name, for evidence that isn't counted yet. */
		WAITS,
		/** With a small ✓ after the value, in a list that also has other nodes. */
		TICK
	}

	/** One node of the list. */
	public static final class Row {
		private final Node node;
		private final String name, value, hint;
		private final Mark mark;
		private final boolean removable;
		private final transient Icon shape;
		private final String note;

		/**
		 * @param hint      its tooltip; null for the name and the value when they are cut
		 * @param removable whether it has a ✕
		 */
		public Row(Node node, String name, String value, String hint, Mark mark, boolean removable) {
			this(node, name, value, hint, mark, removable, null);
		}

		/** @param shape what stands before the name, such as the shape of the node's kind; null for nothing */
		Row(Node node, String name, String value, String hint, Mark mark, boolean removable, Icon shape) {
			this(node, name, value, hint, mark, removable, shape, null);
		}

		/** @param note a few words before the value. They are left out when the name needs their room, and then the tooltip has them; null for none */
		Row(Node node, String name, String value, String hint, Mark mark, boolean removable, Icon shape, String note) {
			this.shape = shape;
			this.note = note;
			this.node = node;
			this.name = name;
			this.value = value;
			this.hint = hint;
			this.mark = mark;
			this.removable = removable;
		}
	}

	/** Some rows under a title. */
	public static final class Group {
		private final String title;
		private final int first;
		private final List<Row> rows;
		private final String action;
		private final transient Runnable run;

		/**
		 * @param title null for none
		 * @param first how many rows show before the user asks for all of them
		 */
		public Group(String title, int first, List<Row> rows) {
			this(title, first, rows, null, null);
		}

		/** @param action the words of a link beside the title, for something that is done to the whole group; @param run does it */
		public Group(String title, int first, List<Row> rows, String action, Runnable run) {
			this.title = title;
			this.first = first;
			this.rows = new ArrayList<Row>(rows);
			this.action = action;
			this.run = run;
		}
	}

	private static final int ROW_HEIGHT = 25;

	private final String all, takeBack, observedWord;
	private List<Group> groups = Collections.emptyList();
	private transient JButton focused;
	/** Its row is filled, as the selected one of a list is. */
	private transient Node selected;
	private final String selectedWord;
	/** The room at the sides of a row, inside its fill. */
	private int left = 5, right = 5;
	/** The titles of the groups that show all their rows. */
	private final Set<String> open = new HashSet<String>();
	private transient Consumer<Node> chooser = node -> { };
	private transient Consumer<Node> remover = node -> { };

	/** An empty list in the program's language. */
	public NodeValueList() {
		this(unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.gui.resources.GuiResources.class.getName()));
	}

	/** @param resource the words, from {@code unbbayes.gui.resources.GuiResources} */
	NodeValueList(ResourceBundle resource) {
		all = resource.getString("nodeValuesAll");
		takeBack = resource.getString("nodeValuesTakeBack");
		observedWord = resource.getString("nodeObserved");
		selectedWord = resource.getString("nodeSelected");
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
	}

	/** @param chooser is told which node the user clicked */
	public void setChooser(Consumer<Node> chooser) {
		this.chooser = chooser;
	}

	/** @param remover is told which node's ✕ the user clicked */
	public void setRemover(Consumer<Node> remover) {
		this.remover = remover;
	}

	/** Shows these groups. A group that showed all its rows still does, if it has the same title. */
	public void setGroups(List<Group> groups) {
		this.groups = new ArrayList<Group>(groups);
		fill();
	}

	/** For a list whose rows line up with those of the node list: their fill, their icon and their value. */
	void setSides(int left, int right) {
		this.left = left;
		this.right = right;
		fill();
	}

	/**
	 * Marks the row of this node as selected, and scrolls to it. A screen reader hears it in the row's name.
	 *
	 * @param node null, or a node with no row, for none
	 */
	void setSelected(Node node) {
		if (node == selected) {
			return;
		}
		selected = node;
		for (JButton button : named("nodeValue")) {
			RowButton row = (RowButton) button;
			row.getAccessibleContext().setAccessibleName(row.whole());
			if (row.row.node == node) {
				// once the list is laid out: the row may be new
				SwingUtilities.invokeLater(() -> row.scrollRectToVisible(new Rectangle(row.getSize())));
			}
		}
		repaint();
	}

	/**
	 * Makes the rows again. The buttons are new then, so the focus goes to the one that stands for the button that had it: the same row, or after a
	 * ✕ the next row that can be taken back.
	 */
	private void fill() {
		JButton before = focused;
		focused = null; // the old one says that it lost the focus only later
		int cross = named("takeBack").indexOf(before);
		makeRows();
		if (before == null) {
			return;
		}
		List<JButton> crosses = named("takeBack"), rows = named("nodeValue");
		JButton next = rows.isEmpty() ? null : rows.get(0);
		if (cross >= 0 && !crosses.isEmpty()) {
			next = crosses.get(Math.min(cross, crosses.size() - 1));
		} else if (before instanceof RowButton) {
			for (JButton row : rows) {
				if (((RowButton) row).row.node == ((RowButton) before).row.node) {
					next = row;
				}
			}
		}
		focus(next);
	}

	/** @param button null for none */
	private void focus(JButton button) {
		focused = button;
		if (button != null) {
			button.requestFocusInWindow();
		}
	}

	/** @return the button that has the focus or is getting it, or null */
	JButton getFocused() {
		return focused;
	}

	/** @return the buttons of this name, from the top */
	private List<JButton> named(String name) {
		List<JButton> found = new ArrayList<JButton>();
		collect(this, name, found);
		return found;
	}

	private static void collect(Container parent, String name, List<JButton> found) {
		for (Component child : parent.getComponents()) {
			if (name.equals(child.getName())) {
				found.add((JButton) child);
			} else if (child instanceof Container) {
				collect((Container) child, name, found);
			}
		}
	}

	private <B extends JButton> B followed(B button) {
		button.addFocusListener(new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				focused = button;
			}

			@Override
			public void focusLost(FocusEvent e) {
				if (focused == button && !e.isTemporary()) {
					focused = null;
				}
			}
		});
		return button;
	}

	private void makeRows() {
		removeAll();
		for (Group group : groups) {
			if (group.title != null) {
				JLabel title = new CutLabel();
				title.setText(group.title);
				title.setFont(PartButton.font(Font.PLAIN, 12));
				title.setForeground(CanvasPalette.current().mutedText());
				title.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(getComponentCount() == 0 ? 0 : 8), 0, UIScale.scale(2), 0));
				if (group.action == null) {
					addLine(title);
				} else {
					JButton link = followed(link(group.action));
					link.setName("nodeValuesAction");
					link.addActionListener(e -> group.run.run());
					JPanel head = new Line();
					head.add(title, BorderLayout.CENTER);
					head.add(link, BorderLayout.EAST);
					addLine(head);
				}
			}
			// one more row takes no more room than the link
			boolean whole = open.contains(String.valueOf(group.title)) || group.rows.size() <= group.first + 1;
			for (Row row : whole ? group.rows : group.rows.subList(0, group.first)) {
				addRow(row);
			}
			if (!whole) {
				JButton link = followed(link(MessageFormat.format(all, String.valueOf(group.rows.size()))));
				link.setName("nodeValuesAll");
				link.addActionListener(e -> {
					open.add(String.valueOf(group.title));
					fill();
					for (JButton row : named("nodeValue")) {
						if (((RowButton) row).row == group.rows.get(group.first)) {
							focus(row);
						}
					}
				});
				addLine(link);
			}
		}
		revalidate();
		repaint();
	}

	static JButton link(String words) {
		JButton link = new LinkButton(words);
		link.putClientProperty("JButton.buttonType", "borderless");
		link.putClientProperty("FlatLaf.style", "foreground:$Component.linkColor;margin:1,0,1,0");
		link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		return link;
	}

	private static final FontRenderContext SHARP = new FontRenderContext(AffineTransform.getScaleInstance(2, 2), true, false);

	/** @return how much wider that text is on a sharp screen than it is measured, which would cut its last letter */
	static int sharpExtra(JComponent part, String text) {
		double sharp = part.getFont().getStringBounds(text, SHARP).getWidth();
		return Math.max(0, (int) Math.ceil(sharp) - part.getFontMetrics(part.getFont()).stringWidth(text));
	}

	/**
	 * A link with room for its words on a sharper screen too: letters are measured at one pixel to the point, and drawn at two
	 * they can be a little wider, so that the last one was cut.
	 */
	private static class LinkButton extends JButton {

		private static final long serialVersionUID = 1L;

		LinkButton(String words) {
			super(words);
		}

		@Override
		public Dimension getPreferredSize() {
			Dimension size = super.getPreferredSize();
			size.width += sharpExtra(this, getText());
			return size;
		}

		@Override
		public Dimension getMinimumSize() {
			return getPreferredSize();
		}
	}

	/** The ✕ of a row. A double-click is one click: after the first one, the ✕ of the next row is under the pointer. */
	private static class CrossButton extends JButton {

		private static final long serialVersionUID = 1L;

		CrossButton() {
			super(new SidePanel.Cross());
		}

		@Override
		protected void processMouseEvent(MouseEvent e) {
			if (e.getID() != MouseEvent.MOUSE_PRESSED || e.getClickCount() == 1) {
				super.processMouseEvent(e);
			}
		}
	}

	/** Parts beside each other, as high as a row. */
	private static class Line extends JPanel {

		private static final long serialVersionUID = 1L;

		Line() {
			super(new BorderLayout(UIScale.scale(4), 0));
			setOpaque(false);
		}

		@Override
		public Dimension getMaximumSize() {
			return new Dimension(Integer.MAX_VALUE, Math.max(UIScale.scale(ROW_HEIGHT), getPreferredSize().height));
		}
	}

	private void addLine(JComponent line) {
		line.setAlignmentX(LEFT_ALIGNMENT);
		add(line);
	}

	private void addRow(Row row) {
		JPanel line = new Line();
		JButton choose = followed(new RowButton(row));
		choose.setName("nodeValue");
		choose.addActionListener(e -> chooser.accept(row.node));
		line.add(choose, BorderLayout.CENTER);
		if (row.removable) {
			JButton remove = followed(new CrossButton());
			remove.setName("takeBack");
			String what = MessageFormat.format(takeBack, row.name);
			remove.setToolTipText(what);
			remove.getAccessibleContext().setAccessibleName(what);
			remove.putClientProperty("JButton.buttonType", "toolBarButton");
			remove.addActionListener(e -> remover.accept(row.node));
			line.add(remove, BorderLayout.EAST);
		}
		addLine(line);
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (open != null) { // null while the constructor of the superclass calls this
			fill();
		}
	}

	/** The check mark, the name, and the value at the right. */
	private class RowButton extends JButton {

		private static final long serialVersionUID = 1L;

		private static final int CHECK = 13;
		private static final int GAP = 8;
		private final transient Icon tick = new Tick(CanvasPalette.current().mutedText());

		private final transient Row row;
		private boolean outlined;

		RowButton(Row row) {
			this.row = row;
			putClientProperty("html.disable", true);
			setContentAreaFilled(false);
			setBorderPainted(false);
			setFocusPainted(false);
			setRolloverEnabled(true);
			setToolTipText(""); // decided when one is asked for
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			getAccessibleContext().setAccessibleName(whole());
			addChangeListener(e -> repaint());
			addFocusListener(new FocusListener() {
				@Override
				public void focusGained(FocusEvent e) {
					outlined = true;
					repaint();
				}

				@Override
				public void focusLost(FocusEvent e) {
					outlined = false;
					repaint();
				}
			});
		}

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(UIScale.scale(120), UIScale.scale(ROW_HEIGHT));
		}

		@Override
		public Dimension getMinimumSize() {
			return new Dimension(0, UIScale.scale(ROW_HEIGHT));
		}

		private String whole() {
			return row.name + (row.note == null ? "" : ", " + row.note) + (row.value == null ? "" : ", " + row.value) + (row.mark == Mark.TICK ? ", " + observedWord : "")
					+ (row.node == selected ? ", " + selectedWord : "");
		}

		/** @return the width of the ✓ after the value, with the space before it */
		private int tickWidth() {
			return row.mark == Mark.TICK ? tick.getIconWidth() + UIScale.scale(4) : 0;
		}

		private int nameLeft() {
			return UIScale.scale(left) + (row.mark == Mark.CHECK || row.mark == Mark.WAITS ? UIScale.scale(CHECK + GAP)
					: row.shape != null ? row.shape.getIconWidth() + UIScale.scale(GAP) : 0);
		}

		private int valueWidth(String value) {
			return value == null ? 0 : getFontMetrics(PartButton.font(Font.PLAIN, 12)).stringWidth(value) + UIScale.scale(GAP) + tickWidth();
		}

		private String withNote() {
			return row.note + "  " + row.value;
		}

		/** @return whether the note has room beside the whole name */
		private boolean isNoteShown() {
			return row.note != null && nameLeft() + getFontMetrics(PartButton.font(Font.PLAIN, 13)).stringWidth(row.name) + valueWidth(withNote())
					+ UIScale.scale(right) <= getWidth();
		}

		private int nameWidth() {
			int all = getWidth() - nameLeft() - UIScale.scale(right);
			int besideTheName = all - getFontMetrics(PartButton.font(Font.PLAIN, 13)).stringWidth(row.name);
			int value = isNoteShown() ? valueWidth(withNote()) : Math.min(valueWidth(row.value), Math.max(getWidth() / 2, besideTheName));
			return all - value;
		}

		@Override
		public String getToolTipText(MouseEvent event) {
			boolean cut = getFontMetrics(PartButton.font(Font.PLAIN, 13)).stringWidth(row.name) > nameWidth()
					|| row.note != null && !isNoteShown()
					|| valueWidth(row.value) > getWidth() - nameLeft() - nameWidth() - UIScale.scale(right) + UIScale.scale(GAP);
			return row.hint == null ? cut || row.mark == Mark.TICK ? whole() : null : cut ? whole() + ". " + row.hint : row.hint;
		}

		@Override
		public JToolTip createToolTip() {
			JToolTip tip = super.createToolTip();
			tip.putClientProperty("html.disable", true);
			return tip;
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			CanvasPalette palette = CanvasPalette.current();
			if (getModel().isRollover() || row.node == selected) {
				g.setColor(palette.selectionFill());
				g.fillRoundRect(0, 0, getWidth(), getHeight(), UIScale.scale(12), UIScale.scale(12));
			}
			if (row.mark == Mark.CHECK) {
				int size = UIScale.scale(CHECK);
				NodeStyle.paintCheck(g, UIScale.scale(left), (getHeight() - size) / 2.0, size, palette.observed(), palette.nodeFill());
			}
			if (row.mark == Mark.WAITS) {
				float size = UIScale.scale((float) CHECK) - 1.5f;
				g.setColor(palette.mutedText());
				g.setStroke(new BasicStroke(UIScale.scale(1.5f)));
				g.draw(new Ellipse2D.Float(UIScale.scale(left) + 0.75f, (getHeight() - size) / 2, size, size));
			} else if (row.mark != Mark.CHECK && row.shape != null) {
				row.shape.paintIcon(this, g, UIScale.scale(left), (getHeight() - row.shape.getIconHeight()) / 2);
			}
			write(g, row.name, PartButton.font(Font.PLAIN, 13), palette.text(), nameLeft(), nameWidth(), false);
			if (row.value != null) {
				int room = getWidth() - nameLeft() - nameWidth() - UIScale.scale(GAP) - tickWidth();
				write(g, isNoteShown() ? withNote() : row.value, PartButton.font(Font.PLAIN, 12), palette.mutedText(), getWidth() - UIScale.scale(right) - tickWidth() - room, room, true);
			}
			if (row.mark == Mark.TICK) {
				tick.paintIcon(this, g, getWidth() - UIScale.scale(right) - tick.getIconWidth(), (getHeight() - tick.getIconHeight()) / 2);
			}
			g.dispose();
			if (outlined) {
				PartRow.paintOutline(g0, new Rectangle(getSize()), -UIScale.scale(1f));
			}
		}

		/** A number is never cut: of <i>transmission  42.8</i> the word gives way. */
		private String fitValue(FontMetrics metrics, String value, int width) {
			int number = value.lastIndexOf("  ");
			if (number < 0 || metrics.stringWidth(value) <= width) {
				return NodeStyle.fit(metrics, value, width);
			}
			String kept = value.substring(number);
			return NodeStyle.fitInTheMiddle(metrics, value.substring(0, number), width - metrics.stringWidth(kept)) + kept;
		}

		private void write(Graphics2D g, String text, Font font, Color color, int left, int width, boolean toTheRight) {
			g.setFont(font);
			g.setColor(color);
			FontMetrics metrics = g.getFontMetrics();
			String shown = toTheRight ? fitValue(metrics, text, width) : NodeStyle.fitWithRoomToSpare(metrics, text, width);
			FlatUIUtils.drawString(this, g, shown, toTheRight ? left + width - metrics.stringWidth(shown) : left,
					(getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
		}
	}
}
