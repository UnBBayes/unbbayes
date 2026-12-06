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
	 * <ul>
	 * <li>qwen3.5:9b: 23-24 of 24 answers; hands-on, it showed evidence in the window in 8 of 9
	 * walkthroughs and built and then showed a network in 2 of 3 runs, in 3-27 s (5 December 2026).</li>
	 * <li>gemma4:12b: 23-24 of 24 and the fastest (2 s), but it built networks without tables
	 * and twice gave no answer within two minutes after showing no evidence.</li>
	 * <li>nemotron-3.5-lightning:30b: 24 of 24, but one edit per reply and it answered from a
	 * hidden query instead of showing.</li>
	 * <li>gpt-oss:20b: 21-23 of 24; built without tables and quoted unsourced numbers.</li>
	 * <li>qwen3:8b, llama3.2: older defaults, much weaker (19 and 8 of 24).</li>
	 * </ul>
	 */
	public static final List<String> PREFERRED = Collections.unmodifiableList(Arrays.asList("qwen3.5:9b", "gemma4:12b",
			"nemotron-3.5-lightning:30b", "gpt-oss:20b", "qwen3:8b", "llama3.2"));

	/** The model the setup screen suggests installing when Ollama has none. */
	public static final String SUGGESTED = "qwen3.5:9b";

	private LocalModels() {
	}

	/**
	 * The installed model to pick: the first of {@link #PREFERRED} that is installed, else the
	 * first installed one, else null.
	 *
	 * @param installed the models Ollama reports, e.g. {@code ["llama3.2:latest", "gemma4:12b"]}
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
		return installed.get(0);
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
