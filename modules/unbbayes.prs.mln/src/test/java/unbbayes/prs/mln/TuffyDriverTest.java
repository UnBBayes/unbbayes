package unbbayes.prs.mln;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/**
 * Issue #653: the PostgreSQL driver 42.x rejects Tuffy's {@code createStatement(1, 1)} ("Unknown value for ResultSet
 * type"), so {@link TuffyCompatibility} wraps the driver's connections. These tests need no server: they record what
 * the wrapped connection receives. {@link SmokeInferenceTest} checks the whole inference on a real server.
 */
public class TuffyDriverTest {

	/** A connection that records each call as "name(arg, arg)" and returns null. */
	private static Connection recorder(final List<String> calls) {
		return (Connection) Proxy.newProxyInstance(TuffyDriverTest.class.getClassLoader(),
				new Class<?>[] { Connection.class }, new InvocationHandler() {
					public Object invoke(Object proxy, Method method, Object[] args) {
						StringBuilder call = new StringBuilder(method.getName()).append('(');
						for (int i = 0; args != null && i < args.length; i++) {
							call.append(i == 0 ? "" : ", ").append(args[i]);
						}
						calls.add(call.append(')').toString());
						return null;
					}
				});
	}

	/** Tuffy's (1, 1) becomes a forward-only, read-only statement. */
	@Test
	public void tuffysStatementArgumentsBecomeTheDefaults() throws Exception {
		List<String> calls = new ArrayList<String>();
		Connection connection = TuffyCompatibility.compatible(recorder(calls));
		connection.createStatement(1, 1);
		connection.createStatement(1, 1, ResultSet.HOLD_CURSORS_OVER_COMMIT);
		connection.prepareStatement("SELECT 1", 1, 1);
		connection.prepareCall("SELECT 1", 1, 1);
		int forward = ResultSet.TYPE_FORWARD_ONLY, readOnly = ResultSet.CONCUR_READ_ONLY;
		assertArrayEquals(new String[] { "createStatement(" + forward + ", " + readOnly + ")",
				"createStatement(" + forward + ", " + readOnly + ", " + ResultSet.HOLD_CURSORS_OVER_COMMIT + ")",
				"prepareStatement(SELECT 1, " + forward + ", " + readOnly + ")",
				"prepareCall(SELECT 1, " + forward + ", " + readOnly + ")" }, calls.toArray());
	}

	/** Valid JDBC constants and every other call pass through unchanged. */
	@Test
	public void everythingElsePassesThrough() throws Exception {
		List<String> calls = new ArrayList<String>();
		Connection connection = TuffyCompatibility.compatible(recorder(calls));
		connection.createStatement(ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_UPDATABLE);
		connection.prepareStatement("SELECT 1", ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY);
		connection.prepareStatement("SELECT 1", new int[] { 1 }); // generated keys: not a type
		connection.setAutoCommit(false);
		connection.createStatement();
		assertArrayEquals(new String[] {
				"createStatement(" + ResultSet.TYPE_SCROLL_INSENSITIVE + ", " + ResultSet.CONCUR_UPDATABLE + ")",
				"prepareStatement(SELECT 1, " + ResultSet.TYPE_FORWARD_ONLY + ", " + ResultSet.CONCUR_READ_ONLY + ")",
				calls.get(2), "setAutoCommit(false)", "createStatement()" }, calls.toArray());
		assertTrue(calls.get(2), calls.get(2).startsWith("prepareStatement(SELECT 1, [I@"));
	}

	/** The wrapper keeps the driver's interfaces: Tuffy casts to PGConnection to bulk-load with CopyManager. */
	@Test
	public void wrappedConnectionIsStillAPGConnection() throws Exception {
		Class<?> pgConnection = Class.forName("org.postgresql.PGConnection");
		Class<?> real = Class.forName("org.postgresql.jdbc.PgConnection");
		List<Class<?>> interfaces = java.util.Arrays.asList(TuffyCompatibility.publicInterfaces(real));
		assertTrue(interfaces.toString(), interfaces.contains(Connection.class));
		// PgConnection implements BaseConnection, which extends PGConnection: a proxy over them is one, as Tuffy's
		// cast needs
		Object proxy = Proxy.newProxyInstance(real.getClassLoader(), TuffyCompatibility.publicInterfaces(real),
				new InvocationHandler() {
					public Object invoke(Object p, Method m, Object[] a) {
						return null;
					}
				});
		assertTrue(pgConnection.isInstance(proxy));
	}

	/** After install, the registered PostgreSQL driver is the wrapper, once, however often install runs. */
	@Test
	public void installWrapsTheDriverOnce() throws Exception {
		TuffyCompatibility.install();
		TuffyCompatibility.install();
		int wrappers = 0;
		for (Driver driver : Collections.list(DriverManager.getDrivers())) {
			assertTrue("unwrapped " + driver, !"org.postgresql.Driver".equals(driver.getClass().getName()));
			if (driver instanceof TuffyCompatibility.TuffyDriver) {
				wrappers++;
				assertTrue(driver.acceptsURL("jdbc:postgresql://localhost/tuffydb"));
				assertTrue(driver.getMajorVersion() >= 42);
			}
		}
		assertEquals(1, wrappers);
		assertTrue(DriverManager.getDriver("jdbc:postgresql://localhost/x") instanceof TuffyCompatibility.TuffyDriver);
	}
}
