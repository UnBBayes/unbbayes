package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** The formats that save a file are asked about the network too (#3183). */
public class WriterByNetworkTest {

	private final File file = new File("asia.net");
	private final ProbabilisticNetwork plain = new ProbabilisticNetwork("plain");
	private final ProbabilisticNetwork special = new ProbabilisticNetwork("special");

	/** The usual writer, which takes any network; the facts kept beside the file are its own. */
	private final Writer usual = new Writer(false, false);
	/** As a plug-in's writer that is for one kind of network only, and keeps what the usual one would lose. */
	private final Writer tree = new Writer(true, true) {
		@Override
		public boolean canSave(File output, Graph graph) {
			return graph == special;
		}

		@Override
		public boolean isNeededToSave(File output, Graph graph) {
			return true;
		}
	};

	private final FileExtensionIODelegator delegator = new FileExtensionIODelegator() {
		{
			setDelegators(new ArrayList<BaseIO>(Arrays.asList(usual, tree)));
		}
	};

	@Test
	public void eachNetworkIsSavedByTheFormatForItWithoutAQuestion() throws IOException {
		delegator.save(file, plain);
		assertEquals(Arrays.asList((Graph) plain), usual.saved);
		delegator.save(file, special);
		assertEquals(Arrays.asList((Graph) special), tree.saved);
		assertEquals("the usual writer would lose part of it", 1, usual.saved.size());
		assertEquals("the question about replacing agrees", Arrays.asList(new File("asia.tree")),
				delegator.getFilesWritten(file, special));
		assertEquals(Arrays.asList(file), delegator.getFilesWritten(file, plain));
		assertTrue(delegator.canSave(file, plain));
	}

	/** A plug-in that was published before these methods answers as it did. */
	@Test
	public void anOldWriterAnswersByTheFileAlone() {
		assertTrue(usual.canSave(file, plain));
		assertFalse(usual.isNeededToSave(file, plain));
		assertFalse(usual.canSave(new File("asia.xml"), plain));
	}

	@Test
	public void afterASaveTheWriterSaysWhatTheFileKeeps() throws IOException {
		delegator.save(file, special);
		assertTrue(delegator.keepsLearnedFromFile(file));
		delegator.save(file, plain);
		assertFalse(delegator.keepsLearnedFromFile(file));
	}

	@Test
	public void whenNoFormatCanSaveTheUserReadsSo() {
		try {
			delegator.save(new File("asia.doc"), plain);
			throw new AssertionError("saved");
		} catch (IOException refused) {
			assertTrue(refused.getMessage(), refused.getMessage().contains("asia.doc"));
		}
	}

	@Test
	public void saveKeepsTheFormatThatTheUserChose() throws IOException {
		Writer other = new Writer(false, false);
		FileExtensionIODelegator two = new FileExtensionIODelegator() {
			{
				setDelegators(new ArrayList<BaseIO>(Arrays.asList(usual, other)));
			}
		};
		File chosen = new File("chosen.net");
		two.savedBy(chosen, other); // as after the list Format
		assertEquals(other, two.getPresentFormat(chosen));
		two.setKeepingFormat(true); // a plain Save
		two.save(chosen, plain);
		assertEquals("no question", Arrays.asList((Graph) plain), other.saved);
		assertTrue(usual.saved.isEmpty());
		two.setKeepingFormat(false); // a file was chosen, the same one or another
		try {
			two.save(chosen, plain);
			throw new AssertionError("saved without asking");
		} catch (FileExtensionIODelegator.MoreThanOneCompatibleIOException asked) {
			assertEquals(2, asked.getIOs().size());
		}
	}

	/** A file that was opened in this run is saved in the format that read it. */
	@Test
	public void theFormatThatReadTheFileIsThePresentOne() {
		File opened = new File("opened.net");
		ReaderChoices.used(opened, tree.getReaderId());
		assertEquals(tree, delegator.getPresentFormat(opened));
	}

	/** A reader that was picked by the file's content is recorded by the delegator alone. */
	@Test
	public void theFormatPickedByContentIsThePresentOneToo() throws Exception {
		File read = File.createTempFile("content", ".net");
		read.deleteOnExit();
		final Writer knows = new Writer(false, false) {
			@Override
			public boolean recognises(File file) {
				return true;
			}

			@Override
			public Graph load(File input) {
				return plain;
			}
		};
		FileExtensionIODelegator two = new FileExtensionIODelegator() {
			{
				setDelegators(new ArrayList<BaseIO>(Arrays.asList(usual, knows)));
			}
		};
		two.load(read);
		assertEquals(knows, two.getPresentFormat(read));
	}

	private static class Writer extends NetIO {
		final List<Graph> saved = new ArrayList<Graph>();
		private final boolean keeps;
		private final boolean ownFile;

		Writer(boolean keeps, boolean ownFile) {
			this.keeps = keeps;
			this.ownFile = ownFile;
		}

		@Override
		public void save(File output, Graph graph) {
			saved.add(graph);
		}

		@Override
		public boolean keepsLearnedFromFile(File read) {
			return keeps;
		}

		@Override
		public List<File> getFilesWritten(File output, Graph graph) {
			return Arrays.asList(ownFile ? new File("asia.tree") : output);
		}
	}
}
