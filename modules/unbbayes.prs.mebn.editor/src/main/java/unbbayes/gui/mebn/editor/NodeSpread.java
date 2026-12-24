package unbbayes.gui.mebn.editor;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Finds places where no node covers another (#2878). A model keeps the places that suited the smaller nodes of the classic
 * editor, and the new shapes are larger, because they show their whole text.
 * <p>
 * From the top down, a node that has room stays where it is, and one that hasn't goes to the nearest place that has. The same
 * nodes always get the same places.
 */
final class NodeSpread {

	/** The least room between two nodes, in pixels at 100%. */
	static final int ROOM = 12;

	private NodeSpread() {
	}

	/**
	 * @param nodes where each node is drawn; not changed
	 * @param fixed nodes that must stay where they are, such as a plug-in's; not changed
	 * @return the new places, in the order of <code>nodes</code>
	 */
	static List<Rectangle> spread(List<Rectangle> nodes, List<Rectangle> fixed) {
		Rectangle[] places = new Rectangle[nodes.size()];
		Integer[] order = new Integer[nodes.size()];
		for (int i = 0; i < order.length; i++) {
			order[i] = i;
		}
		Arrays.sort(order, Comparator.<Integer>comparingInt(i -> nodes.get(i).y).thenComparingInt(i -> nodes.get(i).x));
		List<Rectangle> taken = new ArrayList<>(fixed);
		for (int i : order) {
			places[i] = nearestFree(nodes.get(i), taken);
			taken.add(places[i]);
		}
		return Arrays.asList(places);
	}

	private static Rectangle nearestFree(Rectangle node, List<Rectangle> taken) {
		if (isFree(node, taken)) {
			return new Rectangle(node);
		}
		// the nearest free place touches the room around other nodes, so only those lines need a look
		List<Integer> xs = new ArrayList<>(), ys = new ArrayList<>();
		xs.add(node.x);
		ys.add(node.y);
		for (Rectangle other : taken) {
			xs.add(other.x + other.width + ROOM);
			xs.add(other.x - ROOM - node.width);
			ys.add(other.y + other.height + ROOM);
			ys.add(other.y - ROOM - node.height);
		}
		// nothing goes over the canvas' upper or left edge, except a node that is there already
		xs.removeIf(x -> x < Math.min(0, node.x));
		ys.removeIf(y -> y < Math.min(0, node.y));
		xs.sort(Comparator.comparingInt(x -> Math.abs(x - node.x)));
		ys.sort(Comparator.comparingInt(y -> Math.abs(y - node.y)));
		Rectangle best = null;
		long nearest = Long.MAX_VALUE;
		for (int x : xs) {
			long across = square(x - node.x);
			if (across >= nearest) {
				break;
			}
			for (int y : ys) {
				long distance = across + square(y - node.y);
				if (distance >= nearest) {
					break;
				}
				Rectangle place = new Rectangle(x, y, node.width, node.height);
				if (isFree(place, taken)) {
					best = place;
					nearest = distance;
				}
			}
		}
		return best; // never null: right of all the others there is always room
	}

	private static long square(long length) {
		return length * length;
	}

	private static boolean isFree(Rectangle node, List<Rectangle> taken) {
		Rectangle room = new Rectangle(node.x - ROOM, node.y - ROOM, node.width + 2 * ROOM, node.height + 2 * ROOM);
		for (Rectangle other : taken) {
			if (room.intersects(other)) {
				return false;
			}
		}
		return true;
	}
}
