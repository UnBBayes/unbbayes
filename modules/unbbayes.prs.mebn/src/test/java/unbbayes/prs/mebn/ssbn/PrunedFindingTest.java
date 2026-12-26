package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;

/**
 * A finding that lost a parent when the network was pruned (#4173). {@code ZoneEShips(Z0) = C1} is possible, but without its parent
 * {@code ZoneNature(Z0)} the script takes its last {@code else}, where C1 has the probability 0, and MEBN called the findings impossible.
 */
public class PrunedFindingTest {

	private static final String[] BOTH = { "DangerToSelf,ST0,T0", "DangerToSelf,ST0,T1", "ItExists,ST0", "ItExists,ST1", "ZoneEShips,Z0", "SRDistance,R0,T0",
			"SRDistance,R0,T1", "SRClass,R0,T0", "SRClass,R0,T1" };

	private static List<String> different(String base, String... more) throws Exception {
		File examples = new File("../../examples/mebn/StarTrek");
		HeadlessMebn.Model model = HeadlessMebn.load(new File(examples, "StarTrek_Simple_TwoSTs.ubf"), new File(examples, base));
		List<String> questions = new ArrayList<String>(java.util.Arrays.asList(BOTH));
		Collections.addAll(questions, more);
		List<String> stopped = new ArrayList<String>();
		for (String each : questions) {
			String[] parts = each.split(",");
			List<Question> question = Collections.singletonList(new Question(parts[0], java.util.Arrays.copyOfRange(parts, 1, parts.length)));
			Answer whole = HeadlessMebn.query(model, Collections.<Finding>emptyList(), question, new Options().prune(false)).getAnswers().get(0);
			try {
				Answer pruned = HeadlessMebn.query(model, Collections.<Finding>emptyList(), question, new Options()).getAnswers().get(0);
				assertArrayEquals(each, whole.getMarginals(), pruned.getMarginals(), 1e-5f);
			} catch (HeadlessMebn.HeadlessMebnException e) {
				stopped.add(each + ": " + e.getMessage());
			}
		}
		return stopped;
	}

	@Test
	public void possibleFindingsStayPossible() throws Exception {
		assertEquals(Collections.emptyList(), different("KnowledgeBase_Simple_HP_ST1_T1.plm", "OperatorSpecies,ST1", "CloakMode,ST1", "StarshipClass,ST1"));
		assertEquals(Collections.emptyList(), different("KnowledgeBase_Simple_HP_ST4_T1.plm", "ZoneFShips,Z0"));
	}
}
