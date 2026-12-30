package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;

/** The number of steps that is advised for a table that is too large leads to an answer with the memory of the packaged program (#4839). */
public class AdvisedStepsFitTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void theAdvisedStepsAreAnsweredWithOneGigabyte() throws Exception {
		// sensors and steps of questions whose table is over the limit
		for (int[] question : new int[][] { { 4, 64 }, { 5, 32 }, { 6, 32 } }) {
			int sensors = question[0];
			String said = ask(sensors, question[1]);
			Matcher advised = Pattern.compile("ADVISED (\\d+)").matcher(said);
			assertTrue(sensors + " sensors: " + said, advised.find());
			String after = ask(sensors, Integer.parseInt(advised.group(1)));
			assertTrue(sensors + " sensors, " + advised.group(1) + " steps: " + after, after.contains("ANSWERED"));
		}
	}

	@Test
	public void theExampleIsStillAnsweredAsItIsShipped() throws Exception {
		assertEquals("ANSWERED", ask(new File("examples/mebn/ServerRoom")).trim());
	}

	/** Asks in a program of its own, with the memory that the packaged one has. */
	private String ask(File model) throws Exception {
		Path said = folder.newFile().toPath();
		Process program = new ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-Xmx1g", "-Djava.awt.headless=true", "-cp",
				System.getProperty("java.class.path"), AdvisedStepsFitTest.class.getName(), model.getAbsolutePath())
				.redirectOutput(said.toFile()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
		assertTrue("too slow", program.waitFor(5, TimeUnit.MINUTES));
		return new String(Files.readAllBytes(said), StandardCharsets.UTF_8);
	}

	/** The ServerRoom example with the mean of the readings in place of one of them, no reading, and all sensors in the room that is asked about. */
	private String ask(int sensors, int steps) throws Exception {
		File from = new File("examples/mebn/ServerRoom"), to = folder.newFolder();
		write(to, "ServerRoom.ubf", read(from, "ServerRoom.ubf").replace("Number_Bins=32", "Number_Bins=" + steps));
		write(to, "ServerRoom.owl", read(from, "ServerRoom.owl").replace("any { s : Reading(s) > 30 }", "mean { s : Reading(s) } > 30"));
		StringBuilder facts = new StringBuilder();
		for (String line : read(from, "ServerRoom.plm").split("\\r?\\n")) {
			if (!line.contains("SENSOR_LABEL") && !line.contains("(READING") && !line.contains("(LOCATION")) {
				facts.append(line).append('\n');
			}
		}
		for (int i = 1; i <= sensors; i++) {
			facts.append("(ASSERT (SENSOR_LABEL S" + i + "))\n(ASSERT (= (LOCATION S" + i + ") R1))\n");
		}
		write(to, "ServerRoom.plm", facts.toString());
		return ask(to);
	}

	private static String read(File folder, String name) throws Exception {
		return new String(Files.readAllBytes(new File(folder, name).toPath()), StandardCharsets.UTF_8);
	}

	private static void write(File folder, String name, String text) throws Exception {
		Files.write(new File(folder, name).toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	public static void main(String[] args) {
		try {
			HeadlessMebn.Model model = HeadlessMebn.load(new File(args[0], "ServerRoom.ubf"), new File(args[0], "ServerRoom.plm"));
			HeadlessMebn.query(model, Collections.<HeadlessMebn.Finding>emptyList(),
					Collections.singletonList(new HeadlessMebn.Question("Alarm", "R1")));
			System.out.println("ANSWERED");
		} catch (Throwable e) {
			Throwable root = e;
			while (root.getCause() != null) {
				root = root.getCause();
			}
			if (root instanceof SSBNTableTooLargeException) {
				System.out.println("ADVISED " + ((SSBNTableTooLargeException) root).getFewerSteps());
			}
			System.out.println(root);
		}
		System.exit(0);
	}
}
