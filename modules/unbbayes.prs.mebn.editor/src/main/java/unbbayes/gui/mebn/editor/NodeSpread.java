package unbbayes.gui.mebn.editor;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Finds places where no node covers another (#2878). A model keeps the places that suited the smaller nodes of the classic
 * editor, and the new shapes are larger, because they show their whole text.
 */
final class NodeSpread {

	/** The least room between two nodes, in pixels at 100%. */
	static final int ROOM = 16;

	private NodeSpread() {
	}

	/**
	 * Moves only the nodes that are too close, right or down, by the shorter of the two ways. What was left of another node stays
	 * left of it, and what was above stays above. The same nodes always get the same places.
	 *
	 * @param nodes where each node is drawn; not changed
	 * @param fixed nodes that must stay where they are, such as a plug-in's; not changed
	 * @return the new places, in the order of <code>nodes</code>
	 */
	static List<Rectangle> separate(List<Rectangle> nodes, List<Rectangle> fixed) {
		List<Rectangle> places = new ArrayList<>();
		List<Integer> order = new ArrayList<>();
		for (Rectangle node : nodes) {
			order.add(places.size());
			places.add(new Rectangle(node));
		}
		order.sort(Comparator.<Integer>comparingInt(i -> nodes.get(i).y).thenComparingInt(i -> nodes.get(i).x));
		// It ends: nodes never move back. One goes right only beyond a node that was left of it, and down only beyond one that was
		// above it (or beyond a fixed one), so no two nodes can push each other the same way for ever.
		boolean moved = true;
		while (moved) {
			moved = false;
			for (int a = 0; a < order.size(); a++) {
				int one = order.get(a);
				for (Rectangle other : fixed) {
					if (areClose(places.get(one), other)) {
						pushBeyond(places.get(one), other, places.get(one), other);
						moved = true;
					}
				}
				for (int b = a + 1; b < order.size(); b++) {
					int two = order.get(b);
					if (areClose(places.get(one), places.get(two))) {
						// "one" was above or level; which of them was on the right?
						boolean oneIsRight = nodes.get(one).x > nodes.get(two).x;
						pushBeyond(places.get(oneIsRight ? one : two), places.get(oneIsRight ? two : one), places.get(two), places.get(one));
						moved = true;
					}
				}
			}
		}
		return places;
	}

	/** Makes room between two nodes: the right one goes right, or the lower one goes down. */
	private static void pushBeyond(Rectangle right, Rectangle left, Rectangle lower, Rectangle upper) {
		int x = left.x + left.width + ROOM, y = upper.y + upper.height + ROOM;
		if (x - right.x <= y - lower.y) {
			right.x = x;
		} else {
			lower.y = y;
		}
	}

	/** @return the nearest place with room for a node that was added or dropped; the others stay */
	static Rectangle nearestFree(Rectangle node, List<Rectangle> taken) {
		if (isFree(node, taken)) {
			return new Rectangle(node);
		}
		// that place touches the room around other nodes, so only those lines need a look
		List<Integer> xs = new ArrayList<>(Collections.singleton(node.x)), ys = new ArrayList<>(Collections.singleton(node.y));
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
		for (Rectangle other : taken) {
			if (areClose(node, other)) {
				return false;
			}
		}
		return true;
	}

	static boolean areClose(Rectangle one, Rectangle other) {
		return one.x < other.x + other.width + ROOM && other.x < one.x + one.width + ROOM
				&& one.y < other.y + other.height + ROOM && other.y < one.y + one.height + ROOM;
	}
}
