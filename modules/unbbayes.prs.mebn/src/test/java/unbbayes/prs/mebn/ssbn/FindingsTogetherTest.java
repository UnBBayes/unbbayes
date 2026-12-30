package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Collections;

import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.ErrorCode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/** Findings that can't all be true are refused, whatever the question asks (#4652). */
public class FindingsTogetherTest extends NumberTestModel {

	/** Bell is true exactly when Alarm is; Weather has nothing to do with either. */
	@Before
	public void model() throws Exception {
		type("T", "T0");
		MFragOf alarm = mfrag("Alarms", "x:T");
		ResidentNode cause = alarm.bool("Alarm", "x");
		cause.setTableFunction("[ true = .5, false = .5 ]");
		ResidentNode bell = alarm.bool("Bell", "x");
		alarm.edge(cause, bell);
		bell.setTableFunction("if any x have ( Alarm = true ) [ true = 1, false = 0 ] else [ true = 0, false = 1 ]");
		mfrag("Sky", "y:T").bool("Weather", "y").setTableFunction("[ true = .2, false = .8 ]");
	}

	private static double weatherTrue(Result result) {
		return result.getAnswers().get(0).getMarginals()[result.getAnswers().get(0).getStates().indexOf("true")];
	}

	private void contradict() {
		find("Alarm", "true", "T0");
		find("Bell", "false", "T0");
	}

	@Test
	public void aQuestionThatTheFindingsDoNotBearOnIsRefused() throws Exception {
		contradict();
		for (String node : new String[] { "Weather", "Alarm", "Bell" }) {
			try {
				run(node, "T0");
				fail(node);
			} catch (HeadlessMebnException e) {
				assertEquals(node, ErrorCode.IMPOSSIBLE_EVIDENCE, e.getCode());
				assertTrue(e.getMessage(), e.getMessage().contains("Bell"));
			}
		}
	}

	@Test
	public void findingsThatCanBeTrueChangeNothing() throws Exception {
		find("Alarm", "true", "T0");
		find("Bell", "true", "T0");
		Result result = run("Weather", "T0");
		assertEquals(0.2, weatherTrue(result), 1e-6);
		assertTrue(result.getWarnings().toString(), result.getWarnings().isEmpty());
	}

	@Test
	public void aCheckThatIsTooLargeAnswersAndSaysSo() throws Exception {
		contradict();
		Result result = HeadlessMebn.query(new HeadlessMebn.Model(mebn, null, "", ""), null, findings(),
				Collections.singletonList(new Question("Weather", new String[] { "T0" })), new Options().maxCells(3));
		assertEquals(0.2, weatherTrue(result), 1e-6);
		assertTrue(result.getWarnings().toString(), result.getWarnings().toString().contains("weren't checked together"));
	}

	/** The check's network has all findings, so it can be above the limit while the question's is far below it. */
	@Test
	public void aCheckAboveItsLimitLeavesTheQuestionItsNumbers() throws Exception {
		moreCopies();
		for (String node : new String[] { "Alarm", "Bell", "Lamp", "Echo" }) {
			find(node, "true", "T0");
		}
		for (HeadlessMebn.Finding finding : findings()) {
			unbbayes.prs.mebn.RandomVariableFinding added = HeadlessMebn.toFinding(mebn, finding);
			added.getNode().addRandomVariableFinding(added);
		}
		ModelController controller = new ModelController(mebn);
		// each table has 4 cells at most and the question's network 2 in all
		((LaskeySSBNGenerator) controller.getSSBNGenerator()).setMaxJunctionTreeCells(10);
		SSBN answer = controller.query(Collections.singletonList(new MEBNQueryService().createQuery(mebn, "Weather", "T0")));
		ProbabilisticNode weather = (ProbabilisticNode) answer.getProbabilisticNetwork().getNode("Weather__T0");
		for (int i = 0; i < weather.getStatesSize(); i++) {
			assertEquals(weather.getStateAt(i).equals("true") ? 0.2 : 0.8, weather.getMarginalAt(i), 1e-6);
		}
		assertEquals(answer.getWarningList().toString(), 1, answer.getWarningList().stream()
				.filter(warning -> warning.getCode() == SSBNWarning.FINDINGS_NOT_CHECKED).count());
	}

	/** Lamp and Siren both follow Alarm, Echo follows Siren: nothing observed lies between them. */
	private void moreCopies() throws Exception {
		MFragOf more = mfrag("More", "x:T");
		more.bool("Lamp", "x").setTableFunction(copyOf("Alarm"));
		more.bool("Siren", "x").setTableFunction(copyOf("Alarm"));
		more.input("Alarm", "x");
		MFragOf echo = mfrag("Echoes", "x:T");
		echo.bool("Echo", "x").setTableFunction(copyOf("Siren"));
		echo.input("Siren", "x");
	}

	private static String copyOf(String parent) {
		return "if any x have ( " + parent + " = true ) [ true = 1, false = 0 ] else [ true = 0, false = 1 ]";
	}

	private void assertRefused(String... asked) throws Exception {
		for (String node : asked) {
			try {
				run(node, "T0");
				fail(node);
			} catch (HeadlessMebnException e) {
				assertEquals(node, ErrorCode.IMPOSSIBLE_EVIDENCE, e.getCode());
			}
		}
	}

	@Test
	public void findingsOfOneCauseThatIsNotObservedAreRefused() throws Exception {
		moreCopies();
		find("Bell", "true", "T0");
		find("Lamp", "false", "T0");
		assertRefused("Weather", "Bell", "Lamp", "Alarm");
	}

	@Test
	public void findingsWithAnUnobservedNodeBetweenThemAreRefused() throws Exception {
		moreCopies();
		find("Alarm", "true", "T0");
		find("Echo", "false", "T0");
		assertRefused("Weather", "Echo");
	}

	@Test
	public void findingsAddedToALoadedModelAreChecked() throws Exception {
		HeadlessMebn.Model model = new HeadlessMebn.Model(mebn, null, "", "");
		Question weather = new Question("Weather", new String[] { "T0" });
		find("Alarm", "true", "T0");
		HeadlessMebn.query(model, null, null, Collections.singletonList(weather), new Options());
		for (HeadlessMebn.Finding finding : new HeadlessMebn.Finding[] { findings().get(0) }) {
			unbbayes.prs.mebn.RandomVariableFinding added = HeadlessMebn.toFinding(mebn, finding);
			added.getNode().addRandomVariableFinding(added);
		}
		HeadlessMebn.query(model, null, null, Collections.singletonList(weather), new Options());
		unbbayes.prs.mebn.RandomVariableFinding added = HeadlessMebn.toFinding(mebn,
				new HeadlessMebn.Finding("Bell", new String[] { "T0" }, "false"));
		added.getNode().addRandomVariableFinding(added);
		try {
			HeadlessMebn.query(model, null, null, Collections.singletonList(weather), new Options());
			fail();
		} catch (HeadlessMebnException e) {
			assertEquals(e.getMessage(), ErrorCode.IMPOSSIBLE_EVIDENCE, e.getCode());
		}
	}

	@Test
	public void aModelNeverKeepsAnAnswerForTheNextQuestion() throws Exception {
		find("Alarm", "true", "T0");
		HeadlessMebn.Model model = new HeadlessMebn.Model(mebn, null, "", "");
		for (int i = 0; i < 2; i++) {
			HeadlessMebn.query(model, null, findings(), Collections.singletonList(new Question("Weather", new String[] { "T0" })),
					new Options());
		}
		find("Bell", "false", "T0"); // other findings are checked anew
		for (int i = 0; i < 2; i++) { // and it never keeps that findings which can't be true are fine
			for (String node : new String[] { "Alarm", "Weather" }) {
				try {
					HeadlessMebn.query(model, null, findings(), Collections.singletonList(new Question(node, new String[] { "T0" })),
							new Options());
					fail(node);
				} catch (HeadlessMebnException e) {
					assertEquals(ErrorCode.IMPOSSIBLE_EVIDENCE, e.getCode());
				}
			}
		}
	}

	/** A plug-in's algorithm may build the network in its own way, so its findings aren't checked, and the answer says so. */
	@Test
	public void anotherAlgorithmAnswersAndSaysThatTheFindingsWereNotChecked() throws Exception {
		contradict();
		for (HeadlessMebn.Finding finding : findings()) {
			unbbayes.prs.mebn.RandomVariableFinding added = HeadlessMebn.toFinding(mebn, finding);
			added.getNode().addRandomVariableFinding(added);
		}
		ModelController controller = new ModelController(mebn);
		LaskeySSBNGenerator other = new LaskeySSBNGenerator((LaskeyAlgorithmParameters) ((LaskeySSBNGenerator) controller.getSSBNGenerator()).getParameters()) {
		};
		controller.setSSBNGenerator(other);
		SSBN answer = controller.query(Collections.singletonList(new MEBNQueryService().createQuery(mebn, "Weather", "T0")));
		assertFalse(answer.isFindingsImpossible());
		assertEquals(answer.getWarningList().toString(), 1, answer.getWarningList().stream()
				.filter(warning -> warning.getCode() == SSBNWarning.FINDINGS_NOT_CHECKED).count());
	}

	@Test
	public void theWindowsQueryTellsToo() throws Exception {
		contradict();
		for (HeadlessMebn.Finding finding : findings()) {
			unbbayes.prs.mebn.RandomVariableFinding added = HeadlessMebn.toFinding(mebn, finding);
			added.getNode().addRandomVariableFinding(added);
		}
		ModelController controller = new ModelController(mebn);
		SSBN answer = controller.query(Collections.singletonList(new MEBNQueryService().createQuery(mebn, "Weather", "T0")));
		assertTrue(answer.isFindingsImpossible());

		mebn.getDomainResidentNode("Bell").cleanRandomVariableFindingList();
		assertFalse(controller.query(Collections.singletonList(new MEBNQueryService().createQuery(mebn, "Weather", "T0")))
				.isFindingsImpossible());
	}
}
