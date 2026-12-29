package unbbayes.gui.plugins;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The plug-ins as in the pictures of docs/design/plugin-manager.md, with the texts of its tables in both languages. */
final class Drawn {

	private static final List<String> THEMES = Arrays.asList("Learn from data", "Kinds of models", "Ways to calculate", "Other tools");
	private static final List<String> THEME_NAMES = Arrays.asList("learn", "models", "calculate", "tools");
	private static final List<String> EXPERIMENTAL = Arrays.asList("unbbayes.datamining", "unbbayes.learning.mebn", "unbbayes.prs.mln", "unbbayes.prs.medg",
			"unbbayes.gui.mebn.prowl2rl", "unbbayes.prs.prm", "unbbayes.prs.prm2", "unbbayes.prs.sbn.plugin", "unbbayes.metaphor", "unbbayes.metaphor.afin",
			"unbbayes.model.umpst");

	private Drawn() {
	}

	/** @return for <code>Shelf.drawn</code> */
	static Map<String, String[]> read() throws IOException {
		Map<String, String[]> all = new TreeMap<String, String[]>();
		Pattern row = Pattern.compile("\\| `([^`]+)` \\| \\*\\*([^*]+)\\*\\* · (.+?) \\| \\*\\*([^*]+)\\*\\* · (.+?) \\|");
		String theme = null;
		for (String line : Files.readAllLines(Paths.get("docs/design/plugin-manager.md"), StandardCharsets.UTF_8)) {
			for (String each : THEMES) {
				theme = line.startsWith("**" + each + "** · ") ? THEME_NAMES.get(THEMES.indexOf(each)) : theme;
			}
			Matcher parts = row.matcher(line);
			if (theme != null && parts.matches()) {
				String id = parts.group(1).replace("…", "unbbayes.prs.bn.inference.extension.");
				String[] text = { theme, EXPERIMENTAL.contains(id) ? "experimental" : "supported", parts.group(2), parts.group(3), parts.group(4), parts.group(5) };
				if (id.equals("unbbayes.prs.mln")) {
					text = Arrays.copyOf(text, 8);
					text[6] = "Calculating also needs a server";
					text[7] = "Para calcular, também precisa de um servidor";
				}
				all.put(id, text);
			}
		}
		return all;
	}
}
