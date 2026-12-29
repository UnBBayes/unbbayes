package unbbayes.gui.option.extension;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Enumeration;

import javax.swing.DefaultListModel;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;

import unbbayes.controller.LongPropagation;
import unbbayes.prs.bn.inference.extension.LPEText;
import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.MAPJunctionTreeBuilder;
import unbbayes.prs.bn.ProbabilisticNode;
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

	private JPanel mainPanel;

	private JCheckBox ignoreEvidenceCheckbox;
	
	private static Color defaultNodeColor = ProbabilisticNode.getDescriptionColor();
	
	private Color ignoredNodeColor = Color.DARK_GRAY;

	/**
	 * Default constructor of plug-ins must be public.
	 */
	public JunctionTreeMAPOptionPanel() {
		super();

		JunctionTreeMAPAlgorithm algorithmToSet = new JunctionTreeMAPAlgorithm();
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
		mainPanel = new JPanel(new BorderLayout());
		this.add(mainPanel, BorderLayout.CENTER);

		selectLabel = new JLabel(LPEText.get("mapSelectNodes"), SwingConstants.CENTER);
		mainPanel.add(selectLabel, BorderLayout.NORTH);

		checkboxList = new JList<>(new DefaultListModel<>());
		checkboxList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
		checkboxList.setCellRenderer(new CheckBoxCellRenderer());

		listScrollPane = new JScrollPane(checkboxList);
		checkboxList.setLayoutOrientation(JList.VERTICAL_WRAP);

		mainPanel.add(listScrollPane, BorderLayout.CENTER);

		descriptionLabel = new JLabel();
		mainPanel.add(descriptionLabel, BorderLayout.SOUTH);

		boolean checked = false;
		JunctionTreeMAPAlgorithm alg = getInferenceAlgorithm();
		if (alg != null) {
			checked = alg.isIgnoreEvidenceUnselectedNodes();
		}
		ignoreEvidenceCheckbox = new JCheckBox(LPEText.get("mapIgnoreEvidence"), checked);
		this.add(ignoreEvidenceCheckbox, BorderLayout.SOUTH);

		this.resetCheckBoxList();
	}

	public void resetCheckBoxList() {

		checkboxList.clearSelection();

		INetworkMediator mediator = getMediator();
		if (mediator == null) {
			Debug.println(getClass(), "Mediator was null");
			return;
		}

		Network net = mediator.getNetwork();
		if (net == null) {
			Debug.println(getClass(), "No network was found.");
			return;
		}

		JunctionTreeMAPAlgorithm alg = getInferenceAlgorithm();
		if (alg == null) {
			Debug.println(getClass(), "Inference algorithm was not found");
			return;
		}

		DefaultListModel<JCheckBox> dataModel = (DefaultListModel<JCheckBox>) checkboxList.getModel();
		dataModel.clear();

		for (Node node : net.getNodes()) {
			boolean selected = !alg.getNodesToIgnore().contains(node);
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
				@Override
				public void mousePressed(MouseEvent e) {
					int index = checkboxList.locationToIndex(e.getPoint());
					if (index != -1) {
						JCheckBox checkbox = checkboxList.getModel().getElementAt(index);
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
			getInferenceAlgorithm().getNodesToIgnore().clear();

			for (Enumeration<JCheckBox> iterator = ((DefaultListModel<JCheckBox>) checkboxList.getModel())
					.elements(); iterator.hasMoreElements();) {
				JCheckBox checkBox = iterator.nextElement();
				Node node = net.getNode(checkBox.getText());
				if (!checkBox.isSelected()) {
					getInferenceAlgorithm().getNodesToIgnore().add(node);
					node.setColor(getIgnoredNodeColor());
				} else {
					node.setColor(getDefaultNodeColor());
				}
			}

			getInferenceAlgorithm().setIgnoreEvidenceUnselectedNodes(this.getIgnoreEvidenceCheckbox().isSelected());

		} catch (Exception e) {
			revertChanges();
			throw new UnsupportedOperationException("Failed to commit changes.", e);
		}
	}

	@Override
	public void revertChanges() {
		try {
			this.resetCheckBoxList();

			this.getIgnoreEvidenceCheckbox().setSelected(getInferenceAlgorithm().isIgnoreEvidenceUnselectedNodes());

		} catch (Exception e) {
			throw new UnsupportedOperationException("Failed to revert/reset changes.", e);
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
		if (algorithm != null) {
			algorithm.setStatusLine(text -> {
				Runnable show = () -> {
					if (getMediator() != null) {
						getMediator().getScreen().setStatus(text);
					}
				};
				if (!LongPropagation.runAfterwards(show)) { // a long calculation runs on another thread (#4649)
					show.run();
				}
			});
		}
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

	public JPanel getMainPanel() {
		return mainPanel;
	}

	public void setMainPanel(JPanel mainPanel) {
		this.mainPanel = mainPanel;
	}

	public JCheckBox getIgnoreEvidenceCheckbox() {
		return ignoreEvidenceCheckbox;
	}

	public void setIgnoreEvidenceCheckbox(JCheckBox ignoreEvidenceCheckbox) {
		this.ignoreEvidenceCheckbox = ignoreEvidenceCheckbox;
	}

	/**
	 * @return the default color of nodes.
	 */
	public static Color getDefaultNodeColor() {
		return defaultNodeColor;
	}

	/**
	 * @param defaultNodeColor : the default color of nodes.
	 */
	public static void setDefaultNodeColor(Color defaultNodeColor) {
		JunctionTreeMAPOptionPanel.defaultNodeColor = defaultNodeColor;
	}

	/**
	 * @return color of ignored nodes
	 */
	public Color getIgnoredNodeColor() {
		return ignoredNodeColor;
	}

	/**
	 * @param ignoredNodeColor : color of ignored nodes
	 */
	public void setIgnoredNodeColor(Color ignoredNodeColor) {
		this.ignoredNodeColor = ignoredNodeColor;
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
			value.setFont(list.getFont());
			value.setFocusPainted(false);
			value.setBorderPainted(true);
			value.setBorder(
					isSelected ? UIManager.getBorder("List.focusCellHighlightBorder") : new EmptyBorder(1, 1, 1, 1));

			return value;
		}

	}

}
