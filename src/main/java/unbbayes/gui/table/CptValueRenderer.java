package unbbayes.gui.table;

import java.awt.Color;
import java.awt.Component;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;

import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;

import unbbayes.draw.CanvasPalette;

/**
 * Renders the numbers of a probability or utility table: right-aligned in tabular figures
 * and lined up on the decimal point, with some space from the cell edges.
 * <p>
 * The cell is drawn in the style of {@link CptTableStyle}: the card surface with hairline
 * dividers, accent tints for hover and selection, an accent ring on the focused cell,
 * zeros in the muted text colour, and an orange outline and tint with a tooltip on a
 * column whose values do not sum to 1.
 * <p>
 * Unlike {@link NumberRenderer} (used by the evaluation pane), it does not reformat the
 * value: CPT cells hold the text the user typed or the table model produced, and
 * {@link #getText()} returns it unchanged.
 */
public class CptValueRenderer extends DefaultTableCellRenderer {

	private static final long serialVersionUID = 1L;

	/** Space on the left and right of a value, in pixels. */
	public static final int PADDING = CptTableStyle.PADDING_X;

	/** Room left of the value's right edge to line it up on the decimal point. */
	private int decimalPad;
	private boolean focused;
	private boolean warned;
	private boolean lastRow;
	private Color divider;
	private Color warning;
	private Color accent;

	/** A right-aligned renderer. */
	public CptValueRenderer() {
		setHorizontalAlignment(SwingConstants.RIGHT);
	}

	@Override
	public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
			boolean hasFocus, int row, int column) {
		super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
		CanvasPalette p = CanvasPalette.current();
		float[] values = CptTableStyle.columnValues(table, column);
		warned = values != null && !CptTableStyle.isNormalized(values);
		setBackground(CptTableStyle.cellBackground(p, false, warned, isSelected,
				CptTableStyle.isHoveredCell(table, row, column), CptTableStyle.isHoveredColumn(table, column)));
		setForeground(CptTableStyle.valueForeground(p, value, isSelected));
		setFont(table.getFont());
		// the focus ring is painted below; the look and feel's focus border is not used
		setBorder(CptTableStyle.cellPadding());
		setToolTipText(warned ? CptTableStyle.warningText(CptTableStyle.sum(values)) : null);

		char separator = CptTableStyle.decimalSeparator();
		String text = getText() == null ? "" : getText();
		decimalPad = CptTableStyle.decimalPad(text,
				CptTableStyle.maxFractionDigits(table, column, separator), separator, getFontMetrics(getFont()));
		focused = hasFocus && isSelected;
		lastRow = row == table.getRowCount() - 1;
		divider = p.divider();
		warning = p.warning();
		accent = p.accent();
		return this;
	}

	@Override
	protected void paintComponent(Graphics g) {
		int w = getWidth(), h = getHeight();
		g.setColor(getBackground());
		g.fillRect(0, 0, w, h);
		CptTableStyle.paintDividers(g, w, h, divider, divider);
		if (warned) {
			// an outline down the column: both sides, and the bottom under the last row
			g.setColor(warning);
			g.fillRect(0, 0, 1, h);
			g.fillRect(w - 1, 0, 1, h);
			if (lastRow) {
				g.fillRect(0, h - 1, w, 1);
			}
		}

		String text = getText();
		if (text != null && !text.isEmpty()) {
			Graphics2D g2 = (Graphics2D) g.create();
			try {
				CptTableStyle.textHints(g2);
				g2.setFont(getFont());
				g2.setColor(getForeground());
				FontMetrics fm = g2.getFontMetrics();
				Insets in = getInsets();
				int baseline = (h - fm.getHeight()) / 2 + fm.getAscent();
				CptTableStyle.drawTabular(g2, text, w - in.right - decimalPad, baseline, fm);
			} finally {
				g2.dispose();
			}
		}
		if (focused) {
			CptTableStyle.paintFocusRing(g, w, h, accent);
		}
	}

	/** True if the last cell rendered is in a column that does not sum to 1 (for tests). */
	boolean isWarned() {
		return warned;
	}
}
