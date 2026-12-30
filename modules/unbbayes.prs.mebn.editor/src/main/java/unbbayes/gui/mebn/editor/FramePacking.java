package unbbayes.gui.mebn.editor;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Where the frames of the full MTheory are (#4745). One after the other, each frame goes as far up and then as far left as it fits,
 * with {@link #GAP} between two. This is tried in four orders and in many widths, and the arrangement with the largest letters in the
 * wanted shape stays, the margin of a saved picture counted.
 */
final class FramePacking {

	/** The room between two frames, at 100%. */
	static final int GAP = 28;
	/** The empty margin around a saved or printed picture, at 100%. */
	static final int MARGIN = 20;

	/** The two shapes of <i>Arrange</i>, as width and height. */
	enum Shape {
		/** For a screen or a slide. */
		WIDE(4, 3),
		/** For a page: 16.5 by 21 cm, in points. */
		TALL(468, 600);

		final int width, height;

		Shape(int width, int height) {
			this.width = width;
			this.height = height;
		}

		/** @return how large a drawing of this size is when it fills the shape, its margin included */
		double scaleOf(Dimension drawing) {
			return Math.min(width / (drawing.width + 2.0 * MARGIN), height / (drawing.height + 2.0 * MARGIN));
		}
	}

	/** How many widths are tried between the widest frame and all frames in one row. */
	private static final int WIDTHS = 60;

	private FramePacking() {
	}

	/**
	 * @param frames the size of each frame, in the model's order
	 * @return the place of each frame, in the same order, the first ones at 0
	 */
	static List<Rectangle> arrange(List<Dimension> frames, Shape shape) {
		int widest = 0;
		long row = -GAP;
		for (Dimension frame : frames) {
			widest = Math.max(widest, frame.width);
			row += frame.width + GAP;
		}
		List<Rectangle> best = new ArrayList<>();
		double largest = 0;
		for (Comparator<Integer> order : orders(frames)) {
			Integer[] sorted = new Integer[frames.size()];
			Arrays.setAll(sorted, i -> i);
			Arrays.sort(sorted, order); // stable: equal frames keep the model's order
			for (int step = 0; step <= WIDTHS && !frames.isEmpty(); step++) {
				long room = widest + (row - widest) * step / WIDTHS;
				List<Rectangle> places = place(frames, sorted, room);
				double scale = shape.scaleOf(sizeOf(places));
				if (scale > largest) {
					largest = scale;
					best = places;
				}
			}
		}
		return best;
	}

	/** Highest first, widest first, largest first, and the model's own. */
	private static List<Comparator<Integer>> orders(List<Dimension> frames) {
		Comparator<Integer> highest = Comparator.comparingInt(i -> -frames.get(i).height);
		Comparator<Integer> widest = Comparator.comparingInt(i -> -frames.get(i).width);
		Comparator<Integer> largest = Comparator.comparingLong(i -> -(long) frames.get(i).width * frames.get(i).height);
		Comparator<Integer> own = Comparator.naturalOrder();
		return Arrays.asList(highest, widest, largest, own);
	}

	private static List<Rectangle> place(List<Dimension> frames, Integer[] order, long room) {
		List<Rectangle> placed = new ArrayList<>();
		Rectangle[] places = new Rectangle[frames.size()];
		for (int index : order) {
			Dimension size = frames.get(index);
			Rectangle at = firstFree(size, placed, room);
			places[index] = at;
			placed.add(at);
		}
		return Arrays.asList(places);
	}

	/** The highest and then leftmost place in the room: at the left or top edge, or one gap after a frame. */
	private static Rectangle firstFree(Dimension size, List<Rectangle> placed, long room) {
		List<Integer> xs = new ArrayList<>(Arrays.asList(0));
		List<Integer> ys = new ArrayList<>(Arrays.asList(0));
		for (Rectangle other : placed) {
			xs.add(other.x + other.width + GAP);
			ys.add(other.y + other.height + GAP);
		}
		xs.sort(null);
		ys.sort(null);
		for (int y : ys) {
			for (int x : xs) {
				Rectangle at = new Rectangle(x, y, size.width, size.height);
				if (x + size.width <= room && isFree(at, placed)) {
					return at;
				}
			}
		}
		throw new IllegalStateException("No room below every frame"); // the lowest y at the left edge is always free
	}

	/** Whether a frame at this place keeps the gap to all of these. */
	static boolean isFree(Rectangle at, List<Rectangle> others) {
		for (Rectangle other : others) {
			if (at.x < other.x + other.width + GAP && other.x < at.x + at.width + GAP
					&& at.y < other.y + other.height + GAP && other.y < at.y + at.height + GAP) {
				return false;
			}
		}
		return true;
	}

	/** @return the free place nearest to where a frame was put, no closer to the top and left edges than {@link #MARGIN} */
	static Point nearestFree(Rectangle wanted, List<Rectangle> others) {
		List<Integer> across = new ArrayList<Integer>(), down = new ArrayList<Integer>();
		across.add(Math.max(MARGIN, wanted.x));
		down.add(Math.max(MARGIN, wanted.y));
		across.add(MARGIN);
		down.add(MARGIN);
		for (Rectangle other : others) { // a nearest place touches a frame, or an edge, unless it is the wanted one
			across.add(other.x + other.width + GAP);
			across.add(other.x - GAP - wanted.width);
			down.add(other.y + other.height + GAP);
			down.add(other.y - GAP - wanted.height);
		}
		Point best = null;
		for (int x : across) {
			for (int y : down) {
				if (x >= MARGIN && y >= MARGIN && (best == null || wanted.getLocation().distanceSq(x, y) < wanted.getLocation().distanceSq(best))
						&& isFree(new Rectangle(x, y, wanted.width, wanted.height), others)) {
					best = new Point(x, y);
				}
			}
		}
		return best; // never null: right of every frame and at the top is free
	}

	/**
	 * A step of the keyboard: {@code by} pixels that way, or past what is in the way to the next free place.
	 *
	 * @param right -1, 0 or 1
	 * @param down  -1, 0 or 1
	 * @return the new place; the old one if there is none before the edge
	 */
	static Point step(Rectangle from, int right, int down, int by, List<Rectangle> others) {
		Rectangle to = new Rectangle(from);
		to.translate(right * by, down * by);
		while (!isFree(to, others)) {
			for (Rectangle other : others) {
				if (!isFree(to, java.util.Collections.singletonList(other))) {
					if (right != 0) {
						to.x = right > 0 ? other.x + other.width + GAP : other.x - GAP - to.width;
					} else {
						to.y = down > 0 ? other.y + other.height + GAP : other.y - GAP - to.height;
					}
					break;
				}
			}
			if (to.x < MARGIN || to.y < MARGIN) {
				break;
			}
		}
		return to.x < MARGIN || to.y < MARGIN ? from.getLocation() : to.getLocation();
	}

	/** Moves the frames that overlap one above or to the left, after some grew, right or down by as little as it takes. */
	static void makeRoom(List<Rectangle> places) {
		List<Rectangle> order = new ArrayList<Rectangle>(places);
		order.sort((a, b) -> a.y != b.y ? Integer.compare(a.y, b.y) : Integer.compare(a.x, b.x));
		List<Rectangle> done = new ArrayList<Rectangle>();
		for (Rectangle at : order) {
			while (!isFree(at, done)) {
				int right = at.x, below = at.y;
				for (Rectangle other : done) {
					if (!isFree(at, java.util.Collections.singletonList(other))) {
						right = Math.max(right, other.x + other.width + GAP);
						below = Math.max(below, other.y + other.height + GAP);
					}
				}
				if (right - at.x < below - at.y) {
					at.x = right;
				} else {
					at.y = below;
				}
			}
			done.add(at);
		}
	}

	/** @return the size of the drawing that these places make, from 0 */
	static Dimension sizeOf(List<Rectangle> places) {
		Dimension size = new Dimension();
		for (Rectangle place : places) {
			size.width = Math.max(size.width, place.x + place.width);
			size.height = Math.max(size.height, place.y + place.height);
		}
		return size;
	}
}
