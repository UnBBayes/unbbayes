package unbbayes.assistant;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionResult;

/**
 * A lesson in progress (issue #914): which step the user is on, and the checkpoint that decides
 * whether it is done. Checkpoints read the network and the window through the {@link Workspace},
 * so the model never decides whether a step passed.
 * <p>
 * Check types ({@code check.type}):
 * <ul>
 * <li>{@code none}: nothing to check (read, try, ask); the step is done when the user goes on.</li>
 * <li>{@code nodes}: {@code "nodes": {"Rain": ["yes", "no"], "Wet": null}}: each node exists,
 * with exactly these states when they are given (names and states ignore case).</li>
 * <li>{@code edges}: {@code "edges": [["Rain", "Wet"]]}: each arrow exists.</li>
 * <li>{@code tables}: {@code "nodes": ["Rain", "Wet"]}: each table has been filled in (it isn't
 * a new node's default table any more).</li>
 * <li>{@code compiled}: the window is compiled.</li>
 * <li>{@code evidence}: {@code "evidence": {"X": "yes"}}: the window shows at least these
 * findings.</li>
 * <li>{@code all}: {@code "checks": [...]}: every one of them.</li>
 * </ul>
 */
public final class LessonRun {

	private final Lesson lesson;
	private int index;

	/** Starts {@code lesson} at its first step. */
	public LessonRun(Lesson lesson) {
		this.lesson = lesson;
	}

	public Lesson getLesson() {
		return lesson;
	}

	/** The step the user is on, counted from 0. */
	public int getIndex() {
		return index;
	}

	/** The step the user is on, or null when the lesson is finished. */
	public Lesson.Step current() {
		return isFinished() ? null : lesson.getSteps().get(index);
	}

	public boolean isFinished() {
		return index >= lesson.getSteps().size();
	}

	/** Goes to the next step. */
	public void advance() {
		if (!isFinished()) {
			index++;
		}
	}

	/**
	 * Checks the current step against the network and the window.
	 *
	 * @return what is still missing, in the locale's language; empty when the step is done
	 */
	public List<String> check(Workspace workspace, Locale locale) {
		Lesson.Step step = current();
		if (step == null) {
			return new ArrayList<String>();
		}
		ActionResult described = workspace.read("describe_network", new JSONObject());
		JSONObject network = described.isOk() ? described.getData() : new JSONObject();
		return missing(step.getCheck(), network, workspace.windowState(), locale);
	}

	/**
	 * What a checkpoint finds missing.
	 *
	 * @param check   the checkpoint (see the class comment)
	 * @param network describe_network's data: nodes (name, states), edges, defaultTables
	 * @param window  {@link Workspace#windowState()}: compiled, evidence
	 * @return what is missing, one sentence each; empty when the checkpoint passes
	 */
	static List<String> missing(JSONObject check, JSONObject network, JSONObject window, Locale locale) {
		boolean pt = locale != null && "pt".equals(locale.getLanguage());
		List<String> ret = new ArrayList<String>();
		String type = check.optString("type", "none");
		if ("all".equals(type)) {
			JSONArray checks = check.getJSONArray("checks");
			for (int i = 0; i < checks.length(); i++) {
				ret.addAll(missing(checks.getJSONObject(i), network, window, locale));
			}
		} else if ("nodes".equals(type)) {
			JSONObject nodes = check.getJSONObject("nodes");
			for (String name : nodes.keySet()) {
				JSONObject node = node(network, name);
				if (node == null) {
					ret.add(pt ? "Falta o nó " + name + "." : "There is no node " + name + " yet.");
				} else if (nodes.optJSONArray(name) != null
						&& !sameStates(nodes.getJSONArray(name), node.optJSONArray("states"))) {
					ret.add(pt ? name + " deveria ter os estados " + join(nodes.getJSONArray(name)) + "."
							: name + " should have the states " + join(nodes.getJSONArray(name)) + ".");
				}
			}
		} else if ("edges".equals(type)) {
			JSONArray edges = check.getJSONArray("edges");
			for (int i = 0; i < edges.length(); i++) {
				String from = edges.getJSONArray(i).getString(0);
				String to = edges.getJSONArray(i).getString(1);
				if (!hasEdge(network, from, to)) {
					ret.add(pt ? "Falta a seta de " + from + " para " + to + "."
							: "There is no arrow from " + from + " to " + to + " yet.");
				}
			}
		} else if ("tables".equals(type)) {
			JSONArray names = check.getJSONArray("nodes");
			for (int i = 0; i < names.length(); i++) {
				String name = names.getString(i);
				JSONObject node = node(network, name);
				if (node == null) {
					ret.add(pt ? "Falta o nó " + name + "." : "There is no node " + name + " yet.");
				} else if (node.optBoolean("defaultTable") || contains(network.optJSONArray("defaultTables"), node.getString("name"))) {
					ret.add(pt ? "A tabela de " + name + " ainda não foi preenchida."
							: "The table of " + name + " isn't filled in yet.");
				}
			}
		} else if ("compiled".equals(type)) {
			if (!window.optBoolean("compiled")) {
				ret.add(pt ? "A rede ainda não foi compilada." : "The network isn't compiled yet.");
			}
		} else if ("evidence".equals(type)) {
			JSONObject wanted = check.getJSONObject("evidence");
			JSONObject shown = window.optJSONObject("evidence");
			for (String name : wanted.keySet()) {
				String state = wanted.getString(name);
				Object finding = shown == null ? null : findCaseless(shown, name);
				if (finding == null || !String.valueOf(finding).equalsIgnoreCase(state)) {
					ret.add(pt ? "Falta a evidência " + name + " = " + state + " na janela."
							: "The window doesn't show the finding " + name + " = " + state + " yet.");
				}
			}
		} else if (!"none".equals(type)) {
			ret.add((pt ? "Tipo de verificação desconhecido: " : "Unknown check type: ") + type);
		}
		return ret;
	}

	/**
	 * What the model is told about the lesson, added to its instructions while the lesson runs:
	 * the lesson, the step, and that the lesson bar, not the model, decides when a step is done.
	 */
	public String context(Locale locale) {
		Lesson.Step step = current();
		StringBuilder ret = new StringBuilder("A lesson is in progress: \"").append(lesson.getTitle(Locale.ENGLISH))
				.append("\" (from the tutorial ").append(lesson.getTutorial(Locale.ENGLISH)).append("). ");
		if (step == null) {
			return ret.append("The user has finished it. Congratulate them briefly if they ask.").toString();
		}
		return ret.append("The user is on step ").append(index + 1).append(" of ").append(lesson.getSteps().size())
				.append(": ").append(step.getDo(Locale.ENGLISH).replace('\n', ' '))
				.append(" Help with this step: explain why it matters, answer questions, and give a hint before "
						+ "doing it for them. Do it with the tools only if they ask you to. Don't say a step is "
						+ "done or move on to the next one: the Check button in the lesson bar decides that.")
				.toString();
	}

	private static JSONObject node(JSONObject network, String name) {
		JSONArray nodes = network.optJSONArray("nodes");
		for (int i = 0; nodes != null && i < nodes.length(); i++) {
			if (nodes.getJSONObject(i).optString("name").equalsIgnoreCase(name)) {
				return nodes.getJSONObject(i);
			}
		}
		return null;
	}

	private static boolean hasEdge(JSONObject network, String from, String to) {
		JSONArray edges = network.optJSONArray("edges");
		for (int i = 0; edges != null && i < edges.length(); i++) {
			JSONObject edge = edges.getJSONObject(i);
			if (edge.optString("from").equalsIgnoreCase(from) && edge.optString("to").equalsIgnoreCase(to)) {
				return true;
			}
		}
		return false;
	}

	private static boolean sameStates(JSONArray wanted, JSONArray actual) {
		if (actual == null || wanted.length() != actual.length()) {
			return false;
		}
		for (int i = 0; i < wanted.length(); i++) {
			if (!contains(actual, wanted.getString(i))) {
				return false;
			}
		}
		return true;
	}

	private static boolean contains(JSONArray array, String value) {
		for (int i = 0; array != null && i < array.length(); i++) {
			if (array.optString(i).equalsIgnoreCase(value)) {
				return true;
			}
		}
		return false;
	}

	private static Object findCaseless(JSONObject object, String key) {
		for (String k : object.keySet()) {
			if (k.equalsIgnoreCase(key)) {
				return object.get(k);
			}
		}
		return null;
	}

	private static String join(JSONArray array) {
		List<String> ret = new ArrayList<String>();
		for (int i = 0; i < array.length(); i++) {
			ret.add(array.getString(i));
		}
		return String.join(", ", ret);
	}
}
