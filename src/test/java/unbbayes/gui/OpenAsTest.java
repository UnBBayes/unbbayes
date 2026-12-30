package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JRadioButton;

import org.junit.Test;

import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.FileExtensionIODelegator.MoreThanOneCompatibleIOException;
import unbbayes.io.NetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** The question Open as (issue #2223), answered without a window. */
public class OpenAsTest {

	private final File file = new File("sales.net");

	/** A reader that may be sure of the content, and may fail to read. */
	private static final class Reader extends NetIO {
		final String name;
		boolean sure;
		String failure;
		final Graph read = new ProbabilisticNetwork("read");

		Reader(String name) {
			this.name = name;
		}

		@Override
		public String getName() {
			return name;
		}

		@Override
		public boolean recognises(File file) {
			return sure;
		}

		@Override
		public Graph load(File input) throws IOException {
			if (failure != null) {
				throw new IOException(failure);
			}
			return read;
		}
	}

	private final Reader one = new Reader("One");
	private final Reader two = new Reader("Two");

	/** @return the question that the delegator of the two readers raises for the file */
	private MoreThanOneCompatibleIOException question() throws IOException {
		FileExtensionIODelegator delegator = new FileExtensionIODelegator() {
			{
				setDelegators(new ArrayList<BaseIO>());
				getDelegators().add(one);
				getDelegators().add(two);
			}
		};
		try {
			delegator.load(file);
		} catch (MoreThanOneCompatibleIOException several) {
			return several;
		}
		throw new AssertionError("no question");
	}

	@Test
	public void theChosenReaderReads() throws Exception {
		OpenAs.Read read = OpenAs.read(file, question(), (text, readers) -> readers.get(1));
		assertSame(two, read.io);
		assertSame(two.read, read.graph);
	}

	@Test
	public void cancelReadsNothing() throws Exception {
		assertNull(OpenAs.read(file, question(), (text, readers) -> null));
	}

	@Test
	public void afterAFailedPickTheOthersAreOfferedWithTheReason() throws Exception {
		one.failure = "Bad line 3.";
		List<String> texts = new ArrayList<String>();
		OpenAs.Read read = OpenAs.read(file, question(), (text, readers) -> {
			texts.add(text);
			return readers.get(0);
		});
		assertSame(two, read.io);
		assertEquals(2, texts.size());
		assertEquals(OpenAs.text("openAsFailed", "One", "sales.net", "Bad line 3"), texts.get(1));
	}

	@Test
	public void aSureReaderThatFailsLeavesTheQuestionWithTheOthers() throws Exception {
		two.sure = true;
		two.failure = "cut short";
		MoreThanOneCompatibleIOException several = question();
		assertSame(two, several.getFailedIO());
		OpenAs.read(file, several, (text, readers) -> {
			assertEquals(1, readers.size());
			assertTrue(text, text.contains("Two") && text.contains("cut short"));
			return null;
		});
	}

	@Test
	public void theLastFailureIsThrown() throws Exception {
		one.failure = "first";
		two.failure = "second";
		try {
			OpenAs.read(file, question(), (text, readers) -> readers.get(0));
			fail("nothing could read it");
		} catch (IOException e) {
			assertEquals("second", e.getMessage());
		}
	}

	/** A long message gets the height of all its lines before the dialog takes its size. */
	@Test
	public void aLongMessageWraps() {
		List<BaseIO> readers = new ArrayList<BaseIO>();
		readers.add(new NetIO());
		int one = OpenAs.panel("short", readers, new ArrayList<JRadioButton>()).getPreferredSize().height;
		StringBuilder text = new StringBuilder();
		for (int i = 0; i < 40; i++) {
			text.append("words ");
		}
		assertTrue(OpenAs.panel(text.toString(), readers, new ArrayList<JRadioButton>()).getPreferredSize().height > one);
	}

	/** The core's reader has a plain name; the first button is selected; a name is never read as HTML. */
	@Test
	public void theButtonsHaveThePlainNames() {
		List<BaseIO> readers = new ArrayList<BaseIO>();
		readers.add(new NetIO());
		readers.add(new Reader("<html>x"));
		List<JRadioButton> buttons = new ArrayList<JRadioButton>();
		OpenAs.panel("text", readers, buttons);
		assertEquals(OpenAs.text("openAsNet"), buttons.get(0).getText());
		assertTrue(buttons.get(0).isSelected());
		assertEquals(Boolean.TRUE, buttons.get(1).getClientProperty("html.disable"));
	}
}
