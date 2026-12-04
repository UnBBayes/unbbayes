package unbbayes.gui.table;

import java.awt.Component;

import javax.swing.BorderFactory;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * Renders the numbers of a probability or utility table: right-aligned, with some space
 * from the cell edges, so the digits of a column line up and do not touch the grid.
 * <p>
 * Before, the value cells used JTable's default renderer, which left-aligns and has no
 * padding, while the headers above them are centred (visual review).
 * <p>
 * Unlike {@link NumberRenderer} (used by the evaluation pane), it does not reformat the
 * value: CPT cells hold the text the user typed or the table model produced.
 */
public class CptValueRenderer extends DefaultTableCellRenderer {

	private static final long serialVersionUID = 1L;

	/** Space on the left and right of a value, in pixels. */
	public static final int PADDING = 6;

	/** A right-aligned renderer. */
	public CptValueRenderer() {
		setHorizontalAlignment(SwingConstants.RIGHT);
	}

	@Override
	public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
			boolean hasFocus, int row, int column) {
		super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
		// keep the look and feel's focus border (if any) and add the padding inside it
		setBorder(BorderFactory.createCompoundBorder(getBorder(),
				BorderFactory.createEmptyBorder(0, PADDING, 0, PADDING)));
		return this;
	}
}
