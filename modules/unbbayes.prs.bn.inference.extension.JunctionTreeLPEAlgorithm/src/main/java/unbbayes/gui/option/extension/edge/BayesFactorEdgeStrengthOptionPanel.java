package unbbayes.gui.option.extension.edge;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.GridLayout;
import java.awt.event.ComponentEvent;
import java.awt.event.ContainerEvent;
import java.awt.event.ContainerListener;
import java.util.ArrayList;
import java.util.Map;

import javax.swing.JComboBox;
import javax.swing.JLabel;

import unbbayes.controller.INetworkMediator;
import unbbayes.draw.UShapeLine;
import unbbayes.draw.UShapeProbabilisticNode;
import unbbayes.draw.UShapeState;
import unbbayes.gui.PNCompilationPane;
import unbbayes.gui.PNEditionPane;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.inference.extension.edge.BayesFactorEdgeStrengthAlgorithm;
import unbbayes.prs.bn.inference.extension.edge.IEdgeStrengthAlgorithm;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IClassVariableInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * This is the option panel for the algorithm that calculates and fill
 * {@link Edge#setStrength(float)} with Bayes factors.
 * 
 * @author cardialfly
 */
public class BayesFactorEdgeStrengthOptionPanel extends MutualInfoEdgeStrengthOptionPanel {

	private static final long serialVersionUID = 5810928722806456779L;
	private JComboBox<INode> mainNodeComboBox;
	private JComboBox<IInferenceAlgorithm> abductionComboBox;

	/**
	 * Default constructor of plug-ins must be public.
	 */
	public BayesFactorEdgeStrengthOptionPanel() {
		this(new BayesFactorEdgeStrengthAlgorithm(new JunctionTreeAlgorithm()));
	}

	/**
	 * Default constructor initializing fields.
	 * 
	 * @param algorithm : the algorithm to configure.
	 */
	public BayesFactorEdgeStrengthOptionPanel(BayesFactorEdgeStrengthAlgorithm algorithm) {
		super();
		this.setDefaultGUIEdgeListener(new BayesFactorGuiEdgeListener());
		this.setInferenceAlgorithm(algorithm);
		this.setName("BayesFactorEdgeStrength");

		resetComponents();
	}

	protected void resetComponents() {

		removeAll();

		INetworkMediator mediator = getMediator();
		if (mediator != null) {
			this.setLayout(new GridLayout(0, 1));

			this.add(new JLabel("Select main node: "));

			ArrayList<Node> nodes = mediator.getNetwork().getNodes();
			mainNodeComboBox = new JComboBox<INode>(nodes.toArray(new Node[nodes.size()]));
			try {
				mainNodeComboBox.setSelectedItem(
						((IClassVariableInferenceAlgorithm) getInferenceAlgorithm()).getMainVariable());
			} catch (Exception e) {
				Debug.println(getClass(), "Failed to set main variable to current value.", e);
			}
			this.add(mainNodeComboBox);

			this.add(new JLabel("Select abduction algorithm (optional): "));

			IInferenceAlgorithm abductionAlgorithms[] = { null,
					BayesFactorEdgeStrengthAlgorithm.MPE_ABDUCTION_ALGORITHM };
			abductionComboBox = new JComboBox<IInferenceAlgorithm>(abductionAlgorithms);
			try {
				abductionComboBox.setSelectedItem(
						((BayesFactorEdgeStrengthAlgorithm) getInferenceAlgorithm()).getAbductionAlgorithm());
			} catch (Exception e) {
				Debug.println(getClass(), "Failed to set abduction algorithm to current value.", e);
			}
			this.add(abductionComboBox);

		} else {
			mainNodeComboBox = null;
			abductionComboBox = null;
			this.add(new JLabel("Mediator is not set."));
		}
	}

	@Override
	public void commitChanges() {
		super.commitChanges();

		// extract main node from combo box
		INode mainNode = null;
		JComboBox<INode> comboBox = getMainNodeComboBox();
		if (comboBox != null) {
			mainNode = (INode) comboBox.getSelectedItem();
		}
		// set main node
		IInferenceAlgorithm algorithm = getInferenceAlgorithm();
		if (algorithm instanceof IClassVariableInferenceAlgorithm) {
			((IClassVariableInferenceAlgorithm) algorithm).setMainVariable(mainNode);
		}

		// extract abduction algorithm from combo box
		IInferenceAlgorithm abductionAlgorithm = null;
		JComboBox<IInferenceAlgorithm> abductionComboBox = getAbductionComboBox();
		if (abductionComboBox != null) {
			abductionAlgorithm = (IInferenceAlgorithm) abductionComboBox.getSelectedItem();
		}

		// set abduction algorithm
		if (algorithm instanceof BayesFactorEdgeStrengthAlgorithm) {
			((BayesFactorEdgeStrengthAlgorithm) algorithm).setAbductionAlgorithm(abductionAlgorithm);
		}

	}

	@Override
	public void setMediator(INetworkMediator mediator) {
		super.setMediator(mediator);
		resetComponents();
	}

	/**
	 * @return the mainNodeComboBox
	 */
	public JComboBox<INode> getMainNodeComboBox() {
		return mainNodeComboBox;
	}

	/**
	 * @param mainNodeComboBox the mainNodeComboBox to set
	 */
	public void setMainNodeComboBox(JComboBox<INode> mainNodeComboBox) {
		this.mainNodeComboBox = mainNodeComboBox;
	}

	/**
	 * @return the abductionComboBox
	 */
	public JComboBox<IInferenceAlgorithm> getAbductionComboBox() {
		return abductionComboBox;
	}

	/**
	 * @param abductionComboBox the abductionComboBox to set
	 */
	public void setAbductionComboBox(JComboBox<IInferenceAlgorithm> abductionComboBox) {
		this.abductionComboBox = abductionComboBox;
	}

	/**
	 * This is a listener that will change the stroke of arcs in the GUI accordingly
	 * to edge strength calculated by {@link BayesFactorEdgeStrengthAlgorithm}. This
	 * should be included as a component listener to the BN compilation panel, and a
	 * container listener of the canvas (graph panel).
	 * 
	 * @author cardialfly
	 */
	public class BayesFactorGuiEdgeListener extends GuiEdgeListener {

		private Color mainNodeColorBackup = null;

		/**
		 * Default constructor
		 */
		public BayesFactorGuiEdgeListener() {
			super();
			// limit the line width
			setLineWidthMultiplier(10f);
			setStrengthThreshold(0.01f);
		}

		/** Modify stroke, color, and direction of arcs */
		public void componentAdded(ContainerEvent e) {

			// extract the component that was added
			Component component = e.getChild();
			if (component == null) {
				return;
			}

			IInferenceAlgorithm algorithm = getInferenceAlgorithm();
			// check if algorithm is the selected one
			try {
				if (!getMediator().getInferenceAlgorithm().equals(algorithm)) {
					Debug.println(getClass(), "Current algorithm is not the one managed by this plug-in");
					try {
						// make sure component listener is not invoked again
						getMediator().getScreen().getNetWindowCompilation()
								.removeComponentListener(getDefaultGUIEdgeListener());
					} catch (Exception e2) {
					}
					return;
				}
			} catch (Exception t) {
			}

			if (!isSpecialStrokeEnabled()) {
				return;
			} else if (component instanceof UShapeProbabilisticNode) {
				// the component was a node in the GUI
				final UShapeProbabilisticNode nodeShape = (UShapeProbabilisticNode) component;
				// add a listener to change color of labels of main states
				nodeShape.addContainerListener(new ContainerListener() {
					public void componentRemoved(ContainerEvent e) {
					}

					public void componentAdded(ContainerEvent e) {
						if (!isSpecialStrokeEnabled()) {
							return;
						}
						Component childComponent = e.getChild();
						if (childComponent instanceof UShapeState) {
							// a state shape was added
							UShapeState shape = (UShapeState) childComponent;
							// the node that the parent shape represents
							Node node = nodeShape.getNode();
							// get algorithm to extract the main states of this node
							IInferenceAlgorithm algorithm = getInferenceAlgorithm();
							String mainStateLabel = null;
							if (algorithm instanceof IEdgeStrengthAlgorithm) {
								// get the mapping of main states
								Map<INode, Integer> mainStates = ((IEdgeStrengthAlgorithm) algorithm).getMainStates();
								if (mainStates != null) {
									Integer stateIndex = mainStates.get(node);
									if (stateIndex != null && stateIndex >= 0 && stateIndex < node.getStatesSize()) {
										mainStateLabel = node.getStateAt(stateIndex);
									}
								}
							}
							if (mainStateLabel != null && !mainStateLabel.isEmpty()) {
								if (shape.getName().equalsIgnoreCase(mainStateLabel)) {
									shape.setLabelColor(Color.RED);
								} else {
									shape.setLabelColor(shape.getLineColor());
								}
							}
						}
					}
				});
			} else if (component instanceof UShapeLine) {

				// extract the line (in GUI) and respective edge object
				UShapeLine shape = (UShapeLine) component;
				Edge edge = shape.getEdge();

				// extract the mediator (to access GUI)
				INetworkMediator mediator = getMediator();
				if (mediator == null) {
					return;
				}
				// extract the network
				Graph net = algorithm.getNetwork();
				if (net == null) {
					return;
				}

				// extract strength of current edge
				Float strength = null;
				float totalStrength = 1f;
				if (algorithm instanceof IEdgeStrengthAlgorithm) {
					strength = ((IEdgeStrengthAlgorithm) algorithm).getStrength(edge);
					// wrap infinite width
					if (strength != null && strength.isInfinite()) {
						if (strength < 0) {
							strength = -getLineWidthMultiplier();
						} else {
							strength = getLineWidthMultiplier();
						}
					}

					// get sum of all arc strength, so that we can normalize strength
					totalStrength = 0f;
					for (Float str : ((IEdgeStrengthAlgorithm) algorithm).getAllStrength().values()) {
						if (str == null || str.isNaN()) {
							continue;
						}
						// wrap infinite width
						if (str.isInfinite()) {
							str = getLineWidthMultiplier();
						}
						totalStrength += Math.abs(str);
					}
				}

				if (strength != null) {

//					try {
//						Debug.println(getClass(), "Main state of " + edge.getOriginNode() + " is "
//								+ ((IEdgeStrengthAlgorithm) algorithm).getMainStates().get(edge.getOriginNode()));
//						Debug.println(getClass(), "Main state of " + edge.getDestinationNode() + " is "
//								+ ((IEdgeStrengthAlgorithm) algorithm).getMainStates().get(edge.getDestinationNode()));
//					} catch (Throwable t) {
//						Debug.println(getClass(), "Failed to trace/debug main states of nodes in edge " + edge, t);
//					}

					// the stroke of the line
					if (Math.abs(strength) < getStrengthThreshold()) {
						// null influence
						// take out the direction of the arc
						edge.setDirection(false);

						// use gray dashed line
						shape.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f,
								getLowStrengthShapeDash(), 0.0f));
						shape.setLineColor(Color.GRAY);
						shape.repaint();
					} else {
						// this is negative or positive influence
						// restore the direction of the arc
						edge.setDirection(true);

						// let the width of the line to be proportional to strength
						float width = 1f + (Math.abs(strength) / totalStrength) * getLineWidthMultiplier();
						if (Float.isNaN(width) || width < 1f) {
							// do not allow width smaller than 1pt
							width = 1f;
						}
						shape.setStroke(new BasicStroke(width));
						Debug.println(getClass(), "Setting width of edge... " + edge + " strength = " + strength);

						if (strength > 0) {
							// positive influence
							shape.setLineColor(Color.GREEN);
						} else {
							// negative influence
							shape.setLineColor(Color.RED);
						}
						shape.repaint();
					}
				}
			}
		}

		/**
		 * Backup color of main node
		 */
		@Override
		public void componentShown(ComponentEvent e) {

			IInferenceAlgorithm algorithm = getInferenceAlgorithm();
			// check if algorithm is the selected one
			try {
				if (!getMediator().getInferenceAlgorithm().equals(algorithm)) {
					Debug.println(getClass(), "Current algorithm is not the one managed by this plug-in");
					try {
						// make sure component listener is not invoked again
						getMediator().getScreen().getNetWindowCompilation()
								.removeComponentListener(getDefaultGUIEdgeListener());
					} catch (Exception e2) {
					}
					return;
				}
			} catch (Exception t) {
			}

			if (e.getComponent() instanceof PNCompilationPane) {
				// compilation pane was selected.
				// backup color of main node
				if (algorithm instanceof IClassVariableInferenceAlgorithm) {
					INode mainVariable = ((IClassVariableInferenceAlgorithm) algorithm).getMainVariable();
					if (mainVariable instanceof Node) {
						mainNodeColorBackup = ((Node) mainVariable).getColor();
						((Node) mainVariable).setColor(Color.CYAN);
					}
				}
				// backup attributes from superclasas
				super.componentShown(e);

			} else if (e.getComponent() instanceof PNEditionPane) {
				// BN edit pane was selected.
				// restore to backup
				if (algorithm instanceof IClassVariableInferenceAlgorithm) {
					INode mainVariable = ((IClassVariableInferenceAlgorithm) algorithm).getMainVariable();
					if (mainVariable instanceof Node) {
						if (mainNodeColorBackup != null) {
							((Node) mainVariable).setColor(mainNodeColorBackup);
						}
					}
				}
				// do not call superclass method if we are not showing a compilation pane
			}
		}

		/**
		 * Restore backup of color of main node
		 */
		@Override
		public void componentHidden(ComponentEvent e) {
			// only run this if we are hiding a PNCompilationPane
			if (!(e.getComponent() instanceof PNCompilationPane)) {
				return;
			}

			IInferenceAlgorithm algorithm = getInferenceAlgorithm();

			// check if algorithm is the selected one
			try {
				if (!getMediator().getInferenceAlgorithm().equals(algorithm)) {
					Debug.println(getClass(), "Current algorithm is not the one managed by this plug-in");
					try {
						// make sure component listener is not invoked again
						getMediator().getScreen().getNetWindowCompilation()
								.removeComponentListener(getDefaultGUIEdgeListener());
					} catch (Exception e2) {
					}
					return;
				}
			} catch (Exception t) {
			}

			// this is to make sure that color of node is restored
			// immediately when component is hidden
			if (algorithm instanceof IClassVariableInferenceAlgorithm) {
				INode mainVariable = ((IClassVariableInferenceAlgorithm) algorithm).getMainVariable();
				if ((mainVariable instanceof Node) && mainNodeColorBackup != null) {
					((Node) mainVariable).setColor(mainNodeColorBackup);
				}
			}

			super.componentHidden(e);

		}

		/**
		 * @return the mainNodeColorBackup
		 * @see #componentShown(ComponentEvent)
		 */
		public Color getMainNodeColorBackup() {
			return mainNodeColorBackup;
		}

		/**
		 * @param mainNodeColorBackup the mainNodeColorBackup to set
		 * @see #componentShown(ComponentEvent)
		 */
		public void setMainNodeColorBackup(Color mainNodeColorBackup) {
			this.mainNodeColorBackup = mainNodeColorBackup;
		}

	}
}
