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

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic;
import unbbayes.prs.mebn.compiler.lpd.LpdTranslation;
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
 *      [--no-prune] [--max-cells N] [--timeout-ms N] [--double] [--to-lpd2 new.ubf]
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
 *
 * <p>With {@code --to-lpd2} (#3164), the call translates the scripts of the model's tables to LPD 2 instead: it answers the queries with
 * the old and the new scripts, compares the tables, and saves a copy of the model where each script whose table stays the same is in
 * LPD 2. The output is {@code {"scripts":[{"node":..,"translated":..,"tablesCompared":..,"script":..,"reason":..,"warnings":[..]}]}};
 * {@code tablesCompared} is 0 if no query needed the script, and then nothing shows that its table stays the same.</p>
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
		File model = null, kb = null, input = null, translated = null;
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
				} else if ("--to-lpd2".equals(a)) {
					translated = new File(args[++i]);
				} else {
					throw new IllegalArgumentException("unknown option " + a);
				}
			}
			if (model == null || input == null) {
				throw new IllegalArgumentException("--model and --input are required");
			}
			if (translated != null) {
				for (File file : UbfIO.getInstance().getFilesWritten(translated, null)) { // the name can have no extension, and there is an .owl beside it
					if (file.exists()) {
						throw new IllegalArgumentException("--to-lpd2 needs the name of a new file, and " + file + " exists");
					}
				}
			}
		} catch (RuntimeException e) { // a missing value (index out of range), a bad number, an unknown option
			err.println("HeadlessMebnCli: " + e.getMessage());
			err.println("usage: --model model.ubf [--kb facts.plm] --input call.json [--no-prune] [--max-cells N] [--timeout-ms N] [--double] [--to-lpd2 new.ubf]");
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
			if (translated != null) {
				out.println(translate(m, model, call, options, translated));
				return 0;
			}
			out.println(HeadlessMebn.query(m, entities(call), findings(call), questions(call), options).toJson());
			return 0;
		} catch (HeadlessMebnException e) {
			out.println(new JSONObject().put("error", new JSONObject().put("code", e.getCode().name()).put("message", e.getMessage())));
			return 2;
		}
	}

	/** Translates the model's scripts and saves them in a copy of the model. @return the report */
	private static JSONObject translate(Model m, File model, JSONObject call, Options options, File output) throws HeadlessMebnException {
		List<LpdTranslation.Item> items = LpdTranslation.translate(m, entities(call), findings(call), questions(call), options);
		JSONArray scripts = new JSONArray();
		MultiEntityBayesianNetwork copy = HeadlessMebn.load(model).getMebn(); // without what the questions added
		for (LpdTranslation.Item item : items) {
			String name = item.getNode().getName();
			JSONObject script = new JSONObject().put("node", name).put("translated", item.getScript() != null)
					.put("tablesCompared", item.getTables());
			if (item.getScript() != null) {
				copy.getDomainResidentNode(name).setTableFunction(item.getScript());
				script.put("script", item.getScript());
			} else {
				script.put("reason", item.getReason());
			}
			JSONArray warnings = new JSONArray();
			for (LpdDiagnostic warning : item.getWarnings()) {
				warnings.put(warning.getMessage());
			}
			scripts.put(script.put("warnings", warnings));
		}
		PrintStream standardOutput = System.out;
		try {
			System.setOut(System.err); // Protege prints "... saving successful.", and standard output is for the JSON only
			UbfIO.getInstance().saveMebn(output, copy);
		} catch (Exception e) {
			throw new HeadlessMebnException(ErrorCode.BAD_INPUT, "Cannot save " + output + ": " + e, e);
		} finally {
			System.setOut(standardOutput);
		}
		return new JSONObject().put("scripts", scripts);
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
