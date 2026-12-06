package unbbayes.io.xmlbif;

import java.io.InputStream;

import javax.xml.XMLConstants;
import javax.xml.bind.JAXBException;
import javax.xml.bind.UnmarshalException;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.sax.SAXSource;

import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;

/**
 * Builds the input of the JAXB (JaxMe) unmarshallers of the XMLBIF readers so that a file
 * cannot make the parser read other files or URLs (XML external entities, XXE; issue #752).
 * <p>
 * When JaxMe unmarshals a plain {@link InputSource} it parses it with a default
 * {@link SAXParserFactory}, which accepts a DOCTYPE and resolves external entities. The
 * {@link SAXSource} returned here carries its own {@link XMLReader}, which JaxMe uses instead.
 * That reader refuses any DOCTYPE declaration, and also has external entities, external DTDs
 * and XInclude turned off in case a parser ignores the DOCTYPE feature. XMLBIF files written by
 * UnBBayes have no DOCTYPE, so they are not affected.
 */
public final class SecureXMLSource {

	/** Xerces feature: a DOCTYPE declaration is a fatal error. */
	public static final String DISALLOW_DOCTYPE_DECL = "http://apache.org/xml/features/disallow-doctype-decl";

	/** SAX feature: resolve external general entities. */
	public static final String EXTERNAL_GENERAL_ENTITIES = "http://xml.org/sax/features/external-general-entities";

	/** SAX feature: resolve external parameter entities (and the external DTD subset). */
	public static final String EXTERNAL_PARAMETER_ENTITIES = "http://xml.org/sax/features/external-parameter-entities";

	/** Xerces feature: load the external DTD even when not validating. */
	public static final String LOAD_EXTERNAL_DTD = "http://apache.org/xml/features/nonvalidating/load-external-dtd";

	private SecureXMLSource() {
		// static methods only
	}

	/**
	 * @param input the XML to read. It is not closed here.
	 * @return a source for {@code Unmarshaller.unmarshal(Source)} that reads the input with a
	 * namespace-aware parser which rejects DOCTYPE declarations and never resolves external
	 * entities
	 * @throws JAXBException if no parser supports these settings. The XML is then not read at
	 * all, rather than read without protection.
	 */
	public static SAXSource newSAXSource(InputStream input) throws JAXBException {
		return new SAXSource(newXMLReader(), new InputSource(input));
	}

	/**
	 * @return a namespace-aware {@link XMLReader} which rejects DOCTYPE declarations and never
	 * resolves external entities
	 * @throws JAXBException if the parser does not support one of these settings
	 */
	public static XMLReader newXMLReader() throws JAXBException {
		try {
			SAXParserFactory factory = SAXParserFactory.newInstance();
			factory.setNamespaceAware(true);
			factory.setValidating(false);
			factory.setXIncludeAware(false);
			factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
			factory.setFeature(DISALLOW_DOCTYPE_DECL, true);
			factory.setFeature(EXTERNAL_GENERAL_ENTITIES, false);
			factory.setFeature(EXTERNAL_PARAMETER_ENTITIES, false);
			factory.setFeature(LOAD_EXTERNAL_DTD, false);
			return factory.newSAXParser().getXMLReader();
		} catch (ParserConfigurationException e) {
			throw new UnmarshalException("Cannot configure a safe XML parser", e);
		} catch (SAXException e) {
			throw new UnmarshalException("Cannot configure a safe XML parser", e);
		}
	}
}
