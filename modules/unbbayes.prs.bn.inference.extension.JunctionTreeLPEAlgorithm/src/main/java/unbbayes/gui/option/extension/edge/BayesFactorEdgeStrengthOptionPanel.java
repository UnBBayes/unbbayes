package unbbayes.gui.option.extension.edge;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ComponentEvent;
import java.awt.event.ContainerEvent;
import java.awt.event.ContainerListener;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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

	private float[] negativeStrengthShapeDash = { 3f, 2f };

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

	public float[] getNegativeStrengthShapeDash() {
		return negativeStrengthShapeDash;
	}

	public void setNegativeStrengthShapeDash(float[] negativeStrengthShapeDash) {
		this.negativeStrengthShapeDash = negativeStrengthShapeDash;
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

		private Map<Node, Color> nodeColorBackups = new HashMap<>();
		
		private Color positiveInfluenceColor = 
//												new Color(0x64, 0x8F, 0xFF); 
												new Color(0x5D, 0x3A, 0x9B); 
//												new Color(0x00, 0x5A, 0xB5);
//												Color.GREEN;
		
		private Color negativeInfluenceColor = 
//												new Color(0xFE, 0x61, 0x00); 
												new Color(0xE6, 0x61, 0x00);
//												new Color(0xDC, 0x32, 0x20);
//												Color.RED;

		private Color inactiveNodeColor = Color.WHITE;

		/**
		 * Default constructor
		 */
		public BayesFactorGuiEdgeListener() {
			super();
			// limit the line width
			setMaxWidth(15f);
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
//				Debug.println(getClass(), "Special arc stroke is not enabled now. Skipping...");
				return;
			} else if (component instanceof UShapeProbabilisticNode) {
				// the component was a node in the GUI
				final UShapeProbabilisticNode nodeShape = (UShapeProbabilisticNode) component;

				// Reset to default color == Blue.
				// TODO refactor the shape classes so that default colors are in a single place
				nodeShape.setLineColor(Color.BLUE);

				// information about the name/color of node should be refreshed by default
				nodeShape.setEnableUpdateNodeInformation(true);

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
				}); // end of listener to change label of selected state to red
				
				// also shade the node if it does not belong to active path
				if (algorithm instanceof IEdgeStrengthAlgorithm) {

					// retrieve all nodes in active path
					// (those with arcs containing some non-null strength)
					Set<Node> nodesInActivePath = ((IEdgeStrengthAlgorithm) algorithm).getAllStrength().keySet()
							.stream()
							// retrieve all nodes connected by such arcs
							.flatMap(edge -> Stream.of(edge.getOriginNode(), edge.getDestinationNode()))
							// obtain the nodes, avoid duplicates
							.collect(Collectors.toSet());

					// main variable should be ignored
					INode mainVariable = null;
					if (algorithm instanceof IClassVariableInferenceAlgorithm) {
						mainVariable = ((IClassVariableInferenceAlgorithm) algorithm).getMainVariable();
					}
					// using a final variable so that it can be accessed from lambda expressions
					final INode nodeToIgnore = mainVariable;
					
					// shade the nodes not in the active path
					algorithm.getNetwork().getNodes().stream()
					// ignore the main variable
					.filter(node -> !(node.equals(nodeToIgnore)))
					// change the colors of other nodes
					.forEach(node -> {
						if (nodesInActivePath.isEmpty() 
								|| nodesInActivePath.contains(node)) {
							// use default (backup) color
							Color color = getNodeColorBackups().get(node);
							if (color != null) {
								node.setColor(getNodeColorBackups().get(node));
							}
						} else {
							// nodes not in active path should be shaded
							node.setColor(getInactiveNodeColor());
						}
					});
				}

				if (algorithm instanceof BayesFactorEdgeStrengthAlgorithm) {

//					INode mainVariable = ((BayesFactorEdgeStrengthAlgorithm) algorithm).getMainVariable();
//					String mainVarName = "";
//					if (mainVariable != null) {
//						mainVarName = mainVariable.getName();
//					}
//					// do not display main node's name if it's too long
//					if (mainVarName.length() > 15) {
//						mainVarName = "";
//					}

					// extract the influence map that identifies positive/negative overall influence
					Map<INode, Boolean> influence = ((BayesFactorEdgeStrengthAlgorithm) algorithm)
							.getGlobalQualitativeInfluenceDirection();

					Node node = nodeShape.getNode();
					if (node != null && influence.containsKey(node)) {

						// make sure names/labels are not automatically updated
						nodeShape.setEnableUpdateNodeInformation(false);

						if (Boolean.TRUE.equals(influence.get(nodeShape.getNode()))) {
							// positive influence
							nodeShape.setLineColor(getPositiveInfluenceColor());
//							nodeShape.setName(nodeShape.getNode().getName() + " (+ " + mainVarName + ")");
							nodeShape.setName(nodeShape.getNode().getName() + " (+)");
						} else {
							// negative influence
							nodeShape.setLineColor(getNegativeInfluenceColor());
//							nodeShape.setName(nodeShape.getNode().getName() + " (– " + mainVarName + ")");
							nodeShape.setName(nodeShape.getNode().getName() + " (–)");
						}
						// make sure the label also follows the component name
						nodeShape.setLabel(nodeShape.getName());

						nodeShape.update();
						nodeShape.updateUI();
						nodeShape.repaint();

					} // else node is not in active path
				}

			} else if (component instanceof UShapeLine) {

				// extract the line (in GUI) and respective edge object
				UShapeLine shape = (UShapeLine) component;
				
				// disable labels by default
				shape.setDisplayLabel(false);
				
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

				if (strength == null) {
					// consider it equivalent to "no influence" 
					// (because it does not belong to the active path)
					strength = 0f;
				}
				
				// the stroke of the line
				if (Math.abs(strength) < getStrengthThreshold()) {
					// null influence
					// take out the direction of the arc
					edge.setDirection(false);
					
					// use gray dashed line
					shape.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f
							, getLowStrengthShapeDash(), 0.0f
							));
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
					
					Debug.println(getClass(), "Setting width of edge... " + edge + " strength = " + strength);
					if (strength > 0) {
						// positive influence
						shape.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
						shape.setLineColor(getPositiveInfluenceColor());
						shape.setLabel("+");
					} else {
						// negative influence
						shape.setStroke(new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f
								, getNegativeStrengthShapeDash(), 1f
								));
						shape.setLineColor(getNegativeInfluenceColor());
						shape.setLabel("–");
					}
					shape.setDisplayLabel(true);
					shape.setLineLabelFont(new Font("Arial", Font.BOLD, 16));
					shape.repaint();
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
						Debug.println(getClass(), "Failed to remove component listener", e2);
					}
					return;
				}
			} catch (Exception t) {
				Debug.println(getClass(), "Could not retrieve inference algorithm from mediator", t);
			}

			if (e.getComponent() instanceof PNCompilationPane) {
				// compilation pane was selected.
				// backup colors of nodes
				algorithm.getNetwork().getNodes().stream().forEach(node -> getNodeColorBackups().put(node, node.getColor()));
				// and change main node to cyan
				if (algorithm instanceof IClassVariableInferenceAlgorithm) {
					INode mainVariable = ((IClassVariableInferenceAlgorithm) algorithm).getMainVariable();
					if (mainVariable instanceof Node) {
						((Node) mainVariable).setColor(Color.CYAN);
					}
				}
				// backup attributes from superclasas
				super.componentShown(e);

			} else if (e.getComponent() instanceof PNEditionPane) {
				// BN edit pane was selected.
				// restore to backups
				algorithm.getNetwork().getNodes().stream()
						// make sure the backup exists
						.filter(node -> (getNodeColorBackups().get(node) != null))
						// restore to backup
						.forEach(node -> node.setColor(getNodeColorBackups().get(node)));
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
						Debug.println(getClass(), "Failed to remove component listener", e2);
					}
					return;
				}
			} catch (Exception t) {
				Debug.println(getClass(), "Could not retrieve inference algorithm from mediator", t);
			}

			// this is to make sure that color of node is restored
			// immediately when component is hidden
			algorithm.getNetwork().getNodes().stream()
					// make sure the backup exists
					.filter(node -> (getNodeColorBackups().get(node) != null))
					// restore to backup
					.forEach(node -> node.setColor(getNodeColorBackups().get(node)));

			super.componentHidden(e);

		}

		/**
		 * @return the nodeColorBackups
		 * @see #componentShown(ComponentEvent)
		 */
		public Map<Node, Color> getNodeColorBackups() {
			return nodeColorBackups;
		}

		/**
		 * @param nodeColorBackups the nodeColorBackups to set
		 * @see #componentShown(ComponentEvent)
		 */
		public void setMainNodeColorBackup(Map<Node, Color> nodeColorBackups) {
			this.nodeColorBackups = nodeColorBackups;
		}

		/**
		 * @return color to be used in arcs with positive influence. A color contrast of
		 *         #005AB5 VS #DC3220 gives an accessible pallette accordingly to IBM
		 *         color design standards (https://www.ibm.com/design/language/color/)
		 *         and design systems digital gov
		 *         (https://designsystem.digital.gov/design-tokens/color/overview/). See
		 *         also (https://davidmathlogic.com/colorblind/).
		 */
		public Color getPositiveInfluenceColor() {
			return positiveInfluenceColor;
		}

		/**
		 * @param positiveInfluenceColor : color to be used in arcs with positive
		 *                               influence. A color contrast of #005AB5 VS
		 *                               #DC3220 gives an accessible pallette
		 *                               accordingly to IBM color design standards
		 *                               (https://www.ibm.com/design/language/color/)
		 *                               and design systems digital gov
		 *                               (https://designsystem.digital.gov/design-tokens/color/overview/).
		 *                               See also
		 *                               (https://davidmathlogic.com/colorblind/).
		 */
		public void setPositiveInfluenceColor(Color positiveInfluenceColor) {
			this.positiveInfluenceColor = positiveInfluenceColor;
		}

		/**
		 * @return color to be used in arcs with negative influence. A color contrast of
		 *         #005AB5 VS #DC3220 gives an accessible pallette accordingly to IBM
		 *         color design standards (https://www.ibm.com/design/language/color/)
		 *         and design systems digital gov
		 *         (https://designsystem.digital.gov/design-tokens/color/overview/). See
		 *         also (https://davidmathlogic.com/colorblind/).
		 */
		public Color getNegativeInfluenceColor() {
			return negativeInfluenceColor;
		}

		/**
		 * @param negativeInfluenceColor : color to be used in arcs with negative
		 *                               influence. A color contrast of #005AB5 VS
		 *                               #DC3220 gives an accessible pallette
		 *                               accordingly to IBM color design standards
		 *                               (https://www.ibm.com/design/language/color/)
		 *                               and design systems digital gov
		 *                               (https://designsystem.digital.gov/design-tokens/color/overview/).
		 *                               See also
		 *                               (https://davidmathlogic.com/colorblind/).
		 */
		public void setNegativeInfluenceColor(Color negativeInfluenceColor) {
			this.negativeInfluenceColor = negativeInfluenceColor;
		}

		/**
		 * @return color of nodes not in the active path
		 */
		public Color getInactiveNodeColor() {
			return inactiveNodeColor;
		}

		/**
		 * @param inactiveNodeColor : color of nodes not in the active path
		 */
		public void setInactiveNodeColor(Color inactiveNodeColor) {
			this.inactiveNodeColor = inactiveNodeColor;
		}

	}
}
