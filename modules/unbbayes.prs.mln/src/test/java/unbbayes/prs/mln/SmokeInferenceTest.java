package unbbayes.prs.mln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import tuffy.parse.CommandOptions;
import tuffy.util.Config;
import tuffy.util.UIMan;

/**
 * Runs Tuffy, as Infer does, on the smoke example ({@code samples/smoke}) against a real PostgreSQL server
 * (issues #511 and #652): MAP inference must say that Bob and Frank smoke and Gary and Helen don't, which is the
 * most likely world (checked by enumerating every world in {@code MlnPageTest}).
 * <p>
 * <b>Needs a PostgreSQL server, so it is skipped without one</b> (CI has none). The settings are read like the
 * plug-in's, from the file named by the environment variable {@value #SETTINGS_VARIABLE}, or else from
 * {@code ~/.unbbayes/mln.properties}; the test is skipped if neither exists or nothing listens there. How to set
 * up a server: the MLN tutorial ({@code docs/tutorials/mln.md}, "Infer").
 * <p>
 * Tuffy calls {@code System.exit} on errors (#654): if this test makes the test JVM exit, Tuffy failed.
 */
public class SmokeInferenceTest {

	/** Environment variable with the path of a settings file for this test (jdbc, user, password). */
	public static final String SETTINGS_VARIABLE = "UNBBAYES_MLN_TEST_SETTINGS";

	/** The example's folder; the tests run in the module's folder. */
	static final File SAMPLES = new File("samples/smoke");

	/**
	 * @return the settings, or skips the test if there are none or nothing listens at their host and port. A server
	 *         that answers but refuses the login (e.g. a scram-sha-256 password the driver can't do, #653) fails
	 *         the test instead of skipping it.
	 */
	static DatabaseConfiguration reachableServer() throws IOException {
		String path = System.getenv(SETTINGS_VARIABLE);
		File file = path != null ? new File(path) : DatabaseConfiguration.userConfigurationFile();
		assumeTrue("no PostgreSQL settings (" + file + "): skipped", file.isFile());
		DatabaseConfiguration settings = new DatabaseConfiguration(file);
		assumeTrue("nothing listens at " + settings.getJdbc() + ": skipped", listening(settings.getJdbc()));
		try {
			Connection connection = DriverManager.getConnection(settings.getJdbc(), settings.getUser(),
					settings.getPassword());
			connection.close();
		} catch (SQLException e) {
			throw new AssertionError("PostgreSQL at " + settings.getJdbc() + " answers, but the login fails: "
					+ e.getMessage(), e);
		}
		return settings;
	}

	/**
	 * @param jdbc a {@code jdbc:postgresql://host[:port]/database} address
	 * @return true if something accepts a TCP connection at its host and port (5432 if none) within 2 seconds
	 */
	static boolean listening(String jdbc) {
		Matcher m = Pattern.compile("jdbc:postgresql://([^/:]+)(?::(\\d+))?/.*").matcher(jdbc);
		if (!m.matches()) {
			return false;
		}
		int port = m.group(2) == null ? 5432 : Integer.parseInt(m.group(2));
		Socket socket = new Socket();
		try {
			socket.connect(new InetSocketAddress(m.group(1), port), 2000);
			return true;
		} catch (IOException e) {
			return false;
		} finally {
			try {
				socket.close();
			} catch (IOException e) {
				// nothing to do
			}
		}
	}

	/**
	 * @param marginal true for marginal inference (MC-SAT), false for MAP (MaxWalkSAT)
	 * @param samples MC-SAT's number of samples (marginal only)
	 * @return what Infer shows in the Inference tab
	 */
	static String infer(DatabaseConfiguration settings, boolean marginal, int samples) throws IOException {
		Config.db_url = settings.getJdbc();
		Config.db_username = settings.getUser();
		Config.db_password = settings.getPassword();
		Config.db_schema = "unbbayes_mln_test_" + System.nanoTime();
		File work = Files.createTempDirectory("tuffy").toFile();
		Config.dir_working = work.getPath();
		UIMan.setSilent(true);
		CommandOptions options = new CommandOptions();
		options.fprog = new File(SAMPLES, "prog.mln").getPath();
		options.fevid = new File(SAMPLES, "evidence.db").getPath();
		options.fquery = new File(SAMPLES, "query.db").getPath();
		options.fout = new File(work, "out.txt").getPath();
		options.marginal = marginal;
		// MaxWalkSAT with one try (the default) misses Bob in about 1 run of 8; 10 tries found him in 25 of 25
		options.maxTries = 10;
		if (marginal) {
			options.mcsatSamples = samples;
		}
		return new NewPartInfer().run(options);
	}

	/** MAP: Bob and Frank smoke, Gary and Helen don't. */
	@Test
	public void mapSaysBobAndFrankSmoke() throws Exception {
		DatabaseConfiguration settings = reachableServer();
		String result = infer(settings, false, 0);
		List<String> smokers = new ArrayList<String>();
		Matcher m = Pattern.compile("Smokes\\(\"(\\w+)\"\\)").matcher(result);
		while (m.find()) {
			smokers.add(m.group(1));
		}
		assertEquals(result, "[Anna, Bob, Edward, Frank]", smokers.toString());
	}
}
