package unbbayes.gui.option.extension.edge;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.ContainerEvent;
import java.awt.event.ContainerListener;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import unbbayes.controller.INetworkMediator;
import unbbayes.draw.UShapeLine;
import unbbayes.gui.NetworkWindow;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.inference.extension.edge.IEdgeStrengthAlgorithm;
import unbbayes.prs.bn.inference.extension.edge.MutualInfoEdgeStrengthAlgorithm;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/**
 * This is the option panel for the algorithm that calculates and fill
 * {@link Edge#setStrength(float)} with mutual information.
 * 
 * @author cardialfly
 */
public class MutualInfoEdgeStrengthOptionPanel extends InferenceAlgorithmOptionPanel {

	private static final long serialVersionUID = 6882278918654228067L;

	private GuiEdgeListener defaultGUIEdgeListener = new GuiEdgeListener();
	private IInferenceAlgorithm inferenceAlgorithm;

	/**
	 * Default constructor of plug-ins must be public.
	 */
	public MutualInfoEdgeStrengthOptionPanel() {
		this(new MutualInfoEdgeStrengthAlgorithm(new JunctionTreeAlgorithm()));
	}

	/**
	 * Default constructor initializing fields.
	 * 
	 * @param algorithm : the algorithm to configure.
	 */
	public MutualInfoEdgeStrengthOptionPanel(MutualInfoEdgeStrengthAlgorithm algorithm) {
		super();
		this.setInferenceAlgorithm(algorithm);
		this.setName("MutualInfoEdgeStrength");
	}

	@Override
	public IInferenceAlgorithm getInferenceAlgorithm() {
		return inferenceAlgorithm;
	}

	/**
	 * @param algorithm the inference algorithm to be configured by this panel
	 */
	public void setInferenceAlgorithm(IInferenceAlgorithm algorithm) {
		this.inferenceAlgorithm = algorithm;
	}

	@Override
	public void revertChanges() {
	}

	@Override
	public void commitChanges() {
		if (getMediator() != null) {
			NetworkWindow networkWindow = getMediator().getScreen();
			if (networkWindow == null) {
				return;
			}
			// make sure component listener is not included twice
			networkWindow.getNetWindowCompilation().removeComponentListener(getDefaultGUIEdgeListener());
			networkWindow.getNetWindowCompilation().addComponentListener(getDefaultGUIEdgeListener());
			networkWindow.getGraphPane().removeContainerListener(getDefaultGUIEdgeListener());
			networkWindow.getGraphPane().addContainerListener(getDefaultGUIEdgeListener());
		}
	}

	/**
	 * Visits the components in the container recursively and returns all instances
	 * of {@link UShapeLine} found.
	 * 
	 * @param container : the container to visit recursively.
	 * @return all instances of {@link UShapeLine} found.
	 */
	public Collection<UShapeLine> getEdgeUShapes(Container container) {
		Collection<UShapeLine> ret = new HashSet<UShapeLine>();
		if (container instanceof UShapeLine) {
			ret.add((UShapeLine) container);
		}
		for (Component component : container.getComponents()) {
			if (container instanceof Container) {
				ret.addAll(getEdgeUShapes((Container) component));
			} else if (component instanceof UShapeLine) {
				// this block will run if UShapeLine is not a Container anymore
				ret.add((UShapeLine) component);
			}
		}
		return ret;
	}

	/**
	 * @return Default component listener that will change the arcs in GUI
	 *         accordingly to its strength calculated by
	 *         {@link MutualInfoEdgeStrengthAlgorithm} and restore the direction of
	 *         arcs in network when component is shown, and re-add direction when
	 *         component is hidden. It's used in {@link #commitChanges()} in order
	 *         to remove direction of arcs when
	 *         {@link NetworkWindow#getNetWindowCompilation()} is shown and to
	 *         change the arc parameters when {@link UShapeLine} is added to
	 *         {@link NetworkWindow#getGraphPane()}.
	 * 
	 * @see GuiEdgeListener
	 */
	public GuiEdgeListener getDefaultGUIEdgeListener() {
		return defaultGUIEdgeListener;
	}

	/**
	 * @param listener : Default component listener that will change the arcs in GUI
	 *                 accordingly to its strength calculated by
	 *                 {@link MutualInfoEdgeStrengthAlgorithm} and restore the
	 *                 direction of arcs in network when component is shown, and
	 *                 re-add direction when component is hidden. It's used in
	 *                 {@link #commitChanges()} in order to remove direction of arcs
	 *                 when {@link NetworkWindow#getNetWindowCompilation()} is shown
	 *                 and to change the arc parameters when {@link UShapeLine} is
	 *                 added to {@link NetworkWindow#getGraphPane()}.
	 * 
	 * @see GuiEdgeListener
	 */
	public void setDefaultGUIEdgeListener(GuiEdgeListener listener) {
		this.defaultGUIEdgeListener = listener;
	}

	/**
	 * This is a listener that will change the stroke of arcs in the GUI accordingly
	 * to edge strength calculated by {@link MutualInfoEdgeStrengthAlgorithm}. This
	 * should be included as a component listener to the BN compilation panel, and a
	 * container listener of the canvas (graph panel).
	 * 
	 * @author cardialfly
	 */
	public class GuiEdgeListener implements ComponentListener, ContainerListener {

		private float strengthThreshold = 0.01f;

		private float lineWidthMultiplier = 60f;

		private Map<Edge, Boolean> directionBackup = new HashMap<Edge, Boolean>();
		private Map<Edge, BasicStroke> strokeBackup = new HashMap<Edge, BasicStroke>();
//		private Map<Edge, Color> colorBackup = new HashMap<Edge, Color>();

		private boolean specialStrokeEnabled = false;

		private float[] lowStrengthShapeDash = { 5.0f };

		/** Nothing to perform */
		public void componentRemoved(ContainerEvent e) {
		}

		/** Nothing to perform */
		public void componentResized(ComponentEvent e) {
		}

		/** Nothing to perform */
		public void componentMoved(ComponentEvent e) {
		}

		/** Modify stroke, color, and direction of arcs */
		public void componentAdded(ContainerEvent e) {
			// extract the component that was added
			Component component = e.getChild();
			if (specialStrokeEnabled && (component != null) && (component instanceof UShapeLine)) {

				IInferenceAlgorithm algorithm = getInferenceAlgorithm();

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
				if (algorithm instanceof IEdgeStrengthAlgorithm) {
					strength = ((IEdgeStrengthAlgorithm) algorithm).getStrength(edge);
				}

				if (strength != null) {
					// take out the direction of the arc
					edge.setDirection(false);

					// the stroke of the line
					if (strength < strengthThreshold) {
						// use dashed line
						shape.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f,
								lowStrengthShapeDash, 0.0f));
						shape.setLineColor(Color.GRAY);
						shape.repaint();
					} else {

						// extract all edges' strengths
//						@SuppressWarnings("unchecked")
//						Map<Edge, Float> edgeStrengthMap = (Map<Edge, Float>) net
//								.getProperty(MutualInfoEdgeStrengthAlgorithm.EDGE_TO_STRENGTH_MAP_PROPERTY_NAME);
//						if (edgeStrengthMap == null) {
//							return;
//						}
//
//						// use sum so that we can proportionally set line width
//						float sum = 0f;
//						for (Float str : edgeStrengthMap.values()) {
//							sum += Math.abs(str);
//						}
//						if (sum <= 0f) {
//							sum = 1f;
//						}

						// let the width of the line to be proportional to strength
//						float width = 1f + (Math.abs(strength) / sum) * lineWidthMultiplier;
						float width = 1f + Math.abs(strength) * lineWidthMultiplier;
						shape.setStroke(new BasicStroke(width));
						shape.setLineColor(Color.MAGENTA);
						shape.repaint();
					}
				}

			}

		}

		/** Backup parameters of arcs */
		public void componentShown(ComponentEvent e) {
			// extract the mediator
			INetworkMediator mediator = getMediator();
			if (mediator == null) {
				return;
			}

			// extract the algorithm
			IInferenceAlgorithm algorithm = getInferenceAlgorithm();

			// only make change if currently selected algorithm
			// is the one used by this algorithm
			if (mediator != null) {

				if (mediator.getInferenceAlgorithm() != algorithm) {
					Debug.println(getClass(), "Current algorithm is not the one managed by this plug-in");
					NetworkWindow networkWindow = mediator.getScreen();
					if (networkWindow == null) {
						return;
					}
					// make sure component listener is not invoked again
					networkWindow.getNetWindowCompilation().removeComponentListener(getDefaultGUIEdgeListener());
					return;
				}
			}
			if (algorithm != null && algorithm.getNetwork() != null && algorithm.getNetwork().getEdges() != null) {
				Debug.println(getClass(), "Making backups of directions of arcs");
				// iterate on edges
				for (UShapeLine shape : getEdgeUShapes(mediator.getScreen().getGraphPane())) {
					Edge edge = shape.getEdge();
					if (edge != null) {
						Debug.println(getClass(), "Making backup of edge " + edge);
						directionBackup.put(edge, edge.hasDirection());
//						colorBackup.put(edge, shape.getLineColor());
						strokeBackup.put(edge, shape.getStroke());
					}
				}
				if (directionBackup.isEmpty()) {
					Debug.println(getClass(), "No backup of directions created. Using alternative backup...");
					for (Edge edge : algorithm.getNetwork().getEdges()) {
						if (edge != null) {
							Debug.println(getClass(), "Making backup of edge " + edge + " with alternative method...");
							directionBackup.put(edge, edge.hasDirection());
//							colorBackup.put(edge, Color.BLUE);
							strokeBackup.put(edge, new BasicStroke(1.0f));
						}
					}
				}
			}

			// enable special stroke and coloring of arcs
			specialStrokeEnabled = true;

		}

		/** Restore parameters of arcs */
		public void componentHidden(ComponentEvent e) {
			// disable special stroke and coloring of arcs
			specialStrokeEnabled = false;

			if (getMediator() == null) {
				return;
			}

			// extract the algorithm
			IInferenceAlgorithm algorithm = getInferenceAlgorithm();

			// only make change if currently selected algorithm
			// is the one used by this algorithm
			if (getMediator().getInferenceAlgorithm() != algorithm) {
				Debug.println(getClass(), "Current algorithm is not the one managed by this plug-in");
				return;
			}
			Debug.println(getClass(), "Restoring direction of arcs");
			if (algorithm != null && algorithm.getNetwork() != null && algorithm.getNetwork().getEdges() != null) {
				for (UShapeLine shape : getEdgeUShapes(getMediator().getScreen().getGraphPane())) {
					Edge edge = shape.getEdge();
//					if (!directionBackup.isEmpty() && !directionBackup.containsKey(edge)) {
//						// remove edges that were automatically created
//						Debug.println(getClass(), "Removing automatically created edge: " + edge);
//						algorithm.getNetwork().removeEdge(edge);
//					}
					Boolean direction = directionBackup.get(edge);
					if (direction != null) {
						Debug.println(getClass(), "Resetting direction of edge: " + edge + " to " + direction);
						edge.setDirection(direction);
					}
//					Color color = colorBackup.get(edge);
//					if (color != null) {
//						Debug.println(getClass(), "Resetting color of edge: " + edge + " to " + color);
//						shape.setLineColor(color);
//					}
					BasicStroke stroke = strokeBackup.get(edge);
					if (stroke != null) {
						Debug.println(getClass(), "Resetting stroke of edge: " + edge + " to " + stroke);
						shape.setStroke(stroke);
					}
				}
			}
			if (algorithm instanceof MutualInfoEdgeStrengthAlgorithm) {
				Debug.println(getClass(), "Deleting automatically created moralization arcs...");
				((MutualInfoEdgeStrengthAlgorithm) algorithm).deleteMoralizationArcs();
			}
			getMediator().getScreen().getGraphPane().update();
			getMediator().getScreen().getGraphPane().repaint();
			getMediator().getScreen().getGraphPane().resizeAllToFitText();
		}

		protected Map<Edge, Boolean> getDirectionBackup() {
			return directionBackup;
		}

		protected void setDirectionBackup(Map<Edge, Boolean> directionBackup) {
			this.directionBackup = directionBackup;
		}

		/** Strength below this value will be considered as ignorable. */
		public float getStrengthThreshold() {
			return strengthThreshold;
		}

		/** Strength below this value will be considered as ignorable. */
		public void setStrengthThreshold(float strengthThreshold) {
			this.strengthThreshold = strengthThreshold;
		}

		protected boolean isSpecialStrokeEnabled() {
			return specialStrokeEnabled;
		}

		protected void setSpecialStrokeEnabled(boolean specialStrokeEnabled) {
			this.specialStrokeEnabled = specialStrokeEnabled;
		}

		public float[] getLowStrengthShapeDash() {
			return lowStrengthShapeDash;
		}

		public void setLowStrengthShapeDash(float[] lowStrengthShapeDash) {
			this.lowStrengthShapeDash = lowStrengthShapeDash;
		}

		public float getLineWidthMultiplier() {
			return lineWidthMultiplier;
		}

		public void setLineWidthMultiplier(float lineWidthMultiplier) {
			this.lineWidthMultiplier = lineWidthMultiplier;
		}

		protected Map<Edge, BasicStroke> getStrokeBackup() {
			return strokeBackup;
		}

		protected void setStrokeBackup(Map<Edge, BasicStroke> strokeBackup) {
			this.strokeBackup = strokeBackup;
		}

//		protected Map<Edge, Color> getColorBackup() {
//			return colorBackup;
//		}
//
//		protected void setColorBackup(Map<Edge, Color> colorBackup) {
//			this.colorBackup = colorBackup;
//		}

	}

}
