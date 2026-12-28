package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Model;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/**
 * An answer warns about a table that names a variable its MFrag doesn't have (#3472). Before #3253 a renamed variable left such
 * tables behind: they compile, but the evidence they should read counts for nothing.
 */
public class UnknownVariableWarningTest {

	private static final File VEHICLES = new File("../../examples/mebn/VehicleIdentification");
	private static final File FACTS = new File(VEHICLES, "VehicleIdentification.plm");
	private static final Question OBJECT = new Question("ObjectType", "Obj1");

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static Result ask(File file, Question question) throws Exception {
		Model model = HeadlessMebn.load(file, FACTS);
		return HeadlessMebn.query(model, Collections.<Finding>emptyList(), Arrays.asList(question));
	}

	/** @return a file of the example in which MTI's table has the name that a variable had before it was renamed */
	private File withAnOldName() throws Exception {
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(new File(VEHICLES, "VehicleIdentification.ubf"));
		ResidentNode mti = mebn.getDomainResidentNode("MTI");
		String table = mti.getTableFunction();
		String old = table.replaceAll("\\bobj\\b", "vehicle");
		assertNotEquals("the table names obj", table, old);
		mti.setTableFunction(old);
		File file = new File(folder.getRoot(), "OldName.ubf");
		UbfIO.getInstance().saveMebn(file, mebn);
		return file;
	}

	@Test
	public void theAnswerNamesTheTableAndTheVariable() throws Exception {
		Result right = ask(new File(VEHICLES, "VehicleIdentification.ubf"), OBJECT);
		assertEquals(Collections.emptyList(), right.getWarnings());
		assertFalse(right.toJson(), right.toJson().contains("warnings"));

		Result wrong = ask(withAnOldName(), OBJECT);
		// the reason for the warning: an answer comes, and it is another one
		assertNotEquals(right.getAnswers().get(0).getMarginal("Tracked"), wrong.getAnswers().get(0).getMarginal("Tracked"), 0.01);
		assertEquals(wrong.getWarnings().toString(), 1, wrong.getWarnings().size());
		String warning = wrong.getWarnings().get(0);
		assertTrue(warning, warning.contains("MTI") && warning.contains("Speed_MFrag") && warning.contains("'vehicle'"));
		assertTrue(wrong.toJson(), wrong.toJson().contains(",\"warnings\":[\"") && wrong.toJson().contains("],\"answers\":["));
	}

	/** Terrain is a fact of the file, so its answer doesn't come from MTI's table. */
	@Test
	public void aTableThatTheAnswerDoesNotUseGivesNoWarning() throws Exception {
		assertEquals(Collections.emptyList(), ask(withAnOldName(), new Question("TerrainType", "Rgn1")).getWarnings());
	}

	/** The warning window lists it, as it lists the other warnings of a query. */
	@Test
	public void theWarningWindowShowsIt() throws Exception {
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(withAnOldName());
		MEBNQueryService service = new MEBNQueryService();
		// an algorithm that doesn't say which nodes it used: all tables of the model are looked at
		SSBN ssbn = service.generateSSBN(Arrays.asList(service.createQuery(mebn, "ObjectType", "Obj1")), null,
				new unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator(new unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters()) {
			@Override
			public SSBN generateSSBN(java.util.List<Query> queries, unbbayes.prs.mebn.kb.KnowledgeBase knowledgeBase) {
				return new SSBN();
			}
		});
		assertEquals(1, ssbn.getWarningList().size());
		assertEquals(SSBNWarning.UNKNOWN_VARIABLE_IN_TABLE, ssbn.getWarningList().get(0).getCode());
		unbbayes.gui.mebn.WarningPanel panel = new unbbayes.gui.mebn.WarningPanel(null);
		panel.setListWarningAndUpdateText(ssbn.getWarningList());
		String text = panel.getDescriptionText();
		assertTrue(text, text.contains("MTI") && text.contains("'vehicle'"));
	}
}
