package unbbayes.gui.mebn;

import java.awt.Component;

import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;

import unbbayes.controller.IconController;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;

public class InputInstanceTreeCellRenderer extends DefaultTreeCellRenderer {
	
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;
	
	private IconController iconController = IconController.getInstance();

	
	/**
	 * Return a tree cell for the object value. 
	 */
	
	public Component getTreeCellRendererComponent(JTree tree, Object value,
			boolean sel, boolean expanded, boolean leaf, int row,
			boolean hasFocus) {
		super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);

		Object obj = ((DefaultMutableTreeNode) value).getUserObject();

		if (leaf) {
			/*
			 * DefaultMutableTreeNode parent = (DefaultMutableTreeNode)
			 * (((DefaultMutableTreeNode) value) .getParent()); Object obj =
			 * mFragMap.get((DefaultMutableTreeNode) parent);
			 */

			if (obj != null) {

				if (obj instanceof IResidentNode) {
					setIcon(iconController.getYellowNodeIcon());
				} else {
					if (obj instanceof ContextNode) {
						setIcon(iconController.getGreenNodeIcon());
					} else {
						if (obj instanceof MFrag) {
							setIcon(iconController.getOrangeNodeIcon());
						} else {
							setIcon(iconController.getMTheoryNodeIcon());
						}
					}
				}
			}
		} else {
			if (obj instanceof MFrag) {
				setOpenIcon(iconController.getOrangeNodeIcon());
				setClosedIcon(iconController.getOrangeNodeIcon());
				setIcon(iconController.getOrangeNodeIcon());
			} else {
				setOpenIcon(iconController.getMTheoryNodeIcon());
				setClosedIcon(iconController.getMTheoryNodeIcon());
				setIcon(iconController.getMTheoryNodeIcon());
			}
		}
		return this;
	}
}
