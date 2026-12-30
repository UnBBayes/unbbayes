package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;

import org.junit.Test;

import unbbayes.prs.mebn.ssbn.HeadlessMebn;

/** The questions to try of MEBN's examples (#4747), as the editor reads them from {@code examples.json}. */
public class ExampleQuestionTest {

	/** The tests of the plug-ins run in the folder of unbbayes.prs.mebn. */
	private static final File EXAMPLES = new File("examples/mebn");

	@Test
	public void everyExampleOfTheSixHasItsQuestionWithEvidence() {
		String[][] table = {
				{"StarTrek/StarTrek.ubf", "HarmPotential", "ST4,T1"},
				{"ServerRoom/ServerRoom.ubf", "Temperature", "R1"},
				{"VehicleIdentification/VehicleIdentification.ubf", "ObjectType", "OBJ1"},
				{"VehicleIdentification/VehicleIdentification_extended.ubf", "ObjectType", "OBJ1"},
				{"LahoreBombing/LahoreBombing.ubf", "IsTarget", "CONF,CONFATK"},
				{"UAVCriticalMaterialTransportation/UAVCriticalMaterialTransportation.ubf", "GoalAchievement", "HOSP1"}};
		for (String[] row : table) {
			ExampleQuestion question = ExampleQuestion.of(new File(EXAMPLES, row[0]), Locale.ROOT);
			assertNotNull(row[0], question);
			assertEquals(row[1], question.node);
			assertEquals(row[2], String.join(",", question.arguments));
			assertNotNull(row[0], question.evidence);
			assertTrue(question.text, question.text.endsWith("?"));
		}
	}

	@Test
	public void theQuestionIsInTheProgramsLanguageAndAnExampleWithoutOneHasNone() {
		File server = new File(EXAMPLES, "ServerRoom/ServerRoom.ubf");
		assertEquals("How warm is room R1?", ExampleQuestion.of(server, Locale.ROOT).text);
		assertEquals("Qual \u00e9 a temperatura da sala R1?", ExampleQuestion.of(server, new Locale("pt", "BR")).text);
		assertNull(ExampleQuestion.of(new File(EXAMPLES, "HeparII/HeparII_01.ubf"), Locale.ROOT));
	}

	/** The answers of the design's table (#4747): what the engine gives today for each question. */
	@Test
	public void theEngineGivesTheAnswersOfTheDesignsTable() throws Exception {
		assertEquals(0.850, marginal("StarTrek/StarTrek.ubf", "true"), 0.0005);
		assertEquals(0.949, marginal("VehicleIdentification/VehicleIdentification.ubf", "Tracked"), 0.0005);
		assertEquals(0.997, marginal("VehicleIdentification/VehicleIdentification_extended.ubf", "Tracked"), 0.0005);
		assertEquals(0.498, marginal("LahoreBombing/LahoreBombing.ubf", "true"), 0.0005);
		assertEquals(0.868, marginal("UAVCriticalMaterialTransportation/UAVCriticalMaterialTransportation.ubf", "C_High"), 0.0005);
		assertEquals(27.0, answer("ServerRoom/ServerRoom.ubf").getAverage(), 0.05);
	}

	private static double marginal(String example, String state) throws Exception {
		return answer(example).getMarginal(state);
	}

	private static HeadlessMebn.Answer answer(String example) throws Exception {
		File file = new File(EXAMPLES, example);
		ExampleQuestion question = ExampleQuestion.of(file, Locale.ROOT);
		return HeadlessMebn.query(HeadlessMebn.load(file, question.evidence), Collections.<HeadlessMebn.Finding>emptyList(),
				Arrays.asList(new HeadlessMebn.Question(question.node, question.arguments.toArray(new String[0])))).getAnswers().get(0);
	}
}
