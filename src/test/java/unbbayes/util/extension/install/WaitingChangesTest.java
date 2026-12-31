package unbbayes.util.extension.install;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The set that waits for the restart, and <i>Undo</i> (#4067): each row of <i>Plug-ins that need each other</i> on the design page. */
public class WaitingChangesTest {

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private Folder folder;

	@Before
	public void setUp() {
		folder = new Folder(root.getRoot());
	}

	/** <i>user</i> needs <i>base</i> of the same major version; <i>other</i> does too; <i>alone</i> needs nothing. */
	private static PluginList list() throws IOException {
		return Folder.list("base, 1.0.0", "base, 2.0.0", "user, 1.0.0, base 1.0.0", "user, 2.0.0, base 2.0.0", "other, 1.0.0, base 1.0.0",
				"other, 2.0.0, base 2.0.0", "alone, 1.0.0", "alone, 2.0.0");
	}

	private static PluginCopy copy(WaitingChanges waiting, String key) {
		return waiting.getSet().getCopy(key);
	}

	private static String back(WaitingChanges waiting, String key) {
		return Folder.names(waiting.getTakenBackWith(key));
	}

	private static String all(WaitingChanges waiting) {
		return Folder.names(waiting.getChanges());
	}

	@Test
	public void anInstallationBringsWhatItNeeds() throws Exception {
		WaitingChanges waiting = folder.add(list(), "user 1.0.0");
		assertEquals("base -> 1.0.0, user -> 1.0.0", all(waiting));
		assertEquals("base -> 1.0.0, user -> 1.0.0", all(folder.waiting())); // it is saved
		assertEquals("nothing is there yet", "", folder.installed());
		assertTrue(folder.files().isEmpty());
	}

	/** An update of a plug-in that came with UnBBayes is told as one, though the user's folder had no copy of it (#4943). */
	@Test
	public void anUpdateOfOneThatUnBBayesBringsKeepsTheVersionBefore() throws Exception {
		Folder.unzip(folder.program, "alone-1.0.0", Folder.manifest("alone", "1.0.0", "5.0.0"));
		WaitingChange added = folder.add(list(), "alone 2.0.0").get("alone");
		assertNull("the user's folder has none", added.getFrom());
		assertEquals("1.0.0", added.getVersionBefore());
		assertEquals("it is saved", "1.0.0", folder.waiting().get("alone").getVersionBefore());
		PluginStart.run(folder.plugins, folder.program, null, Folder.CORE);
		assertEquals("1.0.0", StartMemory.read(folder.plugins).getChanged().get("alone").from());
	}

	// ---- Undo

	@Test
	public void undoTakesBackWhatCameWithIt() throws Exception {
		WaitingChanges waiting = folder.add(list(), "user 1.0.0");
		assertEquals("base -> 1.0.0, user -> 1.0.0", back(waiting, "user"));
		waiting.takeBack("user");
		waiting.save();
		assertEquals("", all(folder.waiting()));
		assertEquals("no download is left", 0, new File(folder.plugins, ".arriving/ready").list().length);
	}

	@Test
	public void undoTakesBackWhatNeedsIt() throws Exception {
		assertEquals("base -> 1.0.0, user -> 1.0.0", back(folder.add(list(), "user 1.0.0"), "base"));
	}

	@Test
	public void undoLeavesWhatAnotherOneNeeds() throws Exception {
		folder.add(list(), "user 1.0.0");
		WaitingChanges waiting = folder.add(list(), "other 1.0.0");
		assertEquals("user -> 1.0.0", back(waiting, "user"));
		waiting.takeBack("user");
		assertEquals("base -> 1.0.0, other -> 1.0.0", all(waiting));
		assertEquals("now nobody else needs it", "base -> 1.0.0, other -> 1.0.0", back(waiting, "other"));
	}

	@Test
	public void undoLeavesWhatTheUserAskedForToo() throws Exception {
		folder.add(list(), "base 1.0.0");
		assertEquals("user -> 1.0.0", back(folder.add(list(), "user 1.0.0"), "user"));
	}

	/** user 1 can't work with base 2, so one can't go back without the other. */
	@Test
	public void undoOfAnUpdateLeavesNoOldVersionWithoutWhatItNeeds() throws Exception {
		folder.install(list(), "user 1.0.0", "alone 1.0.0");
		WaitingChanges waiting = folder.add(list(), "base 2.0.0", "alone 2.0.0");
		assertEquals("alone 1.0.0 -> 2.0.0, base 1.0.0 -> 2.0.0, user 1.0.0 -> 2.0.0", all(waiting));
		assertEquals("base 1.0.0 -> 2.0.0, user 1.0.0 -> 2.0.0", back(waiting, "user"));
		assertEquals("base 1.0.0 -> 2.0.0, user 1.0.0 -> 2.0.0", back(waiting, "base"));
		assertEquals("alone 1.0.0 -> 2.0.0", back(waiting, "alone"));
	}

	@Test
	public void undoOfARemoval() throws Exception {
		folder.install(list(), "user 1.0.0", "other 1.0.0");
		WaitingChanges waiting = folder.waiting();
		waiting.remove(copy(waiting, "base"));
		assertEquals("base 1.0.0 -> removed, other 1.0.0 -> removed, user 1.0.0 -> removed", all(waiting));
		// user can't come back without base, and other only went because of base
		assertEquals("base 1.0.0 -> removed, other 1.0.0 -> removed, user 1.0.0 -> removed", back(waiting, "user"));

		waiting = folder.waiting();
		waiting.remove(copy(waiting, "other"));
		waiting.remove(copy(waiting, "base"));
		assertEquals("the user removed other too", "base 1.0.0 -> removed, user 1.0.0 -> removed", back(waiting, "user"));
		waiting.takeBack("user");
		assertEquals("other 1.0.0 -> removed", all(waiting));
	}

	@Test
	public void undoOfNothing() throws Exception {
		assertEquals("", back(folder.waiting(), "user"));
	}

	// ---- Remove

	@Test
	public void aRemovalNamesWhatNeedsIt() throws Exception {
		folder.install(list(), "user 1.0.0", "other 1.0.0", "alone 1.0.0");
		WaitingChanges waiting = folder.waiting();
		WaitingChanges.Removal removal = waiting.getRemovedWith(copy(waiting, "base"));
		assertEquals("base 1.0.0", removal.getRemoved().get(0).toString());
		assertEquals("base 1.0.0, other 1.0.0, user 1.0.0", Folder.names(removal.getRemoved()));
		assertEquals("", Folder.names(removal.getStopping()));
		assertEquals("nothing is changed by asking", "", all(waiting));
		assertEquals("alone 1.0.0", Folder.names(waiting.getRemovedWith(copy(waiting, "alone")).getRemoved()));
	}

	@Test
	public void aRemovalTakesBackAnInstallationThatNeedsIt() throws Exception {
		folder.install(list(), "base 1.0.0");
		WaitingChanges waiting = folder.add(list(), "user 1.0.0", "alone 1.0.0");
		WaitingChanges.Removal removal = waiting.getRemovedWith(copy(waiting, "base"));
		assertEquals("base 1.0.0", Folder.names(removal.getRemoved()));
		assertEquals("user -> 1.0.0", Folder.names(removal.getTakenBack()));
		waiting.remove(copy(waiting, "base"));
		assertEquals("alone -> 1.0.0, base 1.0.0 -> removed", all(waiting));
	}

	/** <i>Go back:</i> the version that came with UnBBayes is used again. */
	@Test
	public void goBack() throws Exception {
		Folder.unzip(folder.program, "base", Folder.manifest("base", "1.0.0", "5.0.0"));
		folder.install(list(), "base 2.0.0");
		WaitingChanges waiting = folder.waiting();
		waiting.remove(copy(waiting, "base"));
		assertTrue(Folder.names(waiting.getInstalled()), Folder.names(waiting.getInstalled()).contains("base 1.0.0"));

		folder.install(list(), "user 2.0.0");
		waiting = folder.waiting();
		assertEquals("off, because user needs the newer one", "base 2.0.0, user 2.0.0",
				Folder.names(waiting.getRemovedWith(copy(waiting, "base")).getRemoved()));
	}

	/** What came with UnBBayes can't be removed. It is named, and then it stops. */
	@Test
	public void aRemovalThatStopsAPartOfUnBBayes() throws Exception {
		Folder.unzip(folder.program, "fixed", Folder.manifest("fixed", "1.0.0", "5.0.0", "base 1.0.0"));
		folder.install(list(), "base 1.0.0");
		WaitingChanges waiting = folder.waiting();
		assertEquals("fixed 1.0.0", Folder.names(waiting.getRemovedWith(copy(waiting, "base")).getStopping()));
		waiting.remove(copy(waiting, "base"));
		assertEquals("base 1.0.0 -> removed", all(waiting));
		waiting.save();
		assertEquals("base 1.0.0 -> removed", Folder.names(folder.restart().getDone()));
		try {
			folder.waiting().remove(folder.others().get(0));
			fail("removed from the program's folder");
		} catch (IllegalArgumentException e) {
			assertTrue(new File(folder.program, "fixed").exists());
		}
	}

	// ---- downloads

	/** <i>Not updated, because it needs base 2.0.0.</i> The same as if the user took the failed one back. */
	@Test
	public void aDownloadThatFails() throws Exception {
		folder.install(list(), "user 1.0.0", "alone 1.0.0");
		WaitingChanges waiting = folder.waiting();
		PluginList list = list();
		waiting.add(UpdatePlan.of(Arrays.asList(Folder.release(list, "base 2.0.0"), Folder.release(list, "alone 2.0.0"),
				Folder.release(list, "user 2.0.0")), waiting.getInstalled(), list, Folder.CORE));
		assertEquals("base 1.0.0 -> 2.0.0, user 1.0.0 -> 2.0.0", back(waiting, "base"));
		waiting.takeBack("base");
		assertEquals("alone 1.0.0 -> 2.0.0", all(waiting));
	}

	/** UnBBayes ends during <i>Update all</i>: what is ready stays, if it works without the rest. */
	@Test
	public void savedIsOnlyWhatIsReady() throws Exception {
		folder.install(list(), "user 1.0.0", "alone 1.0.0");
		WaitingChanges waiting = folder.waiting();
		PluginList list = list();
		waiting.add(UpdatePlan.of(Arrays.asList(Folder.release(list, "user 2.0.0"), Folder.release(list, "alone 2.0.0")),
				waiting.getInstalled(), list, Folder.CORE));
		waiting.save();
		assertEquals("", all(folder.waiting()));
		folder.prepare(Folder.release(list, "alone 2.0.0"));
		folder.prepare(Folder.release(list, "user 2.0.0"));
		waiting.save();
		assertEquals("user needs base", "alone 1.0.0 -> 2.0.0", all(folder.waiting()));
		folder.prepare(Folder.release(list, "base 2.0.0"));
		waiting.save();
		assertEquals("alone 1.0.0 -> 2.0.0, base 1.0.0 -> 2.0.0, user 1.0.0 -> 2.0.0", all(folder.waiting()));
	}

	@Test
	public void aNewerVersionTakesTheWaitingOnesPlace() throws Exception {
		folder.add(list(), "alone 1.0.0");
		assertEquals("alone -> 2.0.0", all(folder.add(list(), "alone 2.0.0")));
		assertEquals(1, new File(folder.plugins, ".arriving/ready").list().length);
	}

	// ---- what is there

	/** A plug-in that doesn't work already isn't a reason to keep the others from changing. */
	@Test
	public void oneThatIsBrokenAlready() throws Exception {
		Folder.unzip(folder.plugins, "broken", Folder.manifest("broken", "1.0.0", "5.0.0", "nowhere 1.0.0"));
		WaitingChanges waiting = folder.add(list(), "user 1.0.0");
		assertEquals("base -> 1.0.0, user -> 1.0.0", back(waiting, "user"));
		waiting.remove(copy(waiting, "broken/"));
		assertEquals("base -> 1.0.0, broken 1.0.0 -> removed, user -> 1.0.0", all(waiting));
	}

	/** One made for UnBBayes 4 isn't used. A new version of it is an update. */
	@Test
	public void oneForUnBBayes4() throws Exception {
		Folder.unzip(folder.plugins, "base-old", Folder.manifest("base", "0.9.0", "4.50.0"));
		WaitingChanges waiting = folder.waiting();
		PluginList list = list();
		assertEquals("base 0.9.0", Folder.names(waiting.getInstalled()));
		UpdatePlan plan = UpdatePlan.of(Collections.singleton(Folder.release(list, "user 1.0.0")), waiting.getInstalled(), list, Folder.CORE);
		assertEquals("[base 1.0.0]", plan.getAlsoUpdated().toString());
	}

	@Test
	public void aPlanThatIsNotPossible() throws Exception {
		WaitingChanges waiting = folder.waiting();
		PluginList list = Folder.list("user, 1.0.0, base 1.0.0");
		UpdatePlan plan = UpdatePlan.of(Collections.singleton(Folder.release(list, "user 1.0.0")), waiting.getInstalled(), list, Folder.CORE);
		try {
			waiting.add(plan);
			fail("added");
		} catch (IllegalArgumentException e) {
			assertEquals("", all(waiting));
		}
	}

	@Test
	public void whatWaitsCannotBeRead() throws Exception {
		folder.add(list(), "user 1.0.0");
		File file = new File(folder.plugins, ".arriving/changes.json");
		String good = new String(Files.readAllBytes(file.toPath()));
		for (String bad : new String[] { "", "{", "{}", good.replace("\"format\": 1", "\"format\": 2"), good.substring(0, good.length() / 2),
				good.replace("\"list\"", "\"lost\""), good.replace("\"to\": \"1.0.0\"", "\"to\": \"3.0.0\""), good.replace("\"asked\"", "\"x\"") }) {
			assertFalse(bad, bad.equals(good));
			Files.write(file.toPath(), bad.getBytes());
			try {
				folder.waiting();
				fail("read: " + bad);
			} catch (IOException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("changes.json"));
			}
		}
	}
}
