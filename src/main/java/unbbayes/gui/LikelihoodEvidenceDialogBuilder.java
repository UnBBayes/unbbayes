/**
 * 
 */
package unbbayes.gui;

import java.awt.Component;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyEvent;
import java.text.NumberFormat;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.KeyStroke;

import unbbayes.gui.table.CptTableModel;
import unbbayes.gui.table.GUIPotentialTableFactoryImpl;
import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * Default implementation of {@link ILikelihoodEvidenceDialogBuilder}
 * @author Shou Matsumoto
 *
 */
public class LikelihoodEvidenceDialogBuilder implements ILikelihoodEvidenceDialogBuilder {

	private NumberFormat numberFormat;
	
	private ResourceBundle resource = ResourceController.newInstance().getBundle(
				unbbayes.gui.resources.GuiResources.class.getName(),
				Locale.getDefault(),
				LikelihoodEvidenceDialogBuilder.class.getClassLoader()
			);

	/**
	 * Default constructor must be public
	 */
	public LikelihoodEvidenceDialogBuilder() {
		// TODO Auto-generated constructor stub
		this.setNumberFormat( NumberFormat.getInstance(Locale.US));
		this.getNumberFormat().setMaximumFractionDigits(2);
	}

	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.gui.ILikelihoodEvidenceDialogBuilder#buildDialog(unbbayes.prs.Graph, unbbayes.prs.INode, java.awt.Component)
	 */
	public JDialog buildDialog(Graph graph, final INode nodeToAddLikelihood, final Component owner) {
		
		final IGUIPotentialTable table = this.buildMainTable( graph, nodeToAddLikelihood);
		
		JPanel mainPanel = this.buildMainPanel( graph, nodeToAddLikelihood, table);
		
		final JOptionPane optPane = new JOptionPane(mainPanel, JOptionPane.QUESTION_MESSAGE, JOptionPane.OK_CANCEL_OPTION);
		
		JDialog ret = optPane.createDialog(owner, getResource().getString("likelihoodName"));
		ret.setResizable(true);
		
		// add lister invoked when closing dialog and OK was pressed
		ret.addComponentListener(this.buildLikelihoodEvidenceDialogComponentListener(graph, nodeToAddLikelihood, table, optPane));
		
		
		ret.pack();
		return ret;
	}

	/**
	 * Builds the center panel of the dialog in {@link #buildDialog(INode, Component)}
	 * @param graph 
	 * @param nodeToAddLikelihood : the node passed from {@link #buildDialog(INode, Component)}
	 * @param table : the table created in {@link #buildMainTable(INode)}
	 * @return a JPanel with a label and table.
	 */
	protected JPanel buildMainPanel(Graph graph, INode nodeToAddLikelihood,
			IGUIPotentialTable table) {
		JPanel panel = new JPanel();
		JLabel label = new JLabel(nodeToAddLikelihood.toString());
		panel.add(label);

//		panel.add(table);
		panel.add(table.getTopComponent());

		return panel;
	}


	/**
	 * Generates the main JTable which will display the states and likelihoods and 
	 * allow input to user.
	 * @param graph 
	 * @param nodeToAddLikelihood : the node passed from {@link #buildDialog(INode, Component)}
	 * @return : a JTable with states and likelihood distribution
	 */
	protected IGUIPotentialTable buildMainTable(Graph graph, INode nodeToAddLikelihood) {
		// dummy table to display to user
		ProbabilisticTable dummyTable = this.buildTableForLikelihoodEvidenceInput(graph, nodeToAddLikelihood);
		
		
		GUIPotentialTableFactoryImpl factory = new GUIPotentialTableFactoryImpl();
		factory.setPotentialTable(dummyTable);
		// likelihoods are ratios, not a distribution: do not warn about their sum (issue #50)
		factory.setToCheckColumnSums(false);
		return factory.makeTable();
	}
	
	/**
	 * This method is used in {@link #buildMainTable(Graph, INode)} in order
	 * to create a dummy potential table to display to user, so that
	 * user can input values for likelhood evidence.
	 * @param graph 
	 * @param nodeToAddLikelihood : the node passed from {@link #buildDialog(INode, Component)}
	 * @return
	 */
	protected ProbabilisticTable buildTableForLikelihoodEvidenceInput(Graph graph, INode nodeToAddLikelihood) {
		ProbabilisticTable ret = new ProbabilisticTable();
		ret.addVariable(nodeToAddLikelihood);
//		float uniform = 1f / nodeToAddLikelihood.getStatesSize();
		float uniform = 1f; // just use 1 as neutral value
		for (int i = 0; i < ret.tableSize(); i++) {
			ret.setValue(i, uniform);
		}
		return ret;
	}


	/**
	 * Generates an instance of component listener which will commit changes on a table after the component is closed (i.e. hidden).
	 * @param graph 
	 * @param nodeToAddLikelihood
	 * @param table
	 * @param optPane
	 * @return {@link LikelihoodEvidenceDialogComponentListener}
	 */
	protected ComponentListener buildLikelihoodEvidenceDialogComponentListener(
			Graph graph, INode nodeToAddLikelihood, IGUIPotentialTable table, JOptionPane optPane) {
		return new LikelihoodEvidenceDialogComponentListener(nodeToAddLikelihood, table, optPane);
	}


	/**
	 * @return the resource
	 */
	public ResourceBundle getResource() {
		return resource;
	}


	/**
	 * @param resource the resource to set
	 */
	public void setResource(ResourceBundle resource) {
		this.resource = resource;
	}


	/**
	 * Format used by the input dialog created in {@link #buildDialog(INode, Component)}
	 * @param numberFormat the numberFormat to set
	 */
	public void setNumberFormat(NumberFormat nuberFormat) {
		this.numberFormat = nuberFormat;
	}


	/**
	 * Format used by the input dialog created in {@link #buildDialog(INode, Component)}
	 * @return the numberFormat
	 */
	public NumberFormat getNumberFormat() {
		return numberFormat;
	}
	
	/**
	 * The number typed for a state. It is the stored one: the cell's text is in the user's language, and {@link #getNumberFormat()}
	 * read a Portuguese 0,25 as 25 (issue #4426).
	 */
	private float likelihoodAt(JTable cells, int state) throws ParseException {
		Float stored = cells.getModel() instanceof CptTableModel ? ((CptTableModel) cells.getModel()).numberAt(state, 1) : null;
		return stored != null ? stored : getNumberFormat().parse((String) cells.getValueAt(state, 1)).floatValue();
	}

	/**
	 * Makes a dialog leave the node as it was unless OK is pressed. The dialogs that take conditions change the node's list of
	 * conditions while they are open, and the numbers that wait for the next propagation are read with that list: after
	 * Cancel they would be read with other conditions, and give a wrong probability (#4466). Cancel, Esc and the close button
	 * of the window all count.
	 *
	 * @param dialog closes on Esc from now on
	 * @param node as it is when this is called
	 */
	static void keepNodeUnlessConfirmed(final JDialog dialog, INode node) {
		dialog.getRootPane().registerKeyboardAction(e -> {
			dialog.setVisible(false);
			dialog.dispose();
		}, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
		if (!(node instanceof TreeVariable)) {
			return;
		}
		final TreeVariable variable = (TreeVariable) node;
		final float[] numbers = variable.getLikelihood();
		final List<INode> conditions = new ArrayList<INode>(variable.getLikelihoodParents());
		// not a component listener: its event can come after the caller of a modal dialog has gone on
		dialog.addHierarchyListener(e -> {
			boolean hidden = (e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !dialog.isShowing();
			// OK gives the node an array of its own
			if (hidden && variable.getLikelihood() == numbers) {
				variable.getLikelihoodParents().clear();
				variable.getLikelihoodParents().addAll(conditions);
			}
		});
	}

	/**
	 * Component listener for the dialog generated in {@link LikelihoodEvidenceDialogBuilder#buildDialog(INode, Component)} 
	 * to commit changes on a table after the component is closed (i.e. hidden)
	 * @author Shou Matsumoto
	 */
	public class LikelihoodEvidenceDialogComponentListener implements ComponentListener {
		private final INode nodeToAddLikelihood;
		private final IGUIPotentialTable table;
		private final JOptionPane optPane;
		/**
		 * @param nodeToAddLikelihood : the node to update
		 * @param table : the table to read
		 * @param optPane : the option pane related to the dialog of {@link LikelihoodEvidenceDialogBuilder#buildDialog(INode, Component)}.
		 * This is accessed in order to obtain the user selection
		 */
		public LikelihoodEvidenceDialogComponentListener(
				INode nodeToAddLikelihood, IGUIPotentialTable table, JOptionPane optPane) {
					this.nodeToAddLikelihood = nodeToAddLikelihood;
					this.table = table;
					this.optPane = optPane;
		}
		
		/*
		 * (non-Javadoc)
		 * @see java.awt.event.ComponentListener#componentHidden(java.awt.event.ComponentEvent)
		 */
		public void componentHidden(ComponentEvent e) {
			if (optPane.getValue()!= null && optPane.getValue().equals(JOptionPane.OK_OPTION)) {
				// commit changes
				
				//Get the original probabilities values
				float[] stateProbabilities = new float[nodeToAddLikelihood.getStatesSize()];
				
				try {
					for (int i = 0; i < nodeToAddLikelihood.getStatesSize(); i++) {
						stateProbabilities[i] = likelihoodAt(table.getTable(), i);
					}
				} catch (ParseException pe) {
					Debug.println(getClass(), "Error parsing number", pe);
					JOptionPane.showMessageDialog(null, pe.getMessage());
					return;
				}
				
				//Get the total probability 
				float totalProbability = 0; 
				for (int i = 0; i < nodeToAddLikelihood.getStatesSize(); i++) {
					totalProbability += stateProbabilities[i];
				}
				
				if (totalProbability == 0.0) {
					JOptionPane.showMessageDialog(null,getResource().getString("likelihoodName") + ": 0");
					return;
				}
				
				//Normalize the probabilities values
				// Also verify the state that has the highest probability
				for (int i = 0; i < nodeToAddLikelihood.getStatesSize(); i++) {
					stateProbabilities[i] = stateProbabilities[i] / totalProbability;
				}
				
				((TreeVariable)nodeToAddLikelihood).addLikeliHood(stateProbabilities);
			}
		}
		public void componentShown(ComponentEvent e) {}
		public void componentResized(ComponentEvent e) {}
		public void componentMoved(ComponentEvent e) {}
	}
}
