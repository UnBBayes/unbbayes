package unbbayes.io.mebn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.rules.Timeout;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.ssbn.StepOrder;
import unbbayes.prs.mebn.ssbn.exception.ImplementationRestrictionException;

/**
 * A .ubf file whose last line isn't finished, by a text editor or a broken copy, opens or fails, and never hangs (#3499). When it
 * opens, the user hears what is missing, and no step is lost (#3584).
 */
public class UbfCutOffTest {

	private static final File EXAMPLES = new File("../../examples/mebn/StarTrek");

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** A loop that never ends fails here instead of stopping the whole Build. */
	@Rule
	public Timeout limit = new Timeout(60, TimeUnit.SECONDS);

	private String text;

	@Before
	public void copyTheExample() throws IOException {
		Files.copy(new File(EXAMPLES, "StarTrek.owl").toPath(), new File(folder.getRoot(), "StarTrek.owl").toPath());
		text = new String(Files.readAllBytes(new File(EXAMPLES, "StarTrek.ubf").toPath()), StandardCharsets.ISO_8859_1);
	}

	private MultiEntityBayesianNetwork open(String ubf) throws Exception {
		File file = new File(folder.getRoot(), "Cut.ubf");
		Files.write(file.toPath(), ubf.getBytes(StandardCharsets.ISO_8859_1));
		return UbfIO.getInstance().loadMebn(file);
	}

	/** @return the .ubf that the model is saved as */
	private byte[] saved(MultiEntityBayesianNetwork model) throws Exception {
		File file = new File(folder.getRoot(), "Saved.ubf");
		UbfIO.getInstance().saveMebn(file, model);
		return Files.readAllBytes(file.toPath());
	}

	@Test
	public void aFileWithoutItsLastLineBreakIsTheSameModel() throws Exception {
		String without = text.replaceAll("\\s+$", "");
		assertTrue("the last line has the steps: " + without, without.endsWith("Instances=T0,T1,T2,T3"));
		assertArrayEquals(saved(open(without + "\n")), saved(open(without)));
	}

	/** The first line of each kind, cut after its word, after the sign, inside the value and before the line break. */
	@Test
	public void aFileThatEndsInsideAnyLineOpensOrFails() throws Exception {
		Set<String> words = new LinkedHashSet<String>();
		Set<Integer> cuts = new TreeSet<Integer>();
		cuts.add(0);
		int at = 0;
		for (String line : text.split("(?<=\n)")) {
			int sign = line.indexOf('=');
			if (sign > 0 && words.add(line.substring(0, sign))) {
				int end = line.replaceAll("[\r\n]+$", "").length();
				cuts.add(at + sign);
				cuts.add(at + sign + 1);
				cuts.add(at + (sign + 1 + end) / 2);
				cuts.add(at + end);
			}
			at += line.length();
		}
		assertTrue("kinds of lines: " + words, words.contains("Color") && words.contains("Instances") && words.contains("NextEntity"));
		for (int cut : cuts) {
			try {
				assertNotNull(open(text.substring(0, cut)));
			} catch (IOException e) {
				assertNotNull("cut at " + cut, e.getMessage());
			}
		}
	}

	/** @return the steps in their order; each one has "<" before it when it is linked to the one before, else "|" */
	private static String steps(MultiEntityBayesianNetwork model, String type) {
		StringBuilder steps = new StringBuilder();
		for (ObjectEntityInstanceOrdereable step : ObjectEntityInstanceOrdereable
				.inOrder(model.getObjectEntityContainer().getObjectEntityByName(type))) {
			steps.append(step.getPrev() == null ? "|" : "<").append(step.getName());
		}
		return steps.toString();
	}

	private void notInOrder(String ubf, String steps, String named) throws Exception {
		MultiEntityBayesianNetwork model = open(ubf);
		assertEquals(steps, steps(model, "TimeStep"));
		assertEquals(model.getOpeningNotices().toString(), 1, model.getOpeningNotices().size());
		assertTrue(model.getOpeningNotices().get(0), model.getOpeningNotices().get(0).contains("TimeStep")
				&& model.getOpeningNotices().get(0).contains(": " + named + "."));
		try {
			StepOrder.check(model.getObjectEntityContainer().getObjectEntityByName("TimeStep"));
			fail("a question that needs the step before has to stop");
		} catch (ImplementationRestrictionException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("TimeStep"));
		}
	}

	@Test
	public void stepsThatTheFileDoesNotNameStayAndHaveNoPlace() throws Exception {
		notInOrder(text.replace("T0,T1,T2,T3", "T0,T1"), "|T0<T1|T2|T3", "T2, T3");
		notInOrder(text.replace("T0,T1,T2,T3", "T2"), "|T2|T0|T1|T3", "T0, T1, T3"); // as #3550 left files
		notInOrder(text.replace("T0,T1,T2,T3", ""), "|T0|T1|T2|T3", "T0, T1, T2, T3");
		// cut before the line of the steps: the file is incomplete too, so there are two texts
		MultiEntityBayesianNetwork model = open(text.substring(0, text.indexOf("Instances=T0")));
		assertEquals("|T0|T1|T2|T3", steps(model, "TimeStep"));
		assertEquals(model.getOpeningNotices().toString(), 2, model.getOpeningNotices().size());
	}

	/** T1 can be all that is left of T10, so it has no place either. In a line that is complete, it has. */
	@Test
	public void theLastNameMayBeCutToo() throws Exception {
		Files.write(new File(folder.getRoot(), "StarTrek.owl").toPath(), new String(Files.readAllBytes(
				new File(EXAMPLES, "StarTrek.owl").toPath()), StandardCharsets.UTF_8).replaceAll("\\bT3\\b", "T10").getBytes(StandardCharsets.UTF_8));
		String upToT1 = text.substring(0, text.indexOf("T0,T1,T2,T3")) + "T0,T2,T1";
		notInOrder(upToT1, "|T0<T2|T1|T10", "T1, T10");
		notInOrder(upToT1 + "\n", "|T0<T2<T1|T10", "T10");
		assertEquals("|T0<T2<T10|T1", steps(open(upToT1 + "0"), "TimeStep"));
	}

	/** Cut in the last part, right before it, in the middle, and before the first MFrag. */
	@Test
	public void aFileThatEndsTooEarlySaysSo() throws Exception {
		int lastPart = text.indexOf("% Object Entity Instances");
		for (int cut : new int[] { text.indexOf("MFrag="), text.length() / 2, lastPart, lastPart + 10, text.indexOf("ObjEntity") + 5,
				text.indexOf("ObjEntity") + 12 }) {
			MultiEntityBayesianNetwork model = open(text.substring(0, cut));
			List<String> notices = model.getOpeningNotices();
			assertEquals("cut at " + cut + ": " + notices, 1, notices.size());
			assertTrue(notices.get(0), notices.get(0).startsWith("Cut.ubf ") && notices.get(0).contains("StarTrek.owl"));
			assertEquals("no step is lost", 4, model.getObjectEntityContainer().getObjectEntityByName("TimeStep").getInstanceList().size());
		}
	}

	@Test
	public void aCompleteFileSaysNothing() throws Exception {
		String noOrder = text.substring(0, text.indexOf("ObjEntity"));
		String portuguese = noOrder.replace("Object Entity Instances", "Inst\u00e2ncias de Entidades Objetos");
		for (String complete : new String[] { text, noOrder, portuguese, text + "% a comment of the user\n",
				new String(portuguese.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1), // the encoding of a Mac
				text.replaceAll("(?m)^(Color|PossibleValuesOrder)=.*\n", "")}) {
			assertEquals(Collections.emptyList(), open(complete).getOpeningNotices());
		}
		// version 0.02 had no last part yet
		assertEquals(Collections.emptyList(), open(text.substring(0, text.indexOf("% Object Entity")).replace("Version=0.03", "Version=0.02")).getOpeningNotices());
		MultiEntityBayesianNetwork cut = open(text.substring(0, text.length() / 2));
		assertFalse(cut.getOpeningNotices().isEmpty());
		saved(cut);
		assertEquals("saved again, it is a complete file", Collections.emptyList(),
				UbfIO.getInstance().loadMebn(new File(folder.getRoot(), "Saved.ubf")).getOpeningNotices());
	}

	/**
	 * A new file says near its start that it has an end line, so these cuts are noticed too: right after the heading of the last part, and
	 * after an ordered type, where another one could follow (#3615). A file of an older version, without that line, opens as before.
	 */
	@Test
	public void aNewFileWithoutItsEndLineSaysSo() throws Exception {
		String complete = new String(saved(open(text)), StandardCharsets.ISO_8859_1).replace("\r\n", "\n");
		assertTrue(complete, complete.endsWith("\nInstances=T0,T1,T2,T3\n\n% End of file\n"));
		String promise = complete.split("\n")[1] + "\n";
		assertTrue(promise, promise.endsWith("% End of file\n"));
		String heading = "% Object Entity Instances\n";
		int afterHeading = complete.indexOf(heading) + heading.length();
		int afterTheType = complete.indexOf("% End of file\n", afterHeading);
		for (int cut : new int[] { afterHeading, afterTheType, complete.length() - 2 }) {
			String shorter = complete.substring(0, cut);
			List<String> notices = open(shorter).getOpeningNotices();
			assertEquals("cut at " + cut + ": " + notices, 1, notices.size());
			assertTrue(notices.get(0), notices.get(0).startsWith("Cut.ubf ") && notices.get(0).contains("Saved.owl"));
			assertEquals("an older file", Collections.emptyList(), open(shorter.replace(promise, "")).getOpeningNotices());
		}
		for (String whole : new String[] { complete, complete.trim(), complete.replace("\n", "\r\n"), complete + "% a comment of the user\n" }) {
			assertEquals(Collections.emptyList(), open(whole).getOpeningNotices());
		}
	}

	/** Its .owl reader calls them _1 to _5; the file's 1 to 5 were not found, and all five were lost. */
	@Test
	public void stepsWhoseNamesAreNumbersKeepTheirOrder() throws Exception {
		MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/WineAndPizza/ModeloArtigo_plusWineExtra.ubf"));
		assertEquals("|_1<_2<_3<_4<_5", steps(model, "Number"));
		assertEquals(Collections.emptyList(), model.getOpeningNotices());
	}
}
