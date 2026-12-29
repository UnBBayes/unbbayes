package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import org.json.JSONObject;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Graph;
import unbbayes.prs.LearnedFromFile;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** The note that a network was learned from a file, in each file format (issue #3408). */
public class LearnedFromFileIOTest {

	private static final String[] COLUMNS = { "Say \"hi\"", "C:\\x", "two\nlines", "a--b---c", "<b> & &#45;", "Café", "肺癌", "😀", "100%" };

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private ProbabilisticNetwork net;

	@Before
	public void open() throws Exception {
		net = (ProbabilisticNetwork) new NetIO().load(new File(getClass().getResource("/testCases/asia.net").toURI()));
	}

	/** {@code .net}, {@code .net.gz} and XML keep the note inside, also one that can't be read, and need no second file. */
	@Test
	public void insideTheFile() throws Exception {
		Object[][] formats = { { "a.net", new NetIO() }, { "a.net.gz", new GZIPNetIO() }, { "b.net", new CountCompatibleNetIO() },
				{ "a.xml", new XMLBIFIO() } };
		for (Object[] format : formats) {
			BaseIO io = (BaseIO) format[1];
			LearnedFromFile.setText(net, null);
			File file = new File(folder.getRoot(), (String) format[0]);
			assertNull(file.getName(), LearnedFromFile.of(saveAndOpen(file, io)));

			LearnedFromFile.add(net, Arrays.asList(COLUMNS));
			Graph opened = saveAndOpen(file, io);
			assertEquals(file.getName(), Arrays.asList(COLUMNS), LearnedFromFile.of(opened).getColumns());
			assertEquals(file.getName(), LearnedFromFile.of(net).getId(), LearnedFromFile.of(opened).getId());
			assertEquals(file.getName(), net.getNodes().size(), opened.getNodes().size());

			for (String damaged : new String[] { "", "not \"JSON\" -- at all -", "{\"version\": 9}" }) {
				LearnedFromFile.setText(net, damaged);
				LearnedFromFile note = LearnedFromFile.of(saveAndOpen(file, io));
				assertFalse(file.getName() + damaged, note.isReadable());
			}
			assertFalse(LearnedFromFileIO.sideFile(file).exists());
		}
	}

	/** Other programs read a .net file in the encoding of their computer. */
	@Test
	public void theNetFileStaysAscii() throws Exception {
		LearnedFromFile.add(net, Arrays.asList(COLUMNS));
		File file = new File(folder.getRoot(), "a.net");
		new NetIO().save(file, net);
		for (String line : new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).split("\n")) {
			if (line.contains(NetIO.LEARNED_FROM_FILE)) {
				assertTrue(line, line.matches("[ -~]*\r?"));
				return;
			}
		}
		fail("no note in the file");
	}

	/**
	 * What keeps older versions able to open the file: they skip an attribute of the network that they don't know. Checked by hand
	 * with the published 4.51.0. This test guards the same for the next attribute.
	 */
	@Test
	public void anAttributeThatAVersionDoesntKnowIsSkipped() throws Exception {
		LearnedFromFile.add(net, Arrays.asList(COLUMNS));
		File file = new File(folder.getRoot(), "a.net");
		new NetIO().save(file, net);
		String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
		Files.write(file.toPath(), text.replace(NetIO.LEARNED_FROM_FILE, "UnBBayes_SomethingLater").getBytes(StandardCharsets.UTF_8));
		NetIO io = new NetIO();
		Graph opened = io.load(file);
		assertEquals(8, opened.getNodes().size());
		assertTrue(io.getLoadWarnings().isEmpty());
		assertNull(LearnedFromFile.of(opened));
	}

	/** Core 4.51.0's XML reader refuses an attribute or an element that it doesn't know, so the note has to be a comment. */
	@Test
	public void theXmlFileOnlyGetsAComment() throws Exception {
		File without = new File(folder.getRoot(), "without.xml");
		File with = new File(folder.getRoot(), "with.xml");
		new XMLBIFIO().save(without, net);
		LearnedFromFile.add(net, Arrays.asList(COLUMNS));
		new XMLBIFIO().save(with, net);
		String text = new String(Files.readAllBytes(with.toPath()), StandardCharsets.UTF_8);
		assertTrue(text, text.contains("<!-- " + LearnedFromFile.PROPERTY));
		assertEquals(new String(Files.readAllBytes(without.toPath()), StandardCharsets.UTF_8),
				text.replaceFirst("(?s)\n  <!--.*?-->", ""));
	}

	/** A format without a place for the note has it in the file beside the network, and what else is there stays. */
	@Test
	public void besideTheFile() throws Exception {
		BaseIO io = new DneIO();
		File file = new File(folder.getRoot(), "a.dne");
		Files.copy(new File(getClass().getResource("/testCases/asia.net").toURI()).toPath(), file.toPath());
		File side = LearnedFromFileIO.sideFile(file);
		LearnedFromFileIO.saveBeside(file, new Anything(), net);
		assertFalse("no note, no file", side.exists());

		LearnedFromFile.add(net, Arrays.asList(COLUMNS));
		LearnedFromFileIO.saveBeside(file, new Anything(), net);
		ProbabilisticNetwork opened = new ProbabilisticNetwork("opened");
		LearnedFromFileIO.loadBeside(file, io, opened);
		assertEquals(LearnedFromFile.textOf(net), LearnedFromFile.textOf(opened));

		JSONObject content = read(side).put("nodes", new JSONObject().put("Asia", 1));
		Files.write(side.toPath(), content.toString().getBytes(StandardCharsets.UTF_8));
		LearnedFromFile.setText(net, null);
		LearnedFromFileIO.saveBeside(file, new Anything(), net);
		assertTrue(read(side).similar(new JSONObject().put("format", "unbbayes-provenance").put("version", 1)
				.put("nodes", new JSONObject().put("Asia", 1))));
		LearnedFromFile.setText(opened, null);
		LearnedFromFileIO.loadBeside(file, io, opened);
		assertNull(LearnedFromFile.of(opened));
	}

	/** Somebody else's file, or a link, is neither overwritten nor trusted: the network counts as learned from a file. */
	@Test
	public void aFileBesideTheNetworkThatCantBeRead() throws Exception {
		File file = new File(folder.getRoot(), "a.dne");
		File side = LearnedFromFileIO.sideFile(file);
		for (String text : new String[] { "mine", "{\"format\": \"mine\", \"version\": 1}", "{\"format\": \"unbbayes-provenance\", \"version\": 2}" }) {
			Files.write(side.toPath(), text.getBytes(StandardCharsets.UTF_8));
			assertUntouched(file, side, text);
		}
		Files.delete(side.toPath());
		File target = folder.newFile("target.json");
		String text = "{\"format\": \"unbbayes-provenance\", \"version\": 1}";
		Files.write(target.toPath(), text.getBytes(StandardCharsets.UTF_8));
		try {
			Files.createSymbolicLink(side.toPath(), target.toPath());
		} catch (UnsupportedOperationException | IOException e) {
			Assume.assumeNoException("symbolic links cannot be made here", e);
		}
		assertUntouched(file, side, text);
	}

	private void assertUntouched(File file, File side, String text) throws Exception {
		LearnedFromFile.setText(net, null);
		LearnedFromFileIO.saveBeside(file, new Anything(), net); // nothing to write or to take away
		LearnedFromFile.add(net, Arrays.asList("A"));
		try {
			LearnedFromFileIO.saveBeside(file, new Anything(), net);
			fail("written over " + text);
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("a.dne") && e.getMessage().contains(side.getName()));
		}
		assertEquals(text, new String(Files.readAllBytes(side.toPath()), StandardCharsets.UTF_8));
		ProbabilisticNetwork opened = new ProbabilisticNetwork("opened");
		LearnedFromFileIO.loadBeside(file, new DneIO(), opened);
		assertFalse(LearnedFromFile.of(opened).isReadable());
	}

	private Graph saveAndOpen(File file, BaseIO io) throws Exception {
		io.save(file, net);
		LearnedFromFileIO.saveBeside(file, io, net);
		Graph opened = io.load(file);
		LearnedFromFileIO.loadBeside(file, io, opened);
		return opened;
	}

	private static JSONObject read(File side) throws IOException {
		return new JSONObject(new String(Files.readAllBytes(side.toPath()), StandardCharsets.UTF_8));
	}

	/** A plug-in's format that knows nothing of the note. */
	private static class Anything extends DneIO {
	}
}
