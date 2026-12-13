package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.undo.UndoManager;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Every action name that a hint, a tool description or the assistant's prompt tells a model to
 * call must be a registered action (issue #811). A model follows these texts literally, so a
 * hint naming {@code remove_arc} when the action is {@code remove_edge} turns a recoverable
 * error into an "unknown action" one.
 * <p>
 * Hints are built in code and only some are reachable from a test, so this reads the string
 * literals of the action layer's and the assistant's sources as well as the registry's tool
 * definitions.
 */
public class ActionNamesInTextTest {

	/** snake_case words, e.g. {@code remove_edge} or {@code new_name}. */
	private static final Pattern SNAKE = Pattern.compile("\\b[a-z]+(?:_[a-z]+)+\\b");
	/** A Java string literal, without escapes spanning quotes. */
	private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\\\n]|\\\\.)*)\"");

	/** The folders whose string literals are hints, descriptions or prompts. */
	private static final String[] SOURCES = { "src/main/java/unbbayes/actions",
			"src/main/java/unbbayes/assistant" };

	/**
	 * Words that look like actions but are arguments of the assistant's own tools, which are not
	 * in the registry: {@code show_in_window}'s {@code clear_all}.
	 */
	private static final Set<String> ASSISTANT_ARGUMENTS = new HashSet<String>(Arrays.asList("clear_all"));

	/**
	 * The assistant's own tools, which are not in the registry but are real names for the model:
	 * {@code show_in_window}, {@code search_docs} and the desktop's {@code new_network_window} (#1274).
	 */
	private static final Set<String> ASSISTANT_TOOLS = new HashSet<String>(Arrays.asList(
			unbbayes.assistant.Workspace.SHOW, unbbayes.assistant.Assistant.SEARCH_DOCS,
			unbbayes.assistant.Assistant.NEW_WINDOW));

	private final ActionRegistry registry = ActionRegistry.standard();

	/** The tool descriptions, and the descriptions of every argument, name only real actions. */
	@Test
	public void toolDescriptionsNameRegisteredActions() {
		JSONArray tools = registry.toolDefinitions();
		List<String> problems = new ArrayList<String>();
		for (int i = 0; i < tools.length(); i++) {
			JSONObject tool = tools.getJSONObject(i);
			StringBuilder text = new StringBuilder(tool.getString("description"));
			collectDescriptions(tool.getJSONObject("inputSchema"), text);
			for (String unknown : unknownActionNames(text.toString())) {
				problems.add(tool.getString("name") + " mentions " + unknown);
			}
		}
		assertTrue(problems.toString(), problems.isEmpty());
	}

	/** The string literals of the action layer and the assistant name only real actions. */
	@Test
	public void sourceTextNamesRegisteredActions() throws IOException {
		List<String> problems = new ArrayList<String>();
		int files = 0;
		for (String folder : SOURCES) {
			File dir = new File(folder);
			assertTrue("run the tests from the core module's folder: " + dir.getAbsolutePath(), dir.isDirectory());
			for (File file : javaFiles(dir)) {
				files++;
				String source = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
				Matcher literal = LITERAL.matcher(source);
				while (literal.find()) {
					for (String unknown : unknownActionNames(literal.group(1))) {
						problems.add(file.getName() + " mentions " + unknown);
					}
				}
			}
		}
		assertTrue("no sources read", files > 10);
		assertTrue(problems.toString(), problems.isEmpty());
	}

	/** The check itself sees the mistake of #811. */
	@Test
	public void detectsAMadeUpActionName() {
		assertEquals(new TreeSet<String>(Arrays.asList("remove_arc")),
				unknownActionNames("Remove one of the arcs of the cycle with remove_arc."));
		assertTrue(unknownActionNames("Remove one of the arcs of the cycle with remove_edge.").isEmpty());
		// argument names and error codes are not action names
		assertTrue(unknownActionNames("pass new_name; clear_all; compile_failed").isEmpty());
	}

	/**
	 * The hint a cyclic network gets on compile (only a file can hold a cycle, since
	 * {@code add_edge} refuses one) names the action that removes an arc.
	 */
	@Test
	public void cycleHintNamesRemoveEdge() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("Cycle");
		ProbabilisticNode a = node(net, "A");
		ProbabilisticNode b = node(net, "B");
		net.addEdge(new Edge(a, b));
		net.addEdge(new Edge(b, a));
		NetworkSession session = new NetworkSession(net, new UndoManager(), null);
		ActionResult result = registry.run(session, "compile", null);
		assertFalse(result.isOk());
		assertEquals(ActionException.COMPILE_FAILED, result.getError().getCode());
		String hint = result.getError().getHint();
		assertTrue(hint, hint.contains("remove_edge"));
		assertTrue(hint, unknownActionNames(hint).isEmpty());
	}

	// ------------------------------------------------------------------------------------

	/**
	 * The snake_case words in {@code text} that look like an action's name but are not one. A
	 * word looks like one when its first part is the first part of a registered action (add,
	 * remove, set, ...) and it is neither an argument name ({@code new_name}, {@code clear_all})
	 * nor an error code ({@code compile_failed}).
	 */
	private Set<String> unknownActionNames(String text) {
		Set<String> verbs = new HashSet<String>();
		Set<String> names = new HashSet<String>(ASSISTANT_TOOLS);
		Set<String> arguments = new HashSet<String>(ASSISTANT_ARGUMENTS);
		arguments.addAll(errorCodes());
		JSONArray tools = registry.toolDefinitions();
		for (int i = 0; i < tools.length(); i++) {
			String name = tools.getJSONObject(i).getString("name");
			names.add(name);
			verbs.add(name.split("_")[0]);
			collectPropertyNames(tools.getJSONObject(i).getJSONObject("inputSchema"), arguments);
		}
		Set<String> ret = new TreeSet<String>();
		Matcher word = SNAKE.matcher(text);
		while (word.find()) {
			String candidate = word.group();
			if (verbs.contains(candidate.split("_")[0]) && !names.contains(candidate)
					&& !arguments.contains(candidate)) {
				ret.add(candidate);
			}
		}
		return ret;
	}

	/** The values of {@link ActionException}'s public String constants: the error codes. */
	private static Set<String> errorCodes() {
		Set<String> ret = new HashSet<String>();
		for (Field field : ActionException.class.getFields()) {
			if (Modifier.isStatic(field.getModifiers()) && field.getType() == String.class) {
				try {
					ret.add((String) field.get(null));
				} catch (IllegalAccessException e) {
					throw new AssertionError(e);
				}
			}
		}
		return ret;
	}

	/** Appends every "description" in a JSON schema. */
	private static void collectDescriptions(Object schema, StringBuilder into) {
		if (schema instanceof JSONObject) {
			JSONObject object = (JSONObject) schema;
			for (Iterator<String> keys = object.keys(); keys.hasNext();) {
				String key = keys.next();
				Object value = object.get(key);
				if ("description".equals(key) && value instanceof String) {
					into.append(' ').append(value);
				} else {
					collectDescriptions(value, into);
				}
			}
		} else if (schema instanceof JSONArray) {
			JSONArray array = (JSONArray) schema;
			for (int i = 0; i < array.length(); i++) {
				collectDescriptions(array.get(i), into);
			}
		}
	}

	/** Adds every property name declared anywhere in a JSON schema. */
	private static void collectPropertyNames(Object schema, Set<String> into) {
		if (schema instanceof JSONObject) {
			JSONObject object = (JSONObject) schema;
			JSONObject properties = object.optJSONObject("properties");
			if (properties != null) {
				into.addAll(properties.keySet());
			}
			for (String key : object.keySet()) {
				collectPropertyNames(object.get(key), into);
			}
		} else if (schema instanceof JSONArray) {
			JSONArray array = (JSONArray) schema;
			for (int i = 0; i < array.length(); i++) {
				collectPropertyNames(array.get(i), into);
			}
		}
	}

	private static List<File> javaFiles(File dir) {
		List<File> ret = new ArrayList<File>();
		File[] children = dir.listFiles();
		if (children == null) {
			fail("cannot list " + dir);
		}
		for (File child : children) {
			if (child.isDirectory()) {
				ret.addAll(javaFiles(child));
			} else if (child.getName().endsWith(".java")) {
				ret.add(child);
			}
		}
		return ret;
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}
}
