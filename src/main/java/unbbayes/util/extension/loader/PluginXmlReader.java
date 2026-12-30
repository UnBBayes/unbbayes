package unbbayes.util.extension.loader;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.util.Arrays;
import java.util.List;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.java.plugin.registry.PluginRegistry;
import org.w3c.dom.Document;
import org.xml.sax.EntityResolver;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/**
 * Reads a {@code plugin.xml}, offline: every external entity is answered here, so no address written in the file is ever
 * opened. The file is validated with the DTD that is in JPF's jar, and the parser fills in the DTD's defaults (such as
 * {@code match="compatible"} on an import and {@code type="string"} on a parameter definition).
 */
public class PluginXmlReader {

	/** Where the DTD is, seen from {@link PluginRegistry}'s package. */
	private static final String DTD = "xml/plugin_1_0.dtd";

	/** The public identifiers that JPF answers with its DTD. */
	private static final List<String> PUBLIC_IDS = Arrays.asList(
			"-//JPF//Java Plug-in Manifest 1.0", "-//JPF//Java Plug-in Manifest 0.7",
			"-//JPF//Java Plug-in Manifest 0.6", "-//JPF//Java Plug-in Manifest 0.5",
			"-//JPF//Java Plug-in Manifest 0.4", "-//JPF//Java Plug-in Manifest 0.3",
			"-//JPF//Java Plug-in Manifest 0.2");

	private final byte[] dtd = loadDtd();

	/**
	 * @param manifest the address of a {@code plugin.xml}: a file, or an entry of a ZIP ({@code jar:...!/plugin.xml})
	 * @return the validated document
	 * @throws IOException if the file can't be read
	 * @throws SAXException if it isn't well formed or doesn't follow the DTD
	 */
	public Document read(URL manifest) throws IOException, SAXException {
		URLConnection connection = manifest.openConnection();
		connection.setUseCaches(false); // a cached ZIP stays open, and Windows can't delete an open file
		try (InputStream stream = connection.getInputStream()) {
			return newBuilder().parse(stream);
		}
	}

	/** A new builder each time: a builder isn't safe for two threads. */
	private DocumentBuilder newBuilder() {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setValidating(true);
		DocumentBuilder builder;
		try {
			builder = factory.newDocumentBuilder();
		} catch (ParserConfigurationException e) {
			throw new IllegalStateException("No validating XML parser", e);
		}
		builder.setEntityResolver(resolver());
		builder.setErrorHandler(new ErrorHandler() {
			@Override
			public void warning(SAXParseException e) {
				// as in JPF, a warning doesn't stop the reading
			}

			@Override
			public void error(SAXParseException e) throws SAXException {
				throw e; // a validation error
			}

			@Override
			public void fatalError(SAXParseException e) throws SAXException {
				throw e;
			}
		});
		return builder;
	}

	/**
	 * Never returns null, which would let the parser open the address itself. The DTD is given for JPF's public
	 * identifiers, or for a system identifier alone that names it; anything else is empty.
	 */
	EntityResolver resolver() {
		return (publicId, systemId) -> {
			boolean isDtd = publicId != null ? PUBLIC_IDS.contains(publicId)
					: systemId != null && systemId.endsWith("/plugin_1_0.dtd");
			InputSource source = new InputSource(new ByteArrayInputStream(isDtd ? dtd : new byte[0]));
			source.setPublicId(publicId);
			source.setSystemId(systemId);
			return source;
		};
	}

	private static byte[] loadDtd() {
		try (InputStream stream = PluginRegistry.class.getResourceAsStream(DTD)) {
			if (stream == null) {
				throw new IllegalStateException("The plug-in DTD isn't in JPF's jar: " + DTD);
			}
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			byte[] buffer = new byte[4096];
			for (int read = stream.read(buffer); read >= 0; read = stream.read(buffer)) {
				bytes.write(buffer, 0, read);
			}
			return bytes.toByteArray();
		} catch (IOException e) {
			throw new IllegalStateException("Can't read the plug-in DTD", e);
		}
	}
}
