package unbbayes.io.msbn.impl;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.msbn.SingleAgentMSBN;

/** Both folder formats say which files saving writes, so that UnBBayes can ask before it replaces one (#3047). */
public class MSBNFilesWrittenTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** What the format says is what appears in the folder. */
	@Test
	public void saysTheFilesThatSavingWrites() throws Exception {
		SingleAgentMSBN msbn = DefaultMSBNIO.newInstance().loadMSBN(new File("examples/msbn/5partc"));
		File nets = folder.newFolder();
		List<File> said = DefaultMSBNIO.newInstance().getFilesWritten(nets, msbn);
		assertEquals(msbn.getNetCount(), said.size());
		DefaultMSBNIO.newInstance().save(nets, msbn);
		assertEquals(new TreeSet<File>(said), new TreeSet<File>(Arrays.asList(nets.listFiles())));

		File xmls = folder.newFolder();
		said = XMLBIFMSBNIO.getInstance().getFilesWritten(xmls, msbn);
		assertEquals(msbn.getNetCount(), said.size());
		XMLBIFMSBNIO.getInstance().save(xmls, msbn);
		assertEquals(new TreeSet<File>(said), new TreeSet<File>(Arrays.asList(xmls.listFiles())));

		File missing = new File(folder.getRoot(), "missing");
		assertEquals("nothing is written without the folder", Collections.emptyList(),
				DefaultMSBNIO.newInstance().getFilesWritten(missing, msbn));
		assertEquals("no graph", Collections.singletonList(nets), DefaultMSBNIO.newInstance().getFilesWritten(nets, null));
		assertEquals("no graph", Collections.singletonList(xmls), XMLBIFMSBNIO.getInstance().getFilesWritten(xmls, null));
	}
}
