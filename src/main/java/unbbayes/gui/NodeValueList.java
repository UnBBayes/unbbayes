package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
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
import javax.swing.JButton;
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

	/** One node of the list. */
	public static final class Row {
		private final Node node;
		private final String name, value, hint;
		private final boolean observed, removable;

		/**
		 * @param hint      its tooltip; null for the name and the value when they are cut
		 * @param observed  whether it has the green check mark
		 * @param removable whether it has a ✕
		 */
		public Row(Node node, String name, String value, String hint, boolean observed, boolean removable) {
			this.node = node;
			this.name = name;
			this.value = value;
			this.hint = hint;
			this.observed = observed;
			this.removable = removable;
		}
	}

	/** Some rows under a title. */
	public static final class Group {
		private final String title;
		private final int first;
		private final List<Row> rows;

		/**
		 * @param title null for none
		 * @param first how many rows show before the user asks for all of them
		 */
		public Group(String title, int first, List<Row> rows) {
			this.title = title;
			this.first = first;
			this.rows = new ArrayList<Row>(rows);
		}
	}

	private static final int ROW_HEIGHT = 25;

	private final String all, takeBack;
	private List<Group> groups = Collections.emptyList();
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
	public NodeValueList(ResourceBundle resource) {
		all = resource.getString("nodeValuesAll");
		takeBack = resource.getString("nodeValuesTakeBack");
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

	private void fill() {
		removeAll();
		for (Group group : groups) {
			if (group.title != null) {
				JLabel title = new CutLabel();
				title.setText(group.title);
				title.setFont(PartButton.font(Font.PLAIN, 12));
				title.setForeground(CanvasPalette.current().mutedText());
				title.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(getComponentCount() == 0 ? 0 : 8), 0, UIScale.scale(2), 0));
				addLine(title);
			}
			// one more row takes no more room than the link
			boolean whole = open.contains(String.valueOf(group.title)) || group.rows.size() <= group.first + 1;
			for (Row row : whole ? group.rows : group.rows.subList(0, group.first)) {
				addRow(row);
			}
			if (!whole) {
				JButton link = new JButton(MessageFormat.format(all, String.valueOf(group.rows.size())));
				link.setName("nodeValuesAll");
				link.putClientProperty("JButton.buttonType", "borderless");
				link.putClientProperty("FlatLaf.style", "foreground:$Component.linkColor;margin:1,0,1,0");
				link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
				link.addActionListener(e -> {
					open.add(String.valueOf(group.title));
					fill();
				});
				addLine(link);
			}
		}
		revalidate();
		repaint();
	}

	private void addLine(JComponent line) {
		line.setAlignmentX(LEFT_ALIGNMENT);
		add(line);
	}

	private void addRow(Row row) {
		JPanel line = new JPanel(new BorderLayout(UIScale.scale(4), 0)) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, UIScale.scale(ROW_HEIGHT));
			}
		};
		line.setOpaque(false);
		JButton choose = new RowButton(row);
		choose.setName("nodeValue");
		choose.addActionListener(e -> chooser.accept(row.node));
		line.add(choose, BorderLayout.CENTER);
		if (row.removable) {
			JButton remove = new JButton(new SidePanel.Cross());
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
	private static class RowButton extends JButton {

		private static final long serialVersionUID = 1L;

		private static final int CHECK = 13;
		private static final int GAP = 8;

		private final transient Row row;

		RowButton(Row row) {
			this.row = row;
			putClientProperty("html.disable", true);
			setContentAreaFilled(false);
			setBorderPainted(false);
			setFocusPainted(false);
			setRolloverEnabled(true);
			setToolTipText(""); // decided when one is asked for
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			getAccessibleContext().setAccessibleName(row.value == null ? row.name : row.name + ", " + row.value);
			addChangeListener(e -> repaint());
		}

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(UIScale.scale(120), UIScale.scale(ROW_HEIGHT));
		}

		@Override
		public Dimension getMinimumSize() {
			return new Dimension(0, UIScale.scale(ROW_HEIGHT));
		}

		private int nameLeft() {
			return UIScale.scale(2) + (row.observed ? UIScale.scale(CHECK + GAP) : 0);
		}

		private int nameWidth() {
			int value = row.value == null ? 0 : getFontMetrics(PartButton.font(Font.PLAIN, 12)).stringWidth(row.value) + UIScale.scale(GAP);
			return getWidth() - nameLeft() - Math.min(value, getWidth() / 2) - UIScale.scale(2);
		}

		@Override
		public String getToolTipText(MouseEvent event) {
			boolean cut = getFontMetrics(PartButton.font(Font.PLAIN, 13)).stringWidth(row.name) > nameWidth();
			String whole = row.value == null ? row.name : row.name + ", " + row.value;
			return row.hint == null ? cut ? whole : null : cut ? whole + ". " + row.hint : row.hint;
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
			if (getModel().isRollover()) {
				g.setColor(palette.selectionFill());
				g.fillRoundRect(0, 0, getWidth(), getHeight(), UIScale.scale(12), UIScale.scale(12));
			}
			if (row.observed) {
				int size = UIScale.scale(CHECK);
				NodeStyle.paintCheck(g, UIScale.scale(2), (getHeight() - size) / 2.0, size, palette.observed(), palette.nodeFill());
			}
			write(g, row.name, PartButton.font(Font.PLAIN, 13), palette.text(), nameLeft(), nameWidth(), false);
			if (row.value != null) {
				int room = getWidth() - nameLeft() - nameWidth() - UIScale.scale(GAP);
				write(g, row.value, PartButton.font(Font.PLAIN, 12), palette.mutedText(), getWidth() - UIScale.scale(2) - room, room, true);
			}
			g.dispose();
			if (isFocusOwner()) {
				PartRow.paintOutline(g0, new Rectangle(getSize()), -UIScale.scale(1f));
			}
		}

		private void write(Graphics2D g, String text, Font font, Color color, int left, int width, boolean toTheRight) {
			g.setFont(font);
			g.setColor(color);
			FontMetrics metrics = g.getFontMetrics();
			String shown = NodeStyle.fit(metrics, text, width);
			FlatUIUtils.drawString(this, g, shown, toTheRight ? left + width - metrics.stringWidth(shown) : left,
					(getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
		}
	}
}
