package unbbayes.prs.mebn.golden;

import java.util.Collection;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

/**
 * Part 2 of the golden tests of the shipped MEBN examples: the same test as {@link MebnExampleGoldenTest}, on the other half
 * of the cases, in a class of its own so that the module's second Surefire fork runs it at the same time (#2689). See
 * {@link MebnExampleGoldenTest} for what a case checks and how to regenerate the expected files.
 */
@RunWith(Parameterized.class)
public class MebnExampleGoldenPart2Test {

	private final JSONObject golden;

	/** @param id the case id, for the test name; @param golden the case entry */
	public MebnExampleGoldenPart2Test(String id, JSONObject golden) {
		this.golden = golden;
	}

	/** @return one {id, case} pair per case of part 2 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> cases() throws Exception {
		return MebnExampleGoldenTest.part(2);
	}

	/** The engine's answers to the case's questions equal the expected file's. */
	@Test
	public void answersMatchTheExpectedFile() throws Exception {
		MebnExampleGoldenTest.check(golden);
	}
}
