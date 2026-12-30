package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** The small pictures on the start page (#4513). */
public class ExamplePictureTest {

	private static JSONArray list() throws IOException {
		return new JSONObject(new String(Files.readAllBytes(new File("release-examples/examples.json").toPath()),
				StandardCharsets.UTF_8)).getJSONArray("examples");
	}

	/** Run {@link ExamplePictureTool} after a change to one of these networks. */
	@Test
	public void everyPictureMatchesItsFile() throws IOException {
		JSONArray entries = list();
		for (int i = 0; i < entries.length(); i++) {
			JSONObject entry = entries.getJSONObject(i);
			if (entry.has("picture")) {
				JSONObject fromFile = ExamplePictureTool.of(ExamplePictureTool.fileOf(entry.getString("file")));
				assertTrue(entry.getString("file"), fromFile.similar(entry.getJSONObject("picture")));
				assertEquals(entry.getString("file"), entry.getInt("nodes"), fromFile.getJSONArray("nodes").length());
			}
		}
	}

	@Test
	public void theSixExamplesOfTheStartPageComeFirstWithTheirPictures() throws IOException {
		JSONArray entries = list();
		List<String> first = new ArrayList<String>();
		for (int i = 0; i < StartPage.EXAMPLES; i++) {
			JSONObject entry = entries.getJSONObject(i);
			first.add(entry.getJSONObject("name").getString("en"));
			assertNotNull(first.get(i), ExamplePicture.of(entry.optJSONObject("picture")));
		}
		assertEquals(Arrays.asList("Chest clinic", "Oil wildcatter", "Car buyer", "Alarm", "Mildew", "Pathfinder"), first);
	}

	@Test
	public void theListOfTheDistributionIsReadWithItsPictures() {
		List<ExampleLibrary.Example> examples = ExampleLibrary.read(new File("release-examples"), Arrays.asList("net"),
				Locale.ENGLISH);
		assertNotNull(examples.get(0).getPicture());
		assertNull(examples.get(examples.size() - 1).getPicture());
	}

	@Test
	public void aPictureThatCannotBeReadIsNone() {
		for (String broken : new String[] {"{}", "{\"nodes\": [], \"arcs\": []}", "{\"nodes\": [[1, 2, \"q\"]], \"arcs\": []}",
				"{\"nodes\": [[1, \"two\", \"c\"]], \"arcs\": []}", "{\"nodes\": [[1, 2, \"c\"]], \"arcs\": [[0, 1]]}",
				"{\"nodes\": [[1, 2]], \"arcs\": []}"}) {
			assertNull(broken, ExamplePicture.of(new JSONObject(broken)));
		}
		assertNull(ExamplePicture.of(null));
	}

	/** An MTheory has its MFrags as frames, which fill the area; the nodes keep their places in them (#4747). */
	@Test
	public void theFramesOfAnMTheoryFillTheAreaAndItsNodesStayInThem() {
		ExamplePicture picture = ExamplePicture.of(new JSONObject("{\"frames\": [[0, 0, 500, 300], [520, 0, 480, 400]],"
				+ " \"nodes\": [[100, 40, \"v\"], [250, 150, \"x\"], [600, 200, \"i\"], [700, 300, \"r\"]], \"arcs\": [[2, 3]]}"));
		assertNotNull(picture);
		Rectangle2D area = new Rectangle2D.Double(10, 20, 224, 185);
		List<Rectangle2D> frames = picture.framesIn(area);
		assertEquals(10 + 12, frames.get(0).getX(), 1e-6);
		assertEquals(20 + 12, frames.get(0).getY(), 1e-6);
		assertEquals(10 + 224 - 12, frames.get(1).getMaxX(), 1e-6);
		assertEquals(20 + 185 - 12, frames.get(1).getMaxY(), 1e-6);
		List<Point2D> places = picture.placesIn(area);
		assertTrue(frames.get(0).contains(places.get(0)) && frames.get(0).contains(places.get(1)));
		assertTrue(frames.get(1).contains(places.get(2)) && frames.get(1).contains(places.get(3)));
		assertNull(ExamplePicture.of(new JSONObject("{\"frames\": [[0, 0, 0, 5]], \"nodes\": [[1, 1, \"r\"]], \"arcs\": []}")));
	}

	/** The network is stretched to the area, and no node is cut: also with all nodes in one line, or only one. */
	@Test
	public void thePlacesFillTheAreaWithAMargin() {
		Rectangle2D area = new Rectangle2D.Double(10, 20, 200, 185);
		List<Point2D> places = ExamplePicture
				.of(new JSONObject("{\"nodes\": [[0, 50, \"c\"], [900, 50, \"d\"], [450, 50, \"u\"]], \"arcs\": [[0, 1]]}"))
				.placesIn(area);
		assertEquals(10 + 12 + 9, places.get(0).getX(), 1e-6);
		assertEquals(210 - 12 - 9, places.get(1).getX(), 1e-6);
		assertEquals(110, places.get(2).getX(), 1e-6);
		assertEquals(area.getCenterY(), places.get(0).getY(), 1e-6);
		Point2D alone = ExamplePicture.of(new JSONObject("{\"nodes\": [[3, 3, \"c\"]], \"arcs\": []}")).placesIn(area).get(0);
		assertEquals(area.getCenterX(), alone.getX(), 1e-6);
	}
}
