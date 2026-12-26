package unbbayes.gui;

import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.SingleEntityNetwork;

/**
 * Finds free places on the compiled canvas for the nodes that likelihood evidence adds (#3972). The algorithm puts such a node
 * at a random place near the node that got the evidence, and doesn't know how large the cards of the compiled view are.
 */
final class EvidenceNodePlaces {

	/** Pixels between two places that are tried. */
	private static final int STEP = 30;

	/** How many steps away from the node with the evidence a place may be. */
	private static final int RINGS = 60;

	private EvidenceNodePlaces() {
	}

	/**
	 * Moves each evidence node that lies on another card, or under it, to the nearest free place around the node with the
	 * evidence. The others stay where they are, so a node that has a good place keeps it.
	 *
	 * @param shapes what the canvas shows; the nodes have their final size
	 */
	static void arrange(SingleEntityNetwork net, Component[] shapes) {
		List<UShape> cards = new ArrayList<UShape>();
		for (Component shape : shapes) {
			if (shape instanceof UShape && !(shape instanceof UShapeLine) && ((UShape) shape).getNode() != null) {
				cards.add((UShape) shape);
			}
		}
		for (UShape card : cards) {
			Node node = card.getNode();
			if (net.isEvidenceNode(node) && !isFree(card.getBounds(), card, cards)) {
				Point place = freePlace(card, cards);
				if (place != null) {
					card.setLocation(place);
					node.setPosition(place.x, place.y);
				}
			}
		}
	}

	/** @return the free place nearest to the card's first parent, or null if there is none within {@link #RINGS} steps */
	private static Point freePlace(UShape card, List<UShape> cards) {
		Rectangle around = card.getBounds();
		List<INode> parents = card.getNode().getParentNodes();
		for (UShape other : cards) {
			if (!parents.isEmpty() && other.getNode() == parents.get(0)) {
				around = other.getBounds();
			}
		}
		Point best = null;
		double bestDistance = Double.MAX_VALUE;
		for (int row = -RINGS; row <= RINGS; row++) {
			for (int column = -RINGS; column <= RINGS; column++) {
				Rectangle place = new Rectangle(around.x + column * STEP, around.y + row * STEP, card.getWidth(), card.getHeight());
				double distance = Point.distance(place.getCenterX(), place.getCenterY(), around.getCenterX(), around.getCenterY());
				if (distance < bestDistance && place.x >= 0 && place.y >= 0 && isFree(place, card, cards)) {
					best = place.getLocation();
					bestDistance = distance;
				}
			}
		}
		return best;
	}

	private static boolean isFree(Rectangle place, UShape card, List<UShape> cards) {
		for (UShape other : cards) {
			if (other != card && other.getBounds().intersects(place)) {
				return false;
			}
		}
		return true;
	}
}
