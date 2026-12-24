package unbbayes.io.xmlbif;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.XMLBIFIO;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * An XMLBIF file with a picture opens in each of the three versions (issue #3119): it failed on Java 9 and later, because
 * JaxMe decodes pictures with {@code sun.misc.BASE64Decoder}. UnBBayes ignores the picture, so a damaged one must not stop
 * the file from opening either.
 */
public class XMLBIFPictureTest {

	private static final String[] VERSIONS = {"0.6", "0.5", "0.4"};

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void aFileWithAPictureOpens() throws Exception {
		assertOpensWith(Base64.getEncoder().encodeToString(picture()));
	}

	/** Other programs break the text into lines, which the plain decoder refuses. */
	@Test
	public void aPictureWithLineBreaksOpens() throws Exception {
		String text = Base64.getMimeEncoder().encodeToString(picture());
		assertTrue("the text has no line break", text.contains("\r\n"));
		assertOpensWith("\n\t" + text + "\n");
	}

	@Test
	public void aDamagedPictureDoesNotStopTheFileFromOpening() throws Exception {
		assertOpensWith("A");
		assertOpensWith("AQI=D===");
	}

	@Test
	public void thePictureIsDecodedAndADamagedOneIsLeftOut() {
		PictureConverter converter = new PictureConverter();
		assertArrayEquals(picture(), converter.parseBase64Binary(Base64.getEncoder().encodeToString(picture())));
		assertArrayEquals(picture(), converter.parseBase64Binary(Base64.getMimeEncoder().encodeToString(picture())));
		assertNull(converter.parseBase64Binary("A"));
	}

	private static byte[] picture() {
		byte[] picture = new byte[200];
		for (int i = 0; i < picture.length; i++) {
			picture[i] = (byte) i;
		}
		return picture;
	}

	/** Puts the picture in a variable (and in a state, from 0.5 on), and opens the file with the version's reader and with the one users get. */
	private void assertOpensWith(String picture) throws Exception {
		for (String version : VERSIONS) {
			File file = save(version, picture);
			ProbabilisticNetwork read = new ProbabilisticNetwork("read");
			load(version, file, read);
			assertNetwork(version, read);
			XMLBIFIO io = new XMLBIFIO();
			assertNetwork(version, io.load(file));
			assertEquals(version + " was read as another version", 0, io.getLoadWarnings().size());
		}
	}

	private static void assertNetwork(String version, ProbabilisticNetwork network) {
		assertEquals(version, 1, network.getNodeCount());
		ProbabilisticNode node = (ProbabilisticNode) network.getNode("Rain");
		assertEquals(version, 2, node.getStatesSize());
		assertEquals(version, "yes", node.getStateAt(0));
		assertEquals(version, 0.3f, node.getProbabilityFunction().getValue(0), 1e-6f);
	}

	private File save(String version, String picture) throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("net");
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("Rain");
		node.setDescription("Rain");
		node.appendState("yes");
		node.appendState("no");
		PotentialTable table = node.getProbabilityFunction();
		table.addVariable(node);
		table.setValue(0, 0.3f);
		table.setValue(1, 0.7f);
		network.addNode(node);
		File file = folder.newFile();
		try (FileWriter writer = new FileWriter(file)) {
			if (version.equals("0.6")) {
				unbbayes.io.xmlbif.version6.XMLBIFIO.saveXML(writer, network);
			} else if (version.equals("0.5")) {
				unbbayes.io.xmlbif.version5.XMLBIFIO.saveXML(writer, network);
			} else {
				unbbayes.io.xmlbif.version4.XMLBIFIO.saveXML(writer, network);
			}
		}
		String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.US_ASCII);
		String changed;
		if (version.equals("0.4")) {
			// only a variable can have one
			changed = text.replace("</mstns:LABEL>", "</mstns:LABEL><mstns:MMIDIA>" + picture + "</mstns:MMIDIA>");
		} else {
			String element = "<xbifns:mmedia>" + picture + "</xbifns:mmedia>";
			changed = text.replace("</xbifns:description>", "</xbifns:description>" + element)
					.replace("<xbifns:state name=\"yes\"/>", "<xbifns:state name=\"yes\">" + element + "</xbifns:state>");
			assertEquals("pictures in the file", 3, changed.split("<xbifns:mmedia>").length);
		}
		assertTrue("no picture was put in the file", changed.contains(picture) && !changed.equals(text));
		Files.write(file.toPath(), changed.getBytes(StandardCharsets.US_ASCII));
		return file;
	}

	private static void load(String version, File file, ProbabilisticNetwork network) throws Exception {
		if (version.equals("0.6")) {
			unbbayes.io.xmlbif.version6.XMLBIFIO.loadXML(file, network);
		} else if (version.equals("0.5")) {
			unbbayes.io.xmlbif.version5.XMLBIFIO.loadXML(file, network);
		} else {
			unbbayes.io.xmlbif.version4.XMLBIFIO.loadXML(file, network);
		}
	}
}
