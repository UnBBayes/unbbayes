package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import edu.isi.stella.Stella;
import edu.isi.stella.StringToIntegerHashTable;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;

/** #3013: the states of an exported MTheory have the names of the values in the data, always legal and unique, and the answers don't change. */
public class StateNamesTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Values that a table script would read as something else, or that become the same name: enough for every column of the worlds. */
	private static final String[] ODD = { "São Paulo", "if", "3", "a = 1 ] else [ b", "sao paulo", "Sao_Paulo", "東京", "\"><x>&amp;", "true", "-2.5",
			"max", "x\ny", "inactive", "Unknown" };

	/** The two modules that each of MEBN's knowledge bases makes in PowerLoom. */
	private static final String MEBN_MODULE = "(?i)(GENERATIVE|FINDINGS)_MODULE_\\d+";

	private static List<String> names(Set<String> taken, String... values) throws Exception {
		JSONObject schema = new JSONObject().put("attrs", new JSONArray().put(new JSONObject().put("name", "T.C").put("r", values.length)));
		return StateNames.plan(schema, new JSONObject().put("T.C", new JSONArray(Arrays.asList(values))), taken).get("T.C");
	}

	private static List<String> names(String... values) throws Exception {
		return names(Collections.<String> emptySet(), values);
	}

	@Test
	public void aNameThatIsLegalStaysAsItIs() throws Exception {
		assertEquals(Arrays.asList("NonVehicle", "Tracked", "Wheeled"), names("NonVehicle", "Tracked", "Wheeled"));
		assertEquals(Arrays.asList("very_high", "B2", "a__b"), names("very_high", "B2", "a__b"));
	}

	@Test
	public void whatATableScriptCannotHoldIsWrittenAsCloseAsItCan() throws Exception {
		assertEquals(Arrays.asList("Sao_Paulo", "value_3", "minus_2_5", "A_B", "value_2024_01_05", "Ohne_Ma"),
				names("São Paulo", "3", "-2.5", " A / B ", "2024-01-05", "Ohne Maß"));
		assertEquals("groups of a number", Arrays.asList("up_to_minus_5", "above_minus_5_up_to_12_5", "above_12_5"),
				names("(-inf, -5]", "(-5, 12.5]", "(12.5, +inf]"));
		assertEquals("no Latin letter or digit", Arrays.asList("state_1", "state_2", "ok"), names("東京", "???", "ok"));
	}

	/** The compiler of MEBN 1.23.1 reads {@code inactive = .2} as an {@code if} that is malformed. */
	@Test
	public void noNameStartsWithASmallI() throws Exception {
		assertEquals(Arrays.asList("active", "Inactive", "Icy_road"), names("active", "inactive", "icy road"));
		assertEquals(Arrays.asList("Inactive", "value_inactive"), names("Inactive", "inactive"));
	}

	@Test
	public void twoValuesNeverGetTheSameNameWhateverTheCase() throws Exception {
		// a table script doesn't tell upper from lower case. The value that is already a name keeps it
		assertEquals(Arrays.asList("value_Sao_Paulo", "Sao_Paulo", "value_sao_paulo_2"), names("São Paulo", "Sao_Paulo", "sao paulo"));
		assertEquals(Arrays.asList("yes", "value_YES"), names("yes", "YES"));
	}

	@Test
	public void theLearnersOwnOtherAndMissingKeepTheirNamesBesideTheUsers() throws Exception {
		assertEquals(Arrays.asList("ATL", "other", "missing"), names("ATL", "other", "missing"));
		assertEquals(Arrays.asList("value_missing", "value_other", "other", "missing"), names("missing", "other", "other", "missing"));
	}

	@Test
	public void aWordOfTheScriptTheFormatOrTheModelIsNotUsed() throws Exception {
		assertEquals(Arrays.asList("value_if", "value_True", "value_max", "value_Entity"), names("if", "True", "max", "Entity"));
		Set<String> taken = new HashSet<String>(Arrays.asList("Region", "T__C"));
		assertEquals("a type of the model, and what the file names after the node", Arrays.asList("value_Region", "value_T__C_1"), names(taken, "Region", "T__C_1"));
	}

	@Test
	public void everyNamePrOwlDefinesIsReserved() throws Exception {
		String owl = new String(Files.readAllBytes(new File("../unbbayes.prs.mebn/pr-owl/pr-owl1-base.owl").toPath()), StandardCharsets.UTF_8);
		Matcher m = Pattern.compile("rdf:(?:ID|about)=\"#?([A-Za-z][A-Za-z0-9_]*)\"").matcher(owl);
		int n = 0;
		while (m.find()) {
			assertTrue(m.group(1), StateNames.RESERVED.contains(m.group(1).toLowerCase(Locale.ROOT)));
			n++;
		}
		assertTrue("the file was read", n > 50);
	}

	/**
	 * PowerLoom holds the findings, and has names of its own: it refuses {@code Unknown} as a value, and reads {@code Class} back as something
	 * else. So every name it knows, in all its modules, becomes a state here, is observed and is read back.
	 */
	@Test
	public void everyNamePowerLoomOwnsCanBeObserved() throws Exception {
		PowerLoomKB.initialize();
		Set<String> owned = new TreeSet<String>();
		for (edu.isi.stella.Iterator modules = Stella.allModules(); modules.nextP();) {
			edu.isi.stella.Module module = (edu.isi.stella.Module) modules.value;
			if (module.moduleName.matches(MEBN_MODULE)) {
				continue; // a knowledge base of another test in this run
			}
			for (StringToIntegerHashTable names : new StringToIntegerHashTable[] { module.symbolOffsetTable, module.surrogateOffsetTable }) {
				if (names != null && names.theHashTable != null) {
					for (Object name : names.theHashTable.keySet()) {
						String n = String.valueOf(name);
						if (n.matches("[A-Za-z][A-Za-z0-9_]*") && !n.matches(MEBN_MODULE)) {
							owned.add(n.substring(0, 1).toUpperCase(Locale.ROOT) + n.substring(1).toLowerCase(Locale.ROOT));
						}
					}
				}
			}
		}
		assertTrue("PowerLoom's names were read: " + owned.size(), owned.size() > 500 && owned.contains("Unknown") && owned.contains("Weight"));

		List<String> states = names(owned.toArray(new String[0]));
		assertTrue("a word PowerLoom has no trouble with stays", states.contains("Weight"));
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("M");
		MFrag mfrag = new MFrag("Node_MFrag", mebn);
		mebn.addDomainMFrag(mfrag);
		ObjectEntity type = mebn.getObjectEntityContainer().createObjectEntity("Row");
		OrdinaryVariable ov = new OrdinaryVariable("o", type.getType(), mfrag);
		mfrag.addOrdinaryVariable(ov);
		ResidentNode node = new ResidentNode("Node", mfrag);
		mfrag.addResidentNode(node);
		node.addArgument(ov, true);
		for (String state : states) {
			node.addPossibleValueLink(mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(state));
		}
		List<String> lost = new ArrayList<String>();
		PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
		kb.setMaximumQueryAttemptCount(1); // a refused name stays refused
		try {
			kb.createGenerativeKnowledgeBase(mebn);
			for (int k = 0; k < states.size(); k++) {
				ObjectEntityInstance row = type.addInstance("Row_" + k);
				kb.insertEntityInstance(row);
				StateLink back = null;
				try {
					kb.insertRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] { row }, node.getPossibleValueByName(states.get(k)).getState(), mebn));
					back = kb.searchFinding(node, Collections.singletonList(OVInstance.getInstance(ov, LiteralEntityInstance.getInstance("Row_" + k, type.getType()))));
				} catch (RuntimeException refused) {
					// back stays null
				}
				if (back == null || !back.getState().getName().equals(states.get(k))) {
					lost.add(states.get(k));
				}
			}
		} finally {
			kb.destroy();
		}
		assertEquals("states whose finding is refused or not read back", Collections.<String> emptyList(), lost);
	}

	/** Only a labels file made by hand has an empty value: the import turns it into the learner's own "missing". */
	@Test
	public void anEmptyValueGetsAName() throws Exception {
		assertEquals(Arrays.asList("state_1", "a"), names("", "a"));
	}

	@Test
	public void labelsOfAnotherTheoryAreRefused() throws Exception {
		JSONObject schema = new JSONObject().put("attrs", new JSONArray().put(new JSONObject().put("name", "T.C").put("r", 2)));
		for (JSONObject labels : new JSONObject[] { new JSONObject(), new JSONObject().put("T.C", new JSONArray().put("a")) }) {
			try {
				StateNames.plan(schema, labels, Collections.<String> emptySet());
				org.junit.Assert.fail("accepted " + labels);
			} catch (IllegalArgumentException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("T.C has 2 states"));
			}
		}
	}

	private static JSONObject read(File f) throws Exception {
		return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
	}

	private static String run(int code, String... args) throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream(), err = new ByteArrayOutputStream();
		int got = Main.run(args, new PrintStream(out, true, "UTF-8"), new PrintStream(err, true, "UTF-8"));
		assertEquals(String.join(" ", args) + "\n" + err.toString("UTF-8"), code, got);
		return err.toString("UTF-8");
	}

	/** Labels for every column of a theory, a different part of {@link #ODD} for each, so that columns also share values. */
	private static JSONObject oddLabels(JSONObject theory) throws Exception {
		JSONArray attrs = theory.getJSONObject("schema").getJSONArray("attrs");
		JSONObject labels = new JSONObject();
		for (int i = 0; i < attrs.length(); i++) {
			JSONArray values = new JSONArray();
			for (int k = 0; k < attrs.getJSONObject(i).getInt("r"); k++) {
				values.put(k < ODD.length ? ODD[(i + k) % ODD.length] : "v" + k);
			}
			labels.put(attrs.getJSONObject(i).getString("name"), values);
		}
		return labels;
	}

	/** The file is written, opened again and asked: each world's questions have the learner's own answers beside them. */
	@Test
	public void theAnswersOfTheOpenedFileAreTheLearnersInTheLearnersOrder() throws Exception {
		File[] worlds = new File("src/test/resources/roundtrip").listFiles();
		Arrays.sort(worlds);
		int asked = 0;
		for (File world : worlds) {
			File theoryFile = new File(world, "theory.json"), findings = new File(world, "roundtrip.json");
			if (!theoryFile.isFile() || !findings.isFile()) {
				continue;
			}
			JSONObject labels = oddLabels(read(theoryFile)), fx = read(findings);
			File l = new File(tmp.getRoot(), world.getName() + "-labels.json"), ubf = new File(tmp.getRoot(), world.getName() + ".ubf"),
					m = new File(tmp.getRoot(), world.getName() + "-mapping.json"), out = new File(tmp.getRoot(), "answer.json");
			Files.write(l.toPath(), labels.toString().getBytes(StandardCharsets.UTF_8));
			run(0, "export", theoryFile.getPath(), ubf.getPath(), "--labels", l.getPath(), "--mapping", m.getPath());
			JSONArray order = fx.getJSONObject("states").getJSONArray("order");
			JSONObject query = fx.getJSONArray("queries").getJSONObject(0);
			String attr = query.getString("attr");
			List<String> before = new ArrayList<String>();
			for (int k = 0; k < order.length() && !order.getString(k).equals(attr); k++) {
				before.add(order.getString(k));
			}
			run(0, "query", ubf.getPath(), findings.getPath(), "--mapping", m.getPath(), "--node", attr, "--entity", query.getString("entity"),
					"--observe", String.join(",", before), "--out", out.getPath());
			JSONObject got = read(out).getJSONArray("queries").getJSONObject(0);
			JSONArray expected = query.getJSONArray("expected");
			for (int k = 0; k < expected.length(); k++) {
				assertEquals(world.getName() + ": " + attr + " state " + k, expected.getDouble(k), got.getJSONArray("probabilities").getDouble(k),
						RoundTripTest.TOLERANCE);
			}
			assertEquals("the user's own words", labels.getJSONArray(attr).toString(), got.getJSONArray("values").toString());
			for (int k = 0; k < got.getJSONArray("states").length(); k++) {
				assertTrue(got.getJSONArray("states").getString(k).matches("[A-Za-z][A-Za-z0-9_]*"));
				assertFalse(got.getJSONArray("states").getString(k).endsWith("_s" + k));
			}
			asked++;
		}
		assertTrue("worlds asked: " + asked, asked >= 3);
	}

	@Test
	public void aStateIsNotGuessedWithoutTheMapping() throws Exception {
		File world = new File("src/test/resources/roundtrip/world-e"), theory = new File(world, "theory.json"), findings = new File(world, "roundtrip.json");
		File l = new File(tmp.getRoot(), "labels.json"), ubf = new File(tmp.getRoot(), "m.ubf"), m = new File(tmp.getRoot(), "mapping.json"),
				out = new File(tmp.getRoot(), "answer.json");
		Files.write(l.toPath(), oddLabels(read(theory)).toString().getBytes(StandardCharsets.UTF_8));
		run(0, "export", theory.getPath(), ubf.getPath(), "--labels", l.getPath(), "--mapping", m.getPath());
		JSONObject fx = read(findings);
		String first = fx.getJSONObject("states").getJSONArray("order").getString(0);
		String[] ask = { "query", ubf.getPath(), findings.getPath(), "--node", first, "--entity", fx.getJSONArray("queries").getJSONObject(0).getString("entity"),
				"--observe", first, "--out", out.getPath() };
		String said = run(1, ask);
		assertTrue(said, said.contains("--mapping"));
		assertFalse(out.exists());

		// the mapping of another model is refused too
		JSONObject other = read(m);
		other.getJSONObject("attributes").getJSONObject(first).getJSONArray("states").getJSONObject(0).put("written", "elsewhere");
		Files.write(m.toPath(), other.toString().getBytes(StandardCharsets.UTF_8));
		List<String> withOther = new ArrayList<String>(Arrays.asList(ask));
		withOther.addAll(Arrays.asList("--mapping", m.getPath()));
		assertTrue(run(1, withOther.toArray(new String[0])).contains("another MTheory"));
		run(2, "export", theory.getPath(), ubf.getPath(), "--labels", l.getPath());
	}

	/** Every kind of node the exporter writes (helpers, copies, gates) reads the named states: nothing is left over from the numbers. */
	@Test
	public void everyScriptOfTheGoldenTheoriesNamesTheStatesOfItsOwnNodes() throws Exception {
		File[] dirs = new File(GoldenTheoriesTest.DIR).listFiles();
		int checked = 0;
		for (File dir : dirs) {
			File f = new File(dir, "theory.json");
			if (!f.isFile()) {
				continue;
			}
			JSONObject theory = read(f), labels = oddLabels(theory);
			TheoryExporter plain = new TheoryExporter(), named = new TheoryExporter();
			unbbayes.prs.mebn.MultiEntityBayesianNetwork before = plain.export(theory, "M"), after = named.export(theory, "M", labels);
			JSONObject attributes = named.getMapping().getJSONObject("attributes");
			for (unbbayes.prs.mebn.ResidentNode node : after.getDomainResidentNodes()) {
				String script = node.getTableFunction();
				if (script == null) {
					continue;
				}
				// put the numbers back, node by node: "Parent = name" in a condition, and the node's own states in the rows
				unbbayes.prs.mebn.ResidentNode old = before.getDomainResidentNode(node.getName());
				List<String> to = TheoryExporter.stateNames(node), from = TheoryExporter.stateNames(old);
				String expected = old.getTableFunction();
				for (String attr : attributes.keySet()) {
					String written = attributes.getJSONObject(attr).getString("written");
					JSONArray states = attributes.getJSONObject(attr).getJSONArray("states");
					for (int k = 0; k < states.length(); k++) {
						expected = expected.replaceAll("\\b" + written + " = " + written + "_s" + k + "\\b",
								written + " = " + states.getJSONObject(k).getString("written"));
					}
				}
				for (int k = 0; k < to.size(); k++) {
					expected = expected.replaceAll("(?<!= )\\b" + from.get(k) + "\\b", to.get(k));
				}
				assertEquals(dir.getName() + ": " + node.getName(), expected, script);
				checked++;
			}
		}
		assertTrue("scripts compared: " + checked, checked > 100);
	}
}
