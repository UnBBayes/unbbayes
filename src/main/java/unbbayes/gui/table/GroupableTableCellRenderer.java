package unbbayes.gui.table;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;

import javax.swing.BorderFactory;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;

import unbbayes.draw.CanvasPalette;

/**
 * Cell renderer changing foreground and background colors. Used for the CPT editor's
 * parent names (the header cells over the state-name column, legacy white on blue) and
 * its state-name column (legacy black on yellow).
 * <p>
 * Those two legacy colour pairs select the CPT editor's style (issue #50), drawn from the
 * current theme's {@link CanvasPalette} when rendering:
 * <ul>
 * <li><b>parent names</b>: bold, muted and right-aligned, next to the states they label,
 * on the header tint;</li>
 * <li><b>state names</b>: left-aligned on the header tint, with the hover and selection
 * tints of {@link CptTableStyle} and a firmer line between them and the values.</li>
 * </ul>
 * Any other colours passed to the constructor are used as given, with the old centred
 * look, so plug-ins that colour their own cells keep their colours.
 */
public class GroupableTableCellRenderer extends DefaultTableCellRenderer {

	/**
	 *
	 */
	private static final long serialVersionUID = -3785644336203425095L;
	private Color foregroundColor = Color.WHITE;
	private Color backgroundColor = Color.BLUE;
	private Color selectionForegroundColor = Color.WHITE;
	private Color selectionBackgroundColor = Color.BLUE;

	/** What the last rendered cell is: decides the dividers {@link #paintComponent} draws. */
	private Role role = Role.CUSTOM;
	private Color divider;
	private Color edge;
	private Color accent;
	private boolean focused;
	private boolean lowestHeader;

	/** The kinds of cell this renderer draws. */
	enum Role {
		/** A parent name, over the state-name column (legacy white on blue). */
		PARENT_NAME,
		/** A state name of the node, left of the values (legacy black on yellow). */
		STATE_NAME,
		/** Colours chosen by the caller: the old look. */
		CUSTOM
	}

	public GroupableTableCellRenderer() {

	}

	public GroupableTableCellRenderer(Color foregroundColor, Color backgroundColor) {
		this.foregroundColor = foregroundColor;
		this.backgroundColor = backgroundColor;
	}

	/**
	 *
	 * @param table
	 * @param value
	 * @param selected
	 * @param focused
	 * @param row
	 * @param column
	 * @return
	 */
	public Component getTableCellRendererComponent(JTable table, Object value,
			boolean selected, boolean focused, int row, int column) {
		CanvasPalette palette = CanvasPalette.current();
		role = roleOf(foregroundColor, backgroundColor);
		setText(value != null ? value.toString() : " ");
		setIcon(null);
		this.focused = false;
		// the parent name in the lowest header row sits on the line that closes the header
		lowestHeader = row < 0 && column >= 0;
		divider = palette.divider();
		edge = palette.nodeBorder();
		accent = palette.accent();
		Font font = table != null ? table.getFont() : getFont();
		int vertical = Math.max(2, (CptTableStyle.ROW_HEIGHT - getFontMetrics(font).getHeight()) / 2);
		switch (role) {
		case PARENT_NAME:
			setForeground(palette.mutedText());
			setBackground(palette.tableHeader());
			setFont(font.deriveFont(Font.BOLD));
			setHorizontalAlignment(SwingConstants.RIGHT);
			setBorder(BorderFactory.createEmptyBorder(vertical, CptTableStyle.PADDING_X, vertical,
					CptTableStyle.PADDING_X));
			break;
		case STATE_NAME:
			setForeground(palette.tableHeaderText());
			setBackground(CptTableStyle.cellBackground(palette, true, false, selected,
					CptTableStyle.isHoveredCell(table, row, column), false));
			setFont(font);
			setHorizontalAlignment(SwingConstants.LEFT);
			setBorder(CptTableStyle.cellPadding());
			this.focused = selected && focused;
			break;
		default:
			if (table != null && table.getTableHeader() != null) {
				Color[] colors = selected
						? themedSelectionColors(selectionForegroundColor, selectionBackgroundColor)
						: themedColors(foregroundColor, backgroundColor, palette);
				setForeground(colors[0]);
				setBackground(colors[1]);
			}
			setFont(font);
			setHorizontalAlignment(SwingConstants.CENTER);
			setBorder(UIManager.getBorder("TableHeader.cellBorder"));
			break;
		}
		return this;
	}

	@Override
	protected void paintComponent(Graphics g) {
		super.paintComponent(g);
		int w = getWidth(), h = getHeight();
		switch (role) {
		case PARENT_NAME:
			// firm line on the right (next to the states) and a hairline below, firm under
			// the lowest header row
			CptTableStyle.paintDividers(g, w, h, edge, lowestHeader ? edge : divider);
			break;
		case STATE_NAME:
			CptTableStyle.paintDividers(g, w, h, edge, divider);
			if (focused) {
				CptTableStyle.paintFocusRing(g, w, h, accent);
			}
			break;
		default:
			break;
		}
	}

	/** Which kind of cell a colour pair given to the constructor asks for. */
	static Role roleOf(Color foreground, Color background) {
		if (Color.WHITE.equals(foreground) && Color.BLUE.equals(background)) {
			return Role.PARENT_NAME;
		}
		if (Color.BLACK.equals(foreground) && Color.YELLOW.equals(background)) {
			return Role.STATE_NAME;
		}
		return Role.CUSTOM;
	}

	/**
	 * Maps the legacy colour pairs to the palette: parent names (white on blue) become
	 * muted text on the header tint, state names (black on yellow) the header text on the
	 * header tint. Other pairs are returned unchanged.
	 *
	 * @return {foreground, background}
	 */
	static Color[] themedColors(Color foreground, Color background, CanvasPalette palette) {
		switch (roleOf(foreground, background)) {
		case PARENT_NAME:
			return new Color[] {palette.mutedText(), palette.tableHeader()};
		case STATE_NAME:
			return new Color[] {palette.tableHeaderText(), palette.tableHeader()};
		default:
			return new Color[] {foreground, background};
		}
	}

	/** The legacy white-on-blue selection becomes the look and feel's table selection. */
	static Color[] themedSelectionColors(Color foreground, Color background) {
		if (Color.WHITE.equals(foreground) && Color.BLUE.equals(background)) {
			Color fg = UIManager.getColor("Table.selectionForeground");
			Color bg = UIManager.getColor("Table.selectionBackground");
			if (fg != null && bg != null) {
				return new Color[] {fg, bg};
			}
		}
		return new Color[] {foreground, background};
	}
}
