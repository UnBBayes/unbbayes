package unbbayes.learning.mebn.sample;

import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Model;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;

/**
 * Queries an MTheory on one sampled world only, headless (#2567, the learn-back demonstration; #2886, {@code mebn-learning compare}):
 *
 * <pre>
 * java -cp ... unbbayes.learning.mebn.sample.QueryWorld MTHEORY.ubf CALL.json [--max-cells N] [--timeout-ms N]
 * </pre>
 *
 * <p>{@code CALL.json} is the input of {@link unbbayes.prs.mebn.ssbn.HeadlessMebnCli}: {@code entities}, {@code findings} and
 * {@code queries}; the two options are its limits on the query. The output is {@link HeadlessMebn.Result#toJson()} on standard output, or
 * {@code {"error":{"code":..,"message":..}}} with exit code 2 (a bad command line: exit code 1).</p>
 *
 * <p>With {@code "checked": true} in the call (#3015, {@code compare}), every answer also has {@code doubleMarginals}, the posterior summed out in logarithms, and a
 * question for which that pass can't run is an error with the reason, never an answer. HeadlessMebn itself checks only questions with
 * findings, and only from MEBN 1.23.1 on (#2926); an older MEBN is refused, because its pass in doubles can lose a state without a sign.</p>
 *
 * <p>If MEBN left links that nobody knows out of its search (#4183), the answer can be wrong. The result then has {@code leftOut}, the text of
 * that warning, apart from the warnings that come with right answers (#4178).</p>
 *
 * <p>The one difference from {@code HeadlessMebnCli}: before the query, the MTheory's own entity instances and findings are removed,
 * as {@link Grounder} removes them before it grounds a population ({@code Grounder.emptyWorld}). A model file may carry instances of
 * its own (FraudInPublicProcurement-v04 stores a {@code procurement1}); the sampler never sees them, so a query that answers for a
 * sampled world must not see them either. Without this, that stray procurement leaves a context node unknown and the SSBN fails.
 * A knowledge base ({@code .plm}) beside the MTheory is not read, for the same reason (#2886).</p>
 */
public final class QueryWorld {

	private QueryWorld() {
	}

	/** Runs the command line and exits with its code. */
	public static void main(String[] args) {
		System.exit(run(args, System.out, System.err));
	}

	/**
	 * Runs the command line without exiting (for tests).
	 *
	 * @return 0 on success, 1 on a bad command line, 2 when the call fails (the error is written as JSON to {@code out})
	 */
	static int run(String[] args, PrintStream out, PrintStream err) {
		HeadlessMebn.Options options = new HeadlessMebn.Options();
		try {
			if (args.length < 2) {
				throw new IllegalArgumentException("MTHEORY.ubf and CALL.json are required");
			}
			for (int i = 2; i < args.length; i += 2) {
				if (i + 1 >= args.length) {
					throw new IllegalArgumentException("no value for " + args[i]);
				} else if ("--max-cells".equals(args[i])) {
					options.maxCells(Long.parseLong(args[i + 1]));
				} else if ("--timeout-ms".equals(args[i])) {
					options.timeoutMillis(Long.parseLong(args[i + 1]));
				} else {
					throw new IllegalArgumentException("unknown option " + args[i]);
				}
			}
		} catch (IllegalArgumentException e) { // a missing or bad number too
			err.println("QueryWorld: " + e.getMessage());
			err.println("usage: QueryWorld MTHEORY.ubf CALL.json [--max-cells N] [--timeout-ms N]");
			return 1;
		}
		try {
			JSONObject call;
			try {
				call = new JSONObject(new String(Files.readAllBytes(new File(args[1]).toPath()), StandardCharsets.UTF_8));
			} catch (Exception e) {
				throw new IllegalArgumentException("Cannot read " + args[1] + " as JSON: " + e.getMessage(), e);
			}
			boolean checked = call.optBoolean("checked");
			if (checked && !checksInLogarithms()) {
				out.println(error("NOT_CHECKED", "no answer: this MEBN plug-in can't check an answer in logarithms, so a wrong one could look right. "
						+ "Use MEBN 1.23.1 or later (run 'mebn-learning setup-java' again)"));
				return 2;
			}
			options.doublePosterior(checked);
			Model model = load(new File(args[0]));
			HeadlessMebn.Result answered = HeadlessMebn.query(model, entities(call), findings(call), questions(call), options);
			String result = answered.toJson();
			String why = checked ? unchecked(new JSONObject(result)) : null;
			if (why != null) {
				out.println(error("NOT_CHECKED", why));
				return 2;
			}
			String leftOut = leftOut(answered.getWarnings());
			out.println(leftOut == null ? result : new JSONObject(result).put("leftOut", leftOut));
			return 0;
		} catch (HeadlessMebn.HeadlessMebnException e) {
			out.println(error(e.getCode().name(), e.getMessage()));
			return 2;
		} catch (RuntimeException e) { // a call that is not of the documented shape
			out.println(error("BAD_INPUT", String.valueOf(e.getMessage())));
			return 2;
		}
	}

	/** The warning that links were left out, or null. The result has only the warnings' texts, so it is found by the sentence that only this one ends with. */
	static String leftOut(List<String> warnings) {
		String canBeWrong = unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName()).getString("linkLeftOutAdvice");
		java.util.Set<String> each = new java.util.LinkedHashSet<String>(); // one for each kind of link
		for (String warning : warnings) {
			if (warning.contains(canBeWrong)) {
				each.add(warning.replaceAll("\\s+", " ").trim());
			}
		}
		return each.isEmpty() ? null : String.join(" ", each);
	}

	/** Whether the MEBN plug-in's double-precision pass works in logarithms: the class came with #2926. */
	private static boolean checksInLogarithms() {
		try {
			Class.forName("unbbayes.prs.mebn.ssbn.LogPosterior", false, HeadlessMebn.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException e) {
			return false;
		}
	}

	/** Why an answer has no posterior from the pass in logarithms, or null when each has one. */
	static String unchecked(JSONObject result) {
		JSONArray answers = result.getJSONArray("answers");
		for (int i = 0; i < answers.length(); i++) {
			JSONObject a = answers.getJSONObject(i);
			JSONArray exact = a.optJSONArray("doubleMarginals");
			if (exact == null) {
				return "no safe answer for " + a.getString("node") + a.getJSONArray("arguments") + ": the check in logarithms could not run: "
						+ a.optString("doubleError", "no reason given");
			}
		}
		return null;
	}

	/** Loads an MTheory and removes the entity instances and findings its file carries, as the sampler does. */
	static Model load(File ubf) throws HeadlessMebn.HeadlessMebnException {
		Model model = HeadlessMebn.load(ubf);
		Grounder.emptyWorld(model.getMebn());
		return model;
	}

	private static JSONObject error(String code, String message) {
		return new JSONObject().put("error", new JSONObject().put("code", code).put("message", message));
	}

	/** {@code entities}: type name to entity names; types sorted, as {@code HeadlessMebnCli} sorts them. */
	static Map<String, List<String>> entities(JSONObject call) {
		Map<String, List<String>> map = new LinkedHashMap<String, List<String>>();
		JSONObject e = call.optJSONObject("entities");
		if (e != null) {
			List<String> types = new ArrayList<String>(e.keySet());
			Collections.sort(types);
			for (String type : types) {
				map.put(type, strings(e.getJSONArray(type)));
			}
		}
		return map;
	}

	static List<Finding> findings(JSONObject call) {
		List<Finding> list = new ArrayList<Finding>();
		JSONArray a = call.optJSONArray("findings");
		for (int i = 0; a != null && i < a.length(); i++) {
			JSONObject f = a.getJSONObject(i);
			List<String> args = strings(f.optJSONArray("arguments"));
			list.add(new Finding(f.getString("node"), args.toArray(new String[args.size()]), f.getString("state")));
		}
		return list;
	}

	static List<Question> questions(JSONObject call) {
		JSONArray a = call.optJSONArray("queries");
		if (a == null) {
			throw new IllegalArgumentException("The input has no \"queries\"");
		}
		List<Question> list = new ArrayList<Question>();
		for (int i = 0; i < a.length(); i++) {
			JSONObject q = a.getJSONObject(i);
			List<String> args = strings(q.optJSONArray("arguments"));
			list.add(new Question(q.getString("node"), args.toArray(new String[args.size()])));
		}
		return list;
	}

	private static List<String> strings(JSONArray a) {
		List<String> list = new ArrayList<String>();
		for (int i = 0; a != null && i < a.length(); i++) {
			list.add(a.getString(i));
		}
		return list;
	}
}
