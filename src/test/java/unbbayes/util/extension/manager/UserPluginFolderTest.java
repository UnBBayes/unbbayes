package unbbayes.util.extension.manager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * #1782: the app image is read-only, so plug-ins load from the app's own plug-in folder and from a per-user folder
 * (<code>~/.unbbayes/plugins</code>), which is created on first start. A user plug-in with the id of a bundled one is refused.
 */
public class UserPluginFolderTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private void plugin(File plugins, String folder, String id, String version) throws IOException {
		File dir = new File(plugins, folder);
		dir.mkdirs();
		String xml = "<?xml version=\"1.0\" ?>\n"
				+ "<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" \"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n"
				+ "<plugin id=\"" + id + "\" version=\"" + version + "\"/>\n";
		Files.write(new File(dir, "plugin.xml").toPath(), xml.getBytes(StandardCharsets.UTF_8));
	}

	private UnBBayesPluginContextHolder holder(File app, File user) {
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder();
		holder.setPluginsDirectoryName(app.getAbsolutePath());
		holder.setUserPluginsDirectory(user);
		return holder;
	}

	@Test
	public void pluginsLoadFromBothFolders() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "bundled", "test.bundled", "1.0.0");
		plugin(user, "mine", "test.mine", "1.0.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		h.publishPlugins();
		assertNotNull(h.getPluginManager().getRegistry().getPluginDescriptor("test.bundled"));
		assertNotNull(h.getPluginManager().getRegistry().getPluginDescriptor("test.mine"));
	}

	@Test
	public void theUserFolderIsCreatedOnFirstStart() throws IOException {
		File app = tmp.newFolder("app");
		File user = new File(tmp.getRoot(), "home/.unbbayes/plugins");
		assertFalse(user.exists());
		holder(app, user).publishPlugins();
		assertTrue(user.isDirectory());
	}

	@Test
	public void aUserPluginWithABundledIdIsRefusedWithAMessage() throws IOException {
		File app = tmp.newFolder("app");
		File user = tmp.newFolder("user");
		plugin(app, "bundled", "test.same", "1.0.0");
		plugin(user, "copy", "test.same", "2.0.0");
		UnBBayesPluginContextHolder h = holder(app, user);
		PrintStream err = System.err;
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		System.setErr(new PrintStream(out, true));
		try {
			h.publishPlugins();
		} finally {
			System.setErr(err);
		}
		String said = out.toString();
		assertTrue(said, said.contains("test.same") && said.contains("already installed"));
		assertEquals("the bundled one is the one loaded", "1.0.0",
				h.getPluginManager().getRegistry().getPluginDescriptor("test.same").getVersion().toString());
	}
}
