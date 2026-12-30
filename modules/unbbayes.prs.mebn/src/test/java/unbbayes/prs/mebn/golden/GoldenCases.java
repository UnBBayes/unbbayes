package unbbayes.prs.mebn.golden;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;

/**
 * The golden tests of the shipped MEBN examples (#1771): the case list, the questions each case asks, and how a case's
 * answers are written as JSON.
 *
 * <p>The list is {@code src/test/resources/golden/cases.json} (paths are relative to the repository root):</p>
 * <ul>
 * <li>{@code roots}: the folders scanned for example files ({@code *.ubf} models and {@code *.plm} PowerLoom facts);</li>
 * <li>{@code cases}: one entry per (model, knowledge base) pair, with an {@code id} that names its expected file
 * {@code golden/expected/<id>.json}, the {@code model}, the optional {@code kb}, the optional {@code perNode} and
 * {@code maxQueries} limits, the optional {@code entities} (entity name to instance names, added for each query, for a
 * model that has no entities and no situation file), an optional {@code maxCells} cell cap (a question whose SSBN has
 * a table or clique larger than that is answered with the error code {@code CELL_CAP_EXCEEDED}, within milliseconds, instead
 * of building it: for a model whose situation is too large for exact inference, #2477), and an optional {@code issues} list
 * of known bugs its numbers carry;</li>
 * <li>{@code excluded}: example files that have no case, each with the {@code reason} and the {@code issue} that will give it
 * one. {@link MebnExampleListTest} fails when an example file is in neither list.</li>
 * </ul>
 *
 * <p><b>The questions</b> are derived from the model, so no one picks them by hand: for each resident node of the MTheory, in
 * the file's order, the first {@code perNode} argument tuples (default 2) over the entity instances of the model and of its
 * knowledge base (the type assertions of the {@code .plm}), in alphabetical order, up to {@code maxQueries} questions in all (default 40). Each question is its own
 * {@link HeadlessMebn#query} call with no extra findings, so the answer is the SSBN the GUI would build for that one query
 * with the example's own findings.</p>
 *
 * <p><b>The tables</b> (#2012): every question's SSBN also gives the table the LPD compiler filled for each of its nodes.
 * A case keeps each distinct table once, keyed by its variables (the node, then its parents), with the SHA-256 of the
 * table, in {@code golden/tables/<id>.json}, one table per line. They are the compatibility contract of the LPD compiler: a
 * change to it must leave them equal within {@link #TABLE_TOL}. A table of more than {@link #TABLE_VALUES_MAX} cells is stored
 * by its cell count and SHA-256 only, which keeps the files small (all values of the examples' SSBNs would be 150 MB) and is
 * an exact comparison.</p>
 */
final class GoldenCases {

	/** The repository root, seen from the module folder (Maven's working folder for the tests). */
	static final File REPO = new File("../..");
	/** The case list. */
	static final File CASES = new File("src/test/resources/golden/cases.json");
	/** The folder of the expected files. */
	static final File EXPECTED = new File("src/test/resources/golden/expected");
	/** Set to {@code true} to rewrite the expected files from the engine's current answers. */
	static final String REGENERATE = "golden.regenerate";
	/** Marginals are float32 numbers: equal within this. */
	static final double TOL = 1e-6;

	/**
	 * How far from 1 an answer's sum may be: what core 4.49.0 leaves alone. It rescales a table only when its sum is more than
	 * this from 1; 4.50.0 does so from 1e-6 (#2091), so the two give the same answer up to a scale factor (#2851).
	 */
	static final double SUM_TOL = 5e-5;
	/** The folder of the stored LPD tables (#2012). */
	static final File TABLES = new File("src/test/resources/golden/tables");
	/** The stored tables are the compiler's own float32 cells: equal within this, which is equality of the floats (#2012). */
	static final double TABLE_TOL = 1e-12;
	/** A stored table of more cells than this keeps only its cell count and SHA-256, not its values (#2012). */
	static final int TABLE_VALUES_MAX = 1024;

	static final int DEFAULT_PER_NODE = 2;
	static final int DEFAULT_MAX_QUERIES = 40;
	/**
	 * A question that takes longer (milliseconds; {@code -Dgolden.timeoutMs} changes it) is a broken case, not an answer: the
	 * golden file must not hold a timing.
	 */
	static final long QUERY_TIMEOUT_MS = Long.getLong("golden.timeoutMs", 120000L);

	private GoldenCases() {
	}

	/** @return the case list file, parsed */
	static JSONObject list() throws IOException {
		return new JSONObject(read(CASES));
	}

	/** @return the file's text, UTF-8 */
	static String read(File file) throws IOException {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}

	/** @return the expected file of a case */
	static File expectedFile(JSONObject c) {
		return new File(EXPECTED, c.getString("id") + ".json");
	}

	/** @return the file of a case's stored LPD tables (#2012) */
	static File tablesFile(JSONObject c) {
		return new File(TABLES, c.getString("id") + ".json");
	}

	/** @return true when the run should rewrite the expected files */
	static boolean regenerate() {
		return Boolean.getBoolean(REGENERATE);
	}

	/**
	 * Runs one case: loads the model (and knowledge base), asks every question and returns the answers as the JSON an
	 * expected file holds, plus a {@code tables} array: the LPD tables of every question's SSBN, as a tables file holds them
	 * ({@link #tableEntry}). The caller splits the two.
	 */
	static JSONObject run(JSONObject c) throws Exception {
		long start = System.nanoTime();
		File model = new File(REPO, c.getString("model"));
		File kb = c.isNull("kb") || !c.has("kb") ? null : new File(REPO, c.getString("kb"));
		HeadlessMebn.Model m = HeadlessMebn.load(model, kb);
		Map<String, List<String>> entities = entities(c);
		JSONObject out = new JSONObject();
		out.put("id", c.getString("id"));
		out.put("model", c.getString("model"));
		out.put("kb", kb == null ? JSONObject.NULL : c.getString("kb"));
		out.put("entities", c.has("entities") ? c.getJSONObject("entities") : new JSONObject());
		out.put("issues", c.optJSONArray("issues") == null ? new JSONArray() : c.getJSONArray("issues"));
		JSONArray answers = new JSONArray();
		SortedMap<String, JSONObject> tables = new TreeMap<String, JSONObject>();
		for (String[] q : questions(m.getMebn(), kb, entities, c.optInt("perNode", DEFAULT_PER_NODE),
				c.optInt("maxQueries", DEFAULT_MAX_QUERIES))) {
			answers.put(answer(c, m, entities, q, c.optLong("maxCells", 0L), tables));
		}
		out.put("answers", answers);
		out.put("tables", new JSONArray(tables.values()));
		// one line per case in the build log, so the hosted runners' times can be read without the test reports (#2555)
		System.out.println("golden case " + c.getString("id") + ": " + answers.length() + " questions in "
				+ (System.nanoTime() - start) / 1000000L + " ms");
		return out;
	}

	/**
	 * @return the case's own entities, entity name to instance names, in the order given; null when it has none. A model
	 *         that has no entities and no situation file gets its entities this way, for each query only, so its MFrags
	 *         are still built and compiled into an SSBN (the class comment of {@link HeadlessMebn} on call entities).
	 */
	static Map<String, List<String>> entities(JSONObject c) {
		if (!c.has("entities")) {
			return null;
		}
		JSONObject e = c.getJSONObject("entities");
		Map<String, List<String>> out = new TreeMap<String, List<String>>();
		for (String type : e.keySet()) {
			List<String> names = new ArrayList<String>();
			JSONArray a = e.getJSONArray(type);
			for (int i = 0; i < a.length(); i++) {
				names.add(a.getString(i));
			}
			out.put(type, names);
		}
		return out;
	}

	/** @return the questions of a model, each as {node, argument...}, as the class comment says */
	static List<String[]> questions(MultiEntityBayesianNetwork mebn, File kb, Map<String, List<String>> entities, int perNode,
			int maxQueries) throws IOException {
		Map<String, List<String>> instances = instances(mebn, kb, entities);
		List<String[]> out = new ArrayList<String[]>();
		for (ResidentNode node : mebn.getDomainResidentNodes()) {
			List<List<String>> tuples = new ArrayList<List<String>>();
			tuples.add(new ArrayList<String>());
			for (OrdinaryVariable ov : node.getOrdinaryVariableList()) {
				List<String> values = instances.get(ov.getValueType().getName());
				List<List<String>> next = new ArrayList<List<String>>();
				for (List<String> t : tuples) {
					for (String v : values == null ? Collections.<String>emptyList() : values) {
						if (next.size() >= perNode) {
							break; // tuples come out in alphabetical order, so the first ones are enough
						}
						List<String> t2 = new ArrayList<String>(t);
						t2.add(v);
						next.add(t2);
					}
				}
				tuples = next;
			}
			for (List<String> t : tuples) {
				if (out.size() >= maxQueries) {
					return out;
				}
				String[] q = new String[t.size() + 1];
				q[0] = node.getName();
				for (int i = 0; i < t.size(); i++) {
					q[i + 1] = t.get(i);
				}
				out.add(q);
			}
		}
		return out;
	}

	/**
	 * A type assertion of a PowerLoom module, {@code (ASSERT (Vehicle_label obj1))}: an entity instance the situation adds.
	 * PowerLoom reads the modules case-insensitively, so the type is matched ignoring case.
	 */
	private static final Pattern TYPE_ASSERTION = Pattern.compile("(?i)\\(\\s*ASSERT\\s*\\(\\s*([^\\s()=]+)\\s+([^\\s()]+)\\s*\\)\\s*\\)");

	/** @return entity type name (as the model spells it) to its instance names in the model and the knowledge base, sorted */
	private static Map<String, List<String>> instances(MultiEntityBayesianNetwork mebn, File kb, Map<String, List<String>> entities)
			throws IOException {
		Map<String, List<String>> out = new TreeMap<String, List<String>>(String.CASE_INSENSITIVE_ORDER);
		for (ObjectEntity e : mebn.getObjectEntityContainer().getListEntity()) {
			List<String> names = new ArrayList<String>();
			for (ObjectEntityInstance i : e.getInstanceList()) {
				names.add(i.getName());
			}
			out.put(e.getType().getName(), names);
		}
		if (entities != null) {
			for (Map.Entry<String, List<String>> e : entities.entrySet()) {
				ObjectEntity type = mebn.getObjectEntityContainer().getObjectEntityByName(e.getKey());
				List<String> names = type == null ? null : out.get(type.getType().getName());
				if (names == null) {
					throw new IllegalArgumentException("The case names an entity type the model does not have: " + e.getKey());
				}
				for (String n : e.getValue()) {
					if (!containsIgnoreCase(names, n)) {
						names.add(n);
					}
				}
			}
		}
		if (kb != null) {
			Matcher m = TYPE_ASSERTION.matcher(read(kb));
			while (m.find()) {
				List<String> names = out.get(m.group(1));
				if (names != null && !containsIgnoreCase(names, m.group(2))) {
					names.add(m.group(2));
				}
			}
		}
		for (List<String> names : out.values()) {
			Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
		}
		return out;
	}

	private static boolean containsIgnoreCase(List<String> names, String name) {
		for (String n : names) {
			if (n.equalsIgnoreCase(name)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * @param c the case
	 * @param maxCells the case's cell cap, 0 for none
	 * @param tables    the case's LPD tables so far, by key ({@link #tableEntry}): this question's SSBN adds its own
	 * @return one question's answer: the states and marginals and the SSBN's size, or the error code
	 */
	private static JSONObject answer(JSONObject c, HeadlessMebn.Model m, Map<String, List<String>> entities, String[] q,
			long maxCells, SortedMap<String, JSONObject> tables) throws HeadlessMebnException {
		String id = c.getString("id");
		long start = System.nanoTime();
		JSONObject a = new JSONObject();
		a.put("node", q[0]);
		String[] args = new String[q.length - 1];
		System.arraycopy(q, 1, args, 0, args.length);
		a.put("args", new JSONArray(args));
		try {
			HeadlessMebn.Result r = HeadlessMebn.query(m, entities, null,
					Collections.singletonList(new HeadlessMebn.Question(q[0], args)),
					options(c, new HeadlessMebn.Options().timeoutMillis(QUERY_TIMEOUT_MS).maxCells(maxCells).nodeTables(true)));
			for (HeadlessMebn.NodeTable t : r.getNodeTables().values()) {
				JSONObject entry = tableEntry(t);
				JSONObject before = tables.put(entry.getString("key"), entry);
				if (before != null && !before.getString("sha256").equals(entry.getString("sha256"))) {
					// the same node with the same parents must get the same table in every SSBN
					throw new AssertionError("golden case " + id + ": the table of " + entry.getString("key")
							+ " differs between two questions' SSBNs");
				}
			}
			HeadlessMebn.Answer ans = r.getAnswers().get(0);
			a.put("ssbnNodes", r.getSsbnNodes());
			a.put("states", new JSONArray(ans.getStates()));
			JSONArray p = new JSONArray();
			for (double v : ans.getMarginals()) {
				p.put(Double.parseDouble(String.format(Locale.ROOT, "%.9g", v)));
			}
			a.put("marginals", p);
		} catch (HeadlessMebnException e) {
			if (e.getCode() == HeadlessMebn.ErrorCode.TIMEOUT) {
				// a timing is not a golden: cut the case with perNode or maxQueries, or exclude it. Name the case, the question
				// and the time, so a slow runner can be told from a hang (#2555)
				throw new AssertionError("golden case " + id + ": the question " + q[0] + java.util.Arrays.toString(args)
						+ " had no answer after " + (System.nanoTime() - start) / 1000000L + " ms (limit " + QUERY_TIMEOUT_MS
						+ " ms, -Dgolden.timeoutMs)", e);
			}
			a.put("error", e.getCode().name());
		}
		return a;
	}

	/**
	 * @return one stored table: {@code key} (its variables, the node first, joined by {@code " | "}), {@code variables},
	 *         {@code cells}, {@code sha256} ({@link #sha256(List, float[])}) and, for a table of at most
	 *         {@link #TABLE_VALUES_MAX} cells, {@code values} (the first variable varies fastest)
	 */
	static JSONObject tableEntry(HeadlessMebn.NodeTable t) {
		// hash the float cells directly and write decimals only for a table that keeps its values: the golden run reads
		// every table of every SSBN, up to 400,000 cells each, and must not make the per-PR build slower
		float[] cells = t.getCells();
		JSONObject entry = new JSONObject();
		entry.put("key", String.join(" | ", t.getVariables()));
		entry.put("variables", new JSONArray(t.getVariables()));
		entry.put("cells", cells.length);
		entry.put("sha256", sha256(t.getVariables(), cells));
		if (cells.length <= TABLE_VALUES_MAX) {
			JSONArray values = new JSONArray();
			for (double v : t.getValues()) {
				values.put(v);
			}
			entry.put("values", values);
		}
		return entry;
	}

	/** @return a case's tables as a tables file holds them: the case id, then one table per line */
	static String tablesFileText(String id, JSONArray tables) {
		StringBuilder text = new StringBuilder("{\n \"id\": ").append(JSONObject.quote(id)).append(",\n \"tables\": [");
		for (int i = 0; i < tables.length(); i++) {
			text.append(i == 0 ? "\n  " : ",\n  ").append(tables.getJSONObject(i).toString());
		}
		return text.append("\n ]\n}\n").toString();
	}

	/**
	 * @return SHA-256 (hex) of a stored table, from its stored decimal values: each value read back as the float it was
	 *         written from ({@link #sha256(List, float[])}). A hand edit of a stored value is caught this way.
	 */
	static String sha256(JSONArray variables, JSONArray values) {
		List<String> names = new ArrayList<String>();
		for (int i = 0; i < variables.length(); i++) {
			names.add(variables.getString(i));
		}
		float[] cells = new float[values.length()];
		for (int i = 0; i < cells.length; i++) {
			// a float's shortest decimal form reads back as the same float
			cells[i] = (float) values.getDouble(i);
		}
		return sha256(names, cells);
	}

	/**
	 * @return SHA-256 (hex) of a table: each variable name followed by a newline, in UTF-8, then each cell widened to double
	 *         and written as the 8 bytes of {@link Double#doubleToLongBits}, big-endian. Hashing the bits keeps the per-PR
	 *         build fast and is exact. {@code doubleToLongBits} folds every NaN to one value, so a NaN cell hashes the same
	 *         whatever its payload; {@code -0.0} and {@code 0.0} keep different bits, so a zero that changes sign changes the
	 *         hash (the decimal-text hash of the first version did the same: "-0.0" against "0.0").
	 */
	static String sha256(List<String> variables, float[] cells) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			for (String v : variables) {
				md.update((v + "\n").getBytes(StandardCharsets.UTF_8));
			}
			ByteBuffer bits = ByteBuffer.allocate(8 * cells.length);	// big-endian by default
			for (float c : cells) {
				bits.putLong(Double.doubleToLongBits(c));
			}
			byte[] digest = md.digest(bits.array());
			StringBuilder hex = new StringBuilder();
			for (byte b : digest) {
				hex.append(String.format(Locale.ROOT, "%02x", b & 0xff));
			}
			return hex.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("no SHA-256 in this JVM", e);
		}
	}

	/** @return a label for one answer, for failure messages */
	static String label(JSONObject a) {
		StringBuilder sb = new StringBuilder(a.getString("node")).append('(');
		JSONArray args = a.getJSONArray("args");
		for (int i = 0; i < args.length(); i++) {
			sb.append(i == 0 ? "" : ", ").append(args.getString(i));
		}
		return sb.append(')').toString();
	}
	/** The check stays on for a case with "checkFindings" in the list: its expected answers say that its findings are impossible. */
	private static HeadlessMebn.Options options(JSONObject c, HeadlessMebn.Options options) {
		return c.optBoolean("checkFindings") ? options : withoutFindingsCheck(options);
	}

	/**
	 * The golden tests ask hundreds of questions of models whose findings are possible, and compare the answers, which the check of all
	 * findings together (#4652) doesn't change. It builds a second network for each question, which more than doubled their time, so
	 * they switch it off. {@code FindingsTogetherTest} tests the check.
	 */
	static HeadlessMebn.Options withoutFindingsCheck(HeadlessMebn.Options options) {
		try {
			java.lang.reflect.Field field = HeadlessMebn.Options.class.getDeclaredField("checkFindings");
			field.setAccessible(true);
			field.setBoolean(options, false);
			return options;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

}
