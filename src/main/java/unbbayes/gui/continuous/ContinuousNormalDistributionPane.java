package unbbayes.gui.continuous;

import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.SvgIcons;
import unbbayes.gui.table.CptTableStyle;
import unbbayes.util.ResourceController;
import unbbayes.util.SortUtil;

/**
 * The editor of a continuous node's normal distribution.
 * <p>
 * Drawn like the CPT editor (issues #50 and #79): a card on the canvas colour of
 * {@link CanvasPalette}, with a tinted header strip that holds the formula and the states of
 * the discrete parents, the parameters as label and field pairs, and the buttons at the
 * bottom. Colours are read from {@link CanvasPalette#current()} and set again after a theme
 * switch; nothing is hard-coded.
 *
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 * @deprecated Continuous node is no longer supported in UnBBayes core. It has
 * now been replaced by the CPS plugin available at http://sourceforge.net/projects/prognos/.
 */
public class ContinuousNormalDistributionPane extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Space around the card, and between the rows of the form, in pixels. */
	static final int GAP = 8;

	/** Columns of each parameter field. */
	static final int FIELD_COLUMNS = 10;

	/** Size of the icons on the formula and the buttons. */
	static final int ICON_SIZE = 14;

	private JPanel followsPane;
	private JLabel followsLabel;

	private List<String> discreteParentNodeNameList;
	private List<String> continuousParentNodeNameList;

	private JPanel parentStateListPane;
	private List<JComboBox> discreteParentNodeStateSelectionList;

	private JPanel inputPane;
	private List<JTextField> constantTextFieldList;
	private JTextField meanTextField;
	private JTextField varianceTextField;

	private JPanel buttonPane;
	private JButton confirmButton;
	private JButton cancelButton;

	/** The card that holds the rows; its border follows the palette. */
	private JPanel card;

	/** Labels drawn in the muted text colour: parameter and parent names. */
	private final List<JLabel> mutedLabels = new ArrayList<JLabel>();

	private ResourceBundle resource = ResourceController.RS_GUI;

	public ContinuousNormalDistributionPane(List<String> discreteParentNodeNameList, List<String> continuousParentNodeNameList) {
		if (discreteParentNodeNameList != null) {
			this.discreteParentNodeNameList = discreteParentNodeNameList;
		} else {
			this.discreteParentNodeNameList = new ArrayList<String>(0);
		}
		if (continuousParentNodeNameList != null) {
			this.continuousParentNodeNameList = continuousParentNodeNameList;
		} else {
			this.continuousParentNodeNameList = new ArrayList<String>(0);
		}
		SortUtil.sort(this.discreteParentNodeNameList);
		SortUtil.sort(this.continuousParentNodeNameList);

		createFollowsPane();
		createParentStateListPane();
		createInputPane();
		createButtonPane();
		createMainPane();
		applyColours();
	}

	private void createMainPane() {
		this.setLayout(new GridBagLayout());

		card = new JPanel();
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		// header strip: the formula, then the discrete parents' states
		card.add(followsPane);
		if (!discreteParentNodeNameList.isEmpty()) {
			card.add(parentStateListPane);
		}
		card.add(inputPane);
		card.add(buttonPane);
		for (Component c : card.getComponents()) {
			((JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT);
		}

		// the card sits at the top left of the canvas, as the CPT table does
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.gridy = 0;
		c.anchor = GridBagConstraints.NORTHWEST;
		c.insets = new Insets(GAP, GAP, GAP, GAP);
		c.weightx = 1;
		c.weighty = 1;
		this.add(card, c);
	}

	public void addConfirmButtonActionListener(ActionListener al) {
		this.confirmButton.addActionListener(al);
	}

	public void addCancelButtonActionListener(ActionListener al) {
		this.cancelButton.addActionListener(al);
	}

	public void addParentStateChangeActionListener(ActionListener al) {
		for (JComboBox comboBox : discreteParentNodeStateSelectionList) {
			comboBox.addActionListener(al);
		}
	}

	private void createButtonPane() {
		this.buttonPane = new JPanel(new FlowLayout(FlowLayout.RIGHT, GAP, GAP));
		this.confirmButton = new JButton(resource.getString("confirmLabel"));
		this.cancelButton = new JButton(resource.getString("cancelLabel"));
		setIcon(confirmButton, "check");
		setIcon(cancelButton, "undo-2");
		buttonPane.add(confirmButton);
		buttonPane.add(cancelButton);
	}

	private static void setIcon(JButton button, String lucideName) {
		Icon icon = SvgIcons.load(SvgIcons.LUCIDE_DIR + lucideName + ".svg", ICON_SIZE);
		if (icon != null) {
			button.setIcon(icon);
			button.setIconTextGap(6);
		}
	}

	private void createInputPane() {
		this.inputPane = new JPanel(new GridBagLayout());
		this.inputPane.setBorder(BorderFactory.createEmptyBorder(GAP, 0, 0, GAP));

		meanTextField = new JTextField(FIELD_COLUMNS);
		varianceTextField = new JTextField(FIELD_COLUMNS);
		int cell = 0;
		addParameter(resource.getString("meanLabel"), meanTextField, cell++);
		addParameter(resource.getString("varianceLabel"), varianceTextField, cell++);

		this.constantTextFieldList = new ArrayList<JTextField>(continuousParentNodeNameList.size());
		for (int i = 0; i < continuousParentNodeNameList.size(); i++) {
			constantTextFieldList.add(i, new JTextField(FIELD_COLUMNS));
			addParameter(resource.getString("constantLabel") + i, constantTextFieldList.get(i), cell++);
		}

	}

	/** Adds a label and its field to the form, two pairs per row as before. */
	private void addParameter(String name, JTextField field, int cell) {
		field.setHorizontalAlignment(SwingConstants.RIGHT);
		JLabel label = mutedLabel(name);
		label.setHorizontalAlignment(SwingConstants.RIGHT);
		label.setLabelFor(field);

		GridBagConstraints c = new GridBagConstraints();
		c.gridy = cell / 2;
		c.gridx = (cell % 2) * 2;
		c.anchor = GridBagConstraints.LINE_END;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.insets = new Insets(0, cell % 2 == 0 ? CptTableStyle.PADDING_X : 2 * GAP, GAP, GAP);
		inputPane.add(label, c);
		c.gridx++;
		c.fill = GridBagConstraints.NONE;
		c.anchor = GridBagConstraints.LINE_START;
		c.insets = new Insets(0, 0, GAP, 0);
		inputPane.add(field, c);
	}

	private JLabel mutedLabel(String text) {
		JLabel label = new JLabel(text);
		mutedLabels.add(label);
		return label;
	}

	public void createFollowsPane() {
		followsPane = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));

		StringBuffer followsTitle = new StringBuffer();
		followsTitle.append(resource.getString("followsLabel") + " ");
		for (int i = 0; i < continuousParentNodeNameList.size(); i++) {
			if (i != 0) {
				followsTitle.append(" + ");
			}
			followsTitle.append(resource.getString("constantLabel") + i + " * " + continuousParentNodeNameList.get(i));
		}
		if (continuousParentNodeNameList.size() > 0) {
			followsTitle.append(" + ");
		}
		followsTitle.append(resource.getString("normalFunctionLabel"));

		followsLabel = new JLabel(followsTitle.toString());
		followsLabel.setIcon(SvgIcons.tinted(SvgIcons.LUCIDE_DIR + "chart-bell-curve.svg", ICON_SIZE,
				() -> CanvasPalette.current().mutedText()));
		followsLabel.setIconTextGap(6);
		followsPane.add(followsLabel);
	}

	private void createParentStateListPane() {
		parentStateListPane = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		discreteParentNodeStateSelectionList = new ArrayList<JComboBox>(discreteParentNodeNameList.size());
		JLabel label;
		JComboBox comboBox;
		boolean first = true;
		for (String name : discreteParentNodeNameList) {
			if (!first) {
				parentStateListPane.add(Box.createHorizontalStrut(2 * GAP));
			}
			first = false;
			// the parent's name, bold and muted as in the CPT header
			label = mutedLabel(name);
			label.setFont(label.getFont().deriveFont(Font.BOLD));
			comboBox = new JComboBox();
			label.setLabelFor(comboBox);
			discreteParentNodeStateSelectionList.add(comboBox);
			parentStateListPane.add(label);
			parentStateListPane.add(Box.createHorizontalStrut(6));
			parentStateListPane.add(comboBox);
		}
	}

	/**
	 * Sets the colours, fonts and borders from {@link CanvasPalette#current()}: the canvas
	 * around the card, the card surface and its hairline border, the header tint behind the
	 * formula and the parents, muted labels.
	 */
	void applyColours() {
		if (card == null) {
			return;
		}
		CanvasPalette p = CanvasPalette.current();
		setBackground(p.canvas());
		card.setBackground(p.nodeFill());
		card.setBorder(BorderFactory.createLineBorder(p.nodeBorder()));
		int pad = CptTableStyle.PADDING_X;
		int vertical = Math.max(2, (CptTableStyle.ROW_HEIGHT - getFontMetrics(baseFont()).getHeight()) / 2);
		boolean parents = parentStateListPane.getParent() == card;
		followsPane.setBackground(p.tableHeader());
		followsPane.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createMatteBorder(0, 0, 1, 0, parents ? p.divider() : p.nodeBorder()),
				BorderFactory.createEmptyBorder(vertical, pad, vertical, pad)));
		parentStateListPane.setBackground(p.tableHeader());
		parentStateListPane.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createMatteBorder(0, 0, 1, 0, p.nodeBorder()),
				BorderFactory.createEmptyBorder(4, pad, 4, pad)));
		inputPane.setBackground(p.nodeFill());
		buttonPane.setBackground(p.nodeFill());
		buttonPane.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, p.divider()));

		followsLabel.setFont(baseFont().deriveFont(Font.BOLD));
		followsLabel.setForeground(p.tableHeaderText());
		for (JLabel label : mutedLabels) {
			label.setForeground(p.mutedText());
		}
	}

	private static Font baseFont() {
		Font f = UIManager.getFont("Table.font");
		if (f == null) {
			f = UIManager.getFont("Label.font");
		}
		return f != null ? f : new JLabel().getFont();
	}

	@Override
	public void updateUI() {
		super.updateUI();
		// a theme switch updates this pane before its children, which then take the look
		// and feel's colours: set the palette's once they are done
		SwingUtilities.invokeLater(this::applyColours);
	}

	/** @return the label that shows the distribution's formula */
	JLabel getFollowsLabel() {
		return followsLabel;
	}

	/** @return the confirm button */
	JButton getConfirmButton() {
		return confirmButton;
	}

	/** @return the cancel button */
	JButton getCancelButton() {
		return cancelButton;
	}

	/** Chooses a state of a discrete parent, if the panel has that parent and state. */
	void selectParentState(String parentName, int state) {
		int parent = discreteParentNodeNameList.indexOf(parentName);
		if (parent >= 0 && state >= 0 && state < discreteParentNodeStateSelectionList.get(parent).getItemCount()) {
			discreteParentNodeStateSelectionList.get(parent).setSelectedIndex(state);
		}
	}

	/**
	 * Chooses the parent states chosen in an earlier panel of the same node, so that a panel built again, e.g. by Undo, shows the
	 * same numbers (#4974). Call it after the states are filled in.
	 */
	public void keepSelectionOf(ContinuousNormalDistributionPane earlier) {
		int[] chosen = earlier.getDiscreteParentNodeStateSelectedList();
		for (int i = 0; i < chosen.length; i++) {
			selectParentState(earlier.discreteParentNodeNameList.get(i), chosen[i]);
		}
	}

	public void fillDiscreteParentStateSelection(String parentName, List<String> stateList) {
		JComboBox comboBox = null;
		for (int i = 0; i < discreteParentNodeNameList.size(); i++) {
			if (discreteParentNodeNameList.get(i).equals(parentName)) {
				comboBox = discreteParentNodeStateSelectionList.get(i);
				break;
			}
		}
		if (comboBox != null) {
			comboBox.removeAllItems();
			for (String state : stateList) {
				comboBox.addItem(state);
			}
		}
	}

	public void setDiscreteAndContinuousParentNodeNameList(
			List<String> discreteParentNodeNameList, List<String> continuousParentNodeNameList) {
		this.discreteParentNodeNameList = discreteParentNodeNameList;
		this.continuousParentNodeNameList = continuousParentNodeNameList;
		SortUtil.sort(this.discreteParentNodeNameList);
		SortUtil.sort(this.continuousParentNodeNameList);
		createParentStateListPane();
	}

	public void setDiscreteParentNodeNameList(
			List<String> discreteParentNodeNameList) {
		this.discreteParentNodeNameList = discreteParentNodeNameList;
		SortUtil.sort(this.discreteParentNodeNameList);
		createParentStateListPane();
	}

	public void setContinuousParentNodeNameList(
			List<String> continuousParentNodeNameList) {
		this.continuousParentNodeNameList = continuousParentNodeNameList;
		SortUtil.sort(this.continuousParentNodeNameList);
		createParentStateListPane();
	}

	public static void main(String[] args) {
		JFrame f = new JFrame();

		List<String> dis = new ArrayList<String>();
		dis.add("D2");
		dis.add("D1");
		dis.add("D4");
		dis.add("D3");

		List<String> con = new ArrayList<String>();
		con.add("C2");
		con.add("C1");
		con.add("C3");

		ContinuousNormalDistributionPane p = new ContinuousNormalDistributionPane(dis, con);

		for (String string : dis) {
			p.fillDiscreteParentStateSelection(string, con);
		}


		f.add(p);
		f.pack();
		f.setVisible(true);
		f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
	}

	public String getMeanText() {
		return meanTextField.getText();
	}

	public void setMeanText(String mean) {
		meanTextField.setText(mean);
	}

	public String getVarianceText() {
		return varianceTextField.getText();
	}

	public void setVarianceText(String variance) {
		varianceTextField.setText(variance);
	}

	public List<String> getConstantTextList() {
		List<String> constantTextList = new ArrayList<String>(constantTextFieldList.size());
		for (JTextField textField : constantTextFieldList) {
			constantTextList.add(textField.getText());
		}
		return constantTextList;
	}

	public void setConstantTextList(List<String> constantList) {
		if (constantList.size() == constantTextFieldList.size()) {
			for (int i = 0; i < constantList.size(); i++) {
				constantTextFieldList.get(i).setText(constantList.get(i));
			}
		}
	}

	public int[] getDiscreteParentNodeStateSelectedList() {
		int[] parentStateList  = new int[discreteParentNodeStateSelectionList.size()];
		for (int i = 0; i < discreteParentNodeStateSelectionList.size(); i++) {
			parentStateList[i] = discreteParentNodeStateSelectionList.get(i).getSelectedIndex();
		}
		return parentStateList;
	}

}
