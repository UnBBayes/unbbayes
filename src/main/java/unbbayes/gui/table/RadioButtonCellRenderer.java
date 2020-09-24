package unbbayes.gui.table;

import java.awt.Component;

import javax.swing.BorderFactory;
import javax.swing.JRadioButton;
import javax.swing.JTable;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.UIResource;
import javax.swing.table.TableCellRenderer;

/**
 * Adapted from BooleanRenderer class found in source code of
 * javax.swing.JTable
 */
public class RadioButtonCellRenderer implements TableCellRenderer, UIResource {
	JRadioButton radioButton;

	Border emptyBorder;

	public RadioButtonCellRenderer() {
		radioButton = new JRadioButton();
		radioButton.setHorizontalAlignment(JRadioButton.CENTER);
		radioButton.setBorderPainted(true);
		emptyBorder = BorderFactory.createEmptyBorder(1, 1, 1, 1);
	}

	public Component getTableCellRendererComponent(JTable table,
			Object value, boolean isSelected, boolean hasFocus, int row,
			int col) {
		if (isSelected) {
			radioButton.setBackground(table.getSelectionBackground());
			radioButton.setForeground(table.getSelectionForeground());
		} else {
			radioButton.setBackground(table.getBackground());
			radioButton.setForeground(table.getForeground());
		}
		if (hasFocus)
			radioButton.setBorder(UIManager
					.getBorder("Table.focusCellHighlightBorder"));
		else
			radioButton.setBorder(emptyBorder);

		radioButton.setSelected(((Boolean) value).booleanValue());
		return radioButton;
	}
}
