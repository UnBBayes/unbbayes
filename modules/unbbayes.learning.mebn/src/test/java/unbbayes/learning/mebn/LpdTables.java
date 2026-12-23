package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The LPD tables of a learned model's SSBNs, collected query by query through {@link RoundTrip#networkProbe} and compared with a
 * stored file (#2602). The MEBN plug-in holds the shipped examples' tables the same way ({@code GoldenCases} there, #2012); these are
 * the scripts the exporter writes, which no example has.
 *
 * <p>The file maps each distinct table, by its variables (the node, then its parents), to its cell count, its SHA-256 (variable names,
 * then the bits of each float cell, so the comparison is exact) and, up to {@link #VALUES_MAX} cells, its values, to read a
 * difference.</p>
 */
final class LpdTables implements Consumer<ProbabilisticNetwork> {

	/** A larger table is stored by its cell count and SHA-256 only, to keep the files small. */
	static final int VALUES_MAX = 64;

	private final String name;
	private final SortedMap<String, JSONObject> tables = new TreeMap<String, JSONObject>();

	/** @param name what the tables belong to, for failure messages */
	LpdTables(String name) {
		this.name = name;
	}

	@Override
	public void accept(ProbabilisticNetwork net) {
		for (Node n : net.getNodes()) {
			if (n instanceof ProbabilisticNode) {
				PotentialTable table = ((ProbabilisticNode) n).getProbabilityFunction();
				StringBuilder key = new StringBuilder();
				for (int i = 0; i < table.getVariablesSize(); i++) {
					key.append(i == 0 ? "" : " | ").append(table.getVariableAt(i).getName());
				}
				JSONObject entry = entry(key.toString(), table);
				JSONObject before = tables.put(key.toString(), entry);
				if (before != null) {
					assertEquals(name + ": the table of " + key + " differs between two queries", before.toString(), entry.toString());
				}
			}
		}
	}

	private static JSONObject entry(String key, PotentialTable table) {
		int cells = table.tableSize();
		ByteBuffer bits = ByteBuffer.allocate(4 * cells);
		JSONArray values = new JSONArray();
		for (int i = 0; i < cells; i++) {
			bits.putInt(Float.floatToIntBits(table.getValue(i)));
			if (cells <= VALUES_MAX) {
				values.put(Double.parseDouble(Float.toString(table.getValue(i))));
			}
		}
		JSONObject entry = new JSONObject().put("cells", cells);
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			md.update(key.getBytes(StandardCharsets.UTF_8));
			entry.put("sha256", String.format("%064x", new java.math.BigInteger(1, md.digest(bits.array()))));
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IllegalStateException("no SHA-256 in this JVM", e);
		}
		return cells <= VALUES_MAX ? entry.put("values", values) : entry;
	}

	/** Compares the collected tables with the stored file, or rewrites it. */
	void check(File file, boolean regenerate) throws Exception {
		assertTrue(name + ": no table was collected", !tables.isEmpty());
		if (regenerate) {
			StringBuilder text = new StringBuilder("{");
			for (Map.Entry<String, JSONObject> e : tables.entrySet()) {
				text.append(text.length() == 1 ? "\n " : ",\n ").append(JSONObject.quote(e.getKey())).append(": ").append(e.getValue());
			}
			Files.write(file.toPath(), text.append("\n}\n").toString().getBytes(StandardCharsets.UTF_8));
			return;
		}
		assertTrue(name + ": no stored tables in " + file + "; run with golden.regenerate=true to write them", file.isFile());
		JSONObject stored = new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
		assertEquals(name + ": the tables (a node or a parent appeared or disappeared)", new TreeSet<String>(stored.keySet()).toString(),
				tables.keySet().toString());
		for (Map.Entry<String, JSONObject> e : tables.entrySet()) {
			JSONObject want = stored.getJSONObject(e.getKey());
			assertEquals(name + ": the table of " + e.getKey() + ": expected " + want + ", got " + e.getValue(), want.getString("sha256"),
					e.getValue().getString("sha256"));
		}
	}
}
