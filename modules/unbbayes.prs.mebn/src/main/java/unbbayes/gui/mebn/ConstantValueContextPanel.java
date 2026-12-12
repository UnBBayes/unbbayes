package unbbayes.gui.mebn;

import java.awt.BorderLayout;
import java.awt.Component;
import java.util.HashSet;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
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
		
		this.setLayout(new BorderLayout());

		jlEntities = new JList<Entity>(listModel);
		jlEntities.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		jlEntities.setLayoutOrientation(JList.VERTICAL);
		jlEntities.setVisibleRowCount(-1);
		jlEntities.setCellRenderer(new ListEntitiesCellRenderer());

		addListListener();

		
		JScrollPane scrollPane = new JScrollPane(jlEntities);
		this.add(scrollPane, BorderLayout.CENTER);
		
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
//			listModel.addElement(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
//			listModel.addElement(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
//			listModel.addElement(mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity());
			// disabling booleans for now, because they can be xsd:boolean (incompatible with owl individuals)

			Set<String> namesAdded = new HashSet<>();
			
			// add entity instances
			for (ObjectEntityInstance entity : mebn.getObjectEntityContainer().getListEntityInstances()) {
				listModel.addElement(entity);
				namesAdded.add(entity.getName());
			}

			// add categorical values
			for (CategoricalStateEntity entity : mebn.getCategoricalStatesEntityContainer().getListEntity()) {
				if (namesAdded.contains(entity.getName())) {
					// avoid inserting categorical value with same name of existing individual
					continue;
				}
				listModel.addElement(entity);
			}

			// add boolean values
			// avoid inserting same names
			if (!namesAdded.contains(mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity().getName())) {
				listModel.addElement(mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity());
			}
			if (!namesAdded.contains(mebn.getBooleanStatesEntityContainer().getTrueStateEntity().getName())) {
				listModel.addElement(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
			}
			if (!namesAdded.contains(mebn.getBooleanStatesEntityContainer().getFalseStateEntity().getName())) {
				listModel.addElement(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
			}

			jlEntities.setModel(listModel);
		}

	}

	protected void addListListener() {

		jlEntities.addListSelectionListener(new ListSelectionListener() {
			public void valueChanged(ListSelectionEvent e) {

				Entity selected = jlEntities.getSelectedValue();
//				formulaTreeController.addConstant(selected);
				formulaTreeController.addEntity(selected);
				if (mebnController != null) {
					mebnController.updateFormulaActiveContextNode();
				}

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
