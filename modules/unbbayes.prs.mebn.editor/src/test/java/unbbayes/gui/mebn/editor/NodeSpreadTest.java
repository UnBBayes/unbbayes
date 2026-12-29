package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Test;

/** Nodes get room, and move no further than they must; and the rows of an MFrag that nobody has arranged (#2878). */
public class NodeSpreadTest {

	private static final List<Rectangle> NONE = Collections.emptyList();

	private static void assertRoom(List<Rectangle> places) {
		for (int i = 0; i < places.size(); i++) {
			for (int k = i + 1; k < places.size(); k++) {
				assertFalse(places.get(i) + " and " + places.get(k), NodeSpread.areClose(places.get(i), places.get(k)));
			}
		}
	}

	@Test
	public void nodesWithRoomStay() {
		List<Rectangle> nodes = Arrays.asList(new Rectangle(0, 0, 100, 40), new Rectangle(116, 0, 100, 40), new Rectangle(0, 56, 100, 40));
		assertEquals(nodes, NodeSpread.separate(nodes, NONE));
	}

	/** Also when the left one is a little lower. */
	@Test
	public void theRightOneOfTwoGoesRight() {
		List<Rectangle> nodes = Arrays.asList(new Rectangle(0, 3, 100, 40), new Rectangle(95, 0, 100, 40));
		assertEquals(Arrays.asList(new Rectangle(0, 3, 100, 40), new Rectangle(116, 0, 100, 40)), NodeSpread.separate(nodes, NONE));
	}

	@Test
	public void theLowerOneOfTwoGoesDown() {
		List<Rectangle> nodes = Arrays.asList(new Rectangle(5, 36, 100, 40), new Rectangle(0, 0, 100, 40));
		assertEquals(Arrays.asList(new Rectangle(5, 56, 100, 40), new Rectangle(0, 0, 100, 40)), NodeSpread.separate(nodes, NONE));
	}

	@Test
	public void aPluginsNodeStaysAndTheOthersGiveWay() {
		Rectangle plugin = new Rectangle(0, 0, 100, 40);
		List<Rectangle> places = NodeSpread.separate(Arrays.asList(new Rectangle(0, 0, 80, 40)), Arrays.asList(plugin));
		assertRoom(Arrays.asList(plugin, places.get(0)));
	}

	/** Nodes only go right or down, always to the same places, and a second time none of them moves. */
	@Test
	public void crowdedNodesGetRoom() {
		Random random = new Random(2878);
		List<Rectangle> nodes = new ArrayList<>();
		for (int i = 0; i < 80; i++) {
			nodes.add(new Rectangle(random.nextInt(900), random.nextInt(600), 80 + random.nextInt(170), 30 + random.nextInt(30)));
		}
		List<Rectangle> places = NodeSpread.separate(nodes, NONE);
		assertRoom(places);
		for (int i = 0; i < nodes.size(); i++) {
			assertTrue(places.get(i).x >= nodes.get(i).x && places.get(i).y >= nodes.get(i).y);
		}
		assertEquals(places, NodeSpread.separate(nodes, NONE));
		assertEquals("spread nodes stay", places, NodeSpread.separate(places, NONE));
	}

	/** A node that is added or dropped goes to the nearest place, which can be on the left or above. */
	@Test
	public void aDroppedNodeGoesToTheNearestPlace() {
		List<Rectangle> taken = Arrays.asList(new Rectangle(200, 200, 100, 40));
		assertEquals(new Rectangle(84, 205, 100, 40), NodeSpread.nearestFree(new Rectangle(90, 205, 100, 40), taken));
		assertEquals(new Rectangle(210, 144, 100, 40), NodeSpread.nearestFree(new Rectangle(210, 150, 100, 40), taken));
	}

	@Test
	public void theRowsAreByKindAndArcsPointDown() {
		Dimension size = new Dimension(100, 40);
		// a resident, an input, a condition, a variable, and a resident below the first one
		int[] kinds = {NodeRows.RESIDENTS, NodeRows.INPUTS, NodeRows.CONTEXT, NodeRows.VARIABLES, NodeRows.RESIDENTS};
		List<Rectangle> places = NodeRows.arrange(Collections.nCopies(5, size), kinds,
				Arrays.asList(new int[] {1, 0}, new int[] {0, 4}), 600);
		int[] fromTheTop = {3, 2, 1, 0, 4};
		int[] space = {32, 32, 40, 40};
		for (int i = 1; i < 5; i++) {
			assertEquals(space[i - 1], places.get(fromTheTop[i]).y - places.get(fromTheTop[i - 1]).y - 40);
			assertEquals("centred", places.get(3).x, places.get(fromTheTop[i]).x);
		}
	}

	@Test
	public void aLongRowOfVariablesGoesOnInAnotherOne() {
		int[] kinds = new int[10];
		List<Rectangle> places = NodeRows.arrange(Collections.nCopies(10, new Dimension(100, 40)), kinds, Collections.emptyList(), 600);
		assertRoom(places);
		for (Rectangle place : places) {
			assertTrue(place.toString(), place.x + place.width <= 600);
		}
	}

	@Test
	public void inputsStandInTheOrderOfTheirChildren() {
		int[] kinds = {NodeRows.INPUTS, NodeRows.INPUTS, NodeRows.RESIDENTS, NodeRows.RESIDENTS};
		List<Rectangle> places = NodeRows.arrange(Collections.nCopies(4, new Dimension(100, 40)), kinds,
				Arrays.asList(new int[] {0, 3}, new int[] {1, 2}), 600);
		assertEquals("no arc crosses another", places.get(0).x < places.get(1).x, places.get(3).x < places.get(2).x);
	}

	/** A node whose value depends on the one before it has an arc to itself. */
	@Test
	public void anArcToTheNodeItselfMovesNothing() {
		int[] kinds = {NodeRows.RESIDENTS, NodeRows.RESIDENTS};
		List<Rectangle> places = NodeRows.arrange(Collections.nCopies(2, new Dimension(100, 40)), kinds,
				Collections.singletonList(new int[] {0, 0}), 600);
		assertEquals(places.get(1).y, places.get(0).y);
	}

	/** Arcs in a circle aren't allowed in an MFrag, but a file can have them. */
	@Test(timeout = 5000)
	public void aCircleOfArcsStillGetsRows() {
		int[] kinds = {NodeRows.RESIDENTS, NodeRows.RESIDENTS};
		assertRoom(NodeRows.arrange(Collections.nCopies(2, new Dimension(100, 40)), kinds,
				Arrays.asList(new int[] {0, 1}, new int[] {1, 0}), 600));
	}
}
