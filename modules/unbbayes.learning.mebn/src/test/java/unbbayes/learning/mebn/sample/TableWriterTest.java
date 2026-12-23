package unbbayes.learning.mebn.sample;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * {@link TableWriter} and {@link SampleTables} (#1911): the tables follow the link-table rule, the conditionals give the row every state was drawn
 * from, and the same seed writes the same bytes.
 */
public class TableWriterTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** The entity names of the Vehicle Identification population, as it spells them. */
	private static final List<String> SPELLINGS = Arrays.asList("r1", "r2", "o1", "o2", "o3", "p1", "p2", "p3", "T0", "T1");

	private static String read(File f) throws Exception {
		return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
	}

	private static List<String> lines(File f) throws Exception {
		return Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
	}

	/** Samples the committed population of {@code model} with {@code seed} into a new folder. */
	private File sample(String model, File ubf, long seed, int worlds) throws Exception {
		File out = new File(tmp.getRoot(), model + "-" + seed + "-" + System.nanoTime());
		int status = SampleTables.run(new String[] { ubf.getPath(), new File(GrounderTest.SAMPLES, model + ".population.json").getPath(),
				Long.toString(seed), Integer.toString(worlds), out.getPath() });
		assertEquals(0, status);
		return out;
	}

	/**
	 * Vehicle Identification, two worlds: one table per type and per pair of types, foreign keys for the given relations, every entity a row in
	 * each world, and a schema file that declares it all.
	 */
	@Test
	public void theVehiclesAreWrittenByTheLinkTableRule() throws Exception {
		File out = sample("vehicle-identification", GrounderTest.VEHICLES, 7, 2);
		assertEquals("id,Location,ObjectType", lines(new File(out, "Object.csv")).get(0));
		assertEquals(1 + 2 * 3, lines(new File(out, "Object.csv")).size());
		assertTrue(lines(new File(out, "Object.csv")).get(1).startsWith("0:o1,0:r1,"));
		assertTrue(lines(new File(out, "Object.csv")).get(4).startsWith("1:o1,1:r1,"));
		assertEquals("id,Object,TimeStep,Speed", lines(new File(out, "Object_TimeStep.csv")).get(0));
		assertEquals(1 + 2 * 3 * 2, lines(new File(out, "Object_TimeStep.csv")).size());
		assertTrue(lines(new File(out, "Object_TimeStep.csv")).get(1).startsWith("0:o1|0:T0,0:o1,0:T0,"));
		JSONObject schema = new JSONObject(read(new File(out, "database.json")));
		assertEquals("categorical", schema.getJSONObject("tables").getJSONObject("Object_TimeStep").getJSONObject("columns").getString("Speed"));
		JSONArray fks = schema.getJSONArray("foreign_keys");
		boolean location = false;
		for (int i = 0; i < fks.length(); i++) {
			JSONObject fk = fks.getJSONObject(i);
			location |= fk.getString("table").equals("Object") && fk.getJSONArray("columns").getString(0).equals("Location")
					&& fk.getString("references").equals("Region");
		}
		assertTrue(fks.toString(), location);
		JSONObject record = new JSONObject(read(new File(out, "sample.json")));
		assertEquals(0, record.getJSONArray("ungrounded_given").length());
	}

	/**
	 * Every sampled node has one line per world; its state is in its row, its row sums to 1 and is one of the resident's tables' rows, and the
	 * states file lists the states in that row's order. Given relations get no line.
	 */
	@Test
	public void conditionalsGiveTheRowEachStateWasDrawnFrom() throws Exception {
		File out = sample("vehicle-identification", GrounderTest.VEHICLES, 11, 3);
		JSONObject states = new JSONObject(read(new File(out, "states.json")));
		JSONObject record = new JSONObject(read(new File(out, "sample.json")));
		List<String> lines = lines(new File(out, "conditionals.jsonl"));
		assertEquals(3 * record.getInt("sampled_nodes"), lines.size());
		for (String line : lines) {
			JSONObject c = new JSONObject(line);
			String resident = c.getString("resident");
			assertTrue(resident + " is given", !Arrays.asList("Location", "ReportedObject", "ReportedRegion").contains(resident));
			JSONArray names = states.getJSONArray(resident);
			JSONArray p = c.getJSONArray("p");
			assertEquals(names.length(), p.length());
			double sum = 0;
			boolean found = false;
			for (int s = 0; s < p.length(); s++) {
				sum += p.getDouble(s);
				found |= names.getString(s).equals(c.getString("state"));
			}
			assertEquals(line, 1.0, sum, 1e-5);
			assertTrue(line, found);
			for (int i = 0; i < c.getJSONArray("arguments").length(); i++) {
				String a = c.getJSONArray("arguments").getString(i);
				assertTrue(line, SPELLINGS.contains(a)); // the population's spelling, not PowerLoom's upper case
			}
		}
	}

	/** The same seed writes the same bytes in every file but the cost; another seed draws other worlds. */
	@Test
	public void aSeedFixesEveryFile() throws Exception {
		File a = sample("vehicle-identification", GrounderTest.VEHICLES, 5, 2);
		File b = sample("vehicle-identification", GrounderTest.VEHICLES, 5, 2);
		File c = sample("vehicle-identification", GrounderTest.VEHICLES, 6, 2);
		String[] files = a.list();
		Arrays.sort(files);
		String[] other = b.list();
		Arrays.sort(other);
		assertArrayEquals(files, other);
		for (String f : files) {
			if (!f.equals("cost.json")) {
				assertArrayEquals(f, Files.readAllBytes(new File(a, f).toPath()), Files.readAllBytes(new File(b, f).toPath()));
			}
		}
		assertTrue(!read(new File(a, "conditionals.jsonl")).equals(read(new File(c, "conditionals.jsonl"))));
	}

	/**
	 * Fraud in Public Procurement v04: a true-or-false relation of two entities is the table of its true pairs, a gate is a column of its
	 * entity's table, and a sampled variable of two entities is a column of their pairs' table with a row for every pair.
	 */
	@Test
	public void theFraudModelKeepsTrueRelationsAsTablesOfPairs() throws Exception {
		File out = sample("fraud-in-public-procurement-v04", GrounderTest.FRAUD, 7, 1);
		List<String> same = lines(new File(out, "livesAtSameAddress.csv"));
		assertEquals(Arrays.asList("id,Person_1,Person_2", "0:p1|0:p2,0:p1,0:p2", "0:p2|0:p1,0:p2,0:p1"), same);
		assertEquals("id,Person,Procurement", lines(new File(out, "isMemberOfCommittee.csv")).get(0));
		assertEquals(1 + 4, lines(new File(out, "isMemberOfCommittee.csv")).size());
		assertTrue(lines(new File(out, "Procurement.csv")).get(0).contains("isProcurementFinished"));
		List<String> procurements = lines(new File(out, "Procurement.csv"));
		int finished = Arrays.asList(procurements.get(0).split(",")).indexOf("isProcurementFinished");
		assertEquals("true", procurements.get(1).split(",")[finished]); // c1 is given as finished
		assertEquals("false", procurements.get(2).split(",")[finished]);
		assertEquals("id,Person,Enterprise,isFrontFor", lines(new File(out, "Person_Enterprise.csv")).get(0));
		assertEquals(1 + 4 * 3, lines(new File(out, "Person_Enterprise.csv")).size());
		for (String line : lines(new File(out, "Person_Enterprise.csv")).subList(1, 13)) {
			assertTrue(line, line.endsWith(",true") || line.endsWith(",false"));
		}
	}

	/** Wrong arguments are a usage error, exit status 2, and write nothing. */
	@Test
	public void badArgumentsExitWithTwo() throws Exception {
		assertEquals(2, SampleTables.run(new String[] { "only-one" }));
		File out = new File(tmp.getRoot(), "none");
		assertEquals(2, SampleTables.run(new String[] { GrounderTest.VEHICLES.getPath(), "no-such-population.json", "1", "1", out.getPath() }));
		assertTrue(!out.exists());
	}
}
