package unbbayes.gui.option.extension;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Enumeration;

import javax.swing.DefaultListModel;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IMapJunctionTreeBuilder;
import unbbayes.prs.bn.MAPJunctionTreeBuilder;
import unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/**
 * Option panel for abductive reasoning, such as the Maximum a Posteriori (MAP)
 * algorithm. This can be also used for Most Probable Explanation (MPE) if MAP
 * is applied for all nodes in the network.
 * 
 * @author Shou Matsumoto
 */
public class JunctionTreeMAPOptionPanel extends InferenceAlgorithmOptionPanel {

	private static final long serialVersionUID = 6494193465483927050L;

	private transient JunctionTreeMAPAlgorithm algorithm;
	private JLabel selectLabel;
	private JList<JCheckBox> checkboxList;
	private JScrollPane listScrollPane;
	private JLabel descriptionLabel;

	/**
	 * Default constructor of plug-ins must be public.
	 */
	public JunctionTreeMAPOptionPanel() {
		super();

		JunctionTreeMAPAlgorithm algorithmToSet = new JunctionTreeMAPAlgorithm();
		algorithmToSet.setOptionPanel(this);
		this.setInferenceAlgorithm(algorithmToSet);

		this.setName("MAP");

		this.initComponents();
		this.initListeners();
	}

	/**
	 * Instantiates the GUI components of this panel. The components will be used to
	 * fill {@link MAPJunctionTreeBuilder#setNodesToIgnore(java.util.Collection)} of
	 * {@link #getInferenceAlgorithm()}.
	 */
	protected void initComponents() {

		INetworkMediator mediator = getMediator();
		if (mediator == null) {
			// do not initialize GUI component if there is no network mediator/controller
			return;
		}

		// reset this panel
		this.removeAll();

		this.setLayout(new BorderLayout());

		selectLabel = new JLabel("Select the nodes to consider:", SwingConstants.CENTER);
		this.add(selectLabel, BorderLayout.NORTH);

		checkboxList = new JList<>(new DefaultListModel<>());
		checkboxList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
		checkboxList.setCellRenderer(new CheckBoxCellRenderer());

		listScrollPane = new JScrollPane();
		listScrollPane.setViewportView(checkboxList);
		checkboxList.setLayoutOrientation(JList.VERTICAL);

		this.add(listScrollPane, BorderLayout.CENTER);

		descriptionLabel = new JLabel();
		this.add(descriptionLabel, BorderLayout.SOUTH);

		this.resetCheckBoxList();
	}

	public void resetCheckBoxList() {

		checkboxList.clearSelection();

		INetworkMediator mediator = getMediator();
		if (mediator == null) {
			Debug.println(getClass(), "Mediator was null");
			return;
		}

		JunctionTreeMAPAlgorithm alg = getInferenceAlgorithm();
		if (alg == null) {
			Debug.println(getClass(), "Inference algorithm was null");
			return;
		}

		Network net = mediator.getNetwork();
		if (net == null) {
			Debug.println(getClass(), "No network was associated with the algorithm: " + alg);
			return;
		}

		IMapJunctionTreeBuilder builder = null;
		if (alg.getDefaultJunctionTreeBuilder() instanceof IMapJunctionTreeBuilder) {
			builder = (IMapJunctionTreeBuilder) alg.getDefaultJunctionTreeBuilder();
		} else {
			Debug.println(getClass(), alg + " was not associated with a " + IMapJunctionTreeBuilder.class.getName());
			return;
		}

		DefaultListModel<JCheckBox> dataModel = (DefaultListModel<JCheckBox>) checkboxList.getModel();
		dataModel.clear();

		for (Node node : net.getNodes()) {
			boolean selected = !builder.getNodesToIgnore().contains(node);
			dataModel.addElement(new JCheckBox(node.getName(), selected));
		}

		checkboxList.updateUI();
		checkboxList.repaint();

	}

	/**
	 * Fills the components of {@link #initComponents()} with listeners.
	 */
	protected void initListeners() {

		if (getMediator() == null) {
			return;
		}

		if (checkboxList != null) {

			// listener to show description
			checkboxList.addListSelectionListener(event -> {

				descriptionLabel.setText("");

				try {
					JCheckBox selectedValue = checkboxList.getSelectedValue();
					if (selectedValue != null) {
						descriptionLabel
								.setText(getMediator().getNetwork().getNode(selectedValue.getText()).getDescription());
					}
				} catch (Exception e) {
					Debug.println(getClass(), "Failed to handle list selection event: " + event);
				}

				descriptionLabel.updateUI();
				descriptionLabel.repaint();

			});

			// listener to check the checkbox
			checkboxList.addMouseListener(new MouseAdapter() {
				public void mousePressed(MouseEvent e) {
					int index = checkboxList.locationToIndex(e.getPoint());
					if (index != -1) {
						JCheckBox checkbox = (JCheckBox) checkboxList.getModel().getElementAt(index);
						checkbox.setSelected(!checkbox.isSelected());
						checkboxList.repaint();
					}
				}
			});
		}
	}

	@Override
	public void commitChanges() {
		try {
			Network net = getMediator().getNetwork();
			IMapJunctionTreeBuilder builder = ((IMapJunctionTreeBuilder) getInferenceAlgorithm()
					.getDefaultJunctionTreeBuilder());
			builder.getNodesToIgnore().clear();

			for (Enumeration<JCheckBox> iterator = ((DefaultListModel<JCheckBox>) checkboxList.getModel())
					.elements(); iterator.hasMoreElements();) {
				JCheckBox checkBox = iterator.nextElement();
				Node node = net.getNode(checkBox.getText());
				if (!checkBox.isSelected()) {
					builder.getNodesToIgnore().add(node);
				}
			}
		} catch (Exception e) {
			revertChanges();
			throw new RuntimeException(e);
		}
	}

	@Override
	public void revertChanges() {
		try {
			this.resetCheckBoxList();
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	@Override
	public JunctionTreeMAPAlgorithm getInferenceAlgorithm() {
		return algorithm;
	}

	/**
	 * Setter for {@link #getInferenceAlgorithm()}.
	 * 
	 * @param algorithm : the Maximum a Posteriori (MAP) algorithm to run.
	 */
	public void setInferenceAlgorithm(JunctionTreeMAPAlgorithm algorithm) {
		this.algorithm = algorithm;
	}

	@Override
	public void setMediator(INetworkMediator mediator) {
		super.setMediator(mediator);
		initComponents();
		initListeners();
	}

	public JLabel getSelectLabel() {
		return selectLabel;
	}

	public void setSelectLabel(JLabel selectLabel) {
		this.selectLabel = selectLabel;
	}

	public JList<JCheckBox> getCheckboxList() {
		return checkboxList;
	}

	public void setCheckboxList(JList<JCheckBox> checkboxList) {
		this.checkboxList = checkboxList;
	}

	public JScrollPane getListScrollPane() {
		return listScrollPane;
	}

	public void setListScrollPane(JScrollPane listScrollPane) {
		this.listScrollPane = listScrollPane;
	}

	public JLabel getDescriptionLabel() {
		return descriptionLabel;
	}

	public void setDescriptionLabel(JLabel descriptionLabel) {
		this.descriptionLabel = descriptionLabel;
	}

	/**
	 * A list cell renderer for a list of checkboxes with node names as labels.
	 * 
	 * @author Shou Matsumoto
	 */
	public class CheckBoxCellRenderer implements ListCellRenderer<JCheckBox> {

		@Override
		public Component getListCellRendererComponent(JList<? extends JCheckBox> list, JCheckBox value, int index,
				boolean isSelected, boolean cellHasFocus) {

			if (value == null) {
				return null;
			}

			value.setBackground(isSelected ? list.getSelectionBackground() : list.getBackground());
			value.setForeground(isSelected ? list.getSelectionForeground() : list.getForeground());
			value.setEnabled(list.isEnabled());
//			value.setSelected(isSelected);
			value.setFont(list.getFont());
			value.setFocusPainted(false);
			value.setBorderPainted(true);
			value.setBorder(
					isSelected ? UIManager.getBorder("List.focusCellHighlightBorder") : new EmptyBorder(1, 1, 1, 1));

			return value;
		}

	}

}
