/*
 *  UnBBayes
 *  Copyright (C) 2002, 2008 Universidade de Brasilia - http://www.unb.br
 *
 *  This file is part of UnBBayes.
 *
 *  UnBBayes is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  UnBBayes is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with UnBBayes.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package unbbayes.gui.mebn;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ResourceBundle;

import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToolBar;

import unbbayes.controller.IconController;
import unbbayes.controller.mebn.FormulaTreeController;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.mebn.auxiliary.MebnToolkit;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.ResidentNodePointer;

/**
 * This class build the pane for edition of the formula of one ContextNode. The
 * formula is a tree structure.
 * 
 * @author Laecio Lima dos Santos
 * @author cardialfly
 *
 */

public class FormulaEditionPane extends JPanel {

	private JToolBar jtbOperator;
	private JPanel upPanel;
	private JPanel downPanel;

	private JScrollPane jspFormulaTree;
	private JToolBar jtbSelectArgTree;
//	private JPanel argTreePanel;
//	private JScrollPane jspArgTreePanel;

//	private JPanel jpOperandos;

	// buttons of the jpOperator

	private JButton btnEqualTo;
	private JButton btnAnd;
	private JButton btnOr;
	private JButton btnNot;
	private JButton btnImplies;
	private JButton btnIf;
	private JButton btnExists;
	private JButton btnForAll;

	private JButton btnOVariableTree;
	private JButton btnNodeTree;
	private JButton btnEntityTree;
	private JButton btnSkolenTree;

	private JPanel variablePanel;
	private ArgumentsTypedPane argsPanel;

	private MEBNController mebnController;
	private FormulaTreeController formulaTreeController;
//	private MFrag mFrag;
	private ContextNode contextNode;

	private CardLayout cardLayout;
	private JPanel jpArgTree;

	/** Load resource file from this package */
	@SuppressWarnings("deprecation")
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.mebn.resources.Resources.class.getName());

	protected IconController iconController = IconController.getInstance();
	
	private JButton btnInstanceTree;

	public FormulaEditionPane(MEBNController _controller, ContextNode context) {

		super();

		this.setBorder(MebnToolkit.getBorderForTabPanel("Context Node"));

		mebnController = _controller;
//		mFrag = mebnController.getCurrentMFrag();
		contextNode = context;

		btnEqualTo = new JButton(iconController.getEqualIcon());
		btnAnd = new JButton(iconController.getAndIcon());
		btnOr = new JButton(iconController.getOrIcon());
		btnNot = new JButton(iconController.getNotIcon());
		btnImplies = new JButton(iconController.getImpliesIcon());
		btnIf = new JButton(iconController.getIffIcon());
		btnExists = new JButton(iconController.getExistsIcon());
		btnForAll = new JButton(iconController.getForallIcon());

		btnEqualTo.setToolTipText(resource.getString("equalToToolTip"));
		btnAnd.setToolTipText(resource.getString("andToolTip"));
		btnOr.setToolTipText(resource.getString("orToolTip"));
		btnNot.setToolTipText(resource.getString("notToolTip"));
		btnImplies.setToolTipText(resource.getString("impliesToolTip"));
		btnIf.setToolTipText(resource.getString("iffToolTip"));
		btnExists.setToolTipText(resource.getString("existsToolTip"));
		btnForAll.setToolTipText(resource.getString("forallToolTip"));

		jtbOperator = new JToolBar();
		jtbOperator.setLayout(new GridLayout(2, 4));
		jtbOperator.add(btnEqualTo);
		jtbOperator.add(btnAnd);
		jtbOperator.add(btnOr);
		jtbOperator.add(btnNot);
		jtbOperator.add(btnImplies);
		jtbOperator.add(btnIf);
		jtbOperator.add(btnExists);
		jtbOperator.add(btnForAll);
		jtbOperator.setFloatable(false);

		formulaTreeController = new FormulaTreeController(_controller, contextNode, this);
		jspFormulaTree = new JScrollPane(formulaTreeController.getFormulaTree());

		btnOVariableTree = new JButton(iconController.getOVariableNodeIcon());
		btnNodeTree = new JButton(iconController.getNodeNodeIcon());
		btnEntityTree = new JButton(iconController.getObjectEntityIcon());
		btnInstanceTree = new JButton(iconController.getEntityInstanceIcon());
		btnSkolenTree = new JButton(iconController.getSkolenNodeIcon());

		btnOVariableTree.setToolTipText(resource.getString("addOVariableTip"));
		btnNodeTree.setToolTipText(resource.getString("addNodeTip"));
		btnEntityTree.setToolTipText(resource.getString("addEntityTip"));
		btnInstanceTree.setToolTipText(resource.getString("addInstanceTip"));
		btnSkolenTree.setToolTipText(resource.getString("addSkolenTip"));

		jtbSelectArgTree = new JToolBar();
		jtbSelectArgTree.setLayout(new GridLayout(1, 4));
		jtbSelectArgTree.add(btnOVariableTree);
		jtbSelectArgTree.add(btnNodeTree);
		jtbSelectArgTree.add(btnEntityTree);
		jtbSelectArgTree.add(btnInstanceTree);
		jtbSelectArgTree.add(btnSkolenTree);

		jtbSelectArgTree.setFloatable(false);

		upPanel = new JPanel(new BorderLayout());
		upPanel.add(jtbOperator, BorderLayout.NORTH);
		upPanel.add(jspFormulaTree, BorderLayout.CENTER);

		cardLayout = new CardLayout();
		jpArgTree = new JPanel(cardLayout);
		jpArgTree.add("NodeTab", replaceByNode());
		jpArgTree.add("OVariableTab", replaceByOVariable());
		variablePanel = formulaTreeController.getFormulaTree().replaceByVariable();
		jpArgTree.add("VariableTab", variablePanel);
		jpArgTree.add("EntityTab", replaceByEntity());
		jpArgTree.add("InstanceTab", new ConstantValueContextPanel(mebnController, formulaTreeController));

	

		cardLayout.show(jpArgTree, "NodeTab");

		downPanel = new JPanel(new BorderLayout());
		downPanel.add(jtbSelectArgTree, BorderLayout.NORTH);
		downPanel.add(jpArgTree, BorderLayout.CENTER);

		GridBagLayout gridbag = new GridBagLayout();
		GridBagConstraints constraints = new GridBagConstraints();

		this.setLayout(gridbag);

		constraints.gridx = 0;
		constraints.gridy = 0;
		constraints.gridwidth = 1;
		constraints.gridheight = 1;
		constraints.weightx = 100;
		constraints.weighty = 60;
		constraints.fill = GridBagConstraints.BOTH;
		constraints.anchor = GridBagConstraints.CENTER;
		gridbag.setConstraints(upPanel, constraints);
		this.add(upPanel);

		constraints.gridx = 0;
		constraints.gridy = 1;
		constraints.gridwidth = 1;
		constraints.gridheight = 1;
		constraints.weightx = 0;
		constraints.weighty = 40;
		constraints.fill = GridBagConstraints.BOTH;
		constraints.anchor = GridBagConstraints.CENTER;
		gridbag.setConstraints(downPanel, constraints);
		this.add(downPanel);

		addListeners();

	}

	/**
	 * Create a empty painel
	 */

	public FormulaEditionPane() {

	}

	public void update() {

	}

	// ---------------------------------------------------------------

	public void setNodeTabActive() {

		cardLayout.show(jpArgTree, "NodeTab");

	}

	public void setOVariableTabActive() {

		cardLayout.show(jpArgTree, "OVariableTab");

	}

	public void setVariableTabActive() {

		jpArgTree.remove(variablePanel);
		variablePanel = replaceByOVariable();
		jpArgTree.add("VariableTab", variablePanel);
		cardLayout.show(jpArgTree, "VariableTab");

	}

	public void setEntityTabActive() {

		cardLayout.show(jpArgTree, "EntityTab");

	}

	public void setArgumentSelectionTab(ResidentNodePointer residentPointer) {

		argsPanel = new ArgumentsTypedPane(contextNode, residentPointer, mebnController);
		JScrollPane scroll = new JScrollPane(argsPanel);
		jpArgTree.add("ResidentArgsTab", scroll);
		cardLayout.show(jpArgTree, "ResidentArgsTab");

	}

	// --------------------------------------------------------------------

	public void addListeners() {

		btnAnd.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				try {
					formulaTreeController.addOperatorAnd();
				} catch (Exception e) {
					showErrorMessage(e.getMessage());
				}
			}
		});

		btnOr.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				try {
					formulaTreeController.addOperatorOr();
				} catch (Exception e) {
					showErrorMessage(e.getMessage());
				}
			}
		});

		btnNot.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				try {
					formulaTreeController.addOperatorNot();
				} catch (Exception e) {
					showErrorMessage(e.getMessage());
				}
			}
		});

		btnEqualTo.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				try {
					formulaTreeController.addOperatorEqualTo();
				} catch (Exception e) {
					showErrorMessage(e.getMessage());
				}
			}
		});

		btnIf.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				try {
					formulaTreeController.addOperatorIf();
				} catch (Exception e) {
					showErrorMessage(e.getMessage());
				}
			}
		});

		btnImplies.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				try {
					formulaTreeController.addOperatorImplies();
				} catch (Exception e) {
					showErrorMessage(e.getMessage());
				}
			}
		});

		btnForAll.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				try {
					formulaTreeController.addOperatorForAll();
				} catch (Exception e) {
					showErrorMessage(e.getMessage());
				}
			}
		});

		btnExists.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				try {
					formulaTreeController.addOperatorExists();
				} catch (Exception e) {
					showErrorMessage(e.getMessage());
				}
			}
		});

		btnNodeTree.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				setNodeTabActive();
			}
		});

		btnEntityTree.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				setEntityTabActive();
			}
		});

		btnOVariableTree.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				setOVariableTabActive();
			}
		});

		btnSkolenTree.setEnabled(false);
		
		
		btnInstanceTree.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				cardLayout.show(jpArgTree, "InstanceTab");
			}
		});

	}

	/**
	 * open the tree for selected the ordinary variable that replaces the actual
	 * node selected.
	 */

	public JPanel replaceByNode() {

		JPanel painel = new JPanel(new BorderLayout());

		MTheoryTreeForReplaceInFormula mTheoryTree = new MTheoryTreeForReplaceInFormula(mebnController,
				formulaTreeController);
		JScrollPane jspOVariableTreeMFrag = new JScrollPane(mTheoryTree);
		painel.add(jspOVariableTreeMFrag, BorderLayout.CENTER);

		return painel;
	}

	/**
	 * open the tree for selected the ordinary variable that replaces the actual
	 * node selected.
	 */

	public JPanel replaceByOVariable() {

		JPanel painelOVariableSelection = new JPanel(new BorderLayout());

		OVariableTreeForReplaceInFormula oVariableTreeMFragReplaceInFormula = new OVariableTreeForReplaceInFormula(
				mebnController, formulaTreeController);
		JScrollPane jspOVariableTreeMFrag = new JScrollPane(oVariableTreeMFragReplaceInFormula);
		painelOVariableSelection.add(jspOVariableTreeMFrag, BorderLayout.NORTH);

		return painelOVariableSelection;

	}

	public JPanel replaceByEntity() {

		JPanel painelEntitySelection = new JPanel(new BorderLayout());

		EntityListForReplaceInFormula entityList = new EntityListForReplaceInFormula(mebnController,
				formulaTreeController);
		JScrollPane jspEntityList = new JScrollPane(entityList);
		painelEntitySelection.add(jspEntityList, BorderLayout.NORTH);
		return painelEntitySelection;

	}

	public void showErrorMessage(String msg) {
		JOptionPane.showMessageDialog(null, msg, resource.getString("error"), JOptionPane.ERROR_MESSAGE);
	}

}
