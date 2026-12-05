package unbbayes.prs.mln;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.Locale;

import org.junit.Test;

/**
 * Issue #511: when Infer can't reach Tuffy's database, the MLN window says that a PostgreSQL server is needed,
 * which address and user it tried, what the driver said, and which settings file to change; in English and in
 * Portuguese. It never shows the password.
 */
public class DatabaseErrorsTest {

	private static DatabaseConfiguration settings(String password) throws IOException {
		File file = File.createTempFile("mln", ".properties");
		file.deleteOnExit();
		Files.write(file.toPath(), ("jdbc=jdbc:postgresql://localhost:5432/tuffydb\nuser=tuffer\npassword="
				+ password + "\n").getBytes(StandardCharsets.ISO_8859_1));
		return new DatabaseConfiguration(file);
	}

	/** The connection error names PostgreSQL, the address, the user, the driver's message and the file. */
	@Test
	public void connectionErrorSaysWhatIsNeededAndWhere() throws IOException {
		DatabaseConfiguration settings = settings("s3cret");
		String message = DatabaseErrors.connectionError(settings,
				new SQLException("Connection refused. Check that the hostname and port are correct"), Locale.ENGLISH);
		assertTrue(message, message.contains("needs a PostgreSQL database server"));
		assertTrue(message, message.contains("jdbc:postgresql://localhost:5432/tuffydb"));
		assertTrue(message, message.contains("as user tuffer"));
		assertTrue(message, message.contains("Connection refused"));
		assertTrue(message, message.contains(settings.getConfigFileName()));
		assertFalse("never the password: " + message, message.contains("s3cret"));
		assertFalse("the old typo: " + message, message.contains("fail!"));
		assertTrue("suggests the per-user file: " + message,
				message.contains("Tip: put your settings in " + DatabaseConfiguration.userConfigurationFile().getPath()));
		assertTrue(DatabaseErrors.connectionErrorTitle(Locale.ENGLISH).contains("MLN"));
	}

	/**
	 * The plug-in's driver logs in with scram-sha-256 passwords (#653), so no message tells the user to give an md5
	 * password any more, in either language.
	 */
	@Test
	public void noMd5Workaround() throws IOException {
		SQLException refused = new SQLException("password authentication failed for user \"tuffer\"");
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			String message = DatabaseErrors.connectionError(settings(""), refused, locale);
			assertFalse(message, message.contains("md5"));
			assertFalse(message, DatabaseErrors.resources(locale).containsKey("dbScramHint"));
		}
	}

	/** Without settings, the message says where to put them: the per-user file. */
	@Test
	public void settingsErrorNamesThePerUserFile() {
		String message = DatabaseErrors.settingsError(new IOException("MLN plug-in folder not found in /x/plugins"),
				Locale.ENGLISH);
		assertTrue(message, message.contains("needs a PostgreSQL database server"));
		assertTrue(message, message.contains("MLN plug-in folder not found in /x/plugins"));
		assertTrue(message, message.contains(DatabaseConfiguration.userConfigurationFile().getPath()));
		assertTrue("one apostrophe: " + message, message.contains("server's address"));
	}

	/** The same messages in Portuguese. */
	@Test
	public void portuguese() throws IOException {
		Locale pt = new Locale("pt", "BR");
		String message = DatabaseErrors.connectionError(settings(""),
				new SQLException("Connection refused."), pt);
		assertTrue(message, message.contains("precisa de um servidor de banco de dados PostgreSQL"));
		assertTrue(message, message.contains("como usuário tuffer"));
		assertTrue(message, message.contains("Connection refused."));
		assertTrue(message, message.contains("Dica: coloque suas configurações em"));
		assertTrue(DatabaseErrors.connectionErrorTitle(pt), DatabaseErrors.connectionErrorTitle(pt).contains("sem banco"));
		assertTrue(DatabaseErrors.settingsError(new IOException("x"), pt).contains("Coloque o endereço"));
		assertTrue(DatabaseErrors.settingsErrorTitle(pt).contains("configurações"));
	}
}
