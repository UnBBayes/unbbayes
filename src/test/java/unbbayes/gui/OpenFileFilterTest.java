package unbbayes.gui;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;

import org.junit.Test;

import unbbayes.io.BaseIO;
import unbbayes.io.NetIO;
import unbbayes.io.OwnerAwareFileExtensionIODelegator;
import unbbayes.prs.Graph;
import unbbayes.util.extension.UnBBayesModule;

/**
 * File &gt; Open builds one file-type filter per module ({@link UnBBayesFrame#fileFilterFor}). A
 * module that claims no file type, such as the Learning plug-in's Virtual Evidence Learning
 * wizard (issue #565), gets none, so the chooser shows no blank entry for it.
 */
public class OpenFileFilterTest {

	/** A module whose I/O is the given one. */
	private static UnBBayesModule moduleWith(final BaseIO io) {
		return new UnBBayesModule() {
			private static final long serialVersionUID = 1L;

			@Override
			public String getModuleName() {
				return "test";
			}

			@Override
			public UnBBayesModule openFile(File file) throws IOException {
				return this;
			}

			@Override
			public BaseIO getIO() {
				return io;
			}

			@Override
			public Graph getPersistingGraph() {
				return null;
			}
		};
	}

	@Test
	public void moduleThatOpensNetFilesGetsAFilterForThem() {
		SimpleFileFilter filter = UnBBayesFrame.fileFilterFor(moduleWith(new NetIO()));
		assertNotNull(filter);
		assertTrue(filter.accept(new File("asia.net")));
	}

	@Test
	public void moduleThatClaimsNoFileGetsNoFilter() {
		OwnerAwareFileExtensionIODelegator none = new OwnerAwareFileExtensionIODelegator(null);
		none.getDelegators().clear();
		assertNull(UnBBayesFrame.fileFilterFor(moduleWith(none)));
	}

	@Test
	public void moduleWithoutIoGetsNoFilter() {
		assertNull(UnBBayesFrame.fileFilterFor(moduleWith(null)));
		assertNull(UnBBayesFrame.fileFilterFor(null));
	}
}
