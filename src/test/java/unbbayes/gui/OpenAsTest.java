package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.JRadioButton;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.ConfigurationsController;
import unbbayes.io.ReaderChoices;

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
		@Override public String getReaderId() { return name; }
		String failure;
		RuntimeException broken;
		final Graph read = new ProbabilisticNetwork("read");

		Reader(String name) {
			this.name = name;
		}

		@Override public String getName() { return name; }

		@Override public boolean recognises(File file) { return sure; }

		@Override
		public Graph load(File input) throws IOException {
			if (broken != null) {
				throw broken;
			}
			if (failure != null) {
				throw new IOException(failure);
			}
			return read;
		}
	}

	private final Reader one = new Reader("One"), two = new Reader("Two");

	/** @return the question that the delegator of the two readers raises for the file */
	private MoreThanOneCompatibleIOException question() throws IOException {
		try {
			delegator().load(file);
		} catch (MoreThanOneCompatibleIOException several) {
			return several;
		}
		throw new AssertionError("no question");
	}

	private FileExtensionIODelegator delegator() {
		return new FileExtensionIODelegator() {
			{
				setDelegators(new ArrayList<BaseIO>());
				getDelegators().add(one);
				getDelegators().add(two);
			}
		};
	}

	@Before
	@After
	public void forget() {
		ReaderChoices.remember(file, null);
	}

	@Test
	public void theChosenReaderReads() throws Exception {
		OpenAs.Read read = OpenAs.read(file, question(), (text, readers) -> readers.get(1));
		assertSame(two, read.io);
		assertSame(two.read, read.graph);
		forget();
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
		assertEquals(OpenAs.text("openAsFailedOne", "One", "sales.net", ": Bad line 3"), texts.get(1));
	}

	@Test
	public void aSureReaderThatFailsLeavesTheQuestionWithTheOthers() throws Exception {
		two.sure = true;
		two.broken = new RuntimeException("  ");
		MoreThanOneCompatibleIOException several = question();
		assertSame(two, several.getFailedIO());
		OpenAs.read(file, several, (text, readers) -> {
			assertEquals(1, readers.size());
			assertTrue(text, text.equals(OpenAs.text("openAsFailedOne", "Two", "sales.net", "")));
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

	@Test
	public void theChoiceIsRememberedForTheFileAndOpenAsAsksAgain() throws Exception {
		ReaderChoices.remember(file, null);
		OpenAs.read(file, question(), (text, readers) -> readers.get(0));
		assertEquals(one.getReaderId(), ReaderChoices.remembered(file));
		assertSame("no question the next time", one.read, delegator().load(file));
		ReaderChoices.askAgain(file);
		MoreThanOneCompatibleIOException again = question();
		assertEquals(2, again.getIOs().size());
		assertSame("the one in use", one, again.getCurrentIO());
		List<JRadioButton> buttons = new ArrayList<JRadioButton>();
		OpenAs.panel("?", again.getIOs(), again.getIOs().get(1), buttons);
		assertSame("it is selected, not the first", buttons.get(1), OpenAs.selected(buttons));
		one.failure = "gone";
		MoreThanOneCompatibleIOException several = question();
		assertSame(one, several.getFailedIO());
		assertNull("forgotten", ReaderChoices.remembered(file));
	}

	@Test
	public void theChoiceIsNotKeptIfTheUserSaysSo() throws Exception {
		OpenAs.read(file, question(), new OpenAs.Question() {
			@Override public BaseIO ask(String text, List<BaseIO> readers) { return readers.get(0); }
			@Override public boolean remember() { return false; }
		});
		assertNull(ReaderChoices.remembered(file));
	}

	/** A save over a remembered file must not leave the old reader for what was written. */
	@Test
	public void writingTheFileReplacesARememberedReaderOnly() {
		ReaderChoices.used(file, "writer");
		assertNull("nothing was remembered, so nothing is", ReaderChoices.remembered(file));
		ReaderChoices.remember(file, one.getReaderId());
		ReaderChoices.used(file, "writer");
		assertEquals("writer", ReaderChoices.remembered(file));
	}

	/** The application keeps the choices in its settings, where they are saved with the recent files. */
	@Test
	public void theChoiceIsKeptInTheSettings() {
		ConfigurationsController controller = ConfigurationsController.getInstance();
		ReaderChoices.remember(file, "kept");
		assertEquals("kept", controller.getConfigurations().getReader(file.toString()));
	}

	/** The core's reader has a plain name; the first button is selected; a name is never read as HTML; a long text wraps. */
	@Test
	public void theButtonsHaveThePlainNames() {
		List<BaseIO> readers = new ArrayList<BaseIO>();
		readers.add(new NetIO());
		readers.add(new Reader("<html>x"));
		List<JRadioButton> buttons = new ArrayList<JRadioButton>();
		int one = OpenAs.panel("short", readers, null, buttons).getPreferredSize().height;
		String text = String.join(" ", Collections.nCopies(40, "words"));
		assertTrue(OpenAs.panel(text, readers, null, new ArrayList<JRadioButton>()).getPreferredSize().height > one);
		assertEquals(OpenAs.text("openAsNet"), buttons.get(0).getText());
		assertTrue(buttons.get(0).isSelected());
		assertEquals(Boolean.TRUE, buttons.get(1).getClientProperty("html.disable"));
	}
}
