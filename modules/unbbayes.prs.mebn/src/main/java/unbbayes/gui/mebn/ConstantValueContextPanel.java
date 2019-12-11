package unbbayes.gui.mebn;

import java.awt.BorderLayout;
import java.awt.Component;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.ListSelectionModel;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;

import unbbayes.controller.IconController;
import unbbayes.controller.mebn.FormulaTreeController;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/**
 * Panel to list entity instances and categories in the context node formula
 * GUI.
 * 
 * @author cardialfly
 *
 */
public class ConstantValueContextPanel extends JPanel {

	private static final long serialVersionUID = 7007086156396596199L;

	private final IconController iconController = IconController.getInstance();

	private JList<Entity> jlEntities;
	private DefaultListModel<Entity> listModel;

	private FormulaTreeController formulaTreeController;
	private MEBNController mebnController;

	public ConstantValueContextPanel(MEBNController controller, FormulaTreeController formulaTreeController) {

		super();
		this.formulaTreeController = formulaTreeController;
		mebnController = controller;

		jlEntities = new JList<Entity>(listModel);
		jlEntities.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		jlEntities.setLayoutOrientation(JList.VERTICAL);
		jlEntities.setVisibleRowCount(-1);
		jlEntities.setCellRenderer(new ListEntitiesCellRenderer());

		addListListener();

		this.setLayout(new BorderLayout());
		this.add(jlEntities, BorderLayout.CENTER);

		repaint();
	}

	@Override
	public void repaint() {

		if (listModel == null) {
			listModel = new DefaultListModel<Entity>();
		} else {
			listModel.clear();
		}

		if (mebnController != null) {
			MultiEntityBayesianNetwork mebn = mebnController.getMultiEntityBayesianNetwork();

			// add booleans
			listModel.addElement(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
			listModel.addElement(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
			listModel.addElement(mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity());

			// add entity instances
			for (ObjectEntityInstance entity : mebn.getObjectEntityContainer().getListEntityInstances()) {
				listModel.addElement(entity);
			}

			// add categorical values
			for (CategoricalStateEntity entity : mebn.getCategoricalStatesEntityContainer().getListEntity()) {
				listModel.addElement(entity);
			}

			jlEntities.setModel(listModel);
		}

	}

	protected void addListListener() {

		jlEntities.addListSelectionListener(new ListSelectionListener() {
			public void valueChanged(ListSelectionEvent e) {

				Entity selected = jlEntities.getSelectedValue();
				formulaTreeController.addConstant(selected);
				mebnController.updateFormulaActiveContextNode();

			}
		});

	}

	/**
	 * Renderer of cells in the list
	 * 
	 * @author cardialfly
	 *
	 */
	public class ListEntitiesCellRenderer extends DefaultListCellRenderer {

		private static final long serialVersionUID = 3996653665811425966L;

		private ImageIcon entityIcon = iconController.getEntityInstanceIcon();

		public ListEntitiesCellRenderer() {
		}

		@Override
		public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
				boolean cellHasFocus) {

			super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);

			super.setIcon(entityIcon);

			if (isSelected) {
				super.setBorder(BorderFactory.createEtchedBorder());
			}

			return this;
		}

	}
}
