package unbbayes.learning.score;

import java.util.Locale;

/**
 * Makes {@link LocalScore}s from their names (issue #829).
 */
public final class Scores {

	/** Separates a score's name from its parameter, as in {@code "BDEU:10"}. */
	public static final String PARAMETER_SEPARATOR = ":";

	/** The names {@link #parse(String)} reads. */
	public static final String[] NAMES = { BicScore.NAME, AicScore.NAME, BDeuScore.NAME, K2Score.NAME };

	private Scores() {
	}

	/**
	 * Reads a score's name, ignoring case and spaces: {@code BIC}, {@code AIC}, {@code K2} or
	 * {@code BDEU}, which may carry its equivalent sample size as in {@code BDEU:10}.
	 *
	 * @param name the name.
	 * @return the score.
	 * @throws IllegalArgumentException if the name is unknown or its parameter is invalid.
	 */
	public static LocalScore parse(String name) {
		if (name == null) {
			throw new IllegalArgumentException("No score name given; use one of BIC, AIC, BDEU[:ess], K2");
		}
		String key = name.trim().toUpperCase(Locale.ROOT);
		String parameter = null;
		int separator = key.indexOf(PARAMETER_SEPARATOR);
		if (separator >= 0) {
			parameter = key.substring(separator + 1).trim();
			key = key.substring(0, separator).trim();
		}
		if (BDeuScore.NAME.equals(key)) {
			if (parameter == null || parameter.isEmpty()) {
				return new BDeuScore();
			}
			try {
				return new BDeuScore(Double.parseDouble(parameter));
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException("Not an equivalent sample size: " + parameter, e);
			}
		}
		if (parameter != null) {
			throw new IllegalArgumentException("The score " + key + " takes no parameter: " + name);
		}
		if (BicScore.NAME.equals(key)) {
			return new BicScore();
		}
		if (AicScore.NAME.equals(key)) {
			return new AicScore();
		}
		if (K2Score.NAME.equals(key)) {
			return new K2Score();
		}
		throw new IllegalArgumentException("Unknown score " + name + "; use one of BIC, AIC, BDEU[:ess], K2");
	}

	/**
	 * @param name a name, as for {@link #parse(String)}.
	 * @return whether {@link #parse(String)} reads it.
	 */
	public static boolean isKnown(String name) {
		try {
			parse(name);
			return true;
		} catch (IllegalArgumentException e) {
			return false;
		}
	}
}
