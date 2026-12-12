package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;

/**
 * Lessons (issue #914): the authored files load and are complete in both languages, each check
 * type finds what is missing, and every lesson can be finished: replaying the edits a learner
 * would make passes each checkpoint in turn, and the checkpoint fails before them.
 */
public class LessonTest {

	private static final Locale PT = new Locale("pt", "BR");

	private final ActionRegistry registry = ActionRegistry.standard();
	private final NetworkSession session = new NetworkSession();
	private final SessionWorkspace workspace = new SessionWorkspace(session, registry);

	/** Runs an action on the session; quotes may be written as '. */
	private void run(String action, String args) {
		ActionResult result = registry.run(session, action, new JSONObject(args.replace('\'', '"')));
		assertTrue(action + " " + args + ": " + result, result.isOk());
	}

	/** A network like describe_network's data, from (name, states...) groups and edges. */
	private static JSONObject network(String json) {
		return new JSONObject(json.replace('\'', '"'));
	}

	private static JSONObject window(boolean compiled, String evidence) {
		return new JSONObject().put("compiled", compiled).put("evidence", new JSONObject(evidence.replace('\'', '"')));
	}

	private static List<String> missing(String check, JSONObject network, JSONObject window, Locale locale) {
		return LessonRun.missing(new JSONObject(check.replace('\'', '"')), network, window, locale);
	}

	@Test
	public void everyLessonLoadsWithBothLanguages() {
		List<Lesson> lessons = Lesson.all();
		assertEquals(4, lessons.size());
		for (Lesson lesson : lessons) {
			for (Locale locale : new Locale[] { Locale.ENGLISH, PT }) {
				String where = lesson.getId() + " " + locale;
				assertFalse(where, lesson.getTitle(locale).isEmpty());
				assertFalse(where, lesson.getSummary(locale).isEmpty());
				assertTrue(where, lesson.getTutorial(locale).startsWith("https://"));
				for (Lesson.Step step : lesson.getSteps()) {
					assertFalse(where, step.getDo(locale).isEmpty());
				}
			}
			// Portuguese text is really there, not the English fallback
			assertFalse(lesson.getId(), lesson.getTitle(PT).equals(lesson.getTitle(Locale.ENGLISH)));
			String start = lesson.getStart();
			assertTrue(lesson.getId() + " start " + start, Lesson.START_EMPTY.equals(start)
					|| Lesson.START_CURRENT.equals(start) || Lesson.class.getResource(Lesson.FOLDER + start) != null);
		}
	}

	@Test(expected = IllegalArgumentException.class)
	public void aLessonIdCannotLeaveTheFolder() {
		Lesson.load("../secrets");
	}

	@Test
	public void nodesCheckWantsEachNodeWithItsStates() {
		JSONObject net = network("{'nodes': [{'name': 'Rain', 'states': ['no', 'yes']}, "
				+ "{'name': 'Wet', 'states': ['true', 'false']}], 'edges': []}");
		JSONObject win = window(false, "{}");
		assertTrue(missing("{'type': 'nodes', 'nodes': {'rain': ['YES', 'no']}}", net, win, Locale.ENGLISH).isEmpty());
		assertEquals("[Wet should have the states yes, no.]",
				missing("{'type': 'nodes', 'nodes': {'Wet': ['yes', 'no']}}", net, win, Locale.ENGLISH).toString());
		assertTrue(missing("{'type': 'nodes', 'nodes': {'Wet': null}}", net, win, Locale.ENGLISH).isEmpty());
		assertEquals("[There is no node Fever yet.]",
				missing("{'type': 'nodes', 'nodes': {'Fever': null}}", net, win, Locale.ENGLISH).toString());
		assertEquals("[Falta o nó Fever.]", missing("{'type': 'nodes', 'nodes': {'Fever': null}}", net, win, PT).toString());
	}

	@Test
	public void edgesCheckWantsEachArrowInItsDirection() {
		JSONObject net = network("{'nodes': [], 'edges': [{'from': 'Rain', 'to': 'Wet'}]}");
		JSONObject win = window(false, "{}");
		assertTrue(missing("{'type': 'edges', 'edges': [['rain', 'wet']]}", net, win, Locale.ENGLISH).isEmpty());
		assertEquals("[There is no arrow from Wet to Rain yet.]",
				missing("{'type': 'edges', 'edges': [['Wet', 'Rain']]}", net, win, Locale.ENGLISH).toString());
		assertEquals("[Falta a seta de Wet para Rain.]",
				missing("{'type': 'edges', 'edges': [['Wet', 'Rain']]}", net, win, PT).toString());
	}

	@Test
	public void tablesCheckWantsTablesThatAreNotDefaults() {
		JSONObject net = network("{'nodes': [{'name': 'Rain', 'states': []}, "
				+ "{'name': 'Wet', 'states': [], 'defaultTable': true}], 'edges': []}");
		JSONObject win = window(false, "{}");
		assertTrue(missing("{'type': 'tables', 'nodes': ['Rain']}", net, win, Locale.ENGLISH).isEmpty());
		assertEquals("[The table of Wet isn't filled in yet., There is no node Fever yet.]",
				missing("{'type': 'tables', 'nodes': ['Wet', 'Fever']}", net, win, Locale.ENGLISH).toString());
		assertEquals("[A tabela de Wet ainda não foi preenchida.]",
				missing("{'type': 'tables', 'nodes': ['Wet']}", net, win, PT).toString());
	}

	@Test
	public void compiledAndEvidenceChecksReadTheWindow() {
		JSONObject net = network("{'nodes': [], 'edges': []}");
		assertEquals("[The network isn't compiled yet.]",
				missing("{'type': 'compiled'}", net, window(false, "{}"), Locale.ENGLISH).toString());
		assertTrue(missing("{'type': 'compiled'}", net, window(true, "{}"), Locale.ENGLISH).isEmpty());
		String check = "{'type': 'evidence', 'evidence': {'X': 'yes'}}";
		assertTrue(missing(check, net, window(true, "{'x': 'YES', 'D': 'no'}"), Locale.ENGLISH).isEmpty());
		assertEquals("[The window doesn't show the finding X = yes yet.]",
				missing(check, net, window(true, "{'X': 'no'}"), Locale.ENGLISH).toString());
		// "not yes" is not the finding yes
		assertEquals(1, missing(check, net, window(true, "{'X': {'not': 'yes'}}"), Locale.ENGLISH).size());
		assertEquals("[Falta a evidência X = yes na janela.]", missing(check, net, window(true, "{}"), PT).toString());
	}

	@Test
	public void allCheckListsEverythingMissingAndNoneAlwaysPasses() {
		JSONObject net = network("{'nodes': [], 'edges': []}");
		List<String> missing = missing("{'type': 'all', 'checks': [{'type': 'compiled'}, "
				+ "{'type': 'nodes', 'nodes': {'A': null}}]}", net, window(false, "{}"), Locale.ENGLISH);
		assertEquals(2, missing.size());
		assertTrue(missing("{'type': 'none'}", net, window(false, "{}"), Locale.ENGLISH).isEmpty());
		assertEquals("[Unknown check type: magic]",
				missing("{'type': 'magic'}", net, window(false, "{}"), Locale.ENGLISH).toString());
	}

	@Test
	public void theRunMovesThroughTheStepsAndTellsTheModelWhereItIs() {
		LessonRun run = new LessonRun(Lesson.load("build-it"));
		assertEquals(0, run.getIndex());
		String context = run.context(Locale.ENGLISH);
		assertTrue(context, context.contains("step 1 of 6") && context.contains("Rain")
				&& context.contains("Check button"));
		for (int i = 0; i < 6; i++) {
			run.advance();
		}
		assertTrue(run.isFinished());
		assertEquals(null, run.current());
		run.advance();
		assertEquals(6, run.getIndex());
		assertTrue(run.context(Locale.ENGLISH).contains("finished"));
		assertTrue(run.check(workspace, Locale.ENGLISH).isEmpty());
	}

	/** Opens a network from the lessons folder in the session, as the window would. */
	private void openLessonNetwork(String resource) throws Exception {
		File file = File.createTempFile("lesson", "-" + resource);
		file.deleteOnExit();
		try (InputStream in = Lesson.class.getResourceAsStream(Lesson.FOLDER + resource)) {
			Files.copy(in, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
		}
		run("open_network", new JSONObject().put("path", file.getPath()).toString());
	}

	/**
	 * Replays a lesson: before each step's edits its checkpoint fails (unless it only asks the
	 * user to read), and after them it passes.
	 */
	private void replay(String id, String... edits) throws Exception {
		Lesson lesson = Lesson.load(id);
		assertEquals(id, lesson.getSteps().size(), edits.length);
		if (Lesson.START_EMPTY.equals(lesson.getStart())) {
			run("new_network", "{'name': 'Lesson'}");
		} else {
			openLessonNetwork(lesson.getStart());
		}
		LessonRun run = new LessonRun(lesson);
		for (int i = 0; i < edits.length; i++) {
			String where = id + " step " + (i + 1);
			if (!run.current().isReadOnly()) {
				assertFalse(where + " passed before its edits", run.check(workspace, Locale.ENGLISH).isEmpty());
			}
			for (String edit : edits[i].isEmpty() ? new String[0] : edits[i].split(" ; ")) {
				int space = edit.indexOf(' ');
				run(edit.substring(0, space), edit.substring(space + 1));
			}
			assertEquals(where, "[]", run.check(workspace, Locale.ENGLISH).toString());
			assertTrue(where, run.check(workspace, PT).isEmpty());
			run.advance();
		}
		assertTrue(run.isFinished());
	}

	@Test
	public void firstNetworkCanBeFinished() throws Exception {
		replay("first-network", "", "compile {}", "set_evidence {'evidence': {'X': 'yes'}}",
				"set_evidence {'evidence': {'D': 'yes'}}", "set_evidence {'evidence': {'A': 'yes'}}", "");
	}

	@Test
	public void buildItCanBeFinished() throws Exception {
		replay("build-it", "add_node {'name': 'Rain', 'states': ['yes', 'no']}",
				"add_node {'name': 'WetGrass', 'states': ['yes', 'no']}",
				"add_edge {'from': 'Rain', 'to': 'WetGrass'}",
				"set_cpt {'node': 'Rain', 'probabilities': [0.2, 0.8]} ; "
						+ "set_cpt {'node': 'WetGrass', 'rows': [{'given': {'Rain': 'yes'}, 'probabilities': [0.9, 0.1]}, "
						+ "{'given': {'Rain': 'no'}, 'probabilities': [0.1, 0.9]}]}",
				"compile {}", "set_evidence {'evidence': {'WetGrass': 'yes'}}");
	}

	@Test
	public void noisyOrCanBeFinished() throws Exception {
		replay("noisy-or",
				"add_node {'name': 'Cold', 'states': ['yes', 'no']} ; add_node {'name': 'Flu', 'states': ['yes', 'no']} ; "
						+ "add_node {'name': 'Malaria', 'states': ['yes', 'no']} ; "
						+ "add_node {'name': 'Fever', 'states': ['yes', 'no']}",
				"add_edge {'from': 'Cold', 'to': 'Fever'} ; add_edge {'from': 'Flu', 'to': 'Fever'} ; "
						+ "add_edge {'from': 'Malaria', 'to': 'Fever'}",
				"set_cpt_noisy_or {'node': 'Fever', 'state': 'yes', 'causes': ["
						+ "{'parent': 'Cold', 'state': 'yes', 'probability': 0.4}, "
						+ "{'parent': 'Flu', 'state': 'yes', 'probability': 0.8}, "
						+ "{'parent': 'Malaria', 'state': 'yes', 'probability': 0.9}]}",
				"set_cpt {'node': 'Cold', 'probabilities': [0.3, 0.7]} ; set_cpt {'node': 'Flu', 'probabilities': [0.1, 0.9]} ; "
						+ "set_cpt {'node': 'Malaria', 'probabilities': [0.01, 0.99]} ; compile {} ; "
						+ "set_evidence {'evidence': {'Fever': 'yes'}}");
	}

	@Test
	public void meetTheAssistantCanBeFinished() throws Exception {
		replay("meet-assistant", "compile {} ; set_evidence {'evidence': {'X': 'yes'}}", "", "",
				"add_node {'name': 'Fever', 'states': ['yes', 'no']} ; add_edge {'from': 'B', 'to': 'Fever'}");
	}

	@Test
	public void theWindowStateComesFromDescribeNetworkByDefault() {
		run("new_network", "{'name': 'W'}");
		run("add_node", "{'name': 'A', 'states': ['yes', 'no']}");
		assertFalse(workspace.windowState().getBoolean("compiled"));
		run("compile", "{}");
		run("set_evidence", "{'evidence': {'A': 'yes'}}");
		JSONObject state = workspace.windowState();
		assertTrue(state.getBoolean("compiled"));
		assertEquals("yes", state.getJSONObject("evidence").get("A"));
	}
}
