package unbbayes.util.extension.install;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.stream.Collectors;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * One plug-in's folder can be read-only while the folder for plug-ins isn't (#4558). A class of its own: the Windows check of
 * {@link PluginExchangeTest} allows no skipped test there.
 */
public class ReadOnlyPluginFolderTest {

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	@Test
	public void itIsNotReportedAsAFileInUse() throws Exception {
		Assume.assumeFalse("Windows sets the rights of a folder another way", System.getProperty("os.name").startsWith("Windows"));
		Folder folder = new Folder(root.getRoot());
		PluginList list = Folder.list("alone, 1.0.0", "alone, 2.0.0");
		folder.install(list, "alone 1.0.0");
		folder.add(list, "alone 2.0.0").save();
		File alone = folder.plugins.listFiles((dir, name) -> name.startsWith("alone"))[0];
		assertTrue(alone.setWritable(false));
		try {
			Assume.assumeFalse("root writes anyway", Files.isWritable(alone.toPath()));
			assertEquals("alone 1.0.0 -> 2.0.0 NOT_WRITABLE", folder.restart().getNotDone().stream()
					.map(each -> each + " " + each.getFailure()).collect(Collectors.joining(", ")));
		} finally {
			alone.setWritable(true);
		}
	}
}
