package unbbayes.util.extension.loader;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FileOutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.java.plugin.ObjectFactory;
import org.java.plugin.registry.PluginRegistry;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/** What the loader refuses, that it reads ZIPs, and that it never goes to the network. */
public class RefusalsAndReadingTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private void refused(Manifests manifests, String... named) throws Exception {
		OwnPluginRegistry ours = new OwnPluginRegistry();
		assertTrue(ours.register(manifests.urls()).isEmpty());
		assertEquals(1, ours.getRegistrationReport().countErrors());
		String message = ours.getRegistrationReport().getItems().iterator().next().getMessage();
		for (String name : named) {
			assertTrue(message, message.contains(name));
		}
	}

	/** Fragments are refused. */
	@Test
	public void fragmentsAreRefused() throws Exception {
		refused(new Manifests(folder.newFolder()).raw(Manifests.DOCTYPE.replace("DOCTYPE plugin", "DOCTYPE plugin-fragment")
				+ "<plugin-fragment id=\"piece\" version=\"1\" plugin-id=\"a\"/>"), "piece", "fragment");
	}

	/** Optional exported and reverse lookup imports are refused. */
	@Test
	public void optionalExportedAndReverseLookupImportsAreRefused() throws Exception {
		for (String kind : new String[] { "optional", "exported", "reverse-lookup" }) {
			refused(new Manifests(folder.newFolder()).plugin("needy",
					"<requires><import plugin-id=\"other\" " + kind + "=\"true\"/></requires>"), "needy", "other", kind);
		}
	}

	/** An export prefix other than star is refused. */
	@Test
	public void anExportPrefixOtherThanStarIsRefused() throws Exception {
		refused(new Manifests(folder.newFolder()).plugin("picky", "<runtime><library id=\"lib\" path=\"x/\" type=\"code\">"
				+ "<export prefix=\"org.example.*\"/></library></runtime>"), "picky", "lib", "org.example.*");
	}

	/** A plugin in a ZIP reads as in JPF. */
	@Test
	public void aPluginInAZipReadsAsInJpf() throws Exception {
		File zip = folder.newFile("plugin.zip");
		try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zip))) {
			out.putNextEntry(new ZipEntry("plugin.xml"));
			out.write((Manifests.DOCTYPE + "<plugin id=\"zipped\" version=\"1.0.0\"><runtime>"
					+ "<library id=\"lib\" path=\"classes/\" type=\"code\"><export prefix=\"*\"/></library>"
					+ "</runtime></plugin>").getBytes(StandardCharsets.UTF_8));
		}
		URL[] urls = { new URL("jar:" + zip.toURI() + "!/plugin.xml") };
		PluginRegistry jpf = ObjectFactory.newInstance().createRegistry();
		OwnPluginRegistry ours = new OwnPluginRegistry();
		jpf.register(urls);
		ours.register(urls);
		assertTrue(ours.isPluginDescriptorAvailable("zipped"));
		assertEquals(RegistryDump.of(jpf), RegistryDump.of(ours));
	}

	/** The resolver never leaves an address to the parser. */
	@Test
	public void theResolverNeverLeavesAnAddressToTheParser() throws Exception {
		PluginXmlReader reader = new PluginXmlReader();
		InputSource dtd = reader.resolver().resolveEntity("-//JPF//Java Plug-in Manifest 1.0",
				"http://jpf.sourceforge.net/plugin_1_0.dtd");
		assertTrue(dtd.getByteStream().available() > 0);
		InputSource other = reader.resolver().resolveEntity("-//Somebody//Else", "http://example.invalid/x.dtd");
		assertEquals(0, other.getByteStream().available());
		InputSource bare = reader.resolver().resolveEntity(null, "http://example.invalid/x.dtd");
		assertEquals(0, bare.getByteStream().available());
	}

	/** A local server stands for the network: addresses in the document type or in an entity are never opened. */
	@Test
	public void noAddressInAManifestIsOpened() throws Exception {
		try (ServerSocket server = new ServerSocket(0, 5, InetAddress.getLoopbackAddress())) {
			server.setSoTimeout(200);
			String address = "http://127.0.0.1:" + server.getLocalPort() + "/";
			Manifests manifests = new Manifests(folder.newFolder())
					.raw("<!DOCTYPE plugin PUBLIC \"-//Other//DTD\" \"" + address + "a.dtd\"><plugin id=\"a\" version=\"1\"/>")
					.raw("<!DOCTYPE plugin SYSTEM \"" + address + "b.dtd\"><plugin id=\"b\" version=\"1\"/>")
					.raw(Manifests.DOCTYPE.replace(">\n", " [<!ENTITY far SYSTEM \"" + address + "c\">]>")
							+ "<plugin id=\"c\" version=\"1\">&far;</plugin>");
			PluginXmlReader reader = new PluginXmlReader();
			for (URL url : manifests.urls()) {
				try {
					reader.read(url);
				} catch (SAXException e) {
					// without its DTD, or with an entity, the file may be invalid: only the connections matter
				}
			}
			try {
				server.accept().close();
				fail("an address was opened");
			} catch (SocketTimeoutException expected) {
				// nobody called
			}
		}
	}
}
