package unbbayes.learning;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

public class ChooseVariablesWindow extends JDialog {

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;

	private JPanel choosePanel;
	private JScrollPane scrollPane;
	private JPanel centerPanel;
	private JPanel buttonPanel;
	/** The variables the window offers: the file's columns but a compacted file's count (#1857). */
	private ArrayList<Node> variablesVector;
	/** Every column of the file, for the class variable's index; set by the class-variable window only. */
	private ArrayList<Node> allVariables;
	private JButton ok;
	private ChooseInterationController chooseController;
	public int classei = -1;

	/**
	 * Constructs the frame where the user decides which variables will
	 * participate on the netwotk learning. The column the user chose as the
	 * count of a compacted file is not offered: it is not a variable (#1857).
	 * 
	 * @param variables -
	 *            A NodeList with the variable read on the file
	 */
	public ChooseVariablesWindow(ArrayList<Node> variables) {
		this(variables, (Node) null);
	}

	/**
	 * As {@link #ChooseVariablesWindow(ArrayList)}, with one variable that can't be left out: the class variable of TAN and
	 * BAN (#3432). Its box is ticked and can't be changed.
	 *
	 * @param variables the variables read on the file
	 * @param required  the variable that stays; null if all can be left out
	 */
	ChooseVariablesWindow(ArrayList<Node> variables, Node required) {
		super(LearningWindows.owner(), LearningWindows.title(), true);
		setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		Container container = getContentPane();
		variablesVector = offered(variables);
		choosePanel = new JPanel();
		int length = variablesVector.size();
		choosePanel.setLayout(new GridLayout(length, 1, 3, 3));

		/* Construct the checkboxes */
		LearningNode variable;
		for (int i = 0; i < length; i++) {
			variable = (LearningNode) variablesVector.get(i);
			JCheckBox box = new JCheckBox(variable.getName(), true);
			if (variable == required) {
				box.setEnabled(false);
				box.setToolTipText(LearningWindows.text("classVariableAlwaysUsed"));
			}
			choosePanel.add(box);
		}
		ok = new JButton(LearningWindows.text("ok"));
		centerPanel = new JPanel(new GridLayout(1, 2, 10, 10));
		scrollPane = new JScrollPane(choosePanel);
		buttonPanel = new JPanel();
		centerPanel.add(scrollPane);
		buttonPanel.add(ok);
		centerPanel.add(buttonPanel);
		container.add(new JLabel(
				LearningWindows.text("chooseVariablesLabel")),
				BorderLayout.NORTH);
		ok.addActionListener(okListener);
		container.add(centerPanel, BorderLayout.CENTER);
		chooseController = new ChooseInterationController(this);
		setResizable(false);
		pack();
		setLocationRelativeTo(getOwner()); // centred on the UnBBayes window (#492)
		setVisible(true);
	}

	/**
	 * Constructs the frame where the user chooses the class variable (TAN and
	 * BAN). As in {@link #ChooseVariablesWindow(ArrayList)}, the count column of a
	 * compacted file is not offered (#1857); {@link #classei} is still the
	 * chosen variable's index in {@code variables}, every column included.
	 * 
	 * @param variables the variables read on the file
	 * @param classe    not used
	 */
	public ChooseVariablesWindow(ArrayList<Node> variables, int classe) {
		super(LearningWindows.owner(), LearningWindows.title(), true);
		classei = -1;
		setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		Container container = getContentPane();
		allVariables = variables;
		variablesVector = offered(variables);
		choosePanel = new JPanel();
		int length = variablesVector.size();
		choosePanel.setLayout(new GridLayout(length, 1, 3, 3));

		LearningNode variable;
		for (int i = 0; i < length; i++) {
			variable = (LearningNode) variablesVector.get(i);
			// choosePanel.add(new JCheckBox(variable.getName(),true));
			choosePanel.add(new JRadioButton(variable.getName(), false));
		}

		ok = new JButton(LearningWindows.text("ok"));
		centerPanel = new JPanel(new GridLayout(1, 2, 10, 10));
		scrollPane = new JScrollPane(choosePanel);
		buttonPanel = new JPanel();
		centerPanel.add(scrollPane);
		buttonPanel.add(ok);
		centerPanel.add(buttonPanel);
		container.add(new JLabel(LearningWindows.text("chooseClassVariableLabel")),
				BorderLayout.NORTH);
		ok.addActionListener(okListener2);
		container.add(centerPanel, BorderLayout.CENTER);
		chooseController = new ChooseInterationController(this);
		setResizable(false);
		pack();
		setLocationRelativeTo(getOwner()); // centred on the UnBBayes window (#492)
		setVisible(true);
	}

	/**
	 * The columns this window offers (#1857): every column of the file but the
	 * one the user chose as the count of a compacted file, which the
	 * compacted-file question now asks first.
	 * 
	 * @param variables the columns of the file, in their order
	 * @return those that are variables, in the same order
	 */
	static ArrayList<Node> offered(ArrayList<Node> variables) {
		ArrayList<Node> offered = new ArrayList<Node>();
		for (Node node : variables) {
			if (!(node instanceof LearningNode) || !((LearningNode) node).getRep()) {
				offered.add(node);
			}
		}
		return offered;
	}

	public JPanel getChoosePanel() {
		return choosePanel;
	}

	public LearningNode getVariable(int i) {
		return (LearningNode) variablesVector.get(i);
	}

	ActionListener okListener = new ActionListener() {
		public void actionPerformed(ActionEvent ae) {
			chooseController.setVariablesState();
		}
	};

	ActionListener okListener2 = new ActionListener() {
		public void actionPerformed(ActionEvent ae) {
			int chosen = chooseController.setVariablesState(0);
			// back to the index among all the columns, which the callers expect (#1857)
			classei = chosen == -1 ? -1 : allVariables.indexOf(variablesVector.get(chosen));
			if (classei != -1) {
				dispose();
			} else {
				String msg = LearningWindows.text("chooseClassVariableError");
				JOptionPane.showMessageDialog(ChooseVariablesWindow.this, msg, LearningWindows.text("errorTitle"),
						JOptionPane.ERROR_MESSAGE);
			}
		}
	};
}