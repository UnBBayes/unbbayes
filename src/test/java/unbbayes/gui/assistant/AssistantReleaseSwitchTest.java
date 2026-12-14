package unbbayes.gui.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import unbbayes.util.ApplicationPropertyHolder;

/**
 * The switch that keeps Help &gt; UnBBayes Assistant out of release builds (issues #488, #489):
 * shown in -SNAPSHOT, alpha (#918) and beta (#1056) builds, hidden in other releases, and the {@code unbbayes.assistant} system
 * property overrides both. Headless: it tests the rule, not the menu.
 */
public class AssistantReleaseSwitchTest {

	@Test
	public void snapshotsShowItReleasesDont() {
		assertTrue(AssistantWindow.isOffered("4.37.62-SNAPSHOT", null));
		assertFalse(AssistantWindow.isOffered("4.37.52", null));
		assertFalse(AssistantWindow.isOffered("4.37.52-rc1", null));
		assertFalse(AssistantWindow.isOffered(null, null));
	}

	/** The first alpha with the assistant (#918) shows it; a release candidate still doesn't. */
	@Test
	public void alphasShowIt() {
		assertTrue(AssistantWindow.isOffered("4.46.66-alpha1", null));
		assertTrue(AssistantWindow.isOffered("4.46.66-alpha", null));
		assertTrue(AssistantWindow.isOffered(" 4.46.66-alpha.2 ", null));
		assertFalse(AssistantWindow.isOffered("4.46.66-alphabet", null));
		assertFalse(AssistantWindow.isOffered("4.46.66-rc1", null));
		assertFalse(AssistantWindow.isOffered("4.46.66-alpha1", "false"));
	}

	/** Beta builds show it too (#1056); the whole suffix must be a beta, and the property still wins. */
	@Test
	public void betasShowIt() {
		assertTrue(AssistantWindow.isOffered("4.49.0-beta1", null));
		assertTrue(AssistantWindow.isOffered("4.49.0-beta", null));
		assertTrue(AssistantWindow.isOffered(" 4.49.0-beta.2 ", null));
		assertFalse(AssistantWindow.isOffered("4.49.0-betamax", null));
		assertFalse(AssistantWindow.isOffered("4.49.0-beta1-rc1", null));
		assertFalse(AssistantWindow.isOffered("4.49.0-rc1", null));
		assertFalse(AssistantWindow.isOffered("4.49.0-beta1", "false"));
	}

	@Test
	public void propertyOverridesTheVersion() {
		assertTrue(AssistantWindow.isOffered("4.37.52", "true"));
		assertTrue(AssistantWindow.isOffered("4.37.52", " TRUE "));
		assertFalse(AssistantWindow.isOffered("4.37.62-SNAPSHOT", "false"));
		// blank means not set
		assertTrue(AssistantWindow.isOffered("4.37.62-SNAPSHOT", "  "));
		assertEquals("unbbayes.assistant", AssistantWindow.ENABLED_PROPERTY);
	}

	/** This checkout is a development build, so the app shows the item (main keeps it visible). */
	@Test
	public void thisBuildFollowsApplicationProperties() {
		String version = ApplicationPropertyHolder.getProperty().getProperty("version");
		String before = System.clearProperty(AssistantWindow.ENABLED_PROPERTY);
		try {
			assertEquals(version.endsWith("-SNAPSHOT") || version.matches(AssistantWindow.PRE_RELEASE), AssistantWindow.isOffered());
			System.setProperty(AssistantWindow.ENABLED_PROPERTY, "false");
			assertFalse(AssistantWindow.isOffered());
		} finally {
			if (before == null) {
				System.clearProperty(AssistantWindow.ENABLED_PROPERTY);
			} else {
				System.setProperty(AssistantWindow.ENABLED_PROPERTY, before);
			}
		}
	}
}
