package unbbayes.learning.mebn.gui;

import java.util.concurrent.Callable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import org.json.JSONObject;

import unbbayes.gui.mebn.extension.MEBNWindowBuilder;

/** What <i>Also save the data</i> says (#4121), in the user's language, from what {@code mebn-learning save-data --facts} found. */
final class SaveDataWords extends PageWords {

	/** Of more tables than this, only the {@link #LARGEST} are named. */
	private static final int ALL = 4, LARGEST = 3;

	/** Whether <i>Open in the MEBN editor</i> opens the editor of MEBN 2.0. A test has its own. */
	static Callable<Boolean> newEditor = new Callable<Boolean>() {
		public Boolean call() {
			return newEditorChosen();
		}
	};

	SaveDataWords(ResourceBundle words, Locale locale) {
		super(words, locale, "review.save.data.");
	}

	static boolean isTooLarge(JSONObject facts) {
		return facts.getInt("rows") > facts.getInt("max_rows");
	}

	/** @return why the data can't be saved, and what to do instead */
	String tooLarge(JSONObject facts) {
		return say("tooLarge", number(facts.getInt("rows")), number(facts.getInt("max_rows")));
	}

	/** @param all whether every table is named, however many there are */
	String gets(JSONObject facts, String file, boolean all) {
		List<JSONObject> tables = TablesCheck.objects(facts.getJSONArray("tables"));
		List<String> named = new ArrayList<String>();
		boolean some = !all && tables.size() > ALL;
		if (some) {
			Collections.sort(tables, new Comparator<JSONObject>() {
				public int compare(JSONObject a, JSONObject b) {
					return Integer.compare(b.getInt("rows"), a.getInt("rows"));
				}
			});
		}
		int others = 0;
		for (int i = 0; i < tables.size(); i++) {
			JSONObject t = tables.get(i);
			if (some && i >= LARGEST) {
				others += t.getInt("rows");
			} else {
				named.add(say("of", number(t.getInt("rows")), t.getString("table")));
			}
		}
		if (some) {
			named.add(say("others", number(others), number(tables.size() - LARGEST)));
		}
		return say("gets", file, count("rows", facts.getInt("rows")), names(named), count("columns", facts.getInt("columns")));
	}

	String open(JSONObject facts) {
		String open = say(opensInNewEditor() ? "openNew" : "open");
		return facts.getBoolean("needs_newer") ? join(open, say("needsNewer")) : open;
	}

	private static boolean opensInNewEditor() {
		try {
			return newEditor.call();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/** By reflection: the released core that the bridge jar is built on (4.53) has no {@code EditorChoice} yet. */
	static boolean newEditorChosen() {
		try {
			return Class.forName("unbbayes.gui.mebn.EditorChoice", true, MEBNWindowBuilder.class.getClassLoader())
					.getMethod("chosen").invoke(null) != null;
		} catch (ReflectiveOperationException e) {
			return false; // a MEBN plug-in with one editor
		}
	}

	/** @return the lines below the one on how to open the file: what the user has to know about these rows */
	List<String> more(JSONObject facts, boolean askLeftOut) {
		List<String> lines = new ArrayList<String>();
		if (facts.getInt("rows") >= facts.getInt("slow_rows")) {
			lines.add(say("slow"));
		}
		String names = names(facts);
		if (!names.isEmpty()) {
			lines.add(names);
		}
		if (askLeftOut) {
			lines.add(say("askLeftOut"));
		}
		return lines;
	}

	/** @return what happens to the names of the rows, or nothing when all stay as they are */
	private String names(JSONObject facts) {
		List<String> said = new ArrayList<String>();
		for (JSONObject first : TablesCheck.objects(facts.getJSONArray("table_first"))) {
			said.add(say("first." + first.getString("why"), some(TablesCheck.strings(first.getJSONArray("tables")), false), first.getString("example")));
		}
		JSONObject numbered = facts.optJSONObject("numbered");
		if (numbered != null) {
			int n = numbered.getInt("rows");
			said.add(say(one(said.isEmpty() ? "numbered" : "numbered.also", n), number(n), numbered.getString("example")));
		}
		if (facts.getInt("signs") > 0) {
			said.add(count("signs", facts.getInt("signs")));
		}
		return join(said.toArray(new String[0]));
	}

	/** @return why there are no facts, or no file */
	String failed(AskProgram.Reply reply) {
		return reply == AskProgram.Reply.NO_PROGRAM ? say("noProgram") : reply.error.contains("invalid choice: 'save-data'") ? say("oldProgram") : say("failed", reply.error);
	}
}
