package unbbayes.prs.mln.resources;

import java.util.ListResourceBundle;

/**
 * Texts of the MLN plug-in, in English (the default). Started with the messages about Tuffy's database (#511);
 * the rest of the MLN window is not translated yet (#512). Texts are {@link java.text.MessageFormat} patterns:
 * write an apostrophe as two ({@code ''}).
 */
public class Resources extends ListResourceBundle {

	/** @return the key and text pairs */
	@Override
	protected Object[][] getContents() {
		return CONTENTS;
	}

	/** The key and text pairs. */
	static final Object[][] CONTENTS = {
		{ "dbSettingsErrorTitle", "MLN: database settings" },
		// {0} what went wrong, {1} the per-user settings file
		{ "dbSettingsError", "Infer runs Tuffy, which needs a PostgreSQL database server, but its settings could not"
				+ " be read:\n{0}\n\nPut the server''s address (jdbc), user and password in\n{1}" },
		{ "dbConnectionErrorTitle", "MLN: no database" },
		// {0} the jdbc address, {1} the user, {2} the driver's message, {3} the settings file that was read
		{ "dbConnectionError", "Infer runs Tuffy, which needs a PostgreSQL database server.\n"
				+ "Could not connect to {0} as user {1}:\n{2}\n\n"
				+ "Start a PostgreSQL server, or change the settings in\n{3}" },
		// {0} the per-user settings file
		{ "dbUserFileHint", "Tip: put your settings in {0} instead. It is read first, and it keeps your password"
				+ " out of the plug-in folder." },
		{ "dbScramHint", "The plug-in''s PostgreSQL driver cannot use scram-sha-256 passwords: give this user an md5"
				+ " password, or use trust on localhost (see the MLN tutorial)." },
	};
}
