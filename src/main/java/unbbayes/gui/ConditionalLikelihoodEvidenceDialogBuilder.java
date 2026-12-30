package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToolBar;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;
import javax.swing.border.TitledBorder;

import unbbayes.controller.IconController;
import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.ProbabilisticTableProxy;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.cpt.IArbitraryConditionalProbabilityExtractor;
import unbbayes.prs.bn.cpt.impl.InCliqueConditionalProbabilityExtractor;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * 
 * This is an extension to {@link LikelihoodEvidenceDialogBuilder} to allow
 * likelihood evidence to conditional probabilities.
 * 
 * @author Shou Matsumoto
 */
public class ConditionalLikelihoodEvidenceDialogBuilder
		extends LikelihoodEvidenceDialogBuilder {

	/**
	 * Create a simple conditional probability generator that returns a constant
	 * conditional probability table with only 1 in the cells (1 is the null
	 * value for likelihood evidence).
	 */
	@SuppressWarnings("deprecation")
	private IArbitraryConditionalProbabilityExtractor conditionalProbabilityExtractor = new InCliqueConditionalProbabilityExtractor() {
		@Override
		public IProbabilityFunction buildCondicionalProbability(INode mainNode,
				List<INode> parentNodes, Graph net,
				IInferenceAlgorithm algorithm) {

			// create a table that has uniform values in its cells
			// but does not actually carry data in the table
			ProbabilisticTableProxy proxy = new ProbabilisticTableProxy() {
				private static final long serialVersionUID = 6859177001860509617L;
				/** Return 1 as neutral uniform likelihood. */
				@Override
				protected Float getUniformProbCache() {
					return 1f;
				}
			};

			// make sure it is in uniform distribution mode
			// to always return the same values to all cells
			proxy.setUniformMode(true);

			// add the variables to the table
			proxy.addVariable(mainNode);
			for (INode parent : parentNodes) {
				proxy.addVariable(parent);
			}

			return proxy;
		}
	};

	private JTable potentialJTable;

	private JButton addNodeButton;

	private JButton removeNodeButton;

	private IGUIPotentialTable table;

	private ProbabilisticTable lastProbabilisticTable;

	private JButton okButton;

	private JButton cancelButton;

	/**
	 * Default public constructor
	 */
	public ConditionalLikelihoodEvidenceDialogBuilder() {
		// empty default constructor
	}

	@Override
	protected JPanel buildMainPanel(Graph graph, INode nodeToAddLikelihood,
			IGUIPotentialTable guiPotTable) {
		final JPanel ret = new JPanel(new BorderLayout());

		JTable jTable = guiPotTable.getTable();

		JScrollPane jsp = new JScrollPane(jTable);
		jsp.getViewport().getView().setSize(jTable.getSize());
		jsp.getViewport().setViewSize(jTable.getSize());
		jsp.setBorder(
				new TitledBorder(getResource().getString("likelihoodName")));
		ret.add(jsp, BorderLayout.CENTER);

		return ret;
	}

	@Override
	public JDialog buildDialog(final Graph graph,
			final INode nodeToAddLikelihood, final Component owner) {

		if (graph instanceof SingleEntityNetwork) {
			SingleEntityNetwork singleEntityNetwork = (SingleEntityNetwork) graph;
			if (singleEntityNetwork.isID()) {
				throw new IllegalArgumentException(
						"Virtual evidence for Influence Diagram is not supported yet.");
			}
		}

		// the dialog itself
		JDialog ret = null;
		// extract window of the owner by going up to the parents
		for (Component window = owner; (window != null && ret == null);) {
			if (window instanceof Frame) {
				ret = new JDialog((Frame) window,
						nodeToAddLikelihood.toString(), true);
			} else if (window instanceof Dialog) {
				ret = new JDialog((Dialog) window,
						nodeToAddLikelihood.toString(), true);
			} else {
				window = window.getParent();
			}
		}
		if (ret == null) {
			ret = new JDialog((Frame) null, nodeToAddLikelihood.toString(),
					true);
		}

		if (nodeToAddLikelihood instanceof TreeVariable) {
			TreeVariable treeVariable = (TreeVariable) nodeToAddLikelihood;
			if (!treeVariable.hasLikelihood()) {
				// force the treeVariable.getLikelihoodParents() to reset
				treeVariable.resetLikelihood();
			}
		}

		keepNodeUnlessConfirmed(ret, nodeToAddLikelihood);
		this.fillDialog(ret, graph, nodeToAddLikelihood);
		this.fillDialogActionListeners(ret, graph, nodeToAddLikelihood);

		return ret;
	}

	/**
	 * Fill the content of a dialog. This is used in
	 * {@link #buildDialog(Graph, INode, Component)}
	 * 
	 * @param dialog
	 * @param graph
	 * @param nodeToAddLikelihood
	 */
	protected void fillDialog(JDialog dialog, final Graph graph,
			final INode nodeToAddLikelihood) {

		// buildMainTable throws IllegalArgumentException if
		// buildTableForLikelihoodEvidenceInput throws IllegalArgumentException.
		// this happens when we attempt to add an invalid condition to soft
		// evidence of nodeToAddLikelihood.
		// so, we are doing buildMainTable first, so that all other routines are
		// called after guaranteeing that conditions are consistent
		setTable(this.buildMainTable(graph, nodeToAddLikelihood));

		// by now, the conditions are consistent

		// destroy all previous content
		dialog.getContentPane().removeAll();

		// panel containing tool bar, label and table
		JPanel mainPanel = this.buildMainPanel(graph, nodeToAddLikelihood,
				getTable());

		dialog.getContentPane().setLayout(new BorderLayout());
		dialog.setResizable(true);

		dialog.getContentPane().add(mainPanel, BorderLayout.CENTER);

		JToolBar toolBar = new JToolBar(
				getResource().getString("addFindingTip"),
				SwingConstants.HORIZONTAL);
		toolBar.add(new JLabel(
				getResource().getString("addConditionsSoftEvidence")));

		setAddNodeButton(
				new JButton(IconController.getInstance().getMoreIcon()));
		getAddNodeButton().setToolTipText(
				getResource().getString("addNodeInConditionalEvidence"));
		toolBar.add(getAddNodeButton());

		setRemoveNodeButton(
				new JButton(IconController.getInstance().getLessIcon()));
		getRemoveNodeButton().setToolTipText(
				getResource().getString("removeNodeInConditionalEvidence"));
		toolBar.add(getRemoveNodeButton());

		dialog.getContentPane().add(toolBar, BorderLayout.NORTH);

		JPanel okCancelPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));

		setOkButton(new JButton(getResource().getString("confirmLabel")));
		getOkButton().setToolTipText(getResource().getString("confirmToolTip"));
		okCancelPanel.add(getOkButton());

		setCancelButton(new JButton(getResource().getString("cancelLabel")));
		getCancelButton()
				.setToolTipText(getResource().getString("cancelToolTip"));
		okCancelPanel.add(getCancelButton());

		dialog.getContentPane().add(okCancelPanel, BorderLayout.SOUTH);

		dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		dialog.pack();
	}

	/**
	 * Fill listeners of components created in
	 * {@link #fillDialog(JDialog, Graph, INode)}
	 * 
	 * @param dialog
	 * @param graph
	 * @param nodeToAddLikelihood
	 */
	protected void fillDialogActionListeners(final JDialog dialog,
			final Graph graph, final INode nodeToAddLikelihood) {
		// prepare possible options for nodeToAddLikelihood
		getAddNodeButton().addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				Node option = (Node) JOptionPane.showInputDialog(dialog,
						getResource().getString("nodeName"),
						getResource().getString("selectOneVariable"),
						JOptionPane.QUESTION_MESSAGE,
						IconController.getInstance().getYellowBallIcon(),
						graph.getNodes().toArray(), graph.getNodes().get(0));
				if (option != null
						&& (nodeToAddLikelihood instanceof TreeVariable)) {

					Debug.println(getClass(), "New parent for "
							+ nodeToAddLikelihood + " is " + option);
					TreeVariable node = (TreeVariable) nodeToAddLikelihood;
					if (!node.getLikelihoodParents().contains(option)) {
						node.getLikelihoodParents().add(option);
						try {
							fillDialog(dialog, graph, nodeToAddLikelihood);
							fillDialogActionListeners(dialog, graph,
									nodeToAddLikelihood);
							dialog.repaint();
						} catch (Exception e2) {
							Debug.println(getClass(), "Could not fill dialogs",
									e2);
							JOptionPane.showMessageDialog(dialog,
									e2.getMessage(),
									getResource().getString("error"),
									JOptionPane.WARNING_MESSAGE);
							// undo
							node.getLikelihoodParents().remove(option);
							// rebuild
							fillDialog(dialog, graph, nodeToAddLikelihood);
							fillDialogActionListeners(dialog, graph,
									nodeToAddLikelihood);
							dialog.repaint();
						}
					}
				}
			}
		});

		// listener for removing last condition
		getRemoveNodeButton().addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					// remove the last condition from nodeToAddLikelihood
					if (nodeToAddLikelihood instanceof TreeVariable) {
						TreeVariable node = (TreeVariable) nodeToAddLikelihood;
						if (!node.getLikelihoodParents().isEmpty()) {
							// only remove is there is something to remove
							node.getLikelihoodParents().remove(
									node.getLikelihoodParents().size() - 1);
							// update dialog
							fillDialog(dialog, graph, nodeToAddLikelihood);
							fillDialogActionListeners(dialog, graph,
									nodeToAddLikelihood);
							dialog.repaint();
						}
					}
				} catch (Exception e2) {
					Debug.println(getClass(), "Could not fill dialogs", e2);
					JOptionPane.showMessageDialog(dialog, e2.getMessage(),
							getResource().getString("error"),
							JOptionPane.WARNING_MESSAGE);
				}
			}
		});

		// add lister invoked when closing dialog
		dialog.addComponentListener(
				this.buildLikelihoodEvidenceDialogComponentListener(graph,
						nodeToAddLikelihood, getTable(), null));

		// commit changes and fill nodeToAddLikelihood.likelihood
		getOkButton().addActionListener(e -> {
			if (nodeToAddLikelihood instanceof TreeVariable) {
				TreeVariable node = (TreeVariable) nodeToAddLikelihood;
				
				

				// The likelihood evidence vector is the user input CPT
				// converted to a uni-dimensional array.
				float[] likelihood = new float[getLastProbabilisticTable()
						.tableSize()];
				/*
				 * Normalize the likelihoods if there are values above 1. It's
				 * OK for the sum of likelihood to exceed 1. However,
				 * conditional likelihood evidence may generate CPTs with
				 * negative values in virtual evidence nodes if there are
				 * likelihoods above 1, so just make sure each value in
				 * likelihood array is between [0,1] (its sum may exceed 1,
				 * though).
				 */
				boolean normalize = false;
				double sum = 0f;
				for (int i = 0; i < likelihood.length; i++) {
					likelihood[i] = getLastProbabilisticTable().getValue(i);
					// just make sure there are no negative values
					if (likelihood[i] < 0f) {
						// TODO use localized resource instead
						String message = likelihood[i] + ": likelihood < 0";
						JOptionPane.showMessageDialog(dialog, message,
								getResource().getString("error"),
								JOptionPane.WARNING_MESSAGE);
						throw new IllegalArgumentException(message);
					} else if (likelihood[i] > 1f) {
						normalize = true;
					}
					sum += likelihood[i];
				}
				if (normalize) {
					// just divide the values in the array with the sum
					for (int i = 0; i < likelihood.length; i++) {
						likelihood[i] /= sum;
					}
				}

				// the node.getLikelihoodParents() is already filled with
				// correct parents. So, keep it as is.
				node.addLikeliHood(likelihood, node.getLikelihoodParents());

				// close dialog
				dialog.setVisible(false);
				dialog.dispose();
			}
		});

		// event on cancel button
		getCancelButton().addActionListener(e -> {
			// this will call component listener created in
			// buildLikelihoodEvidenceDialogComponentListener, because it is
			// a "hide" dialog event
			dialog.setVisible(false);
			dialog.dispose();
		});
	}

	@Override
	protected ProbabilisticTable buildTableForLikelihoodEvidenceInput(
			Graph graph, INode nodeToAddLikelihood) {
		if (nodeToAddLikelihood instanceof TreeVariable) {
			TreeVariable treeVariable = (TreeVariable) nodeToAddLikelihood;
			setLastProbabilisticTable((ProbabilisticTable) this
					.getConditionalProbabilityExtractor()
					.buildCondicionalProbability(nodeToAddLikelihood,
							treeVariable.getLikelihoodParents(), graph, null));
			return getLastProbabilisticTable();
		}
		setLastProbabilisticTable(
				(ProbabilisticTable) this.getConditionalProbabilityExtractor()
						.buildCondicionalProbability(nodeToAddLikelihood, null,
								graph, null));
		return getLastProbabilisticTable();
	}

	/**
	 * Button to add condition in conditional soft evidence.
	 * 
	 * @param addNodeButton
	 *            the addNodeButton to set
	 */
	public void setAddNodeButton(JButton addNodeButton) {
		this.addNodeButton = addNodeButton;
	}

	/**
	 * Button to add condition in conditional soft evidence.
	 * 
	 * @return the addNodeButton
	 */
	public JButton getAddNodeButton() {
		return addNodeButton;
	}

	/**
	 * Button to remove condition in conditional soft evidence.
	 * 
	 * @param removeNodeButton
	 *            the removeNodeButton to set
	 */
	public void setRemoveNodeButton(JButton removeNodeButton) {
		this.removeNodeButton = removeNodeButton;
	}

	/**
	 * Button to remove condition in conditional soft evidence.
	 * 
	 * @return the removeNodeButton
	 */
	public JButton getRemoveNodeButton() {
		return removeNodeButton;
	}

	@Override
	protected ComponentListener buildLikelihoodEvidenceDialogComponentListener(
			Graph graph, INode nodeToAddLikelihood, IGUIPotentialTable table,
			JOptionPane optPane) {
		return new ComponentListener() {
			public void componentShown(ComponentEvent e) {
				// do nothing
			}

			public void componentResized(ComponentEvent e) {
				// do nothing
			}

			public void componentMoved(ComponentEvent e) {
				// do nothing
			}

			public void componentHidden(ComponentEvent e) {
				if (nodeToAddLikelihood instanceof TreeVariable) {
					TreeVariable treeVariable = (TreeVariable) nodeToAddLikelihood;
					if (!treeVariable.hasLikelihood()) {
						// force it to clean treeVariable.getLikelihoodParents()
						treeVariable.resetLikelihood();
						Debug.println(getClass(),
								"Cleaned likelihood parents of " + treeVariable
										+ " in graph " + graph);
					}
				}
			}
		};
	}

	/**
	 * This is the table created in {@link #fillDialog(JDialog, Graph, INode)}
	 * based on {@link #buildTableForLikelihoodEvidenceInput(Graph, INode)}
	 * 
	 * @param table
	 *            the table to set
	 */
	public void setTable(IGUIPotentialTable table) {
		this.table = table;
	}

	/**
	 * This is the table created in {@link #fillDialog(JDialog, Graph, INode)}
	 * based on {@link #buildTableForLikelihoodEvidenceInput(Graph, INode)}
	 * 
	 * @return the table
	 */
	public IGUIPotentialTable getTable() {
		return table;
	}

	/**
	 * This is the last dummy table created in
	 * {@link #buildTableForLikelihoodEvidenceInput(Graph, INode)}
	 * 
	 * @param lastProbabilisticTable
	 *            the lastProbabilisticTable to set
	 */
	public void setLastProbabilisticTable(
			ProbabilisticTable lastProbabilisticTable) {
		this.lastProbabilisticTable = lastProbabilisticTable;
	}

	/**
	 * This is the last dummy table created in
	 * {@link #buildTableForLikelihoodEvidenceInput(Graph, INode)}
	 * 
	 * @return the lastProbabilisticTable
	 */
	public ProbabilisticTable getLastProbabilisticTable() {
		return lastProbabilisticTable;
	}

	/**
	 * @param okButton
	 *            the okButton to set
	 */
	public void setOkButton(JButton okButton) {
		this.okButton = okButton;
	}

	/**
	 * @return the okButton
	 */
	public JButton getOkButton() {
		return okButton;
	}

	/**
	 * @param cancelButton
	 *            the cancelButton to set
	 */
	public void setCancelButton(JButton cancelButton) {
		this.cancelButton = cancelButton;
	}

	/**
	 * @return the cancelButton
	 */
	public JButton getCancelButton() {
		return cancelButton;
	}

	/**
	 * @param potentialJTable
	 *            the potentialJTable to set
	 */
	public void setPotentialJTable(JTable guiPotentialTable) {
		this.potentialJTable = guiPotentialTable;
	}

	/**
	 * @return the potentialJTable
	 */
	public JTable getPotentialJTable() {
		return potentialJTable;
	}

	/**
	 * @param conditionalProbabilityExtractor
	 *            the conditionalProbabilityExtractor to set
	 */
	public void setConditionalProbabilityExtractor(
			IArbitraryConditionalProbabilityExtractor conditionalProbabilityExtractor) {
		this.conditionalProbabilityExtractor = conditionalProbabilityExtractor;
	}

	/**
	 * @return the conditionalProbabilityExtractor
	 */
	public IArbitraryConditionalProbabilityExtractor getConditionalProbabilityExtractor() {
		return conditionalProbabilityExtractor;
	}

}
