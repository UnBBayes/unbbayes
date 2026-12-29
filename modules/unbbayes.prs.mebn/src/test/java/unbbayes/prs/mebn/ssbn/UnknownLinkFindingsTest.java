package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;

import org.junit.Test;

import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;

/** An unknown link (#4173) with a condition that is written twice, with an uncertain finding on the link, and with a number behind it. */
public class UnknownLinkFindingsTest extends NumberTestModel {

	private static final double WINDY = .8, CALM = .1;
	private ResidentNode goal;
	private MFragOf flight;

	/** The table of Goal says A1 with 0.7. */
	private void model(boolean number) throws Exception {
		type("Airport", "A1", "A2");
		type("Flight", "F1");
		MFragOf airport = mfrag("Airport_MFrag", "p:Airport");
		if (number) {
			airport.number("Wind", "Real", "p").setTableFunction("lpd2 normal(20, 5)");
		} else {
			airport.bool("Windy", "p").setTableFunction("lpd2 { true: 0.5, rest }");
		}
		goal = mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g");
		goal.setTableFunction("lpd2 { A1: 0.7, rest }");
		flight = mfrag("Flight_MFrag", "f:Flight", "a:Airport");
		flight.bool("Delay", "f").setTableFunction("lpd2 case { any { a : " + (number ? "Wind(a) > 30" : "Windy(a)") + " } -> { true: 0.8, rest }; else -> { true: 0.1, rest } }");
		flight.input(number ? "Wind" : "Windy", "a");
		flight.link("a", "Goal", "f");
		if (!number) {
			find("Windy", "true", "A1");
			find("Windy", "false", "A2");
		}
	}

	private void uncertain(boolean likelihood, float first, float second) {
		ObjectEntityInstance f1 = mebn.getObjectEntityContainer().getEntityInstanceByName("F1");
		goal.addRandomVariableFinding(new RandomVariableFinding(goal, new ObjectEntityInstance[] { f1 },
				new SoftEvidenceEntity("uncertain", Arrays.asList(first, second), likelihood), mebn));
	}

	private void answers(double right) throws Exception {
		assertEquals(right, ask("Delay", "F1").getMarginal("true"), 1e-6);
	}

	/** MEBN Learning 0.4.0 saved some conditions twice, on purpose. */
	@Test
	public void aConditionThatIsWrittenTwiceChangesNothing() throws Exception {
		model(false);
		answers(.59); // on the guide's page, by hand .7 * .8 + .3 * .1
		flight.link("a", "Goal", "f");
		answers(.7 * WINDY + .3 * CALM);
		flight.linkReversed("a", "Goal", "f");
		answers(.7 * WINDY + .3 * CALM);
	}

	/** The guide's page has this number too. */
	@Test
	public void withoutATableEachAirportCountsTheSame() throws Exception {
		model(false);
		goal.setTableFunction("");
		answers(.45);
	}

	@Test
	public void aLikelihoodOnTheLinkCountsWithItsTable() throws Exception {
		model(false);
		uncertain(true, .2f, .6f);
		double first = .7 * .2, second = .3 * .6;
		answers((first * WINDY + second * CALM) / (first + second));
		find("Delay", "true", "F1");
		assertEquals(first * WINDY / (first * WINDY + second * CALM), ask("Goal", "F1").getMarginal("A1"), 1e-6);
	}

	@Test
	public void newProbabilitiesForTheLinkReplaceItsTable() throws Exception {
		model(false);
		uncertain(false, .25f, .75f);
		answers(.25 * WINDY + .75 * CALM);
	}

	@Test
	public void aNumberBehindTheLink() throws Exception {
		model(true);
		find("Wind", "10", "A2");
		double above30 = 0.022750131948; // two standard deviations
		answers(.7 * (above30 * WINDY + (1 - above30) * CALM) + .3 * CALM);
		find("Wind", "35", "A1");
		answers(.7 * WINDY + .3 * CALM);
	}
}
