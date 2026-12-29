package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.SENController;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** What the status line of a copy says about its algorithm (#4415). It needs no display. */
public class OpenCopySettingsTest {

	/** Like a plug-in's algorithm with a setting, here the number of samples. */
	public static class WithSettings extends JunctionTreeAlgorithm {
		int samples = 1000;

		@Override
		public String getName() {
			return "Sampler";
		}
	}

	/** The copy can't make one anew. */
	public static final class NotToBeMade extends WithSettings {
		NotToBeMade(int samples) {
			this.samples = samples;
		}
	}

	private Locale locale;

	@Before
	public void inEnglish() {
		locale = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void back() {
		Locale.setDefault(locale);
	}

	private static NetworkWindow window() {
		ProbabilisticNetwork network = new ProbabilisticNetwork("one");
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A");
		node.appendState("s0");
		node.appendState("s1");
		node.getProbabilityFunction().addVariable(node);
		node.getProbabilityFunction().setValues(new float[] { .5f, .5f });
		network.addNode(node);
		return new NetworkWindow(network);
	}

	/** @return the status line of the copy, after it was compiled if the original is */
	private static String statusOfCopy(JunctionTreeAlgorithm algorithm, boolean compiled) throws Throwable {
		String[] status = new String[1];
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow original = window();
			original.getController().setInferenceAlgorithm(algorithm);
			if (compiled) {
				assertTrue(original.getController().compileNetwork());
				original.changeToPNCompilationPane();
			}
			NetworkWindow copy = window();
			original.getController().getSENController().copyEvidenceTo(copy.getController().getSENController());
			if (compiled) {
				assertTrue(copy.getController().compileNetwork());
				copy.changeToPNCompilationPane();
			}
			status[0] = copy.getStatus().getText();
		});
		return status[0];
	}

	@Test
	public void theSettingsAreTheUsualOnes() throws Throwable {
		WithSettings changed = new WithSettings();
		changed.samples = 5;
		String status = statusOfCopy(changed, true);
		assertTrue(status, status.startsWith("This copy uses Sampler with its usual settings. "));
		assertEquals("This copy uses Sampler with its usual settings.", statusOfCopy(changed, false));
	}

	@Test
	public void anotherAlgorithm() throws Throwable {
		String status = statusOfCopy(new NotToBeMade(5), true);
		assertTrue(status, status.startsWith("This copy uses " + new JunctionTreeAlgorithm().getName() + ", not Sampler. "));
	}

	/** The user can pick another algorithm after that, and the text would be about one that the copy doesn't use. */
	@Test
	public void nothingIsSaidAfterAFailedCompilation() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow original = window();
			original.getController().setInferenceAlgorithm(new WithSettings());
			assertTrue(original.getController().compileNetwork());
			original.changeToPNCompilationPane();
			NetworkWindow copy = window();
			SENController there = copy.getController().getSENController();
			original.getController().getSENController().copyEvidenceTo(there);
			there.setErrorReporter((title, message) -> { });
			there.compilationFailed(new Exception("as if the first compilation failed"));
			copy.getController().setInferenceAlgorithm(new JunctionTreeAlgorithm());
			assertTrue(copy.getController().compileNetwork());
			copy.changeToPNCompilationPane();
			String status = copy.getStatus().getText();
			assertFalse(status, status.contains("This copy"));
		});
	}

	@Test
	public void theJunctionTreeHasNothingToSay() throws Throwable {
		String status = statusOfCopy(new JunctionTreeAlgorithm(), true);
		assertFalse(status, status.contains("This copy"));
	}
}
