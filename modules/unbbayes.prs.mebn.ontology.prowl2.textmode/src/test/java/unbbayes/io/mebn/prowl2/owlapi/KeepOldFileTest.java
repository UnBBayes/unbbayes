package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.formats.RDFXMLDocumentFormat;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyStorageException;

/** What a real disk doesn't do on request: it is full, or another program has the file open, as on Windows (#3256). */
public class KeepOldFileTest {

	private static final KeepOldFile.Mover REFUSE = (from, to) -> {
		throw new IOException("in use");
	};

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private File file;
	private Locale locale;

	@Before
	public void makeOldFile() throws IOException {
		locale = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
		file = new File(temporary.getRoot().getCanonicalFile(), "My.owl");
		Files.write(file.toPath(), bytes("old"));
	}

	@After
	public void restoreLocale() {
		Locale.setDefault(locale);
	}

	/** Neither OWL API nor a PrintStream throws when the disk is full; the save must fail all the same. */
	@Test
	public void aFullDiskKeepsTheOldFile() throws Exception {
		OWLOntology ontology = OWLManager.createOWLOntologyManager().createOntology(IRI.create("http://example.org/full"));
		KeepOldFile.Writer owl = out -> {
			try {
				ontology.getOWLOntologyManager().saveOntology(ontology, new RDFXMLDocumentFormat(), out);
			} catch (OWLOntologyStorageException e) {
				throw new AssertionError("it is reported now, so that this class need not remember it", e);
			}
		};
		KeepOldFile.Writer ubf = out -> new PrintStream(out).println("a text that is too long");
		for (KeepOldFile.Writer writer : new KeepOldFile.Writer[] { owl, ubf }) {
			try {
				KeepOldFile.write(file, writer, KeepOldFileTest::almostFull, (from, to) -> fail("an incomplete file must not replace the old one"));
				fail("the disk is full");
			} catch (IOException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("My.owl"));
				assertEquals("disk full", e.getCause().getMessage());
			}
			assertEquals("{My.owl=old}", contents().toString());
		}
	}

	/** Some drives say that they are full only when the file is closed, and OWL API may close it. */
	@Test
	public void aFailedCloseKeepsTheOldFile() throws Exception {
		KeepOldFile.Writer closes = out -> {
			try {
				out.close();
			} catch (IOException e) {
				// not reported
			}
		};
		try {
			KeepOldFile.write(file, closes, target -> new FilterOutputStream(new FileOutputStream(target)) {
				@Override
				public void close() throws IOException {
					super.close();
					throw new IOException("disk full");
				}
			}, (from, to) -> fail("an incomplete file must not replace the old one"));
			fail("the disk is full");
		} catch (IOException e) {
			assertTrue(e.toString(), e.toString().contains("disk full") || e.getCause().getMessage().equals("disk full"));
		}
		assertEquals("{My.owl=old}", contents().toString());
	}

	/** The message names the file and says what to do, in both languages, and no copy is left behind. */
	@Test
	public void aFileInUseIsLeftAlone() throws Exception {
		for (String[] language : new String[][] { { "en", "in use by another program" }, { "pt", "em uso por outro programa" } }) {
			Locale.setDefault(new Locale(language[0]));
			try {
				KeepOldFile.restoreIfFails(file,
						() -> KeepOldFile.write(file, out -> out.write(bytes("new")), FileOutputStream::new, REFUSE), REFUSE);
				fail("the file is in use");
			} catch (IOException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("My.owl") && e.getMessage().contains(language[1]));
				assertEquals("in use", e.getCause().getMessage());
			}
			assertEquals("{My.owl=old}", contents().toString());
		}
	}

	/** The old file has changed and can't be put back: its copy stays, and the message says where. */
	@Test
	public void anOldFileThatCannotBePutBackIsKept() throws Exception {
		for (String[] language : new String[][] { { "en", "It is safe here" }, { "pt", "a salvo aqui" } }) {
			makeOldFile();
			Locale.setDefault(new Locale(language[0]));
			try {
				KeepOldFile.restoreIfFails(file, () -> {
					Files.write(file.toPath(), bytes("half"));
					throw new IOException("on purpose");
				}, REFUSE);
				fail("the step failed");
			} catch (IOException e) {
				String copy = e.getMessage().replaceAll("(?s).*(\\.unbbayes-save-[-0-9a-f]+).*", "$1");
				assertTrue(e.getMessage(), e.getMessage().contains("My.owl") && e.getMessage().contains(language[1]));
				assertEquals("old", contents().get(copy));
				assertEquals("the first error is not lost", "on purpose", e.getCause().getSuppressed()[0].getMessage());
				assertTrue(new File(file.getParentFile(), copy).delete());
			}
		}
	}

	@Test
	public void aSaveThatWorksLeavesNoCopy() throws Exception {
		KeepOldFile.restoreIfFails(file, () -> KeepOldFile.write(file, out -> out.write(bytes("new"))));
		assertEquals("{My.owl=new}", contents().toString());
	}

	@Test
	public void bothLanguagesHaveTheMessages() {
		for (String key : new String[] { FormulaCheck.DELETED_NODE, KeepOldFile.NOT_REPLACED, KeepOldFile.KEPT }) {
			String english = new ReadingWarningsResources().getString(key);
			String portuguese = new ReadingWarningsResources_pt().getString(key);
			assertFalse(english.equals(portuguese));
			for (String text : new String[] { english, portuguese }) {
				assertTrue(text, text.contains("{0}") && !text.contains("'"));
			}
		}
	}

	private static OutputStream almostFull(File target) throws IOException {
		return new FilterOutputStream(new FileOutputStream(target)) {
			private int written;

			@Override
			public void write(int b) throws IOException {
				if (++written > 10) {
					throw new IOException("disk full");
				}
				out.write(b);
			}
		};
	}

	private static byte[] bytes(String text) {
		return text.getBytes(StandardCharsets.US_ASCII);
	}

	private Map<String, String> contents() throws IOException {
		Map<String, String> contents = new TreeMap<String, String>();
		for (File each : file.getParentFile().listFiles()) {
			contents.put(each.getName(), new String(Files.readAllBytes(each.toPath()), StandardCharsets.US_ASCII));
		}
		return contents;
	}
}
