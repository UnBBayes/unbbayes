package unbbayes.gui.mebn.editor;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Places the cards of the <i>Map</i> in columns, so that the arrows go from left to right (#2882). It only counts: cards are
 * numbers with a size, and an arrow is a pair of them. The same cards and arrows always get the same places.
 * <p>
 * These are the steps of the Sugiyama method, as in Core's <code>LayeredLayout</code>, which has no cycles to deal with:
 * <ol>
 * <li><b>Direction.</b> Two MFrags can use each other. The cards are put in a row in which few arrows point back (the greedy
 * method of Eades, Lin and Smyth); those that do are turned around until the columns are known.</li>
 * <li><b>Columns.</b> A card is one column after the last card that points to it: <code>column(c) = 1 + max(column(p))</code>. Then
 * a card that nothing points to moves right, next to the first one it points to.</li>
 * <li><b>Order in a column.</b> An arrow over several columns gets a place in each, so that it passes between the cards. Then
 * each card and each such place moves to the mean place of its neighbours, a few times from left to right and back.</li>
 * <li><b>Places.</b> Each column is as wide as its widest card, and is centred beside the highest one.</li>
 * </ol>
 */
final class MapLayout {

	/** Between two columns, between two cards in a column, and the height that a passing arrow gets; in pixels. */
	static final int BESIDE = 100, BELOW = 36, PASSING = 8;
	private static final int SWEEPS = 6;

	/** Where each card is; the first column begins at 0, 0. */
	final Rectangle[] cards;
	/** Of each arrow the points where it enters and leaves the columns between its two cards, from its beginning to its end. */
	final List<List<Point>> passes = new ArrayList<List<Point>>();

	/** A card, or a place where an arrow passes a column. */
	private static final class Place {

		private final Dimension size;
		private final List<Place> before = new ArrayList<Place>(), after = new ArrayList<Place>();
		private double at;
		private int x, y;
		/** How wide its column is: a passing arrow stays level for that long, or it would touch the cards above or below. */
		private int width;

		Place(Dimension size) {
			this.size = size;
		}
	}

	/**
	 * @param sizes  of each card
	 * @param arrows of each arrow the card where it begins and the other one where it ends
	 */
	MapLayout(List<Dimension> sizes, List<int[]> arrows) {
		int count = sizes.size();
		int[] rank = new int[count];
		List<Integer> row = inARow(count, arrows);
		for (int i = 0; i < count; i++) {
			rank[row.get(i)] = i;
		}
		List<int[]> forward = new ArrayList<int[]>(); // the same arrows, all in the row's direction
		for (int[] arrow : arrows) {
			forward.add(rank[arrow[0]] < rank[arrow[1]] ? arrow : new int[] {arrow[1], arrow[0]});
		}
		int[] column = columns(row, forward);

		List<List<Place>> places = new ArrayList<List<Place>>();
		Place[] ofCard = new Place[count];
		for (int card = 0; card < count; card++) {
			ofCard[card] = add(places, column[card], new Place(sizes.get(card)));
		}
		List<List<Place>> passing = new ArrayList<List<Place>>();
		for (int[] arrow : forward) {
			List<Place> through = new ArrayList<Place>();
			Place last = ofCard[arrow[0]];
			for (int at = column[arrow[0]] + 1; at < column[arrow[1]]; at++) {
				Place next = add(places, at, new Place(new Dimension(0, PASSING)));
				through.add(next);
				connect(last, next);
				last = next;
			}
			connect(last, ofCard[arrow[1]]);
			passing.add(through);
		}
		order(places);
		place(places);

		cards = new Rectangle[count];
		for (int card = 0; card < count; card++) {
			cards[card] = new Rectangle(new Point(ofCard[card].x, ofCard[card].y), sizes.get(card));
		}
		for (int i = 0; i < arrows.size(); i++) {
			List<Point> points = new ArrayList<Point>();
			for (Place pass : passing.get(i)) {
				points.add(new Point(pass.x, pass.y + PASSING / 2));
				points.add(new Point(pass.x + pass.width, pass.y + PASSING / 2));
			}
			if (forward.get(i) != arrows.get(i)) {
				Collections.reverse(points); // it was turned around
			}
			passes.add(points);
		}
	}

	private static Place add(List<List<Place>> places, int column, Place place) {
		while (places.size() <= column) {
			places.add(new ArrayList<Place>());
		}
		places.get(column).add(place);
		return place;
	}

	private static void connect(Place one, Place next) {
		one.after.add(next);
		next.before.add(one);
	}

	/** Cards that nothing left points to go to the left end, those that point to nothing left to the right end, then the one with the most arrows more out than in. */
	private static List<Integer> inARow(int count, List<int[]> arrows) {
		List<Integer> left = new ArrayList<Integer>(), right = new ArrayList<Integer>(), rest = new ArrayList<Integer>();
		for (int card = 0; card < count; card++) {
			rest.add(card);
		}
		while (!rest.isEmpty()) {
			Integer sink = null, source = null, most = null;
			int best = Integer.MIN_VALUE;
			for (Integer card : rest) {
				int in = 0, out = 0;
				for (int[] arrow : arrows) {
					in += arrow[1] == card && rest.contains(arrow[0]) ? 1 : 0;
					out += arrow[0] == card && rest.contains(arrow[1]) ? 1 : 0;
				}
				sink = sink == null && out == 0 ? card : sink;
				source = source == null && in == 0 ? card : source;
				if (out - in > best) {
					best = out - in;
					most = card;
				}
			}
			Integer next = sink != null ? sink : source != null ? source : most;
			rest.remove(next);
			if (sink != null) {
				right.add(0, next);
			} else {
				left.add(next);
			}
		}
		left.addAll(right);
		return left;
	}

	private static int[] columns(List<Integer> row, List<int[]> forward) {
		int[] column = new int[row.size()];
		for (Integer card : row) { // what points to a card comes before it in the row
			for (int[] arrow : forward) {
				if (arrow[1] == card) {
					column[card] = Math.max(column[card], column[arrow[0]] + 1);
				}
			}
		}
		for (Integer card : row) {
			int nearest = Integer.MAX_VALUE;
			for (int[] arrow : forward) {
				if (arrow[1] == card) {
					nearest = -1;
				} else if (arrow[0] == card) {
					nearest = Math.min(nearest, column[arrow[1]]);
				}
			}
			if (nearest > 0 && nearest < Integer.MAX_VALUE) {
				column[card] = nearest - 1;
			}
		}
		return column;
	}

	private static void order(List<List<Place>> places) {
		places.forEach(MapLayout::count);
		for (int sweep = 0; sweep < SWEEPS; sweep++) {
			boolean right = sweep % 2 == 0;
			for (int i = 0; i < places.size(); i++) {
				List<Place> column = places.get(right ? i : places.size() - 1 - i);
				for (Place place : column) {
					place.at = (right ? place.before : place.after).stream().mapToDouble(one -> one.at).average().orElse(place.at);
				}
				column.sort(Comparator.comparingDouble(place -> place.at)); // keeps the order of equal ones
				count(column);
			}
		}
	}

	/** Says how far down in its column each place is, from 0 to 1, so that short and long columns compare. */
	private static void count(List<Place> column) {
		for (int i = 0; i < column.size(); i++) {
			column.get(i).at = (i + 0.5) / column.size();
		}
	}

	private static void place(List<List<Place>> places) {
		int[] heights = places.stream().mapToInt(column -> column.stream().mapToInt(place -> place.size.height + BELOW).sum() - BELOW)
				.toArray();
		int highest = Arrays.stream(heights).max().orElse(0), x = 0;
		for (int i = 0; i < places.size(); i++) {
			int width = places.get(i).stream().mapToInt(place -> place.size.width).max().orElse(0);
			int y = (highest - heights[i]) / 2;
			for (Place place : places.get(i)) {
				place.x = x;
				place.width = width;
				place.y = y;
				y += place.size.height + BELOW;
			}
			x += width + BESIDE;
		}
	}
}
