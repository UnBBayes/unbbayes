package unbbayes.io.mebn.prowl2.owlapi.mapper;

import static org.semanticweb.owlapi.util.OWLAPIPreconditions.verifyNotNull;

import java.io.File;

import javax.annotation.Nullable;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.util.AutoIRIMapper;
import org.semanticweb.owlapi.vocab.Namespaces;
import org.semanticweb.owlapi.vocab.OWLXMLVocabulary;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;

/**
 * This class extends {@link AutoIRIMapper}
 * in order to be able to handle 
 * imports for other ontologies by its versionIRI attribute,
 * not only by about or ontologyIRI attribute.
 * @author cardialfly
 */
public class AutoVersionIRIMapper extends AutoIRIMapper {

	private static final long serialVersionUID = -7726458402373042480L;
	
	@Nullable
	private transient File currentFile;

	/**
	 * Default constructor initializing fiels of superclass
	 * @param rootDirectory
	 * @param recursive
	 */
	public AutoVersionIRIMapper(File rootDirectory, boolean recursive) {
		super(rootDirectory, recursive);
	}


	/**
	 * Adds mapping from IRIs to files after parsing OWL files in the 
	 * directory/files provided in {@link #AutoVersionIRIMapper(File, boolean)}.
	 * In addition to the mappings in the superclass, this will also add
	 * mapping of IRI extracted from {@link #versionIRI(Attributes)}.
	 * @see AutoVersionIRIMapper#startElement(String, String, String, Attributes)
	 * @see #versionIRI(Attributes)
	 */
	@Override
	public void startElement(@Nullable String uri, @Nullable String localName,
	    @Nullable String qName, @Nullable Attributes attributes) throws SAXException {
	    String tag = uri + localName;
	    if (OWLXMLVocabulary.ONTOLOGY.toString().equals(tag)) {
	    	IRI ontologyIRI = versionIRI(attributes);
            if (ontologyIRI != null) {
                addMapping(ontologyIRI, verifyNotNull(currentFile));
            }
	    }
	    super.startElement(uri, localName, qName, attributes);
	}
	
	/**
	 * 
	 * @param attributes
	 * @return
	 */
    @Nullable
    protected IRI versionIRI(Attributes attributes) {
        String ontURI = attributes.getValue(Namespaces.OWL.toString(), "versionIRI");
        if (ontURI == null) {
            ontURI = attributes.getValue("versionIRI");
        }
        if (ontURI == null) {
            return null;
        }
        return IRI.create(ontURI);
    }

    /**
     * Delegates to superclass
     * after keeping track of which file is being currently parsed.
     * This tracked file is then used in {@link #startElement(String, String, String, Attributes)}
     */
	@Override
	protected void parseIfExtensionSupported(File file) {
		this.currentFile = file;
		super.parseIfExtensionSupported(file);
	}


}
