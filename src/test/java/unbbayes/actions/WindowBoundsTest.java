package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The desktop's way to the bounds (#2589): {@link WindowBounds} reads the ranges saved next to the window's file
 * onto a copy of its network, and answers through the same code as the {@code bounds} action. Headless.
 */
public class WindowBoundsTest extends ActionTestSupport {

	private static final double EPS = 1e-6;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** The known-answer network of {@link BoundsTest}, saved with its ranges; returns the .net file. */
	private File savedKnownAnswer() {
		buildDiseaseTest();
		for (String[] call : BoundsTest.KNOWN_ANSWER) {
			ok(call[0], call[1]);
		}
		File file = new File(folder.getRoot(), "ranged.net");
		ok("save_network", "{'path': '" + file.getAbsolutePath().replace("\\", "/") + "'}");
		return file;
	}

	/** What the window would hand over: the network read from the file, without findings. */
	private static ProbabilisticNetwork load(File file) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(file);
	}

	/** The same numbers as the action, from the side file, with the window's findings. */
	@Test
	public void theWindowGetsTheActionsAnswer() throws Exception {
		File file = savedKnownAnswer();
		assertTrue(WindowBounds.hasRanges(load(file), file));
		ActionResult result = WindowBounds.answer(load(file), file, new JSONObject().put("Test", "positive"), "Disease");
		assertTrue(result.toString(), result.isOk());
		assertEquals(0.0506857483602, result.getData().getJSONArray("lower").getDouble(0), EPS);
		assertEquals(0.3925619834711, result.getData().getJSONArray("upper").getDouble(0), EPS);
		assertEquals("exact", result.getData().getString("method"));
	}

	/** A likelihood finding from the window is refused with the action's code, not read as hard. */
	@Test
	public void aSoftFindingFromTheWindowIsRefused() throws Exception {
		File file = savedKnownAnswer();
		JSONObject soft = new JSONObject().put("Test",
				new JSONObject().put("likelihood", new JSONArray().put(0.0).put(1.0)));
		ActionResult result = WindowBounds.answer(load(file), file, soft, "Disease");
		assertFalse(result.isOk());
		assertEquals(ActionException.BOUNDS_FINDING_NOT_HARD, result.getError().getCode());
	}

	/**
	 * A table edited in the window since the save loses its ranges, as open_network drops them, and the answer
	 * names it as a point; the other table's range is still used.
	 */
	@Test
	public void aTableEditedInTheWindowIsReadAsAPoint() throws Exception {
		File file = savedKnownAnswer();
		ProbabilisticNetwork edited = load(file);
		PotentialTable prior = ((ProbabilisticNode) edited.getNode("Disease")).getProbabilityFunction();
		prior.setValue(0, 0.015f);
		prior.setValue(1, 0.985f);
		ActionResult result = WindowBounds.answer(edited, file, new JSONObject(), "Disease");
		assertTrue(result.toString(), result.isOk());
		// the prior is now the point 0.015, not the range [0.005, 0.02]
		assertEquals(0.015, result.getData().getJSONArray("lower").getDouble(0), EPS);
		assertEquals(0.015, result.getData().getJSONArray("upper").getDouble(0), EPS);
		assertTrue(result.getData().toString(), result.getData().getJSONArray("tablesAsPoints").toString().contains("Disease"));
	}

	/** No file, or a file saved without ranges: nothing to show. */
	@Test
	public void noRangesWithoutASideFile() throws Exception {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99]}");
		File file = new File(folder.getRoot(), "plain.net");
		ok("save_network", "{'path': '" + file.getAbsolutePath().replace("\\", "/") + "'}");
		assertFalse(WindowBounds.hasRanges(load(file), file));
		assertFalse("a network never saved", WindowBounds.hasRanges(load(file), null));
	}
}
