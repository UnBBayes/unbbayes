package unbbayes.gui.option.extension;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Map.Entry;

import unbbayes.controller.INetworkMediator;
import unbbayes.draw.UShapeLine;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.inference.extension.MutualInfoEdgeStrengthAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * This is the option panel for the algorithm that calculates and fill
 * {@link Edge#setStrength(float)} with mutual information.
 * 
 * @author cardialfly
 */
public class MutualInfoEdgeStrengthOptionPanel extends JunctionTreeOptionPanel {

	private static final long serialVersionUID = -2161958909553161129L;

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

		this.setInferenceAlgorithm(algorithm);
		algorithm.setOptionPanel(this);

		this.setName("MutualInfoEdgeStrength");

		// add listener to update GUI when listener is executed
		algorithm.addInferencceAlgorithmListener(new IInferenceAlgorithmListener() {

			private Map<UShapeLine, BasicStroke> strokeBackup = new HashMap<UShapeLine, BasicStroke>();
			private Map<UShapeLine, Color> colorBackup = new HashMap<UShapeLine, Color>();
			private Map<Edge, Boolean> directionBackup = new HashMap<Edge, Boolean>();

			private float[] dash = { 10.0f };

			/** Backup relevant edge configurations */
			public void onBeforeRun(IInferenceAlgorithm algorithm) {
				INetworkMediator mediator = getMediator();
				if (mediator == null) {
					return;
				}
				// iterate on edges in the GUI
				for (UShapeLine shape : getEdgeUShapes(mediator.getScreen().getGraphPane())) {
					strokeBackup.put(shape, shape.getStroke());
					colorBackup.put(shape, shape.getForeground());
					// the edge that this shape represents
					Edge edge = shape.getEdge();
					if (edge != null) {
						directionBackup.put(edge, edge.hasDirection());
					}
				}
			}

			public void onBeforeReset(IInferenceAlgorithm algorithm) {
			}

			public void onBeforePropagate(IInferenceAlgorithm algorithm) {
			}

			/** Same of #onAfterPropagate(IInferenceAlgorithm) */
			public void onAfterRun(IInferenceAlgorithm algorithm) {
				onAfterPropagate(algorithm);
			}

			/** Restore backups */
			public void onAfterReset(IInferenceAlgorithm algorithm) {
				// extract the network
				Graph net = algorithm.getNetwork();
				if (net == null) {
					return;
				}
				// extract the edge strengths
				@SuppressWarnings("unchecked")
				Map<Edge, Float> edgeStrengthMap = (Map<Edge, Float>) net
						.getProperty(MutualInfoEdgeStrengthAlgorithm.EDGE_TO_STRENGTH_MAP_PROPERTY_NAME);
				// reset the strengths
				if (edgeStrengthMap != null) {
					edgeStrengthMap.clear();
				}
				// reset the strokes in GUI
				for (Entry<UShapeLine, BasicStroke> entry : strokeBackup.entrySet()) {
					entry.getKey().setStroke(entry.getValue());
				}
				// reset the colors in GUI
				for (Entry<UShapeLine, Color> entry : colorBackup.entrySet()) {
					entry.getKey().setForeground(entry.getValue());
				}
				// reset the arc directions
				for (Entry<Edge, Boolean> entry : directionBackup.entrySet()) {
					entry.getKey().setDirection(entry.getValue());
				}
			}

			/** Change arc directions and thickness/stroke */
			public void onAfterPropagate(IInferenceAlgorithm algorithm) {
				INetworkMediator mediator = getMediator();
				if (mediator == null) {
					return;
				}
				// extract the network
				Graph net = algorithm.getNetwork();
				if (net == null) {
					return;
				}
				// extract the edge strengths
				@SuppressWarnings("unchecked")
				Map<Edge, Float> edgeStrengthMap = (Map<Edge, Float>) net
						.getProperty(MutualInfoEdgeStrengthAlgorithm.EDGE_TO_STRENGTH_MAP_PROPERTY_NAME);

				// use sum so that we can proportionally set line width
				float sum = 0f;
				for (Float strength : edgeStrengthMap.values()) {
					sum += Math.abs(strength);
				}

				// iterate on edges in the GUI
				for (UShapeLine shape : getEdgeUShapes(mediator.getScreen().getGraphPane())) {
					// the edge that this shape represents
					Edge edge = shape.getEdge();
					// find strength
					Float strength = edgeStrengthMap.get(edge);
					if (strength != null) {
						// take out the direction of the arc
						edge.setDirection(false);

						// the stroke of the line
						if (strength < 0.01) {
							// use dashed line
							shape.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f,
									dash, 0.0f));
							shape.setForeground(Color.GRAY);
						} else {
							// let the width of the line to be proportional to strength
							float width = 1f + (Math.abs(strength) / sum) * 10f;
							shape.setStroke(new BasicStroke(width));
							shape.setForeground(Color.RED);
						}
					}
				}
			}
		});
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

}
