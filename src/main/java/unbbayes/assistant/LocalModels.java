package unbbayes.assistant;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Which local (Ollama) model the setup screen picks when several are installed (issue #711).
 * The order comes from the assistant's evaluations on this project's tasks: answers (the 24
 * graded tasks of #665) and hands-on work in the window (walkthroughs and building, #711). It
 * favours models that are free, run without limits on the user's computer, answer in seconds
 * and use the window step by step. The user can pick any model in the setup screen.
 */
public final class LocalModels {

	/**
	 * Best first. Names as Ollama lists them; a tag-less entry matches any tag of that model.
	 * Hands-on scores are from the evaluation's show and build tasks, 3 runs of 6 (#719,
	 * 6 December 2026, Apple-silicon Mac).
	 * <ul>
	 * <li>nemotron-3.5-lightning:30b: hands-on 15-16 of 18, the best builder; 23-24 of 24
	 * answers; about 16-28 s a task. Picked first when installed: a user who has it has the
	 * memory for it.</li>
	 * <li>qwen3.5:9b: hands-on 14 of 18; 23-24 of 24 answers; about 11-15 s a task. Smaller, so
	 * it is the one the setup screen suggests installing ({@link #SUGGESTED}).</li>
	 * <li>gpt-oss:20b: hands-on 11 of 18; Ollama failed to parse some of its table calls.</li>
	 * <li>gemma4:12b: 23-24 of 24 answers but hands-on 7 of 18, with 6 two-minute timeouts.</li>
	 * <li>qwen3:8b: an older default, much weaker (19 of 24 answers).</li>
	 * </ul>
	 */
	public static final List<String> PREFERRED = Collections.unmodifiableList(Arrays.asList(
			"nemotron-3.5-lightning:30b", "qwen3.5:9b", "gpt-oss:20b", "gemma4:12b", "qwen3:8b"));

	/**
	 * Never picked, not even when nothing else is installed (#3470); the user can still type them. llama3.2 (3B)
	 * built the tutorial's network in none of its runs: it isn't shown the tools again after a tool's result, and
	 * sometimes said that the network was there when it wasn't.
	 */
	static final List<String> TOO_WEAK = Collections.singletonList("llama3.2");

	/**
	 * The model the setup screen suggests installing when Ollama has none: the best hands-on
	 * model among the small ones (about 7 GB to download), not the overall best. Its memory grows with
	 * use: 8 GB after one request, 27-29 GB after ten builds, on a 128 GB Mac (#3154).
	 */
	public static final String SUGGESTED = "qwen3.5:9b";

	private LocalModels() {
	}

	/**
	 * The installed model to pick: the first of {@link #PREFERRED} that is installed, else the
	 * first installed one that isn't {@link #TOO_WEAK}, else null.
	 *
	 * @param installed the models Ollama reports, e.g. {@code ["llama3.2:latest", "gemma4:12b"]}; may be null
	 */
	public static String pick(List<String> installed) {
		if (installed == null || installed.isEmpty()) {
			return null;
		}
		for (String wanted : PREFERRED) {
			for (String name : installed) {
				if (matches(wanted, name)) {
					return name;
				}
			}
		}
		for (String name : installed) {
			boolean weak = false;
			for (String each : TOO_WEAK) {
				weak |= matches(each, name);
			}
			if (!weak) {
				return name;
			}
		}
		return null;
	}

	/** True if {@code name} is {@code wanted}, ignoring case and a ":latest" tag. */
	static boolean matches(String wanted, String name) {
		String w = wanted.toLowerCase(Locale.ROOT);
		String n = name.toLowerCase(Locale.ROOT);
		if (n.endsWith(":latest")) {
			n = n.substring(0, n.length() - ":latest".length());
		}
		return n.equals(w) || (!w.contains(":") && n.startsWith(w + ":"));
	}
}
