package unbbayes.io.mebn.owlapi;

import java.io.File;
import java.io.StringReader;
import java.net.URI;
import java.util.Arrays;

import javax.xml.parsers.SAXParserFactory;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntologyIRIMapper;
import org.semanticweb.owlapi.util.AutoIRIMapper;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Finds the ontologies that a model imports among the files of the model's folder, by the address each of them gives itself (#2217).
 * The OWL API's {@link AutoIRIMapper} does most of it, but it knows an RDF file only by its <code>xml:base</code>, which many files
 * don't have; for those this class reads the <code>rdf:about</code> of <code>owl:Ontology</code>. Subfolders aren't looked at.
 */
public class ModelFolderIRIMapper implements OWLOntologyIRIMapper {

	private static final String RDF = "http://www.w3.org/1999/02/22-rdf-syntax-ns#";
	private static final String OWL = "http://www.w3.org/2002/07/owl#";

	private final File folder;

	/** @param model the address of the model's file; if it isn't a file, this finds nothing */
	public ModelFolderIRIMapper(URI model) {
		this.folder = model != null && "file".equalsIgnoreCase(model.getScheme()) ? new File(model).getParentFile() : null;
	}

	/** @return the model's folder; null if the model isn't in a file */
	public File getFolder() {
		return folder;
	}

	/** @return the file with that ontology; null if there is none. The folder is read each time, because files are put there meanwhile */
	public IRI getDocumentIRI(IRI ontology) {
		File[] files = folder == null ? null : folder.listFiles();
		if (files == null) {
			return null;
		}
		IRI found = new AutoIRIMapper(folder, false).getDocumentIRI(ontology);
		if (found != null) {
			return found;
		}
		Arrays.sort(files);
		for (File file : files) {
			String name = file.getName().toLowerCase();
			if (file.isFile() && (name.endsWith(".owl") || name.endsWith(".rdf") || name.endsWith(".xml"))
					&& ontology.toString().equals(addressIn(file))) {
				return IRI.create(file);
			}
		}
		return null;
	}

	/** @return the address of the ontology in an RDF file; null if it can't be told */
	private static String addressIn(File file) {
		final String[] address = new String[1];
		try {
			SAXParserFactory factory = SAXParserFactory.newInstance();
			factory.setNamespaceAware(true);
			factory.newSAXParser().parse(file, new DefaultHandler() {
				@Override
				public void startElement(String uri, String localName, String qName, Attributes attributes) throws SAXException {
					if (OWL.equals(uri) && "Ontology".equals(localName)) {
						address[0] = attributes.getValue(RDF, "about");
						throw new SAXException("the rest isn't needed");
					}
				}

				@Override
				public InputSource resolveEntity(String publicId, String systemId) {
					return new InputSource(new StringReader("")); // nothing outside the file is read
				}
			});
		} catch (Exception e) {
			// the address was found, or it isn't such a file
		}
		return address[0];
	}
}
