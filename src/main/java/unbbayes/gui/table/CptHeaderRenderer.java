package unbbayes.gui.table;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.SvgIcons;

/**
 * Renders a parent-state label in the CPT editor's header (issue #50): the state name
 * centred on the faint header tint, with hairline dividers between cells and a stronger
 * line under the lowest header row.
 * <p>
 * Used for the column headers of the value columns (the first parent's states, or
 * "Probability") and, through {@link ColumnGroup}, for the rows above them (the states of
 * the other parents). On a value column that does not sum to 1, the label turns orange,
 * gets a warning icon and an orange line under it, and its tooltip gives the sum.
 */
public class CptHeaderRenderer extends DefaultTableCellRenderer {

	private static final long serialVersionUID = 1L;

	/** Size of the warning icon, in pixels. */
	static final int ICON_SIZE = 12;

	private static ImageIcon warningIcon;

	private Color divider;
	private Color underline;
	private boolean warned;

	/** A centred renderer. */
	public CptHeaderRenderer() {
		setHorizontalAlignment(SwingConstants.CENTER);
	}

	/**
	 * @param column the view column of a column header, or -1 for a group above several
	 *               columns ({@link GroupableTableHeaderUI} passes -1 for groups)
	 */
	@Override
	public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
			boolean hasFocus, int row, int column) {
		super.getTableCellRendererComponent(table, value, false, false, row, column);
		CanvasPalette p = CanvasPalette.current();
		float[] values = column >= 0 ? CptTableStyle.columnValues(table, column) : null;
		warned = values != null && !CptTableStyle.isNormalized(values);
		boolean hovered = column > 0 && CptTableStyle.isHoveredColumn(table, column);
		setBackground(CptTableStyle.cellBackground(p, true, false, false, false, hovered));
		setForeground(warned ? p.warning() : hovered ? p.accent() : p.tableHeaderText());
		Font font = table != null ? table.getFont() : getFont();
		setFont(warned ? font.deriveFont(Font.BOLD) : font);
		setText(value == null ? "" : value.toString());
		setIcon(warned ? warningIcon() : null);
		setIconTextGap(4);
		setToolTipText(warned ? CptTableStyle.warningText(CptTableStyle.sum(values)) : null);
		// the height of a header row: same as a value row
		int vertical = Math.max(2, (CptTableStyle.ROW_HEIGHT - getFontMetrics(getFont()).getHeight()) / 2);
		setBorder(BorderFactory.createEmptyBorder(vertical, CptTableStyle.PADDING_X, vertical,
				CptTableStyle.PADDING_X));
		divider = p.divider();
		// the lowest header row (the column headers) closes the header with a firmer line
		underline = warned ? p.warning() : column >= 0 ? p.nodeBorder() : p.divider();
		return this;
	}

	@Override
	protected void paintComponent(Graphics g) {
		int w = getWidth(), h = getHeight();
		// background, icon and text, as a label paints them
		super.paintComponent(g);
		CptTableStyle.paintDividers(g, w, h, divider, null);
		g.setColor(underline);
		g.fillRect(0, h - (warned ? 2 : 1), w, warned ? 2 : 1);
	}

	/** The warning triangle, in the palette's warning colour. */
	static ImageIcon warningIcon() {
		if (warningIcon == null) {
			warningIcon = SvgIcons.tinted(SvgIcons.LUCIDE_DIR + "triangle-alert.svg", ICON_SIZE,
					() -> CanvasPalette.current().warning());
		}
		return warningIcon;
	}

	/** True if the last header rendered is over a column that does not sum to 1 (for tests). */
	boolean isWarned() {
		return warned;
	}
}
