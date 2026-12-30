package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.exception.UBIOException;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;
import unbbayes.controller.exception.InvalidOperationException;

/** One name for entities of two types is refused: one of the two would be lost, and the numbers wrong (#4413). */
public class SharedEntityNameTest extends NumberTestModel {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private ObjectEntity region, town;

	@Before
	public void model() throws Exception {
		region = type("Region");
		town = type("Town");
		mfrag("Towns", "t:Town").bool("Lucky", "t").setTableFunction("[ true = .5, false = .5 ]");
		MFragOf regions = mfrag("Regions", "r:Region", "t:Town");
		regions.bool("Rich", "r").setTableFunction("[ true = .5, false = .5 ]");
	}

	private File knowledgeBase(String... lines) throws Exception {
		File file = folder.newFile();
		StringBuilder text = new StringBuilder("(IN-MODULE \"/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE/FINDINGS_MODULE\")\n");
		for (String line : lines) {
			text.append("(ASSERT ").append(line).append(")\n");
		}
		Files.write(file.toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private Result ask(File file) throws Exception {
		return HeadlessMebn.query(new HeadlessMebn.Model(mebn, file, "", ""), null, null,
				Collections.singletonList(new Question("Lucky", new String[] { "N2" })), new Options());
	}

	private static void assertNamesBoth(Exception e) {
		String message = e.getMessage();
		assertTrue(message, message.contains("N1") && message.contains("Region") && message.contains("Town"));
	}

	@Test
	public void namesOfTheirOwnLoad() throws Exception {
		assertEquals(1, ask(knowledgeBase("(REGION_LABEL N1)", "(TOWN_LABEL N2)")).getAnswers().size());
	}

	@Test
	public void aFileWithOneNameForTwoTypesIsNotAnswered() throws Exception {
		File file = knowledgeBase("(REGION_LABEL N1)", "(TOWN_LABEL n1)", "(TOWN_LABEL N2)");
		try {
			ask(file);
			fail();
		} catch (HeadlessMebnException | UBIOException e) {
			assertTrue(e.getMessage(), e.getMessage().toUpperCase().contains("N1") && e.getMessage().contains("Town"));
		}
		for (boolean compared : new boolean[] { false, true }) {
			try {
				if (compared) {
					new ModelController(mebn).readFindings(file);
				} else {
					new ModelController(mebn).loadFindings(file);
				}
				fail();
			} catch (UBIOException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("Region") && e.getMessage().contains("Town"));
			}
			assertTrue(mebn.getObjectEntityContainer().getListEntityInstances().isEmpty());
		}
	}

	@Test
	public void aNameThatTheModelHasForAnotherTypeIsRefused() throws Exception {
		ModelController controller = new ModelController(mebn);
		controller.createEntityInstance(region, "N1");
		controller.createEntityInstance(region, "N1"); // again: nothing changes
		assertEquals(1, region.getInstanceList().size());
		try {
			controller.createEntityInstance(town, "N1");
			fail();
		} catch (InvalidOperationException e) {
			assertNamesBoth(e);
		}
		assertTrue(town.getInstanceList().isEmpty());
		try {
			controller.loadFindings(knowledgeBase("(TOWN_LABEL N1)"));
			fail();
		} catch (UBIOException e) {
			assertNamesBoth(e);
		}
	}

	/** A line for the type above does not make the two types below it one. */
	@Test
	public void theTypeAboveTwoTypesDoesNotHideThem() throws Exception {
		ObjectEntity person = type("Person");
		for (String name : new String[] { "Student", "Teacher" }) {
			mebn.getObjectEntityContainer().createObjectEntity(name, person);
		}
		try {
			new ModelController(mebn).loadFindings(knowledgeBase("(STUDENT_LABEL N1)", "(PERSON_LABEL N1)", "(TEACHER_LABEL N1)"));
			fail();
		} catch (UBIOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Student") && e.getMessage().contains("Teacher"));
		}
		assertTrue(mebn.getObjectEntityContainer().getListEntityInstances().isEmpty());
	}

	/** A finding gives its entities a type too: here N1 is used as a town and as a region. */
	@Test
	public void twoTypesGivenByAFindingAreRefused() throws Exception {
		for (String[] lines : new String[][] { { "(TOWN_LABEL N1)", "(RICH N1)" }, { "(LUCKY N1)", "(RICH N1)" } }) {
			try {
				new ModelController(mebn).loadFindings(knowledgeBase(lines));
				fail(lines[0]);
			} catch (UBIOException e) {
				assertNamesBoth(e);
			}
		}
		assertTrue(mebn.getObjectEntityContainer().getListEntityInstances().isEmpty());
	}
}
