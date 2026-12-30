package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** Where several readers take a file's extension, the one that is alone in recognising the content reads it (#2223). */
public class ReaderByContentTest {

	private final File file = new File("sales.net");

	/** A reader of .net files that says of the content what it is told to say. */
	private static class Reader implements BaseIO {
		private final Boolean sure; // null: it fails while looking
		final Graph read = new ProbabilisticNetwork("read");
		boolean keeps;

		@Override
		public boolean keepsLearnedFromFile(File file) {
			return keeps;
		}

		Reader(Boolean sure) {
			this.sure = sure;
		}

		@Override
		public boolean recognises(File file) throws IOException {
			if (sure == null) {
				throw new IOException("can't look");
			}
			return sure;
		}

		@Override
		public Graph load(File input) {
			return read;
		}

		@Override
		public void save(File output, Graph net) {
		}

		@Override
		public boolean supports(File file, boolean isLoadOnly) {
			return true;
		}

		@Override
		public String[] getSupportedFileExtensions(boolean isLoadOnly) {
			return new String[] { "net" };
		}

		@Override
		public String getSupportedFilesDescription(boolean isLoadOnly) {
			return "net";
		}

		@Override
		public void setName(String name) {
		}

		@Override
		public String getName() {
			return "reader";
		}
	}

	private static FileExtensionIODelegator of(BaseIO... readers) {
		FileExtensionIODelegator delegator = new FileExtensionIODelegator();
		List<BaseIO> list = new ArrayList<>();
		for (BaseIO reader : readers) {
			list.add(reader);
		}
		delegator.setDelegators(list);
		return delegator;
	}

	@Test
	public void theOnlyReaderThatIsSureReadsTheFile() throws Exception {
		Reader other = new Reader(false), sure = new Reader(true);
		FileExtensionIODelegator delegator = of(other, sure, new Reader(null));
		assertSame(sure.read, delegator.load(file));
	}

	/** What the file keeps inside is answered by the reader that was picked, so that a file beside it doesn't replace it. */
	@Test
	public void thePickedReaderSaysWhatTheFileKeeps() throws Exception {
		Reader sure = new Reader(true);
		sure.keeps = true;
		FileExtensionIODelegator delegator = of(new Reader(false), sure);
		assertEquals("nothing read yet", false, delegator.keepsLearnedFromFile(file));
		delegator.load(file);
		assertEquals(true, delegator.keepsLearnedFromFile(file));
		assertEquals("another file", false, delegator.keepsLearnedFromFile(new File("other.net")));
	}

	@Test
	public void twoThatAreSureAreAskedAboutAsBefore() throws Exception {
		assertAsks(of(new Reader(true), new Reader(true)));
	}

	@Test
	public void noneThatIsSureIsAskedAboutAsBefore() throws Exception {
		assertAsks(of(new Reader(false), new Reader(null)));
	}

	/** A reader of an older plug-in doesn't have the method, and so is never sure. */
	@Test
	public void aReaderWithoutTheMethodIsNeverSure() throws Exception {
		BaseIO old = new NetIO();
		assertEquals(false, old.recognises(file));
		assertAsks(of(old, new Reader(false)));
	}

	@Test
	public void oneReaderForTheExtensionIsUsedWhateverItSays() throws Exception {
		Reader only = new Reader(false);
		assertSame(only.read, of(only).load(file));
		try {
			of().load(file);
			fail("read with no reader");
		} catch (LoadException expected) {
			// no reader takes the file
		}
		assertNull(of().getCompatibleIOs(file, true).stream().findAny().orElse(null));
	}

	private void assertAsks(FileExtensionIODelegator delegator) throws LoadException {
		try {
			delegator.load(file);
			fail("read without asking");
		} catch (FileExtensionIODelegator.MoreThanOneCompatibleIOException expected) {
			// which reader is the question, as before
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}
}
