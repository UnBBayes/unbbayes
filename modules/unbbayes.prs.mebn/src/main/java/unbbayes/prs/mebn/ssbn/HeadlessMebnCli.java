package unbbayes.prs.mebn.ssbn;

import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.mebn.ssbn.HeadlessMebn.ErrorCode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Model;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.util.Debug;

/**
 * Command line for {@link HeadlessMebn} (#358): one call, JSON in a file, JSON out on standard output.
 *
 * <pre>
 * java -cp &lt;core and MEBN jars&gt; unbbayes.prs.mebn.ssbn.HeadlessMebnCli --model model.ubf [--kb facts.plm] --input call.json
 *      [--no-prune] [--max-cells N] [--timeout-ms N] [--double]
 * </pre>
 *
 * <p>The input file:</p>
 * <pre>
 * {"entities": {"Tender": ["K1", "K2"]},
 *  "findings": [{"node": "InLot", "arguments": ["K1", "L1"], "state": "true"}],
 *  "queries":  [{"node": "Collusion", "arguments": ["L1"]}]}
 * </pre>
 *
 * <p>{@code entities} and {@code findings} may be left out; names are used exactly as written. The entities
 * of an ordered type, such as time steps, have the order of the list, after those the model has (#3550). The output is
 * {@link HeadlessMebn.Result#toJson()}, exit code 0; on an error it is {@code {"error":{"code":..,"message":..}}} with exit
 * code 2 (bad command line: exit code 1, usage on standard error).</p>
 */
public final class HeadlessMebnCli {

	private HeadlessMebnCli() {
	}

	/** Runs the command line and exits with its code. */
	public static void main(String[] args) {
		System.exit(run(args, System.out, System.err));
	}

	/**
	 * Runs the command line without exiting (for tests and embedding).
	 *
	 * @return 0 on success, 1 on a bad command line, 2 when the call fails (the error is written as JSON to {@code out})
	 */
	static int run(String[] args, PrintStream out, PrintStream err) {
		Debug.setDebug(false);
		File model = null, kb = null, input = null;
		Options options = new Options();
		try {
			for (int i = 0; i < args.length; i++) {
				String a = args[i];
				if ("--model".equals(a)) {
					model = new File(args[++i]);
				} else if ("--kb".equals(a)) {
					kb = new File(args[++i]);
				} else if ("--input".equals(a)) {
					input = new File(args[++i]);
				} else if ("--no-prune".equals(a)) {
					options.prune(false);
				} else if ("--max-cells".equals(a)) {
					options.maxCells(Long.parseLong(args[++i]));
				} else if ("--timeout-ms".equals(a)) {
					options.timeoutMillis(Long.parseLong(args[++i]));
				} else if ("--double".equals(a)) {
					options.doublePosterior(true);
				} else {
					throw new IllegalArgumentException("unknown option " + a);
				}
			}
			if (model == null || input == null) {
				throw new IllegalArgumentException("--model and --input are required");
			}
		} catch (RuntimeException e) { // a missing value (index out of range), a bad number, an unknown option
			err.println("HeadlessMebnCli: " + e.getMessage());
			err.println("usage: --model model.ubf [--kb facts.plm] --input call.json [--no-prune] [--max-cells N] [--timeout-ms N] [--double]");
			return 1;
		}
		try {
			JSONObject call;
			try {
				call = new JSONObject(new String(Files.readAllBytes(input.toPath()), StandardCharsets.UTF_8));
			} catch (Exception e) {
				throw new HeadlessMebnException(ErrorCode.BAD_INPUT, "Cannot read " + input + " as JSON: " + e.getMessage(), e);
			}
			Model m = HeadlessMebn.load(model, kb);
			out.println(HeadlessMebn.query(m, entities(call), findings(call), questions(call), options).toJson());
			return 0;
		} catch (HeadlessMebnException e) {
			out.println(new JSONObject().put("error", new JSONObject().put("code", e.getCode().name()).put("message", e.getMessage())));
			return 2;
		}
	}

	/** {@code entities}: type name to entity names, in the file's order of types. */
	private static Map<String, List<String>> entities(JSONObject call) throws HeadlessMebnException {
		Map<String, List<String>> map = new LinkedHashMap<String, List<String>>();
		JSONObject e = call.optJSONObject("entities");
		if (e != null) {
			// JSONObject does not keep the order of keys: sort the types, so the call's hash does not depend on a HashMap
			List<String> types = new ArrayList<String>(e.keySet());
			java.util.Collections.sort(types);
			for (String type : types) {
				map.put(type, strings(e.getJSONArray(type), "entities." + type));
			}
		}
		return map;
	}

	private static List<Finding> findings(JSONObject call) throws HeadlessMebnException {
		List<Finding> list = new ArrayList<Finding>();
		JSONArray a = call.optJSONArray("findings");
		if (a != null) {
			for (int i = 0; i < a.length(); i++) {
				JSONObject f = a.getJSONObject(i);
				List<String> args = strings(f.optJSONArray("arguments"), "findings[" + i + "].arguments");
				list.add(new Finding(f.getString("node"), args.toArray(new String[args.size()]), f.getString("state")));
			}
		}
		return list;
	}

	private static List<Question> questions(JSONObject call) throws HeadlessMebnException {
		List<Question> list = new ArrayList<Question>();
		JSONArray a = call.optJSONArray("queries");
		if (a == null) {
			throw new HeadlessMebnException(ErrorCode.BAD_INPUT, "The input has no \"queries\"");
		}
		for (int i = 0; i < a.length(); i++) {
			JSONObject q = a.getJSONObject(i);
			List<String> args = strings(q.optJSONArray("arguments"), "queries[" + i + "].arguments");
			list.add(new Question(q.getString("node"), args.toArray(new String[args.size()])));
		}
		return list;
	}

	private static List<String> strings(JSONArray a, String where) throws HeadlessMebnException {
		List<String> list = new ArrayList<String>();
		if (a != null) {
			for (int i = 0; i < a.length(); i++) {
				Object o = a.get(i);
				if (!(o instanceof String)) {
					throw new HeadlessMebnException(ErrorCode.BAD_INPUT, where + "[" + i + "] is not a string");
				}
				list.add((String) o);
			}
		}
		return list;
	}
}
