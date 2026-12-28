package unbbayes.prs.mebn.compiler.lpd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/**
 * Every script of the shipped example models compiles without a warning, except the ones named here with the reason (#3149). A new
 * example with a broken script fails this test, and so does an exception that is no longer needed.
 *
 * <p>The models are those of the golden tests' list, which {@code MebnExampleListTest} keeps complete. The ones that list excludes need
 * another module's plug-in to load.</p>
 */
public class ShippedScriptsTest {

	/** "model node" to the reason, for the scripts that do not compile. */
	private static final Map<String, String> REFUSED = new TreeMap<String, String>();
	/** "model node" to the reason, for the scripts that compile with a warning, such as an "if" that can never apply. */
	private static final Map<String, String> WARNED = new TreeMap<String, String>();

	static {
		REFUSED.put("examples/mebn/WineAndPizza/WineAndPizza.ubf WineSugar",
				"the author's placeholder \"formula\" stands for three probabilities");
		REFUSED.put("examples/mebn/WineAndPizza/WineAndPizza_Recursion.ubf WineType",
				"no final else, and no other model says which probabilities it needs");
		REFUSED.put("examples/mebn/WineAndPizza/WineAndPizza_Recursion.ubf OriginCountry",
				"no final else, and no other model says which probabilities it needs");
	}

	@Test
	public void everyScriptCompilesExceptTheNamedOnes() throws Exception {
		Set<String> models = new TreeSet<String>();
		JSONArray cases = new JSONObject(new String(Files.readAllBytes(Paths.get("src/test/resources/golden/cases.json")),
				StandardCharsets.UTF_8)).getJSONArray("cases");
		for (int i = 0; i < cases.length(); i++) {
			models.add(cases.getJSONObject(i).getString("model"));
		}
		Set<String> refused = new TreeSet<String>();
		Set<String> warned = new TreeSet<String>();
		int scripts = 0;
		for (String model : models) {
			for (MFrag mfrag : UbfIO.getInstance().loadMebn(new File("../..", model)).getMFragList()) {
				for (ResidentNode node : mfrag.getResidentNodeList()) {
					String script = node.getTableFunction();
					if (script == null || script.trim().isEmpty()) {
						continue;
					}
					scripts++;
					if (!LpdParserTest.compiles(node, script)) {
						refused.add(model + " " + node.getName());
					} else if (!LpdChecker.warnings(script, node).isEmpty()) {
						warned.add(model + " " + node.getName());
					}
				}
			}
		}
		assertEquals("scripts that do not compile", String.join("\n", REFUSED.keySet()), String.join("\n", refused));
		assertEquals("scripts that compile with a warning", String.join("\n", WARNED.keySet()), String.join("\n", warned));
		assertTrue("the test must see the examples' scripts: " + scripts, scripts > 400);
	}

	/**
	 * Every script that compiles translates to LPD 2 (#3164), in every model file that this plug-in reads; the scripts that the
	 * translation warns about are these. PR-OWL 2 files need another plug-in: docs/design/lpd2.md says what a run on them found.
	 */
	@Test
	public void everyValidScriptTranslates() throws Exception {
		List<File> models;
		try (Stream<Path> files = Files.walk(Paths.get("../.."))) {
			models = files.map(Path::toFile).filter(f -> f.getName().endsWith(".ubf") && !f.getPath().contains(File.separator + "target" + File.separator))
					.sorted().collect(Collectors.toList());
		}
		Set<String> translated = new HashSet<String>();
		Set<String> stay = new TreeSet<String>();
		Set<String> canChange = new TreeSet<String>();
		Set<String> several = new TreeSet<String>();
		for (File model : models) {
			MultiEntityBayesianNetwork mebn;
			try {
				mebn = UbfIO.getInstance().loadMebn(model);
			} catch (IOException e) {
				continue; // PR-OWL 2, or a broken file
			}
			for (MFrag mfrag : mebn.getMFragList()) {
				for (ResidentNode node : mfrag.getResidentNodeList()) {
					String script = node.getTableFunction();
					if (script == null || script.trim().isEmpty() || !LpdParserTest.compiles(node, script)) {
						continue;
					}
					if (Lpd2Parser.isLpd2(script)) {
						continue; // nothing to translate, as in ServerRoom (#2595)
					}
					Lpd2Translator.Result result = Lpd2Translator.translate(script, node);
					if (result.getScript() == null) {
						stay.add(model + " " + node.getName() + ": " + result.getReason());
					}
					translated.add(script);
					for (LpdDiagnostic warning : result.getWarnings()) {
						if (warning.getCode() == LpdDiagnostic.Code.CAN_CHANGE) {
							canChange.add(model.getName() + " " + node.getName());
						} else if (warning.getCode() == LpdDiagnostic.Code.SEVERAL_PARENTS) {
							several.add(model.getName() + " " + node.getName());
						}
					}
				}
			}
		}
		assertEquals("scripts that don't translate", "", String.join("\n", stay));
		assertTrue("different scripts: " + translated.size(), translated.size() > 220);
		assertEquals("scripts that can change", String.join("\n",
				"FraudInPublicProcurement-v02.ubf HasCleanHistory",
				"FraudInPublicProcurement-v03.ubf hasCleanHistory",
				"FraudInPublicProcurement-v03.ubf isCompetitionCompromised",
				"FraudInPublicProcurement-v03.ubf isFrontFor",
				"FraudInPublicProcurement-v04.ubf hasCleanHistory",
				"FraudInPublicProcurement-v04.ubf isCompetitionCompromised",
				"FraudInPublicProcurement-v04.ubf isFrontFor",
				"FraudInPublicProcurement.ubf HasCleanHistory",
				"Licitacao_Indices.ubf DirecionamentoDaLicitacao",
				"Procurement_Indexes_EvidenceAsParent.ubf IsProcurementDirected",
				"StarTrek.ubf DangerToSelf",
				"VehicleIdentification_extended.ubf ImageTypeReport", "example.ubf CardinalityExample", "or.ubf OR"),
				String.join("\n", canChange));
		Set<String> lahore = new TreeSet<String>(); // "if any agt.loc1 have ( AgentAt = true )" is either place, and SNRelated is alike
		for (String version : new String[] { "", "32", "33", "34", "35", "36", "37", "38", "39" }) {
			lahore.add("LahoreBombing" + version + ".ubf LocationConstraint");
			lahore.add("LahoreBombing" + version + ".ubf SNRelated");
		}
		assertEquals("scripts with a name for several parents", String.join("\n", lahore), String.join("\n", several));
	}
}
