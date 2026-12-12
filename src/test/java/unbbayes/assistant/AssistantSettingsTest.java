package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.attribute.PosixFilePermission;
import java.util.EnumSet;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Tests {@link AssistantSettings} (issue #488): per-user storage, owner-only file, no key in logs. */
public class AssistantSettingsTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void savesAndLoadsWithAnOwnerOnlyFile() throws Exception {
		File settingsFolder = new File(folder.getRoot(), ".unbbayes");
		AssistantSettings settings = AssistantSettings.of(Provider.GEMINI, "AIza-test");
		settings.setModel("gemini-x");
		settings.setReasoningEffort("low");
		settings.save(settingsFolder);

		AssistantSettings loaded = AssistantSettings.load(settingsFolder);
		assertEquals(Provider.GEMINI, loaded.getProvider());
		assertEquals(Provider.GEMINI.getBaseUrl(), loaded.getBaseUrl());
		assertEquals("gemini-x", loaded.getModel());
		assertEquals("AIza-test", loaded.getApiKey());
		assertEquals("low", loaded.getReasoningEffort());
		File file = new File(settingsFolder, AssistantSettings.FILE_NAME);
		try {
			assertEquals(EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
					Files.getPosixFilePermissions(file.toPath()));
		} catch (UnsupportedOperationException windows) {
			// no POSIX permissions here
		}
	}

	@Test
	public void noFileMeansNotSetUp() throws Exception {
		AssistantSettings settings = AssistantSettings.load(folder.getRoot());
		assertNull(settings.getProvider());
		assertFalse(settings.isComplete());
	}

	@Test
	public void unknownProviderIsIgnored() throws Exception {
		FileOutputStream out = new FileOutputStream(new File(folder.getRoot(), AssistantSettings.FILE_NAME));
		out.write("provider=SOMETHING_NEW\nmodel=m\n".getBytes("UTF-8"));
		out.close();
		AssistantSettings settings = AssistantSettings.load(folder.getRoot());
		assertNull(settings.getProvider());
		assertEquals("m", settings.getModel());
	}

	@Test
	public void completenessAndToStringWithoutKey() {
		assertTrue(AssistantSettings.of(Provider.OLLAMA, null).isComplete());
		assertFalse(AssistantSettings.of(Provider.GEMINI, " ").isComplete());
		AssistantSettings gemini = AssistantSettings.of(Provider.GEMINI, "AIza-secret");
		assertTrue(gemini.isComplete());
		assertFalse(gemini.toString().contains("AIza-secret"));
		assertTrue(gemini.toString().contains("key set"));
		assertFalse(AssistantSettings.of(Provider.CUSTOM, null).isComplete()); // no URL or model yet
	}
}
