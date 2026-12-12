package unbbayes.io.xmlbif;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import javax.xml.bind.JAXBException;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.XMLBIFIO;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The XMLBIF readers must not resolve XML external entities (issue #752). Each test saves a
 * small network, adds a DOCTYPE that declares an external entity pointing at a local file, puts
 * the entity in the network name, and loads the file again. The load must fail, and the
 * contents of the local file must never end up in the network.
 */
public class XMLBIFExternalEntityTest {

	/** Text in the local file that the entity points at. */
	private static final String SECRET = "local-file-contents-752";

	/** Name the network is saved with, replaced by the entity reference. */
	private static final String PLACEHOLDER = "entityprobe";

	@Rule
	public TemporaryFolder tempFolder = new TemporaryFolder();

	@Test
	public void testVersion6DoesNotResolveExternalEntity() throws Exception {
		assertRejected("0.6");
	}

	@Test
	public void testVersion5DoesNotResolveExternalEntity() throws Exception {
		assertRejected("0.5");
	}

	@Test
	public void testVersion4DoesNotResolveExternalEntity() throws Exception {
		assertRejected("0.4");
	}

	/** The loader that picks the version for the user must also refuse the file. */
	@Test
	public void testXMLBIFIOLoadDoesNotResolveExternalEntity() throws Exception {
		File xml = writeFileWithEntity("0.6");
		try {
			Graph loaded = new XMLBIFIO().load(xml);
			assertFalse("the external entity was resolved",
					String.valueOf(((ProbabilisticNetwork) loaded).getName()).contains(SECRET));
			fail("a file with a DOCTYPE should not load");
		} catch (LoadException expected) {
			assertFalse("the external entity was resolved",
					String.valueOf(expected.getMessage()).contains(SECRET));
		}
	}

	/** Sanity check: the same file without the DOCTYPE loads, so the failure comes from the DOCTYPE. */
	@Test
	public void testSameFileWithoutDoctypeLoads() throws Exception {
		for (String version : new String[] {"0.6", "0.5", "0.4"}) {
			File xml = saveProbeNetwork(version);
			ProbabilisticNetwork loaded = new ProbabilisticNetwork("loaded");
			load(version, xml, loaded);
			assertEquals(version, PLACEHOLDER, loaded.getName());
		}
	}

	private void assertRejected(String version) throws Exception {
		File xml = writeFileWithEntity(version);
		ProbabilisticNetwork loaded = new ProbabilisticNetwork("loaded");
		try {
			load(version, xml, loaded);
			fail("XMLBIF " + version + ": a file with a DOCTYPE should not load, but the network name is \""
					+ loaded.getName() + "\"");
		} catch (JAXBException expected) {
			// refused by the parser
		}
		assertFalse("XMLBIF " + version + ": the external entity was resolved",
				String.valueOf(loaded.getName()).contains(SECRET));
	}

	/** @return a saved network whose name is replaced by a reference to an external entity */
	private File writeFileWithEntity(String version) throws Exception {
		File secret = tempFolder.newFile("secret-" + version + ".txt");
		Files.write(secret.toPath(), SECRET.getBytes(StandardCharsets.US_ASCII));

		File xml = saveProbeNetwork(version);
		String text = new String(Files.readAllBytes(xml.toPath()), StandardCharsets.US_ASCII);
		int endOfDeclaration = text.indexOf("?>") + 2;
		assertTrue("no XML declaration", endOfDeclaration > 1);
		String root = version.equals("0.4") ? "BIF" : "XMLBIF";
		String doctype = "\n<!DOCTYPE " + root + " [<!ENTITY probe SYSTEM \"" + secret.toURI() + "\">]>";
		String withEntity = text.substring(0, endOfDeclaration) + doctype
				+ text.substring(endOfDeclaration).replace(">" + PLACEHOLDER + "<", ">&probe;<");
		assertTrue("the network name was not found in the saved file", withEntity.contains("&probe;"));
		Files.write(xml.toPath(), withEntity.getBytes(StandardCharsets.US_ASCII));
		return xml;
	}

	/** @return the WetGrass network, renamed to {@link #PLACEHOLDER}, saved in the given XMLBIF version */
	private File saveProbeNetwork(String version) throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new XMLBIFIO()
				.load(new File("src/test/resources/testCases/evaluation/WetGrass.xml"));
		net.setName(PLACEHOLDER);
		File xml = tempFolder.newFile("net-" + version + "-" + System.nanoTime() + ".xml");
		FileWriter writer = new FileWriter(xml);
		try {
			if ("0.6".equals(version)) {
				unbbayes.io.xmlbif.version6.XMLBIFIO.saveXML(writer, net);
			} else if ("0.5".equals(version)) {
				unbbayes.io.xmlbif.version5.XMLBIFIO.saveXML(writer, net);
			} else {
				unbbayes.io.xmlbif.version4.XMLBIFIO.saveXML(writer, net);
			}
		} finally {
			writer.close();
		}
		return xml;
	}

	private static void load(String version, File xml, ProbabilisticNetwork net) throws Exception {
		if ("0.6".equals(version)) {
			unbbayes.io.xmlbif.version6.XMLBIFIO.loadXML(xml, net);
		} else if ("0.5".equals(version)) {
			unbbayes.io.xmlbif.version5.XMLBIFIO.loadXML(xml, net);
		} else {
			unbbayes.io.xmlbif.version4.XMLBIFIO.loadXML(xml, net);
		}
	}
}
