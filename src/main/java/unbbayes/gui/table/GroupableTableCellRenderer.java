package unbbayes.gui.table;

import java.awt.Color;
import java.awt.Component;

import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;

import unbbayes.draw.CanvasPalette;

/**
 * Cell renderer changing foreground and background colors. Used for the CPT editor's
 * parent-state headers (white on blue) and its state-name column (black on yellow).
 * <p>
 * Those legacy colour pairs are mapped to the current theme's {@link CanvasPalette} when
 * rendering, so the table matches the canvas in light and dark mode. Any other colours
 * passed to the constructor are used as given.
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
		JTableHeader header = table.getTableHeader();
		if (header != null) {
			Color[] colors = selected
					? themedSelectionColors(selectionForegroundColor, selectionBackgroundColor)
					: themedColors(foregroundColor, backgroundColor, CanvasPalette.current());
			setForeground(colors[0]);
			setBackground(colors[1]);
			
			
		}
		setHorizontalAlignment(SwingConstants.CENTER);
		setText(value != null ? value.toString() : " ");
		setBorder(UIManager.getBorder("TableHeader.cellBorder"));
		return this;
	}

	/**
	 * Maps the legacy colour pairs to the palette: white-on-blue headers become the
	 * palette's header colours, black-on-yellow state cells the node fill with theme text.
	 * Other pairs are returned unchanged.
	 *
	 * @return {foreground, background}
	 */
	static Color[] themedColors(Color foreground, Color background, CanvasPalette palette) {
		if (Color.WHITE.equals(foreground) && Color.BLUE.equals(background)) {
			return new Color[] {palette.tableHeaderText(), palette.tableHeader()};
		}
		if (Color.BLACK.equals(foreground) && Color.YELLOW.equals(background)) {
			return new Color[] {palette.text(), palette.nodeFill()};
		}
		return new Color[] {foreground, background};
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
