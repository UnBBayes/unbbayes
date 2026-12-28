package unbbayes.learning.mebn;

import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * Command line of the MEBN learning module (#1756, slice 6): {@code export} turns a {@code theory.json} into a UBF file and
 * {@code query} runs SSBN queries on an exported theory and writes the posteriors as JSON. No window opens.
 * <pre>
 * java -cp ... unbbayes.learning.mebn.Main export THEORY.json OUT.ubf [--name N] [--report REPORT.json] [--gate-as context_node|input_node]
 * java -cp ... unbbayes.learning.mebn.Main query MODEL FINDINGS.json --node A0 --entity T0x1 [--node ... --entity ...] [--observe A1,A2] [--check always] --out POSTERIORS.json
 * </pre>
 * {@code MODEL} is a {@code .ubf} file or a {@code theory.json}. Exit codes: 0 done, 1 the command failed (message on stderr), 2 usage
 * error (message and usage on stderr). {@code --help} prints the usage on stdout and exits 0.
 * <p>
 * A query whose network cannot be built is caught as {@code built=false} (the MEBN plug-in's cell budget, refused before any table is
 * built; an {@link OutOfMemoryError}, or the core's error for a table above 2^31 cells, whichever comes first for the heap:
 * {@link #notBuiltReason(Throwable)}); after one the JVM may be in
 * a poor state, so treat the rest of a multi-query run as suspect.
 */
public final class Main {

	static final int OK = 0, FAILED = 1, USAGE = 2;

	/** The core's error for a table above 2^31 cells (#2244), named here because the module also compiles against a core released before it. */
	static final String TABLE_TOO_LARGE = "unbbayes.prs.bn.TableTooLargeException";

	/**
	 * The MEBN plug-in's error for an SSBN over its cell budget, raised before any table is built (#2592). Named, as the core's is, because
	 * the bridge compiles against a MEBN plug-in released before it.
	 */
	static final String SSBN_TABLE_TOO_LARGE = "unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException";

	/**
	 * Why UnBBayes could not build a query's network, or null when {@code t} is not one of the ways a network is too large (#2471). Which of
	 * them a too-large network gives depends on the heap: with a small one an earlier table runs out of memory ({@link OutOfMemoryError});
	 * with a large one it fits and a later table passes 2^31 cells, which the core refuses with its own {@code TableTooLargeException}
	 * (older cores: {@link NegativeArraySizeException} or {@link ArrayIndexOutOfBoundsException}). Each is a query that is not built, never
	 * an error of the command. The text names the cause (#2496): the core's refusal, the heap, or an index past 2^31.
	 */
	static String notBuiltReason(Throwable t) {
		boolean tooLarge = t instanceof OutOfMemoryError || t instanceof NegativeArraySizeException
				|| t instanceof ArrayIndexOutOfBoundsException || t.getClass().getName().equals(TABLE_TOO_LARGE)
				|| t.getClass().getName().equals(SSBN_TABLE_TOO_LARGE);
		if (!tooLarge) {
			return null;
		}
		String name = t.getClass().getSimpleName();
		if (t.getClass().getName().equals(SSBN_TABLE_TOO_LARGE)) {
			return "UnBBayes refused a table too large for its cell budget, before building it: " + name + ": " + t.getMessage();
		}
		if (t.getClass().getName().equals(TABLE_TOO_LARGE)) {
			return "UnBBayes refused a table too large to build (over 2^31 cells): " + name + ": " + t.getMessage();
		}
		if (t instanceof OutOfMemoryError) {
			return "UnBBayes ran out of memory building this query's network (a table too large for the heap): " + name;
		}
		return "UnBBayes could not build this query's network (a table too large to index, over 2^31 cells): " + name;
	}

	/**
	 * The {@code code} of a query that isn't built, for {@code mebn-learning ask} (#3239): {@code TOO_LARGE} when the engine itself says that
	 * the network doesn't fit, so that fewer rows can help. An {@link ArrayIndexOutOfBoundsException} doesn't say that: an older core gave it for a
	 * large table, but since core 4.50.0 such a table has its own exception, so it can be any defect.
	 */
	static String notBuiltCode(Throwable t) {
		return t instanceof ArrayIndexOutOfBoundsException ? "NOT_BUILT" : "TOO_LARGE";
	}

	static final String USAGE_TEXT = String.join("\n",
			"usage: Main export THEORY.json OUT.ubf [--name N] [--report REPORT.json] [--gate-as context_node|input_node] [--any-as hub|chain|parents]",
			"                  [--mode-as helper|none] [--labels LABELS.json --mapping MAPPING.json]",
			"                  [--numbers GROUPS.json]",
			"       Main query MODEL FINDINGS.json --node NODE --entity ENTITY [--node NODE --entity ENTITY ...]",
			"                  [--observe ATTR,ATTR] [--any-as hub|chain|parents] [--mode-as helper|none] [--check always] [--mapping MAPPING.json]",
			"                  --out POSTERIORS.json",
			"",
			"export  writes the MTheory of a theory.json (format mebn-learning-theory/1) as a UBF file, and with --report the",
			"        export report: per family its fidelity class, gate route, related instances and table size; 'approximated' and",
			"        'counts' for the theory. A family that cannot be exported (noisy-or, and MODE without --mode-as helper) is",
			"        listed, never written silently.",
			"        --gate-as input_node writes every gate as an input node (it marginalises an unobserved subclass; the default",
			"        context_node does not).",
			"        --any-as hub (the default) writes an ANY over the children of a hub, or over the other children of the entity's own",
			"        parent, as shared count nodes (an indicator per child, one hub count of zero, one or many per group, an own-in node): exact,",
			"        and the cliques stay small however many children there are (up to about 18 per hub, where the count table reaches 2^20 cells);",
			"        any other shape of path keeps the direct form below.",
			"        --any-as chain writes an ANY over a to-many slot as a chain of two-parent nodes (checked up to 500 related instances); the",
			"        parents writes it over the instances themselves (a table of r^c cells, exponential in c). A chain model needs the",
			"        query run with pruning off (query does so by itself); in the UnBBayes editor switch pruning off in the algorithm options.",
			"        --mode-as helper writes a MODE, the most common value of related instances, exactly: a node of its own with a table of",
			"        (states + 1) x states^instances cells, in the table language of MEBN 1.25.0, which is needed to open the file. The default",
			"        none lists such a family as not exported.",
			"        --labels names the states after the values in the data (labels.json of 'import': template -> the value of each state),",
			"        as far as a table script can hold them; --mapping gets the original of each one. Without them state k is <node>_s<k>.",
			"        --numbers writes the columns of numbers as numbers (groups.json of 'check-data': column -> its cuts), each with a second",
			"        node, <node>_group, that has the learner's groups. A column with empty cells keeps its groups as states. The default",
			"        writes the groups alone.",
			"query   loads MODEL (a .ubf, or a theory.json that is exported in memory), puts in the entities, relations, subclass",
			"        flags and the states of the --observe attributes from FINDINGS.json, and runs one SSBN query per --node/--entity",
			"        pair. POSTERIORS.json has, per query: node, entity, states, probabilities, built, warnings, context_failures. A query whose network",
			"        UnBBayes cannot build (a table too large to build: the core refuses one over 2^31 cells, or it does not fit the heap)",
			"        has built=false and the reason, and is not an error. Findings that have probability zero under the model are one (exit 1).",
			"        --check always checks the answer in logarithms also when no node has a finding, and adds the check's numbers as \"exact\".",
			"        --mapping reads the file that 'export --labels' wrote with this .ubf: it is needed to observe a state, and each query",
			"        then also has 'values', what each state is called in the data.",
			"        A column that is a number in MODEL is answered for its groups. FINDINGS.json can give its numbers in \"numbers\" (column ->",
			"        a number or null per entity), which then count and not its states.",
			"",
			"exit codes: 0 done, 1 failed (message on stderr), 2 usage error.");

	private Main() {
	}

	/** Thrown for a mistake in the command line. */
	static final class UsageException extends Exception {
		private static final long serialVersionUID = 1L;

		UsageException(String message) {
			super(message);
		}
	}

	public static void main(String[] args) {
		System.setProperty("java.awt.headless", "true");
		System.exit(run(args, System.out, System.err));
	}

	/** The whole command line, with its streams, for the tests. Returns the exit code. */
	static int run(String[] args, PrintStream out, PrintStream err) {
		try {
			if (args.length == 0) {
				throw new UsageException("a command is needed: export or query");
			}
			if (args[0].equals("--help") || args[0].equals("-h") || args[0].equals("help")) {
				out.println(USAGE_TEXT);
				return OK;
			}
			List<String> rest = new ArrayList<String>(Arrays.asList(args).subList(1, args.length));
			if (rest.contains("--help") || rest.contains("-h")) {
				out.println(USAGE_TEXT);
				return OK;
			}
			if (args[0].equals("export")) {
				export(rest, out);
			} else if (args[0].equals("query")) {
				query(rest, out);
			} else {
				throw new UsageException("unknown command '" + args[0] + "' (expected export or query)");
			}
			return OK;
		} catch (UsageException e) {
			err.println("error: " + e.getMessage());
			err.println(USAGE_TEXT);
			return USAGE;
		} catch (Exception e) {
			err.println("error: " + (e.getMessage() == null ? e.toString() : e.getMessage()));
			return FAILED;
		}
	}

	/** Splits the arguments into positional ones and options (each option takes one value; --node and --entity repeat). */
	private static Map<String, List<String>> options(List<String> rest, List<String> positional, List<String> known)
			throws UsageException {
		Map<String, List<String>> options = new LinkedHashMap<String, List<String>>();
		for (int i = 0; i < rest.size(); i++) {
			String a = rest.get(i);
			if (!a.startsWith("--")) {
				positional.add(a);
				continue;
			}
			if (!known.contains(a)) {
				throw new UsageException("unknown option " + a);
			}
			if (i + 1 >= rest.size()) {
				throw new UsageException("option " + a + " needs a value");
			}
			List<String> values = options.get(a);
			if (values == null) {
				values = new ArrayList<String>();
				options.put(a, values);
			}
			values.add(rest.get(++i));
		}
		return options;
	}

	private static JSONObject readJson(String path) throws IOException {
		File f = new File(path);
		if (!f.isFile()) {
			throw new IOException("no such file: " + path);
		}
		try {
			return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
		} catch (org.json.JSONException e) {
			throw new IOException(path + " is not valid JSON: " + e.getMessage());
		}
	}

	private static void writeJson(String path, JSONObject json) throws IOException {
		File f = new File(path).getAbsoluteFile();
		if (f.getParentFile() != null) {
			f.getParentFile().mkdirs();
		}
		Files.write(f.toPath(), (json.toString(1) + "\n").getBytes(StandardCharsets.UTF_8));
	}

	private static void export(List<String> rest, PrintStream out) throws Exception {
		List<String> positional = new ArrayList<String>();
		Map<String, List<String>> o = options(rest, positional, Arrays.asList("--name", "--report", "--gate-as", "--any-as", "--mode-as", "--labels", "--mapping", "--numbers"));
		if (o.containsKey("--labels") != o.containsKey("--mapping")) {
			throw new UsageException("--labels and --mapping go together");
		}
		if (positional.size() != 2) {
			throw new UsageException("export needs THEORY.json and OUT.ubf");
		}
		String gateAs = o.containsKey("--gate-as") ? o.get("--gate-as").get(0) : TheoryExporter.GATE_AS_CONTEXT_NODE;
		if (!gateAs.equals(TheoryExporter.GATE_AS_CONTEXT_NODE) && !gateAs.equals(TheoryExporter.GATE_AS_INPUT_NODE)) {
			throw new UsageException("--gate-as must be context_node or input_node");
		}
		String name = o.containsKey("--name") ? o.get("--name").get(0) : stem(positional.get(1));
		JSONObject theory = readJson(positional.get(0));
		TheoryExporter exporter = new TheoryExporter();
		helpersAs(exporter, o);
		exporter.setNumbers(o.containsKey("--numbers") ? readJson(o.get("--numbers").get(0)) : null);
		exporter.setNativeGates(gateAs.equals(TheoryExporter.GATE_AS_CONTEXT_NODE));
		MultiEntityBayesianNetwork mebn = o.containsKey("--labels") ? exporter.export(theory, name, readJson(o.get("--labels").get(0)))
				: exporter.export(theory, name);
		exporter.save(mebn, new File(positional.get(1)).getAbsoluteFile());
		JSONObject report = exporter.getReport();
		if (o.containsKey("--report")) {
			writeJson(o.get("--report").get(0), report);
		}
		if (o.containsKey("--mapping")) {
			writeJson(o.get("--mapping").get(0), exporter.getMapping());
		}
		out.println("exported " + report.getJSONObject("families").length() + " families to " + positional.get(1)
				+ (report.getBoolean("approximated") ? "; approximated: " + exporter.getNotExported() : "; every family exact")
				+ (report.getBoolean("counts") ? "" : "; counts: false (see the report)"));
	}

	private static String anyAs(Map<String, List<String>> o) throws UsageException {
		String v = o.containsKey("--any-as") ? o.get("--any-as").get(0) : "hub";
		if (!v.equals("chain") && !v.equals("parents") && !v.equals("hub")) {
			throw new UsageException("--any-as must be hub, chain or parents");
		}
		return v;
	}

	private static void helpersAs(TheoryExporter exporter, Map<String, List<String>> o) throws UsageException {
		String v = anyAs(o);
		exporter.setAnyChain(v.equals("chain"));
		exporter.setHubCounts(v.equals("hub"));
		String mode = o.containsKey("--mode-as") ? o.get("--mode-as").get(0) : "none";
		if (!mode.equals("helper") && !mode.equals("none")) {
			throw new UsageException("--mode-as must be helper or none");
		}
		exporter.setModeHelpers(mode.equals("helper"));
	}

	private static String stem(String path) {
		String n = new File(path).getName();
		int dot = n.lastIndexOf('.');
		return dot > 0 ? n.substring(0, dot) : n;
	}

	private static void query(List<String> rest, PrintStream out) throws Exception {
		List<String> positional = new ArrayList<String>();
		Map<String, List<String>> o = options(rest, positional, Arrays.asList("--node", "--entity", "--observe", "--out", "--any-as", "--mode-as", "--check", "--mapping"));
		if (positional.size() != 2) {
			throw new UsageException("query needs MODEL and FINDINGS.json");
		}
		List<String> nodes = o.containsKey("--node") ? o.get("--node") : new ArrayList<String>();
		List<String> entities = o.containsKey("--entity") ? o.get("--entity") : new ArrayList<String>();
		if (nodes.isEmpty() || nodes.size() != entities.size()) {
			throw new UsageException("give one --entity for every --node (at least one pair)");
		}
		if (!o.containsKey("--out")) {
			throw new UsageException("--out POSTERIORS.json is needed");
		}
		boolean check = o.containsKey("--check");
		if (check && !o.get("--check").get(0).equals("always")) {
			throw new UsageException("--check must be always");
		}
		List<String> observe = new ArrayList<String>();
		if (o.containsKey("--observe")) {
			for (String v : o.get("--observe")) {
				observe.addAll(Arrays.asList(v.split(",")));
			}
		}
		JSONObject findings = readJson(positional.get(1));
		JSONObject mapping = o.containsKey("--mapping") ? readJson(o.get("--mapping").get(0)) : null;
		if (mapping != null && positional.get(0).endsWith(".json")) {
			throw new UsageException("--mapping goes with the .ubf it was written with");
		}
		JSONArray results = new JSONArray();
		for (int i = 0; i < nodes.size(); i++) {
			// every query starts from a fresh MTheory: the SSBN of one query leaves findings and nodes behind
			TheoryExporter exporter = null;
			MultiEntityBayesianNetwork mebn;
			Map<String, String> gates;
			if (positional.get(0).endsWith(".json")) {
				exporter = new TheoryExporter();
				helpersAs(exporter, o);
				mebn = exporter.export(readJson(positional.get(0)), stem(positional.get(0)));
				gates = RoundTrip.nativeGates(exporter);
			} else {
				File ubf = new File(positional.get(0));
				if (o.containsKey("--any-as") || o.containsKey("--mode-as")) {
					throw new UsageException((o.containsKey("--any-as") ? "--any-as" : "--mode-as") + " applies to a theory.json that query exports itself; a .ubf is what it was exported as");
				}
				if (!ubf.isFile()) {
					throw new IOException("no such file: " + positional.get(0));
				}
				mebn = unbbayes.io.mebn.UbfIO.getInstance().loadMebn(ubf.getCanonicalFile());
				if (mapping != null) {
					StateNames.read(mebn, mapping);
				}
				gates = RoundTrip.nativeGatesOf(mebn);
			}
			String node = Identifiers.of(nodes.get(i)); // the learner's name or the MTheory's, alike (#2700)
			if (mebn.getDomainResidentNode(node) == null) {
				throw new IOException("the model has no node " + nodes.get(i));
			}
			Findings.load(mebn, findings, observe);
			JSONObject r = new JSONObject();
			r.put("node", nodes.get(i)).put("entity", entities.get(i));
			try {
				RoundTrip.Result result = check ? RoundTrip.queryChecked(mebn, gates, node, entities.get(i))
						: RoundTrip.queryWithEngineBudgets(mebn, gates, node, entities.get(i));
				JSONArray states = new JSONArray(), probabilities = new JSONArray();
				for (String s : TheoryExporter.stateNames(NumberNodes.learned(mebn, node))) {
					states.put(s);
				}
				for (double p : result.marginals) {
					probabilities.put(p);
				}
				if (mapping != null) {
					r.putOpt("values", StateNames.values(mapping, node));
				}
				r.put("states", states).put("probabilities", probabilities).put("built", true)
						.put("warnings", new JSONArray(result.warnings))
						.put("context_failures", new JSONArray(result.contextFailures));
				if (check) {
					r.put("exact", new JSONArray(result.exact));
				}
			} catch (ArrayIndexOutOfBoundsException | OutOfMemoryError | NegativeArraySizeException | IllegalStateException e) {
				String reason = notBuiltReason(e);
				if (reason == null) {
					throw e;
				}
				r.put("built", false).put("code", notBuiltCode(e)).put("error", reason).put("warnings", new JSONArray());
			} catch (Exception e) {
				// the MEBN plug-in's cell budget (#2592) is a checked exception: a query not built, like the errors above. Found in the
				// causes too, should a later engine wrap it
				Throwable budget = e;
				while (budget != null && !budget.getClass().getName().equals(SSBN_TABLE_TOO_LARGE)) {
					budget = budget.getCause();
				}
				if (budget == null) {
					throw e;
				}
				r.put("built", false).put("code", notBuiltCode(budget)).put("error", notBuiltReason(budget)).put("warnings", new JSONArray());
			}
			results.put(r);
		}
		writeJson(o.get("--out").get(0), new JSONObject().put("queries", results));
		out.println("wrote " + results.length() + " queries to " + o.get("--out").get(0));
	}
}
