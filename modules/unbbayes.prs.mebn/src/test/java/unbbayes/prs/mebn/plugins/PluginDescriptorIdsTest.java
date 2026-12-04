package unbbayes.prs.mebn.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * The plug-in descriptors under this module's {@code plugins/} folder (used to run UnBBayes with
 * the MEBN plug-in from the module folder) must not repeat a plug-in id: JPF keeps only one of
 * them (issue #347).
 */
public class PluginDescriptorIdsTest {

	private static final Pattern PLUGIN_ID = Pattern.compile("<plugin\\s+id=\"([^\"]+)\"");

	@Test
	public void pluginIdsAreUnique() throws Exception {
		File[] folders = new File("plugins").listFiles(File::isDirectory);
		assertNotNull("run from the module folder", folders);
		Map<String, String> folderById = new HashMap<String, String>();
		for (File folder : folders) {
			File descriptor = new File(folder, "plugin.xml");
			if (!descriptor.isFile()) {
				continue;
			}
			String xml = new String(Files.readAllBytes(descriptor.toPath()), StandardCharsets.UTF_8);
			Matcher matcher = PLUGIN_ID.matcher(xml);
			assertTrue(descriptor + " has no plugin id", matcher.find());
			String previous = folderById.put(matcher.group(1), folder.getName());
			assertEquals("plug-in id " + matcher.group(1) + " is declared in " + previous + " and in "
					+ folder.getName(), null, previous);
		}
	}

	@Test
	public void theXmlbifFolderRegistersXmlbif() throws Exception {
		String xml = new String(Files.readAllBytes(new File("plugins/unbbayes.io.XMLBIF/plugin.xml").toPath()),
				StandardCharsets.UTF_8);
		assertTrue(xml, xml.contains("value=\"unbbayes.io.XMLBIFIO\""));
	}
}
