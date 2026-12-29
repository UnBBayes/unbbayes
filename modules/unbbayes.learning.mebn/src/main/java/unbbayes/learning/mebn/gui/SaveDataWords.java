package unbbayes.learning.mebn.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import org.json.JSONObject;

/** What <i>Also save the data</i> says (#4121), in the user's language, from what {@code mebn-learning save-data --facts} found. */
final class SaveDataWords extends PageWords {

	/** Of more tables than this, only the {@link #LARGEST} are named. */
	private static final int ALL = 4, LARGEST = 3;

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

	/** @return the lines below the one on how to open the file: what the user has to know about these rows */
	List<String> more(JSONObject facts, boolean askLeftOut) {
		List<String> lines = new ArrayList<String>();
		if (facts.getInt("rows") >= facts.getInt("slow_rows")) {
			lines.add(say("slow"));
		}
		JSONObject first = facts.optJSONObject("table_first"), other = facts.optJSONObject("other_names"), newer = facts.optJSONObject("need_newer");
		if (first != null) {
			lines.add(say("tableFirst", some(TablesCheck.strings(first.getJSONArray("tables")), false), first.getString("example")));
		}
		if (other != null) {
			int n = other.getInt("rows");
			lines.add(say(one("otherNames", n), number(n), other.getString("name"), other.getString("key")));
		}
		if (newer != null) {
			int n = newer.getInt("names");
			lines.add(say(one("needNewer", n), number(n), names(TablesCheck.strings(newer.getJSONArray("examples")))));
		}
		if (askLeftOut) {
			lines.add(say("askLeftOut"));
		}
		return lines;
	}

	/** @return why there are no facts, or no file */
	String failed(AskProgram.Reply reply) {
		return reply == AskProgram.Reply.NO_PROGRAM ? say("noProgram") : reply.error.contains("invalid choice: 'save-data'") ? say("oldProgram") : say("failed", reply.error);
	}
}
