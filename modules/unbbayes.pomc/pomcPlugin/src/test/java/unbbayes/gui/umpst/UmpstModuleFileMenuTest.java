package unbbayes.gui.umpst;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

import unbbayes.model.umpst.project.UMPSTProject;
import unbbayes.util.extension.UnBBayesModule;

/**
 * The UnBBayes File menu opens and saves {@code .ump} files through
 * {@link UmpstModule#getIO()}, {@link UmpstModule#openFile(File)} and
 * {@link UmpstModule#getPersistingGraph()} (issue #372).
 */
public class UmpstModuleFileMenuTest {

	@Test
	public void theModuleOpensAndExposesTheProjectForSaving() throws Exception {
		File example = new File(getClass().getResource("/unbbayes/io/umpst/related-participants.ump").toURI());
		UmpstModule module = new UmpstModule();

		assertNotNull("File > Open looks for modules whose IO supports the file", module.getIO());
		assertTrue(module.getIO().supports(example, true));
		assertTrue(module.getIO().supports(example, false));

		UnBBayesModule opened = module.openFile(example);
		assertSame(module, opened);
		assertEquals(example, opened.getFile());

		UMPSTProject project = (UMPSTProject) module.getPersistingGraph();
		assertNotNull("File > Save saves getPersistingGraph()", project);
		assertEquals(3, project.getMapEntity().size());
		assertSame(project, module.getMenuPanel().getUmpstProject());
	}
}
