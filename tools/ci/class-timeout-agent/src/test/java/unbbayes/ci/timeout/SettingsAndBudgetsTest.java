package unbbayes.ci.timeout;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

import org.junit.After;
import org.junit.Test;

/** Settings parsing, the fork check and budget lookup (UnBBayes#2611). */
public class SettingsAndBudgetsTest {

	@After
	public void clearProperties() {
		System.clearProperty(Settings.SCALE_PROPERTY);
		System.clearProperty(Settings.DISABLED_PROPERTY);
	}

	@Test
	public void defaults() {
		Settings s = Settings.parse(null);
		assertEquals("a hanging test must not hold the merge queue for long (#3627)", 180, s.floorSeconds, 0);
		assertEquals(1800, s.unknownSeconds, 0);
		assertEquals(30, s.graceSeconds, 0);
		assertEquals(1000, s.periodMillis);
		assertEquals("target/surefire-reports/class-timeouts", s.dumpDir);
		assertNull(s.budgetsFile);
		assertFalse(s.disabled);
	}

	@Test
	public void scaleFromThePropertyWinsAndAppliesToFloorAndUnknown() {
		System.setProperty(Settings.SCALE_PROPERTY, "2");
		Settings s = Settings.parse("floor=100,unknown=300,scale=5,grace=7");
		assertEquals(2, s.scale, 0);
		assertEquals(200, s.floorSeconds, 0);
		assertEquals(600, s.unknownSeconds, 0);
		assertEquals("grace is not scaled", 7, s.graceSeconds, 0);
	}

	@Test
	public void badNumbersAreRefused() {
		for (String bad : new String[] { "floor=abc", "floor=0", "scale=-1" }) {
			try {
				Settings.parse(bad);
				fail(bad + " was accepted");
			} catch (IllegalArgumentException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains("class-timeout agent"));
			}
		}
	}

	@Test
	public void aBadSettingDoesNotStartTheAgentAndDoesNotThrow() {
		assertNull(Agent.start("floor=abc", Thread.currentThread()));
	}

	@Test
	public void disabledStartsNothing() {
		System.setProperty(Settings.DISABLED_PROPERTY, "true");
		assertNull(Agent.start(null, Thread.currentThread()));
	}

	@Test
	public void onlySurefireForksAreWatched() {
		assertTrue(Agent.isSurefireFork("org.apache.maven.surefire.booter.ForkedBooter /tmp/x 1 2"));
		assertTrue(Agent.isSurefireFork("/w/target/surefire/surefirebooter-20261223_1.jar /w/target/surefire 1"));
		assertTrue(Agent.isSurefireFork("C:\\w\\target\\surefire\\surefirebooter123.jar a b"));
		assertFalse(Agent.isSurefireFork("org.codehaus.plexus.classworlds.launcher.Launcher -q test"));
		assertFalse(Agent.isSurefireFork("unbbayes.Main"));
		assertFalse(Agent.isSurefireFork("/tmp/app.jar"));
		assertFalse(Agent.isSurefireFork(""));
		assertFalse(Agent.isSurefireFork(null));
	}

	@Test
	public void budgetsAreScaledAndMissingClassesGetTheFloor() throws Exception {
		File f = File.createTempFile("budgets", ".properties");
		f.deleteOnExit();
		OutputStream out = new FileOutputStream(f);
		out.write("# from the baseline\nclass.a.B=40\nclass.a.C=x\nmethod.a.B=5\nother=1\n".getBytes("UTF-8"));
		out.close();
		Budgets b = new Budgets(Settings.parse("budgets=" + f.getPath() + ",floor=10,scale=1.5"));
		assertEquals(60, b.secondsFor("a.B"), 1e-9);
		assertEquals("unparseable value falls back to the floor", 15, b.secondsFor("a.C"), 1e-9);
		assertEquals(15, b.secondsFor("a.Missing"), 1e-9);
		assertFalse("method keys are not class budgets", b.has("a.B.method"));
	}

	@Test
	public void aLaterLoadOverridesTheFile() throws Exception {
		Budgets b = new Budgets(Settings.parse("floor=10"));
		b.load(new ByteArrayInputStream("class.a.B=40".getBytes("UTF-8")));
		b.load(new ByteArrayInputStream("class.a.B=50".getBytes("UTF-8")));
		assertEquals(50, b.secondsFor("a.B"), 0);
	}
}
