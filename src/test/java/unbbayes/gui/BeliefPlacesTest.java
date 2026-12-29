package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Where the cards of <i>Beliefs</i> stand (#2989): as drawn and moved apart, or in rows. The networks are those of the table under
 * <i>Where the cards stand</i> in <code>docs/design/core-5.md</code>. The sizes of the cards are fixed here, because the real ones
 * depend on the computer's fonts. Nothing needs a display.
 */
public class BeliefPlacesTest {

	/** Alarm is the one that comes with UnBBayes; the one in the repository's examples was drawn again since. */
	private static ProbabilisticNetwork load(String file) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(file.startsWith("alarm") ? "release-examples/bn/net" : "examples/bn/net", file));
	}

	/** About as large as on a Mac in English, with room for the word <i>uncertain</i>, five states and the line for the others. */
	private static Dimension size(Node node) {
		double longest = 0;
		for (int i = 0; i < node.getStatesSize(); i++) {
			longest = Math.max(longest, 6.6 * node.getStateAt(i).length());
		}
		double row = Math.min(220, longest) + 110;
		double title = 27 + Math.min(220, 6.8 * node.getDescription().length()) + 34;
		int rows = node.getStatesSize() > 5 ? 6 : node.getStatesSize();
		return new Dimension((int) Math.max(150, 22 + Math.max(row, title)), 34 + 20 * rows);
	}

	private static Point2D middle(Node node) {
		return new Point2D.Double(node.getPosition().getX() + node.getWidth() / 2.0, node.getPosition().getY() + node.getHeight() / 2.0);
	}

	private static BeliefLayout layout(ProbabilisticNetwork net) {
		return BeliefLayout.of(net.getNodes(), Node::getParentNodes, BeliefPlacesTest::size, BeliefPlacesTest::middle);
	}

	private static String way(String file) throws Exception {
		double factor = layout(load(file)).factor;
		return factor == 0 ? "rows" : factor == 1 ? "as drawn" : "moved apart";
	}

	@Test
	public void theLastColumnOfThePagesTable() throws Exception {
		String[][] table = {{"asia.net", "as drawn"}, {"oil-wildcatter.net", "as drawn"}, {"FootballCompiled.net", "moved apart"},
				{"Pathfinder.net", "moved apart"}, {"mildew3.net", "moved apart"}, {"mildew3-2.net", "moved apart"}, {"Football.net", "rows"},
				{"Cardio7Final4.net", "rows"}, {"HumanIdentification_eng.net", "rows"}, {"HumanIdentification_eng2.net", "rows"},
				{"alarm.net", "rows"}, {"car_buyer.net", "rows"}};
		StringBuilder expected = new StringBuilder(), found = new StringBuilder();
		for (String[] row : table) {
			expected.append(row[0]).append(": ").append(row[1]).append('\n');
			found.append(row[0]).append(": ").append(way(row[0])).append('\n');
		}
		assertEquals(expected.toString(), found.toString());
	}

	/** Some nodes in a line, 10 apart: far too close for cards of 150 x 74. */
	private static List<Node> line(int count, int right, int down) {
		List<Node> nodes = new ArrayList<Node>();
		for (int i = 0; i < count; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("n" + i);
			node.setPosition(100 + i * right, 100 + i * down);
			nodes.add(node);
		}
		return nodes;
	}

	private static BeliefLayout layout(List<Node> nodes) {
		return BeliefLayout.of(nodes, node -> Collections.<Node>emptyList(), node -> new Dimension(150, 74), BeliefPlacesTest::middle);
	}

	@Test
	public void theFactorIsTheSmallestThatLeavesTheGap() {
		List<Node> beside = line(3, 81, 0);
		BeliefLayout layout = layout(beside);
		assertEquals("150 and 12 between the middles", 162 / 81.0, layout.factor, 1e-9);
		assertEquals(12, layout.boxes.get(beside.get(1)).x - (int) layout.boxes.get(beside.get(0)).getMaxX());
		List<Node> diagonal = line(3, 60, 60);
		layout = layout(diagonal);
		assertEquals("one above the other needs less than beside each other", 86 / 60.0, layout.factor, 1e-9);
		assertEquals("far enough already", 1, layout(line(3, 200, 0)).factor, 0);
	}

	@Test
	public void moreThanThreeTimesApartOrInTheSamePlaceIsRows() {
		assertEquals(3, layout(line(3, 54, 0)).factor, 1e-9);
		assertEquals(0, layout(line(3, 53, 0)).factor, 0);
		assertEquals(0, layout(line(2, 0, 0)).factor, 0);
	}

	@Test
	public void noCardCoversAnotherAndAllAreOnTheCanvas() throws Exception {
		for (String file : new String[] {"asia.net", "mildew3.net", "Pathfinder.net", "Football.net", "Cardio7Final4.net", "alarm.net",
				"car_buyer.net", "HumanIdentification_eng.net"}) {
			BeliefLayout layout = layout(load(file));
			Rectangle all = new Rectangle(layout.size);
			List<Rectangle> boxes = new ArrayList<Rectangle>(layout.boxes.values());
			for (int i = 0; i < boxes.size(); i++) {
				assertTrue(file, all.contains(boxes.get(i)));
				Rectangle room = new Rectangle(boxes.get(i));
				room.grow(BeliefLayout.BETWEEN_CARDS - 1, BeliefLayout.BETWEEN_CARDS - 1); // the places are whole pixels
				for (int j = 0; j < i; j++) {
					assertFalse(file, room.intersects(boxes.get(j)));
				}
			}
		}
	}

	@Test
	public void theArrangementStaysAsItWasDrawn() throws Exception {
		ProbabilisticNetwork net = load("mildew3.net");
		BeliefLayout layout = layout(net);
		for (Node one : net.getNodes()) {
			for (Node other : net.getNodes()) {
				assertEquals((middle(other).getX() - middle(one).getX()) * layout.factor,
						layout.boxes.get(other).getCenterX() - layout.boxes.get(one).getCenterX(), 1.01);
				assertEquals((middle(other).getY() - middle(one).getY()) * layout.factor,
						layout.boxes.get(other).getCenterY() - layout.boxes.get(one).getCenterY(), 1.01);
			}
		}
	}

	@Test
	public void theNetworkIsNotChanged() throws Exception {
		ProbabilisticNetwork net = load("mildew3.net");
		Function<Node, String> place = node -> node.getPosition() + " " + node.getWidth() + "x" + node.getHeight();
		List<String> before = new ArrayList<String>(), after = new ArrayList<String>();
		net.getNodes().forEach(node -> before.add(place.apply(node)));
		layout(net);
		net.getNodes().forEach(node -> after.add(place.apply(node)));
		assertEquals(before, after);
	}

	/** From border to border, also when the child's card is lower than the parent's, or beside it. */
	@Test
	public void aStraightArcTouchesBothCards() {
		Rectangle from = new Rectangle(0, 0, 100, 50);
		int[][] places = {{0, 200}, {0, -200}, {300, 0}, {-300, 0}, {300, 200}, {-90, 90}};
		for (int[] place : places) {
			Rectangle to = new Rectangle(place[0], place[1], 100, 50);
			BeliefLayout.Arc arc = BeliefLayout.Arc.straight(null, null, from, to);
			Rectangle around = new Rectangle(to);
			around.grow(1, 1);
			Rectangle within = new Rectangle(to);
			within.grow(-1, -1);
			assertTrue("the tip is on the border", around.contains(arc.tipX, arc.tipY) && !within.contains(arc.tipX, arc.tipY));
			double[] start = new double[6];
			arc.path.getPathIterator(null).currentSegment(start);
			Rectangle aroundFrom = new Rectangle(from);
			aroundFrom.grow(1, 1);
			assertTrue("so is the start", aroundFrom.contains(start[0], start[1]));
		}
	}

	/** Many arcs from the top row to the bottom one pass the row between them. They used to be drawn as a grey bundle. */
	@Test
	public void aGapIsAsWideAsItsArcsNeed() throws Exception {
		for (String file : new String[] {"Cardio7Final4.net", "alarm.net", "Pathfinder.net"}) {
			ProbabilisticNetwork net = load(file);
			BeliefLayout layout = new BeliefLayout(net.getNodes(), Node::getParentNodes, BeliefPlacesTest::size);
			java.util.Map<Integer, List<Double>> passing = new java.util.TreeMap<Integer, List<Double>>(); // by row: where arcs go straight down
			for (BeliefLayout.Arc arc : layout.arcs) {
				double[] at = new double[6];
				double x = 0, y = 0;
				for (PathIterator way = arc.path.getPathIterator(null); !way.isDone(); way.next()) {
					int kind = way.currentSegment(at);
					int end = kind == PathIterator.SEG_CUBICTO ? 4 : 0;
					if (kind == PathIterator.SEG_LINETO && y > layout.boxes.get(arc.parent).getMaxY() + 1) {
						passing.computeIfAbsent((int) y, row -> new ArrayList<Double>()).add(x);
					}
					x = at[end];
					y = at[end + 1];
				}
			}
			for (List<Double> row : passing.values()) {
				Collections.sort(row);
				for (int i = 1; i < row.size(); i++) {
					assertTrue(file + ": " + (row.get(i) - row.get(i - 1)), row.get(i) - row.get(i - 1) > 3.99);
				}
			}
			assertFalse(file, passing.isEmpty());
			for (BeliefLayout.Arc arc : layout.arcs) { // and none runs behind a card
				double[] at = new double[6];
				for (PathIterator way = arc.path.getPathIterator(null, 0.5); !way.isDone(); way.next()) {
					way.currentSegment(at);
					for (Node other : net.getNodes()) {
						assertFalse(file, other != arc.parent && other != arc.child && layout.boxes.get(other).contains(at[0], at[1]));
					}
				}
			}
		}
	}
}
