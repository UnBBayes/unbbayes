package unbbayes.prs.mebn.compiler.lpd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.gui.mebn.WarningPanel;
import unbbayes.prs.mebn.compiler.lpd.LpdTableWarning.Kind;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Model;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.SSBNWarning;

/** The messages about the tables in LPD 2 stay short, whatever the size of the network (#3786). */
public class LpdTableWarningTest {

	private static LpdTableWarning warning(Kind kind, String node, List<String> entities, String... place) {
		return new LpdTableWarning(kind, "Danger", node, entities, place);
	}

	private static List<LpdTableWarning> ofNodes(int nodes) {
		List<LpdTableWarning> all = new ArrayList<LpdTableWarning>();
		for (int i = 0; i < nodes; i++) {
			String node = "Danger(ST" + i + ")";
			all.add(warning(Kind.BuiltWithoutParent, node, Collections.<String>emptyList(), "2", "Alert(s)"));
			all.add(warning(Kind.AllOverNothing, node, Collections.<String>emptyList(), "3", "all { st : B(st) }"));
			all.add(warning(Kind.LeftOut, node, Arrays.asList("X" + i, "Y" + i), "4", "any { st : A(st) and B(st) }", "B(st)"));
			all.add(warning(Kind.BuiltWithoutEntity, node, Collections.<String>emptyList(), "5", "L9", "Place", "Location(s)"));
		}
		return all;
	}

	private static final String MISSING = "Table of 'Danger', line 5: the model has no entity 'L9' of the type 'Place', so 'Location(s)' is never 'L9' here.";

	@Test
	public void oneNode() {
		assertEquals(Arrays.asList(MISSING,
				"Table of 'Danger(ST0)', line 2: 'Alert(s)' is not in the network, so the whole condition doesn't hold.",
				"Table of 'Danger(ST0)', line 3: 'all { st : B(st) }' is true because there is nothing to check.",
				"Table of 'Danger(ST0)', line 4: 'any { st : A(st) and B(st) }' leaves out X0 and Y0, because 'B(st)' is not in the network for them."),
				LpdTableWarning.texts(ofNodes(1)));
	}

	@Test
	public void aFewHundredNodesShareTheirMessages() {
		String nodes = "Danger(ST0), Danger(ST1), Danger(ST2), Danger(ST3), Danger(ST4) and 495 more";
		assertEquals(Arrays.asList(MISSING,
				"Table of 'Danger', line 2: 'Alert(s)' is not in the network for " + nodes + ", so the whole condition doesn't hold for those nodes.",
				"Table of 'Danger', line 3: 'all { st : B(st) }' is true for " + nodes + ", because there is nothing to check.",
				"Table of 'Danger', line 4: 'any { st : A(st) and B(st) }' leaves out entities, because 'B(st)' is not in the network for them."
						+ " This happens in " + nodes + ". For example, Danger(ST0) leaves out X0 and Y0."),
				LpdTableWarning.texts(ofNodes(500)));
	}

	/** The parts of one node's table can leave out different entities. */
	@Test
	public void oneNodeInParts() {
		assertEquals(Arrays.asList("Table of 'Danger(ST0)', line 4: 'A' leaves out X1, X2 and X3, because 'B(st)' is not in the network for them."),
				LpdTableWarning.texts(Arrays.asList(warning(Kind.LeftOut, "Danger(ST0)", Arrays.asList("X1", "X2"), "4", "A", "B(st)"),
						warning(Kind.LeftOut, "Danger(ST0)", Arrays.asList("X2", "X3"), "4", "A", "B(st)"))));
	}

	/** Another line, or another node of the model, has a message of its own. */
	@Test
	public void otherPlaces() {
		assertEquals(3, LpdTableWarning.texts(Arrays.asList(warning(Kind.AllOverNothing, "Danger(ST0)", Collections.<String>emptyList(), "2", "A"),
				warning(Kind.AllOverNothing, "Danger(ST0)", Collections.<String>emptyList(), "3", "A"),
				new LpdTableWarning(Kind.AllOverNothing, "Harm", "Harm(ST0)", Collections.<String>emptyList(), "2", "A"))).size());
	}

	/** A question with 200 time steps: the API's result and the window have one line about the tables. */
	@Test
	public void aQuestionWithHundredsOfNodes() throws Exception {
		String folder = "examples/mebn/StarTrek/";
		Model model = HeadlessMebn.load(new File(folder + "StarTrek.ubf"), new File(folder + "KnowledgeBase_Situation1.plm"));
		model.getMebn().getDomainResidentNode("ZoneMD").setTableFunction("lpd2\ncase {\n  any { tPrev : ZoneMD(z, tPrev) = Low } -> { Low: .6, rest };\n"
				+ "  all { r in SensorReport : r = r } -> { Low: .5, rest };\n  else -> { rest }\n}"); // no parent is about a report
		List<String> steps = new ArrayList<String>(); // the knowledge base has T0 to T3
		for (int i = 4; i < 200; i++) {
			steps.add("T" + i);
		}
		HeadlessMebn.Result result = HeadlessMebn.query(model, Collections.singletonMap("TimeStep", steps), null,
				Arrays.asList(new Question("ZoneMD", "Z0", "T199")), new HeadlessMebn.Options());
		List<String> texts = new ArrayList<String>(result.getWarnings());
		texts.removeIf(each -> each.startsWith("Nobody knows StarshipZone(ST0)")); // it counts wherever it may be (#4183)
		assertEquals(texts.toString(), 1, texts.size());
		String text = texts.get(0);
		assertTrue(text, text.contains("line 4: 'all { r in SensorReport : r = r }' is true for ZoneMD(Z0, ") && text.contains(" and 196 more, because"));
		assertEquals(text, 3, text.split("\n").length);
		WarningPanel window = new WarningPanel(null);
		window.setListWarningAndUpdateText(Arrays.asList(new SSBNWarning(SSBNWarning.TABLE_WARNINGS, null, null,
				LpdTableWarning.texts(ofNodes(500)).toArray())));
		assertTrue(window.getDescriptionText(), window.getDescriptionText().split("\n").length < 12);
	}
}
