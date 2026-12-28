package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.DneEvidenceTest;
import unbbayes.io.LoadWarning;

/** {@code open_network} enters the evidence of a Netica file (#4119). The values are by hand, see {@link DneEvidenceTest}. */
public class FileEvidenceActionsTest {

	private static final String COUNTS = "The evidence of the file counts in the answers: ";

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private final ActionRegistry registry = ActionRegistry.standard();
	private NetworkSession session;

	@Before
	public void newSession() throws Exception {
		session = new NetworkSession();
		session.setFileAccess(FileAccess.within(Collections.singletonList(folder.getRoot())));
	}

	private ActionResult open(String test, String treat) throws Exception {
		File file = new File(folder.getRoot(), "test.dne");
		Files.write(file.toPath(), DneEvidenceTest.network(DneEvidenceTest.diagram(test, treat)).getBytes(StandardCharsets.ISO_8859_1));
		return run("open_network", new JSONObject().put("path", file.getPath()));
	}

	private ActionResult run(String action, JSONObject args) {
		ActionResult result = registry.run(session, action, args);
		assertTrue(result.getSummary(), result.isOk());
		return result;
	}

	private void assertSick(double expected, ActionResult query) {
		assertEquals(expected, query.getData().getJSONArray("posteriors").getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-4);
	}

	private ActionResult sick() {
		return run("query", new JSONObject().put("targets", new JSONArray().put("Sick")));
	}

	@Test
	public void opened() throws Exception {
		ActionResult opened = open("evidence = positive;\n", "evidence = #0;\n");
		assertTrue(opened.getSummary(), opened.getSummary().endsWith(
				" The file has evidence, which counts in the answers: Test = positive, Treat = treat. clear_evidence removes it."));
		assertEquals("{\"Test\":\"positive\",\"Treat\":\"treat\"}", opened.getData().getJSONObject("evidence").toString());
		assertEquals(LoadWarning.DNE_EVIDENCE_ENTERED, opened.getData().getJSONArray("warnings").getJSONObject(0).getString("code"));

		ActionResult first = sick();
		assertSick(4 / 13., first);
		assertTrue(first.getSummary(), first.getSummary().contains(COUNTS + "Test = positive, Treat = treat."));
		assertFalse("only the first time", sick().getSummary().contains(COUNTS));

		run("clear_evidence", new JSONObject());
		assertSick(.1, sick());
	}

	@Test
	public void expectedUtilities() throws Exception {
		open("evidence = positive;\n", "");
		ActionResult first = run("expected_utilities", new JSONObject());
		assertTrue(first.getSummary(), first.getSummary().endsWith(COUNTS + "Test = positive. clear_evidence removes it."));
		JSONArray utilities = first.getData().getJSONArray("decisions").getJSONObject(0).getJSONArray("expectedUtilities");
		assertEquals(640 / 13., utilities.getDouble(0), 1e-3);
		assertEquals(900 / 13., utilities.getDouble(1), 1e-3);
		assertFalse(run("expected_utilities", new JSONObject()).getSummary().contains(COUNTS));
	}

	@Test
	public void likelihoods() throws Exception {
		open("evidence = (0.5, 0.1);\n", "");
		assertEquals("{\"Test\":{\"likelihood\":[0.5,0.1]}}", new JSONObject(InferenceActions.evidenceJSON(session).toString()).toString());
		assertSick(7 / 34., sick());
	}

	/** The node is renamed, or gets other states, before the first calculation. */
	@Test
	public void editedBefore() throws Exception {
		open("evidence = positive;\n", "evidence = treat;\n");
		run("rename_node", new JSONObject().put("name", "Test").put("new_name", "Result"));
		ActionResult first = sick();
		assertSick(4 / 13., first);
		assertTrue(first.getSummary(), first.getSummary().contains(COUNTS + "Result = positive, Treat = treat."));

		open("evidence = positive;\n", "evidence = treat;\n");
		ActionResult removed = run("remove_node", new JSONObject().put("name", "Test"));
		assertTrue(removed.toJSON().toString(), removed.toJSON().toString().contains("Removed the evidence on Test"));
		first = sick();
		assertSick(.1, first);
		assertTrue(first.getSummary(), first.getSummary().contains(COUNTS + "Treat = treat."));
	}

	/** Then none of it stays, and the first answer says so, whichever action gives it. */
	@Test
	public void impossibleTogether() throws Exception {
		for (String action : new String[] { "query", "expected_utilities", "set_evidence", "evidence_impact" }) {
			open("evidence = positive;\n", "evidence = treat;\n");
			JSONArray never = new JSONArray().put(0).put(1);
			run("set_cpt", new JSONObject().put("node", "Test").put("probabilities", new JSONArray().put(never).put(never)));
			JSONObject args = action.equals("set_evidence") ? new JSONObject().put("evidence", new JSONObject().put("Test", "negative"))
					: action.equals("evidence_impact") ? new JSONObject().put("target", "Sick") : new JSONObject();
			ActionResult first = run(action, args);
			assertTrue(first.getSummary(), first.getSummary().contains("The evidence of the file was not entered (Test = positive, Treat ="
					+ " treat): the evidence has probability 0 in this network."));
			assertEquals(action, action.equals("set_evidence") ? "{\"Test\":\"negative\"}" : "{}",
					InferenceActions.evidenceJSON(session).toString());
			assertSick(.1, sick());
		}
	}

	/** The first answer names only the findings of the file that it counts, not one that was replaced for it. */
	@Test
	public void replacedByTheFirstAction() throws Exception {
		JSONObject negative = new JSONObject().put("evidence", new JSONObject().put("Test", "negative"));
		for (String action : new String[] { "query", "expected_utilities", "set_evidence", "evidence_impact" }) {
			JSONObject args = new JSONObject(negative.toString());
			if (action.equals("evidence_impact")) {
				args.put("target", "Sick");
			}
			open("evidence = positive;\n", "");
			String only = run(action, args).getSummary();
			assertFalse(only, only.contains(COUNTS));

			open("evidence = positive;\n", "evidence = treat;\n");
			String one = run(action, args).getSummary();
			assertTrue(one, one.contains(COUNTS + "Treat = treat."));
		}
	}

	/** An answer that doesn't count the finding, or a refusal, leaves the note to the next one. */
	@Test
	public void namedByTheFirstAnswerThatCountsIt() throws Exception {
		open("evidence = positive;\n", "");
		run("query", new JSONObject().put("evidence", new JSONObject().put("Test", "negative")));
		assertTrue(sick().getSummary().contains(COUNTS + "Test = positive."));

		open("evidence = positive;\n", "");
		assertFalse(registry.run(session, "evidence_impact", new JSONObject().put("target", "Test")).isOk());
		assertTrue(sick().getSummary().contains(COUNTS + "Test = positive."));
		assertFalse(sick().getSummary().contains(COUNTS));
	}

	/** Then the file's evidence is there again, and the next answer still checks it and names it. */
	@Test
	public void batchThatFails() throws Exception {
		JSONObject batch = new JSONObject().put("actions", new JSONArray().put(new JSONObject().put("action", "query").put("args", new JSONObject()))
				.put(new JSONObject().put("action", "remove_node").put("args", new JSONObject().put("name", "Nobody"))));
		open("evidence = positive;\n", "");
		assertFalse(registry.run(session, "batch", batch).isOk());
		ActionResult next = sick();
		assertSick(4 / 13., next);
		assertTrue(next.getSummary(), next.getSummary().contains(COUNTS + "Test = positive."));

		open("evidence = positive;\n", "");
		JSONArray never = new JSONArray().put(0).put(1);
		run("set_cpt", new JSONObject().put("node", "Test").put("probabilities", new JSONArray().put(never).put(never)));
		assertFalse(registry.run(session, "batch", batch).isOk());
		next = sick();
		assertSick(.1, next);
		assertTrue(next.getSummary(), next.getSummary().contains("The evidence of the file was not entered (Test = positive)"));
	}
}
