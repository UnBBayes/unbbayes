package unbbayes.prs.mln;

import java.io.File;
import java.sql.SQLException;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

import unbbayes.prs.mln.resources.Resources;

/**
 * The messages the MLN window shows when Infer can't reach Tuffy's PostgreSQL database (issue #511): they say that
 * a PostgreSQL server is needed, which settings were used, what the driver answered, and which file to change.
 * Texts are in {@link Resources} (English) and {@code Resources_pt} (Portuguese).
 */
public final class DatabaseErrors {

	/** Part of the driver's message when the server asks for SCRAM, which the plug-in's old driver can't do (#653) */
	static final String SCRAM_NOT_SUPPORTED = "authentication type 10";

	private DatabaseErrors() {
	}

	/**
	 * @param locale the language of the texts
	 * @return the plug-in's texts in that language (English if there is none)
	 */
	static ResourceBundle resources(Locale locale) {
		// no fallback to the JVM's default language: English is the base bundle
		return ResourceBundle.getBundle(Resources.class.getName(), locale, DatabaseErrors.class.getClassLoader(),
				ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_CLASS));
	}

	/**
	 * @param locale the language
	 * @return the title of the settings error's dialog: {@code dbSettingsErrorTitle}
	 */
	public static String settingsErrorTitle(Locale locale) {
		return resources(locale).getString("dbSettingsErrorTitle");
	}

	/**
	 * @param cause why the settings couldn't be read
	 * @param locale the language
	 * @return the message when no settings file can be read: Tuffy needs PostgreSQL, the cause, and the per-user
	 *         file to create ({@link DatabaseConfiguration#userConfigurationFile()})
	 */
	public static String settingsError(Exception cause, Locale locale) {
		return MessageFormat.format(resources(locale).getString("dbSettingsError"), cause.getMessage(),
				DatabaseConfiguration.userConfigurationFile().getPath());
	}

	/**
	 * @param locale the language
	 * @return the title of the connection error's dialog: {@code dbConnectionErrorTitle}
	 */
	public static String connectionErrorTitle(Locale locale) {
		return resources(locale).getString("dbConnectionErrorTitle");
	}

	/**
	 * @param settings the settings Infer used
	 * @param cause the driver's error
	 * @param locale the language
	 * @return the message when the server doesn't answer or refuses the login: Tuffy needs PostgreSQL, the address
	 *         and user tried (never the password), the driver's message, the settings file to change, the per-user
	 *         file if another file was read, and, when
	 *         the server asked for SCRAM, how to work around the old driver (#653)
	 */
	public static String connectionError(DatabaseConfiguration settings, SQLException cause, Locale locale) {
		ResourceBundle resources = resources(locale);
		String driverMessage = String.valueOf(cause.getMessage());
		String message = MessageFormat.format(resources.getString("dbConnectionError"), settings.getJdbc(),
				settings.getUser(), driverMessage, new File(settings.getConfigFileName()).getPath());
		File userFile = DatabaseConfiguration.userConfigurationFile();
		if (!userFile.getPath().equals(settings.getConfigFileName())) {
			// the settings came from the plug-in's folder: suggest the per-user file (#318)
			message += "\n\n" + MessageFormat.format(resources.getString("dbUserFileHint"), userFile.getPath());
		}
		if (driverMessage.contains(SCRAM_NOT_SUPPORTED)) {
			message += "\n\n" + MessageFormat.format(resources.getString("dbScramHint"), new Object[0]);
		}
		return message;
	}
}
