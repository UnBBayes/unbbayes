package unbbayes.prs.mln;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Logger;

import tuffy.db.SQLMan;
import tuffy.util.Config;
import tuffy.util.ExceptionMan;
import tuffy.util.TuffyThrownError;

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
 * {@code $1 || $2} and works on every PostgreSQL version.
 * <p>
 * Tuffy was written for the PostgreSQL driver 8.4, which can't log in with {@code scram-sha-256} passwords, the
 * default since PostgreSQL 14; the plug-in now ships driver 42.x (issue #653). That driver checks the arguments of
 * {@code createStatement(resultSetType, resultSetConcurrency)}, and Tuffy's {@code RDB.query} passes {@code (1, 1)},
 * which are no JDBC constants ("Unknown value for ResultSet type"; driver 8.4 accepted anything). {@link #install()}
 * therefore also puts a thin wrapper, {@link TuffyDriver}, in front of the PostgreSQL driver: its connections
 * replace an unknown result set type by {@link ResultSet#TYPE_FORWARD_ONLY} and an unknown concurrency by
 * {@link ResultSet#CONCUR_READ_ONLY} (Tuffy never scrolls nor updates a result set), and pass everything else on
 * unchanged. They also keep the driver's own interfaces, because Tuffy casts its connection to
 * {@code org.postgresql.PGConnection} to bulk-load tables with {@code getCopyAPI().copyIn(...)}, which 42.x still has.
 * <p>
 * When something goes wrong, Tuffy calls {@code System.exit}, which closed UnBBayes with every open network
 * (issue #654). All of its exits are in {@link ExceptionMan#die(String)}, which can throw a {@link TuffyThrownError}
 * instead; {@link #install()} asks for that. {@link #startRun()} must be called before each inference.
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
	 * Rewrites Tuffy's {@code random} aggregate ({@link SQLMan#sqlRandomAgg}) and puts {@link TuffyDriver} in front
	 * of the PostgreSQL driver, and makes Tuffy throw a {@link TuffyThrownError} where it would end the process, as
	 * described in the class comment. Call it before Tuffy connects; calling it again does nothing.
	 */
	public static synchronized void install() {
		Config.throw_exception_when_dying = true;
		SQLMan.sqlRandomAgg = compatibleRandomAggregate(SQLMan.sqlRandomAgg);
		installDriver();
	}

	/**
	 * Call it before each inference: {@link #install()}, and Tuffy reports errors again. Tuffy stops reporting them
	 * after an error and also after a run that went well ({@link Config#exiting_mode}), because it expects the process
	 * to end; a mistake in the next run would then go unnoticed (#654).
	 */
	public static void startRun() {
		install();
		Config.exiting_mode = false;
	}

	/**
	 * Replaces each registered {@code org.postgresql.Driver} by a {@link TuffyDriver} around it, so that every
	 * {@code DriverManager.getConnection("jdbc:postgresql:...")} (Tuffy's too) gets a {@link #compatible} connection.
	 * Does nothing if the driver can't be found or is already wrapped.
	 */
	static void installDriver() {
		try {
			// load the driver now: registering it later (e.g. from DriverManager's service loader) would bypass us
			Class.forName("org.postgresql.Driver", true, TuffyCompatibility.class.getClassLoader());
		} catch (ClassNotFoundException e) {
			return; // no PostgreSQL driver: nothing to wrap, and Tuffy can't connect anyway
		}
		for (Driver driver : Collections.list(DriverManager.getDrivers())) {
			if (driver instanceof TuffyDriver) {
				return;
			}
		}
		for (Driver driver : Collections.list(DriverManager.getDrivers())) {
			if ("org.postgresql.Driver".equals(driver.getClass().getName())) {
				try {
					DriverManager.registerDriver(new TuffyDriver(driver));
					DriverManager.deregisterDriver(driver);
				} catch (SQLException e) {
					throw new IllegalStateException("Can't put the MLN plug-in's driver wrapper in place", e);
				}
			}
		}
	}

	/**
	 * @param connection a connection of the PostgreSQL driver
	 * @return the same connection, with all its public interfaces (such as {@code PGConnection}), except that
	 *         statements asked for with result set types or concurrencies that are no JDBC constants get the
	 *         defaults (see the class comment)
	 */
	static Connection compatible(final Connection connection) {
		return (Connection) Proxy.newProxyInstance(connection.getClass().getClassLoader(),
				publicInterfaces(connection.getClass()), new InvocationHandler() {
					public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
						String name = method.getName();
						Class<?>[] types = method.getParameterTypes();
						if (name.equals("createStatement") && types.length >= 2) {
							args[0] = resultSetType((Integer) args[0]);
							args[1] = resultSetConcurrency((Integer) args[1]);
						} else if ((name.equals("prepareStatement") || name.equals("prepareCall")) && types.length >= 3
								&& types[1] == int.class && types[2] == int.class) {
							args[1] = resultSetType((Integer) args[1]);
							args[2] = resultSetConcurrency((Integer) args[2]);
						}
						try {
							return method.invoke(connection, args);
						} catch (InvocationTargetException e) {
							throw e.getCause();
						}
					}
				});
	}

	/**
	 * @param type a class
	 * @return the public interfaces it implements, its superclasses' included, and always {@link Connection}
	 */
	static Class<?>[] publicInterfaces(Class<?> type) {
		Set<Class<?>> interfaces = new LinkedHashSet<Class<?>>();
		interfaces.add(Connection.class);
		for (Class<?> c = type; c != null; c = c.getSuperclass()) {
			for (Class<?> i : c.getInterfaces()) {
				if (Modifier.isPublic(i.getModifiers())) {
					interfaces.add(i);
				}
			}
		}
		return interfaces.toArray(new Class<?>[interfaces.size()]);
	}

	/** @return the type if it is a JDBC result set type, else {@link ResultSet#TYPE_FORWARD_ONLY} */
	static int resultSetType(int type) {
		return type == ResultSet.TYPE_FORWARD_ONLY || type == ResultSet.TYPE_SCROLL_INSENSITIVE
				|| type == ResultSet.TYPE_SCROLL_SENSITIVE ? type : ResultSet.TYPE_FORWARD_ONLY;
	}

	/** @return the concurrency if it is a JDBC concurrency, else {@link ResultSet#CONCUR_READ_ONLY} */
	static int resultSetConcurrency(int concurrency) {
		return concurrency == ResultSet.CONCUR_READ_ONLY || concurrency == ResultSet.CONCUR_UPDATABLE ? concurrency
				: ResultSet.CONCUR_READ_ONLY;
	}

	/**
	 * The PostgreSQL driver, with each connection made {@link TuffyCompatibility#compatible compatible} with
	 * Tuffy (#653). Everything else is the wrapped driver's.
	 */
	static final class TuffyDriver implements Driver {

		private final Driver driver;

		/** @param driver the PostgreSQL driver */
		TuffyDriver(Driver driver) {
			this.driver = driver;
		}

		public Connection connect(String url, Properties info) throws SQLException {
			Connection connection = driver.connect(url, info);
			return connection == null ? null : compatible(connection);
		}

		public boolean acceptsURL(String url) throws SQLException {
			return driver.acceptsURL(url);
		}

		public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) throws SQLException {
			return driver.getPropertyInfo(url, info);
		}

		public int getMajorVersion() {
			return driver.getMajorVersion();
		}

		public int getMinorVersion() {
			return driver.getMinorVersion();
		}

		public boolean jdbcCompliant() {
			return driver.jdbcCompliant();
		}

		public Logger getParentLogger() throws SQLFeatureNotSupportedException {
			return driver.getParentLogger();
		}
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
