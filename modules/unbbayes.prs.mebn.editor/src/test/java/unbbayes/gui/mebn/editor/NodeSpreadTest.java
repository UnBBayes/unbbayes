package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Test;

/** Nodes get room, and move no further than they must (#2878). */
public class NodeSpreadTest {

	private static final List<Rectangle> NONE = Collections.emptyList();

	private static void assertRoom(List<Rectangle> places) {
		for (int i = 0; i < places.size(); i++) {
			for (int k = i + 1; k < places.size(); k++) {
				Rectangle room = new Rectangle(places.get(i));
				room.grow(NodeSpread.ROOM, NodeSpread.ROOM);
				assertFalse(places.get(i) + " and " + places.get(k), room.intersects(places.get(k)));
			}
		}
	}

	@Test
	public void nodesWithRoomStay() {
		List<Rectangle> nodes = Arrays.asList(new Rectangle(0, 0, 100, 40), new Rectangle(112, 0, 100, 40), new Rectangle(0, 52, 100, 40));
		assertEquals(nodes, NodeSpread.spread(nodes, NONE));
	}

	/** Two in a row that touch: the second goes a little to the right, not into another row. */
	@Test
	public void aNodeGoesToTheNearestPlace() {
		List<Rectangle> nodes = Arrays.asList(new Rectangle(0, 0, 100, 40), new Rectangle(95, 2, 100, 40));
		assertEquals(Arrays.asList(new Rectangle(0, 0, 100, 40), new Rectangle(112, 2, 100, 40)), NodeSpread.spread(nodes, NONE));
	}

	@Test
	public void aPluginsNodeStaysAndTheOthersGiveWay() {
		Rectangle plugin = new Rectangle(0, 0, 100, 40);
		List<Rectangle> places = NodeSpread.spread(Arrays.asList(new Rectangle(0, 0, 80, 40)), Arrays.asList(plugin));
		assertRoom(Arrays.asList(plugin, places.get(0)));
	}

	/** The worst case: all in one corner, as in a file without places. Nothing goes off the canvas. */
	@Test
	public void nodesInOneSpotGetRoom() {
		List<Rectangle> places = NodeSpread.spread(Collections.nCopies(60, new Rectangle(0, 0, 150, 40)), NONE);
		assertRoom(places);
		for (Rectangle place : places) {
			assertTrue(place.toString(), place.x >= 0 && place.y >= 0);
		}
	}

	@Test
	public void theSameNodesGetTheSamePlaces() {
		Random random = new Random(2878);
		List<Rectangle> nodes = new ArrayList<>();
		for (int i = 0; i < 80; i++) {
			nodes.add(new Rectangle(random.nextInt(900), random.nextInt(600), 80 + random.nextInt(170), 30 + random.nextInt(30)));
		}
		List<Rectangle> places = NodeSpread.spread(nodes, NONE);
		assertRoom(places);
		assertEquals(places, NodeSpread.spread(nodes, NONE));
		assertEquals("spread nodes stay", places, NodeSpread.spread(places, NONE));
	}
}
