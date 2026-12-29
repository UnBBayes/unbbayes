package unbbayes.gui.mebn.editor;

import java.awt.Color;
import java.awt.Component;
import java.awt.event.MouseEvent;
import java.util.EventObject;
import java.util.function.BiFunction;
import java.util.function.Consumer;

import javax.swing.DefaultCellEditor;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.Entity;

/**
 * The field in which a row of the side bar is renamed: F2, a double-click or the menu opens it, Enter renames and Esc leaves
 * the name as it was. A name that can't be used keeps the field open, with a red outline and the reason in the status line.
 */
class RenameField extends DefaultCellEditor {

	private static final long serialVersionUID = 1L;

	private final transient BiFunction<Object, String, String> rename;
	private final transient Consumer<String> say;
	private transient Object element;
	/** Whether the status line has a reason that must go when the name stays as it was. */
	private boolean refused;

	/**
	 * @param rename gives an element a name, and answers null; or answers why it can't have it
	 * @param say    shows the reason, and null takes it away
	 */
	RenameField(String accessibleName, BiFunction<Object, String, String> rename, Consumer<String> say) {
		super(new Field());
		this.rename = rename;
		this.say = say;
		field().setName("rename");
		field().getAccessibleContext().setAccessibleName(accessibleName);
	}

	/** The field, which ends at the tree's edge: then it follows the cursor through a long name. */
	private static class Field extends JTextField {

		private static final long serialVersionUID = 1L;

		@Override
		public void setBounds(int x, int y, int width, int height) {
			int room = getParent() == null ? 0 : getParent().getWidth() - x;
			super.setBounds(x, y, room > 0 ? Math.min(width, room) : width, height);
		}
	}

	private JTextField field() {
		return (JTextField) getComponent();
	}

	/** @return the name that is edited: a resident node's without its arguments */
	static String nameOf(Object element) {
		return element instanceof MFrag ? ((MFrag) element).getName()
				: element instanceof MultiEntityBayesianNetwork ? ((MultiEntityBayesianNetwork) element).getName()
						: element instanceof Entity ? ((Entity) element).getName() : ((Node) element).getName();
	}

	/** F2 and the menu send no event. With the mouse it takes a double-click. */
	@Override
	public boolean isCellEditable(EventObject event) {
		return !(event instanceof MouseEvent) || ((MouseEvent) event).getClickCount() == 2
				&& SwingUtilities.isLeftMouseButton((MouseEvent) event);
	}

	@Override
	public Component getTreeCellEditorComponent(JTree tree, Object value, boolean selected, boolean expanded, boolean leaf,
			int row) {
		element = ((DefaultMutableTreeNode) value).getUserObject();
		field().setText(nameOf(element));
		field().setColumns(Math.max(14, field().getText().length() + 1));
		field().putClientProperty("JComponent.outline", null);
		field().selectAll();
		return field();
	}

	@Override
	public boolean stopCellEditing() {
		String name = field().getText().trim();
		String reason = name.equals(nameOf(element)) ? null : rename.apply(element, name);
		if (reason != null) {
			// the theme's own red is too faint beside the selected row, and it has another colour without the focus
			Color warning = CanvasPalette.current().warning();
			field().putClientProperty("JComponent.outline", new Color[] {warning, warning});
			say.accept(reason);
			refused = true;
			return false;
		}
		refused = false;
		return super.stopCellEditing();
	}

	@Override
	public void cancelCellEditing() {
		if (refused) {
			refused = false;
			say.accept(null);
		}
		super.cancelCellEditing();
	}
}
