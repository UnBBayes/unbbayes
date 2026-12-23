package unbbayes.prs.mebn.kb.powerloom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

import unbbayes.TextModeRunner;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;

/**
 * {@link PowerLoomKB#loadModule(File, boolean)} rewrites a .plm file into a temporary copy before PowerLoom loads it. The copy
 * was "Temp.plm" in the working directory, one name for every knowledge base: two loading at once (two test JVMs in one module
 * folder, or two threads of one program) overwrote and deleted it under each other, so one loaded the other's modules
 * (PowerLoom's NoSuchContextException) or the other's findings (a wrong SSBN). Found by running a module's tests in two forks
 * (#2689). The copy now has a name of its own in the temporary folder, and is deleted after the load.
 */
public class PowerLoomKBTempFileTest {

	/** The temporary copies this class's loads may leave, by name. */
	private static Set<String> copiesInTmp() {
		Set<String> out = new HashSet<String>();
		String[] names = new File(System.getProperty("java.io.tmpdir")).list();
		if (names != null) {
			for (String n : names) {
				if (n.startsWith("unbbayes-powerloom-") && n.endsWith(".plm")) {
					out.add(n);
				}
			}
		}
		return out;
	}

	/**
	 * The copies in the temporary folder that were not there before this test's load, looked at again for up to about a
	 * second while any are left. Another JVM running this module's tests (forkCount 2) may be in the middle of a load of
	 * its own, and its copy, gone when that load ends, is not one this load left behind.
	 *
	 * @param before the copies seen before this test's load
	 * @return the new copies still there after about a second, or none
	 */
	private static Set<String> newCopies(Set<String> before) throws InterruptedException {
		Set<String> left = copiesInTmp();
		left.removeAll(before);
		for (int i = 0; i < 20 && !left.isEmpty(); i++) {
			Thread.sleep(50);
			Set<String> now = copiesInTmp();
			// only a copy that stays the whole time counts: a new one appearing now is another load's
			left.retainAll(now);
		}
		return left;
	}

	/**
	 * A file called Temp.plm in the working directory is someone else's: a load must neither overwrite nor delete it, and
	 * must leave no copy of its own behind.
	 */
	@Test
	public void loadingAModuleLeavesAFileCalledTempPlmAloneAndNoCopyBehind() throws Exception {
		File other = new File("Temp.plm");
		boolean existed = other.exists();
		byte[] before = existed ? Files.readAllBytes(other.toPath()) : null;
		String mine = "; not PowerLoom's: a file another process owns\n";
		Files.write(other.toPath(), mine.getBytes(StandardCharsets.UTF_8));
		Set<String> copiesBefore = copiesInTmp();
		KnowledgeBase kb = null;
		try {
			MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance()
					.load(new File(getClass().getResource("/SingleNodeWithFindings.owl").toURI()));
			assertNotNull(mebn);
			TextModeRunner runner = new TextModeRunner();
			kb = runner.createKnowledgeBase(PowerLoomKB.getNewInstanceKB(), mebn);
			kb.loadModule(new File(getClass().getResource("/SingleNodeWithFindings.plm").toURI()), true);
			runner.fillFindings(mebn, kb);

			// the findings of the file were loaded: the instances a, b and c are in the MEBN
			assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("a"));

			assertTrue("the load deleted Temp.plm", other.exists());
			assertEquals("the load overwrote Temp.plm", mine,
					new String(Files.readAllBytes(other.toPath()), StandardCharsets.UTF_8));
			Set<String> left = newCopies(copiesBefore);
			assertTrue("temporary copies left behind: " + left, left.isEmpty());
		} finally {
			if (kb instanceof PowerLoomKB) {
				((PowerLoomKB) kb).destroy();
			}
			if (existed) {
				Files.write(other.toPath(), before);
			} else {
				other.delete();
			}
		}
	}
}
