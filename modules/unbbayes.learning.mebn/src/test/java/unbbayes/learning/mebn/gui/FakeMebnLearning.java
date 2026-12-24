package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * A fake {@code mebn-learning} for the plug-in's tests (#2582, Uber TL's condition 4): it echoes its arguments and
 * behaves as its first argument says, then reads the e2e arguments that follow it.
 * <ul>
 * <li>{@code ok}: writes original.ubf, learned/learned.ubf and report.md into --out, exit 0. With the system
 * properties {@code fake.original} and {@code fake.learned} it copies those files; else it writes placeholders.</li>
 * <li>{@code fail}: a line on standard error, exit 3.</li>
 * <li>{@code partial}: writes only original.ubf, exit 0.</li>
 * <li>{@code tree}: starts a child JVM ({@code sleep}), prints both process ids, then waits.</li>
 * <li>{@code events}: as {@code ok}, with the progress events of a check (#3012) on standard error and in events.jsonl.</li>
 * <li>{@code hang}: starts to learn, as its events say, then waits; ended by a request, it says nothing.</li>
 * <li>{@code polite}: as {@code hang}, but it writes the last event, cancelled, when it is asked to end.</li>
 * <li>{@code own-STEP-HOW} and {@code check-STEP-HOW}: the steps of a way to learn up to STEP, where it ends with the reason HOW, or waits when HOW
 * is {@code wait}. With {@code --continue} it keeps the steps before STEP and does the rest.</li>
 * <li>{@code asks}: writes the arguments and the file of {@code --known} into --out, which is a file here (#3023).</li>
 * <li>{@code ask-refused}: no answer, with the reason as the program gives it, exit 1.</li>
 * <li>{@code tables}: {@code check-data}, with the answers that the real program gave (check-data.json, #3019; python/mebn-learning's
 * test_window_answers.py records them). The name of the tables' folder says which; choices without an answer are an error.</li>
 * <li>{@code tables-wait}: starts to read the tables, as its events say, then waits.</li>
 * <li>{@code sleep}: prints its process id and waits.</li>
 * </ul>
 */
public final class FakeMebnLearning {

	private FakeMebnLearning() {
	}

	public static void main(String[] args) throws Exception {
		String mode = args[0];
		String[] rest = Arrays.copyOfRange(args, 1, args.length);
		System.out.println("fake mebn-learning " + String.join(" ", rest));
		System.out.flush();
		if ("sleep".equals(mode)) {
			System.out.println("pid " + pid());
			System.out.flush();
			Thread.sleep(600000L);
			return;
		}
		if ("tree".equals(mode)) {
			ProcessBuilder pb = new ProcessBuilder(java(), "-cp", System.getProperty("java.class.path"),
					FakeMebnLearning.class.getName(), "sleep");
			pb.redirectErrorStream(true);
			pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
			pb.start();
			System.out.println("parent " + pid());
			System.out.flush();
			Thread.sleep(600000L);
			return;
		}
		if (mode.startsWith("tables")) {
			tables(rest, "tables-wait".equals(mode));
			return;
		}
		File out = new File(arg(rest, "--out"));
		if ("asks".equals(mode)) {
			org.json.JSONObject all = new org.json.JSONObject().put("arguments", rest).put("folder", out.getParent());
			if (Arrays.asList(rest).contains("--known")) {
				all.put("known", new org.json.JSONArray(new String(Files.readAllBytes(new File(arg(rest, "--known")).toPath()), StandardCharsets.UTF_8)));
			}
			Files.write(out.toPath(), all.toString().getBytes(StandardCharsets.UTF_8));
			return;
		}
		if ("ask-refused".equals(mode)) {
			System.err.println("mebn-learning: error: no answer: the fake has none");
			System.err.println("a line after it");
			System.exit(1);
		}
		if (mode.startsWith("own-") || mode.startsWith("check-")) {
			steps(out, mode.split("-", 3), Arrays.asList(rest).contains("--continue"));
			return;
		}
		if ("fail".equals(mode)) {
			System.err.println("error: the fake failed on purpose");
			System.exit(3);
		}
		out.mkdirs();
		if ("events".equals(mode) || "hang".equals(mode) || "polite".equals(mode)) {
			Files.write(new File(out, "run.json").toPath(), "{\"seed\": 7, \"sizes\": {\"Object\": 60, \"Region\": 10, \"Object_Region\": 600}}".getBytes(StandardCharsets.UTF_8));
			event(out, "{\"v\": 1, \"event\": \"step\", \"step\": \"import\", \"state\": \"running\"}");
			event(out, "{\"v\": 1, \"event\": \"step\", \"step\": \"import\", \"state\": \"done\", \"seconds\": 0.5, \"detail\": {\"tables\": 6, \"rows\": 2462, \"columns\": 7}}");
			event(out, "{\"v\": 1, \"event\": \"step\", \"step\": \"learn\", \"state\": \"running\"}");
		}
		if ("hang".equals(mode) || "polite".equals(mode)) {
			final File folder = out;
			if ("polite".equals(mode)) {
				Runtime.getRuntime().addShutdownHook(new Thread() {
					@Override
					public void run() {
						try {
							event(folder, "{\"v\": 1, \"event\": \"run\", \"state\": \"cancelled\", \"step\": \"learn\"}");
						} catch (IOException e) {
							e.printStackTrace();
						}
					}
				});
			}
			System.out.println("ready");
			System.out.flush();
			Thread.sleep(600000L);
		}
		if ("events".equals(mode)) {
			event(out, "{\"v\": 1, \"event\": \"step\", \"step\": \"learn\", \"state\": \"done\", \"seconds\": 2, \"detail\": {\"arcs\": 5}}");
			event(out, "{\"v\": 1, \"event\": \"step\", \"step\": \"compare\", \"state\": \"done\", \"seconds\": 1, \"detail\": {\"recovered\": 4, \"of\": 6}}");
			event(out, "{\"v\": 1, \"event\": \"run\", \"state\": \"done\"}");
		}
		write(new File(out, "original.ubf"), System.getProperty("fake.original"), "original");
		if ("partial".equals(mode)) {
			System.exit(0);
		}
		File learned = new File(out, "learned");
		learned.mkdirs();
		write(new File(learned, "learned.ubf"), System.getProperty("fake.learned"), "learned");
		write(new File(out, "report.md"), System.getProperty("fake.report"),
				"# Comparison report\n\n| arcs | in both |\n|---|---|\n| 3 | 3 |\n");
		System.out.println("wrote " + out);
		System.exit(0);
	}

	private static void tables(String[] args, boolean waits) throws Exception {
		String step = "{\"v\": 1, \"event\": \"step\", \"step\": \"check\", \"state\": ";
		System.err.println(step + "\"running\"}");
		System.err.println(step + "\"running\", \"detail\": {\"table\": \"Sale\", \"number\": 2, \"of\": 3}}");
		System.err.flush();
		if (waits) {
			Thread.sleep(600000L);
		}
		InputStream recorded = FakeMebnLearning.class.getResourceAsStream("check-data.json");
		JSONObject said = new JSONObject(new JSONTokener(recorded)).getJSONObject(new File(args[1]).getName());
		recorded.close();
		String asked = choices(new JSONObject(new String(Files.readAllBytes(new File(arg(args, "--choices")).toPath()), StandardCharsets.UTF_8)).getJSONArray("choices"));
		for (Object o : said.getJSONArray("answers")) {
			JSONObject answer = (JSONObject) o;
			if (choices(answer.getJSONArray("choices")).equals(asked)) {
				File run = new File(args[2]);
				if (!run.mkdir()) {
					throw new IOException("not a new folder: " + run);
				}
				boolean ready = answer.getJSONObject("check").getBoolean("ready");
				write(new File(run, "check.json"), null, answer.getJSONObject("check").toString());
				write(new File(run, "left-out.csv"), null, answer.getString("left_out"));
				if (ready) { // every row used, for learn
					new File(run, "data").mkdir();
					write(new File(run, "data/Sale.csv"), null, "all rows");
				}
				System.err.println("TO SETTLE a line that is no event");
				System.err.println(step + "\"done\", \"detail\": {\"ready\": " + ready + "}}");
				System.err.println("{\"v\": 1, \"event\": \"run\", \"state\": \"done\"}");
				System.exit(ready ? 0 : 2);
			}
		}
		System.err.println("mebn-learning: error: no recorded answer for " + asked);
		System.err.println("{\"v\": 1, \"event\": \"run\", \"state\": \"failed\", \"step\": \"check\", \"exit\": 2, \"reason\": \"bad-input\"}");
		System.exit(2);
	}

	/** @return choices in one spelling, whatever their order and the order of their fields */
	private static String choices(JSONArray choices) {
		Set<String> all = new TreeSet<String>();
		for (Object o : choices) {
			JSONObject c = (JSONObject) o;
			StringBuilder one = new StringBuilder();
			for (String field : new String[] { "problem", "table", "columns", "references", "choice", "key", "links" }) {
				if ("links".equals(field) && c.has(field)) {
					one.append(" links");
					for (Object link : c.getJSONArray(field)) {
						one.append(' ').append(((JSONObject) link).getJSONArray("columns")).append("->").append(((JSONObject) link).getString("references"));
					}
				} else if (!c.isNull(field)) {
					one.append(' ').append(c.get(field));
				}
			}
			all.add(one.toString());
		}
		return all.toString();
	}

	private static void steps(File out, String[] mode, boolean goOn) throws Exception {
		String[] names = "own".equals(mode[0]) ? new String[] { "import", "learn", "export", "test" }
				: new String[] { "check", "copy", "sample", "import", "learn", "export", "record", "compare" };
		String[] details = { "import", "{\"tables\": 6, \"rows\": 2462, \"columns\": 7}", "learn", "{\"arcs\": 6}", "compare", "{\"recovered\": 4, \"of\": 6}" };
		out.mkdirs();
		write(new File(out, "state.json"), null, "{\"record\": {\"versions\": {\"mebn_learning\": \"0.3.0\"}}}");
		if (goOn) {
			if ("check".equals(names[0])) { // the program opens the file after its first step has begun
				event(out, "{\"v\": 1, \"event\": \"step\", \"step\": \"check\", \"state\": \"running\"}");
			}
			event(out, "{\"v\": 1, \"event\": \"run\", \"state\": \"continued\"}");
		}
		boolean before = true;
		for (String name : names) {
			before &= !name.equals(mode[1]);
			int d = Arrays.asList(details).indexOf(name);
			String detail = d < 0 ? "{}" : details[d + 1], step = "{\"v\": 1, \"event\": \"step\", \"step\": \"" + name + "\", \"state\": ";
			if (goOn && before && !"check".equals(name)) {
				event(out, step + "\"kept\", \"detail\": " + detail + "}");
				continue;
			}
			if (!goOn || !"check".equals(name)) {
				event(out, step + "\"running\"}");
			}
			if (!goOn && !before) {
				if ("test".equals(name)) {
					event(out, step + "\"running\", \"detail\": {\"round\": 3, \"of\": 5, \"seconds_left\": 350}}");
				}
				System.out.println("ready");
				System.out.flush();
				if ("wait".equals(mode[2])) {
					Thread.sleep(600000L);
				}
				event(out, "{\"v\": 1, \"event\": \"run\", \"state\": \"failed\", \"step\": \"" + name + "\", \"exit\": 2, \"reason\": \"" + mode[2] + "\"}");
				System.exit(2);
			}
			event(out, step + "\"done\", \"seconds\": 0.5, \"detail\": " + detail + "}");
		}
		event(out, "{\"v\": 1, \"event\": \"run\", \"state\": \"done\"}");
		new File(out, "learned").mkdirs();
		write(new File(out, "original.ubf"), null, "original");
		write(new File(out, "learned/learned.ubf"), null, "learned");
		write(new File(out, "report.md"), null, "# Report\n");
	}

	private static void event(File out, String line) throws IOException {
		System.err.println(line);
		System.err.flush();
		Files.write(new File(out, "events.jsonl").toPath(), (line + "\n").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
	}

	static String java() {
		return new File(new File(System.getProperty("java.home"), "bin"), "java").getPath();
	}

	private static String pid() {
		String name = ManagementFactory.getRuntimeMXBean().getName();
		return name.substring(0, name.indexOf('@'));
	}

	private static String arg(String[] args, String flag) {
		for (int i = 0; i + 1 < args.length; i++) {
			if (flag.equals(args[i])) {
				return args[i + 1];
			}
		}
		throw new IllegalArgumentException("missing " + flag);
	}

	private static void write(File to, String copyFrom, String text) throws IOException {
		if (copyFrom != null) {
			Files.copy(new File(copyFrom).toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
			return;
		}
		OutputStream os = new FileOutputStream(to);
		try {
			os.write(text.getBytes(StandardCharsets.UTF_8));
		} finally {
			os.close();
		}
	}
}
