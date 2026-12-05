package unbbayes.prs.mln;

import tuffy.db.SQLMan;

/**
 * Makes Tuffy 0.3, the engine of the MLN plug-in, work on current PostgreSQL servers (issue #652).
 * <p>
 * When Tuffy sets up its database schema, it creates an aggregate, {@code random}, whose state function is
 * PostgreSQL's {@code array_append(anyarray, anyelement)}. PostgreSQL 14 changed that function to
 * {@code array_append(anycompatiblearray, anycompatible)}, so on PostgreSQL 14 or later the aggregate can't be
 * created and inference stops ("function array_append(anyarray, anyelement) does not exist"). PostgreSQL 13, the
 * last version without the change, is out of support.
 * <p>
 * Tuffy keeps that SQL in a public static field, {@link SQLMan#sqlRandomAgg}. {@link #install()} rewrites it to
 * use a state function of its own, {@value #STATE_FUNCTION}{@code (anyarray, anyelement)}, which returns
 * {@code $1 || $2} and works on every PostgreSQL version. Nothing else in Tuffy changes.
 */
public final class TuffyCompatibility {

	/** Name of the state function that replaces {@code array_append} in Tuffy's {@code random} aggregate. */
	public static final String STATE_FUNCTION = "_random_append";

	/** What Tuffy's aggregate says, and what {@link #install()} replaces. */
	static final String TUFFY_STATE_FUNCTION = "SFUNC=array_append";

	/**
	 * SQL that creates {@value #STATE_FUNCTION}: appends an element to an array. Tuffy runs it in its own schema
	 * (it sets {@code search_path} first), as it does its other functions.
	 */
	static final String STATE_FUNCTION_SQL = "CREATE OR REPLACE FUNCTION " + STATE_FUNCTION
			+ "(anyarray, anyelement)\r\n RETURNS anyarray AS\r\n$BODY$\r\n SELECT $1 || $2;\r\n$BODY$\r\n"
			+ "LANGUAGE 'sql' IMMUTABLE;\r\n\r\n";

	private TuffyCompatibility() {
	}

	/**
	 * Rewrites Tuffy's {@code random} aggregate ({@link SQLMan#sqlRandomAgg}) as described in the class comment.
	 * Call it before Tuffy sets up a schema; calling it again does nothing.
	 */
	public static synchronized void install() {
		SQLMan.sqlRandomAgg = compatibleRandomAggregate(SQLMan.sqlRandomAgg);
	}

	/**
	 * @param sql Tuffy's SQL for its {@code random} aggregate
	 * @return the same SQL, with {@value #STATE_FUNCTION} created first and used as the state function instead of
	 *         {@code array_append}; unchanged if it doesn't use {@code array_append} (e.g. already rewritten)
	 */
	static String compatibleRandomAggregate(String sql) {
		if (sql == null || !sql.contains(TUFFY_STATE_FUNCTION)) {
			return sql;
		}
		return STATE_FUNCTION_SQL + sql.replace(TUFFY_STATE_FUNCTION, "SFUNC=" + STATE_FUNCTION);
	}
}
