package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.junit.Test;

import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/** The StarTrek example against a calculation without MEBN (#4173). An answer that isn't right has to say so. */
public class StarTrekWithoutMebnTest {

	@Test
	public void eachAnswerIsRightOrWarns() throws Exception {
		Locale before = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
		int right = 0, needless = 0;
		List<String> warned = new ArrayList<String>(), wrong = new ArrayList<String>();
		try (BufferedReader in = new BufferedReader(new InputStreamReader(getClass().getResourceAsStream("/unknownlinks/startrek-right.txt"), StandardCharsets.UTF_8))) {
			String situation = "";
			HeadlessMebn.Model model = null;
			for (String line = in.readLine(); line != null; line = in.readLine()) {
				if (line.startsWith("#")) {
					continue;
				}
				String[] parts = line.split(" ");
				if (!parts[0].equals(situation)) {
					situation = parts[0];
					model = HeadlessMebn.load(new File("../../examples/mebn/StarTrek/StarTrek.ubf"), new File("../../examples/mebn/StarTrek/KnowledgeBase_Situation" + situation + ".plm"));
				}
				Result result = HeadlessMebn.query(model, Collections.<Finding>emptyList(),
						Collections.singletonList(new Question(parts[1], parts[2].split(","))), new Options());
				double[] answer = result.getAnswers().get(0).getMarginals();
				assertEquals(line, parts.length - 3, answer.length);
				double most = 0;
				for (int i = 0; i < answer.length; i++) {
					most = Math.max(most, Math.abs(answer[i] - Double.parseDouble(parts[3 + i])));
				}
				if (most < 2e-6) {
					right++;
					needless += result.getWarnings().stream().anyMatch(text -> text.startsWith("MEBN left ")) ? 1 : 0;
				} else {
					(result.getWarnings().stream().anyMatch(text -> text.startsWith("MEBN left ")) ? warned : wrong)
							.add("Situation " + situation + " " + parts[1] + "(" + parts[2] + ")");
				}
			}
		} finally {
			Locale.setDefault(before);
		}
		assertTrue("wrong without a warning: " + wrong, wrong.isEmpty());
		System.out.println(right + " right (" + needless + " of them with a warning), " + warned.size() + " with a warning: " + warned);
		// this network is too large with every starship that may be in the zone
		assertEquals(Collections.singletonList("Situation 6 ZoneMD(Z0,T1)"), warned);
		assertEquals(203, right);
		assertTrue(needless + " right answers with a warning", needless <= 2);
	}
}
