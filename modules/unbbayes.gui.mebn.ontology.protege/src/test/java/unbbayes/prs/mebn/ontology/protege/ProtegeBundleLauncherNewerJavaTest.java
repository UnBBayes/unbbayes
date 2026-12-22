package unbbayes.prs.mebn.ontology.protege;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.util.Properties;

import org.junit.Test;

/**
 * Guards the two Felix launch settings that keep the embedded Protégé 4.1 (PR-OWL 2 editor) working on
 * Java 21 and 25, found by the Java 21/25 spike (#1772, see {@code docs/design/mebn-java-21-25.md}).
 * <p>
 * The bundled Felix is 2.0.4 ({@code protege/bin/felix.jar}). Its {@code Felix.init()} calls
 * {@link System#setSecurityManager(SecurityManager)} only when the launch property
 * {@code org.osgi.framework.security} is set. Since Java 24 (JEP 486) that call always throws
 * {@link UnsupportedOperationException}, so the Protégé bundles would no longer start. Today the launcher
 * never sets the property, so Felix never installs a security manager: these tests keep it that way
 * (the wider "no SecurityManager anywhere" check is #1437).
 * <p>
 * They also keep {@code felix.service.urlhandlers=false}, the Java 9+ fix of #585: Felix 2.0's URL
 * handlers wrap the JVM's own by reflection, which Java 9 and later forbid.
 */
public class ProtegeBundleLauncherNewerJavaTest {

	/** OSGi launch property that makes Felix 2.0.4 call {@code System.setSecurityManager}. */
	private static final String FRAMEWORK_SECURITY = "org.osgi.framework.security";

	/** Felix property that turns its reflective URL stream handlers on or off (#585). */
	private static final String URL_HANDLERS = "felix.service.urlhandlers";

	/**
	 * The fixed table of launch properties must not name the security property, whatever its value: Felix
	 * only checks that it is present (an empty value or {@code osgi} installs its own security manager,
	 * any other value names a security manager class to install).
	 */
	@Test
	public void fixedLaunchPropertiesNeverTurnOnOsgiSecurity() {
		for (String[] property : ProtegeBundleLauncher.PROTEGEFRAMEWORKPROPERTIES) {
			assertFalse("Felix would call System.setSecurityManager, which throws on Java 24+",
					FRAMEWORK_SECURITY.equals(property[0]));
		}
	}

	/**
	 * The properties the launcher really hands to Felix (the fixed table plus the computed ones, such as
	 * the path of the OSGi jar) must not set the security property either, and must keep the JVM's own
	 * URL handlers.
	 */
	@Test
	public void launchPropertiesGivenToFelixAreSafeOnNewerJava() {
		Properties launch = ProtegeBundleLauncher.getInstance().getLaunchProperties();
		assertNotNull("the launcher must build its launch properties when created", launch);
		assertNull("Felix would call System.setSecurityManager, which throws on Java 24+",
				launch.getProperty(FRAMEWORK_SECURITY));
		// Felix 2.0's reflective URL handlers break http:/https: imports on Java 9+ (#585).
		assertEquals("false", launch.getProperty(URL_HANDLERS));
	}
}
