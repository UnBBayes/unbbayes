package unbbayes.docs;

import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

/**
 * Docs guard for the cancel feature of issue #1687 in {@code docs/tutorials/learning-api.md}, issue #2227.
 * <p>
 * The audit of #2227 found the cancel text missing from the released docs (it was added to main only after the
 * learning-v1.15.0 tag). This test keeps the section from silently disappearing again before the 4.50.0 docs
 * deploy: it reads the section "Stop a search that runs too long" and requires the exact claims the issue names,
 * for <em>both</em> searches that support cancellation, {@code K2} and the old {@code HillClimbing} class, plus
 * the runnable {@code CancelLearning} example and the output it shows. The example itself is run by
 * {@code tools/plugin-check/run-api-tutorials.sh}; this test checks the prose around it, which that script does
 * not read.
 */
public class LearningApiCancelPageTest {

	private static final String PAGE = "docs/tutorials/learning-api.md";
	private static final String HEADING = "## Stop a search that runs too long";

	private String section;

	/** Reads the page and cuts out the cancel section, up to the next {@code ##} heading. */
	@Before
	public void readCancelSection() throws IOException {
		List<String> lines = TutorialPage.read(PAGE).lines();
		List<String> found = new ArrayList<String>();
		boolean inSection = false;
		for (String line : lines) {
			if (line.trim().equals(HEADING)) {
				inSection = true;
			} else if (inSection && line.startsWith("## ")) {
				break;
			}
			if (inSection) {
				found.add(line);
			}
		}
		assertTrue(PAGE + " must carry the heading \"" + HEADING + "\" (#1687, #2227)", inSection);
		section = String.join(" ", found).replaceAll("\\s+", " ");
	}

	/** The section covers both cancellable searches, not only the K2 example it runs. */
	@Test
	public void bothK2AndHillClimbingCanBeStopped() {
		assertTrue(PAGE + ": the cancel section must name K2", section.contains("`K2`"));
		assertTrue(PAGE + ": the cancel section must name the old HillClimbing class",
				section.contains("the old `HillClimbing` class"));
		assertTrue(PAGE + ": the cancel section must link the issue #1687",
				section.contains("https://github.com/UnBBayes/unbbayes/issues/1687"));
		assertTrue(PAGE + ": the cancel section must say since which version",
				section.contains("Since version 1.15.0"));
	}

	/** The mechanism the section documents: a CancelFlag, checked before every score, then the exception. */
	@Test
	public void cancelFlagAndExceptionAreDocumented() {
		assertTrue(PAGE + ": the section must document giving the constructor a CancelFlag",
				section.contains("Give the constructor a `CancelFlag`"));
		assertTrue(PAGE + ": the section must document calling cancel() from any thread",
				section.contains("call `cancel()` on it from any thread"));
		assertTrue(PAGE + ": the section must say the search checks the flag before every score",
				section.contains("The search checks the flag before every score"));
		assertTrue(PAGE + ": the section must name the exception thrown after cancelling",
				section.contains("`LearningCancelledException`"));
		assertTrue(PAGE + ": the section must say parent lists are restored before the throw",
				section.contains("puts every variable's parent list back as it was"));
	}

	/** The runnable example: a pre-cancelled flag stops K2 at its first score, then K2 runs to the end. */
	@Test
	public void cancelExampleAndItsOutputAreShown() {
		assertTrue(PAGE + ": the section must show the CancelLearning program",
				section.contains("api-tutorial: plugin=unbbayes.learning main=CancelLearning"));
		assertTrue(PAGE + ": the example must pass the flag to K2",
				section.contains("new K2(variables, reader.getMatrix(), reader.getRepeatingRows(), reader.getCaseNumber(),"));
		assertTrue(PAGE + ": the example must show the cancelled run leaving no arcs behind",
				section.contains("The learning was cancelled; arcs left behind: 0"));
		assertTrue(PAGE + ": the example must show the uncancelled run finishing",
				section.contains("K2 finished with 7 arcs"));
	}
}
