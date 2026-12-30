package unbbayes.gui.table;

import java.awt.event.KeyEvent;
import java.util.EventObject;
import java.awt.Component;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;

import javax.swing.DefaultCellEditor;
import javax.swing.JTable;
import javax.swing.JTextField;

/**
 * Class responsible for replacing the old value by the new value typed instead of appending it.
 * However, if the focus is gained by something different than by typing a new value, then it 
 * just selects all the text inside the text field component.
 */
public class ReplaceTextCellEditor extends DefaultCellEditor {
	private static final long serialVersionUID = 1L;

	protected JTextField textField = new JTextField();
	protected String previousValue = "";

	public ReplaceTextCellEditor() {
		super(new JTextField());
		this.textField = (JTextField) this.editorComponent;
		
		this.textField.addFocusListener(new FocusAdapter() {
			public void focusGained(FocusEvent e) {
				// New value that the text field has.
				String text = textField.getText();
				if (stays) { // the new window: the field already has what it should have
					return;
				}
				// If it is the same, just select it all.
				if (previousValue.equals(text)) {
					cancelCellEditing();
//					textField.selectAll();
				// If it is different than what it had before, than just replace the 
				// previous value by the new value typed (text - previousValue). 
				// Because text = previousValue + newValueTyped.
				} else if (text.length() > 0 && previousValue.length() < text.length()) {
					textField.setText(text.substring(previousValue.length()));
				}
			}
		});
		
	}

	/** whether the field keeps its text when it gets the focus */
	private boolean stays;

	/** what started the editing that is about to begin */
	private EventObject opened;

	@Override
	public boolean isCellEditable(EventObject event) {
		opened = event;
		// in the new window a shortcut, or another key that types nothing, leaves the cell as it is
		if (event instanceof KeyEvent && event.getSource() instanceof JTable
				&& ((JTable) event.getSource()).getClientProperty(CptTableListener.SAY) != null && !types((KeyEvent) event)) {
			return false;
		}
		return super.isCellEditable(event);
	}

	private static boolean types(KeyEvent key) {
		boolean shortcut = key.isMetaDown() || key.isControlDown() && !key.isAltDown(); // Ctrl with Alt is AltGr
		return key.getKeyCode() == KeyEvent.VK_F2
				|| !shortcut && key.getKeyChar() != KeyEvent.CHAR_UNDEFINED && !Character.isISOControl(key.getKeyChar());
	}

	public void setValue(Object value) {
		textField.setText((value != null) ? value.toString() : "");
	}

	public Object getCellEditorValue() {
		return textField.getText();
	}

	public Component getTableCellEditorComponent(JTable table, Object value,
			boolean isSelected, int row, int column) {
		
		if (isSelected == false) {
			return null;
		}

		// Used to control what to do when the text filed gains focus (select all or replace text).
		// A number is edited with all its decimals, so an edit that changes nothing keeps it (#4426).
		this.previousValue = String.valueOf(table == null ? value : CptTableModel.exactText(table, row, column));

		this.textField.setText(this.previousValue);
		// in the new window a key that starts the editing replaces the number, and F2 or a double-click open it (#2987)
		stays = column > 0 && table != null && table.getClientProperty(CptTableListener.SAY) != null;
		if (stays && opened instanceof KeyEvent && ((KeyEvent) opened).getKeyCode() != KeyEvent.VK_F2) {
			this.textField.setText(""); // the key is put here next
		}

		// looks only: the edited cell gets the CPT editor's accent ring and alignment (issue #50)
		CptTableStyle.styleEditor(this.textField, table, column);
		if (table != null && table.getClientProperty(CptTableListener.SAY) != null) {
			// the new window's keys (#2987); in a name the arrows always move inside it
			TableKeys.editing(this.textField, table, column > 0 ? opened : null);
		}
		
		

		return this.textField;
	}

}
