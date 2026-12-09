package unbbayes.prs.mln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import org.junit.Test;

/**
 * Issue #653: the plug-in's PostgreSQL driver logs in with a {@code scram-sha-256} password, PostgreSQL's default
 * since version 14. The old driver (8.4, and 9.1 used to compile) failed with "The authentication type 10 is not
 * supported".
 * <p>
 * <b>Needs a PostgreSQL server, so it is skipped without one</b>, like {@link SmokeInferenceTest}, whose settings it
 * uses; it is also skipped if the configured role's password is not stored as SCRAM (then it proves nothing).
 */
public class ScramLoginTest {

	/** Logs in, and checks that the role's password is a SCRAM one and that Tuffy's queries run. */
	@Test
	public void logsInWithAScramPassword() throws Exception {
		DatabaseConfiguration settings = SmokeInferenceTest.reachableServer(); // fails if the login fails
		Connection connection = DriverManager.getConnection(settings.getJdbc(), settings.getUser(),
				settings.getPassword());
		try {
			Statement statement = connection.createStatement();
			// the role is a superuser (Tuffy needs one), so it may read its own stored password's kind
			ResultSet rs = statement.executeQuery(
					"SELECT rolpassword LIKE 'SCRAM-SHA-256$%' FROM pg_authid WHERE rolname = current_user");
			assumeTrue("the role has no SCRAM password: skipped", rs.next() && rs.getBoolean(1));
			rs = statement.executeQuery("SELECT 1");
			rs.next();
			assertEquals(1, rs.getInt(1));
		} finally {
			connection.close();
		}
	}
}
