package unbbayes.gui.table;

import java.awt.Component;
import java.text.NumberFormat;

import javax.swing.BorderFactory;
import javax.swing.JFormattedTextField;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.UIResource;
import javax.swing.table.TableCellRenderer;

/**
 * 
 */
public class NumberRenderer implements TableCellRenderer, UIResource {
	JFormattedTextField ftf;

	Border emptyBorder;
	
	public NumberRenderer() {
		this(2, 2);
	}

	public NumberRenderer(int minFracDigits, int maxFracDigits) {
		NumberFormat numberFormat = NumberFormat.getNumberInstance();
		numberFormat.setMinimumFractionDigits(minFracDigits);
		numberFormat.setMaximumFractionDigits(maxFracDigits);
		numberFormat.setMinimumIntegerDigits(1);
		ftf = new JFormattedTextField(numberFormat);
		ftf.setHorizontalAlignment(JTextField.CENTER);

		emptyBorder = BorderFactory.createEmptyBorder(1, 1, 1, 1);
	}

	public Component getTableCellRendererComponent(JTable table,
			Object value, boolean isSelected, boolean hasFocus, int row,
			int col) {
		if (isSelected) {
			ftf.setBackground(table.getSelectionBackground());
			ftf.setForeground(table.getSelectionForeground());
		} else {
			ftf.setBackground(table.getBackground());
			ftf.setForeground(table.getForeground());
		}
		if (hasFocus)
			ftf.setBorder(UIManager
					.getBorder("Table.focusCellHighlightBorder"));
		else
			ftf.setBorder(emptyBorder);

		ftf.setValue(((Float) value));
		
		return ftf;
	}
}
