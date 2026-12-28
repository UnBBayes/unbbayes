package unbbayes.gui.mebn.editor;

import java.awt.Point;
import java.util.IdentityHashMap;
import java.util.Map;

import unbbayes.prs.Node;

/**
 * Where the canvas shows nodes that had too little room, while the model still has their old places (#2878). Looking at a model
 * doesn't change it, but a file gets the places that the user sees.
 */
final class ShownPlaces {

	private static final class Place {
		private final Point shown;
		private final double x, y;

		private Place(Point shown, Node node) {
			this.shown = shown;
			x = node.getPosition().x;
			y = node.getPosition().y;
		}

		/** Something else can move a node too, and then the model is right. */
		private boolean isStillFor(Node node) {
			return node.getPosition().x == x && node.getPosition().y == y;
		}
	}

	/** By the nodes themselves: two nodes with one name are equal. */
	private final Map<Node, Place> places = new IdentityHashMap<>();

	/** @return where the node is shown, or null when that is its place in the model */
	Point get(Node node) {
		Place place = places.get(node);
		return place != null && place.isStillFor(node) ? place.shown : null;
	}

	void put(Node node, Point shown) {
		places.put(node, new Place(new Point(shown), node));
	}

	void remove(Node node) {
		places.remove(node);
	}

	/**
	 * Writes the places to the model, because it is being saved.
	 *
	 * @return puts them back as they were, for a save that failed
	 */
	Runnable writeToModel() {
		Map<Node, Place> written = new IdentityHashMap<>();
		places.forEach((node, place) -> {
			if (place.isStillFor(node)) {
				node.setPosition(place.shown.x, place.shown.y);
				written.put(node, place);
			}
		});
		places.clear();
		return () -> written.forEach((node, place) -> {
			node.setPosition(place.x, place.y);
			places.put(node, place);
		});
	}
}
