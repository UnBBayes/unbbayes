package unbbayes.io.mebn.prowl2.owlapi.mapper;

import static org.semanticweb.owlapi.util.OWLAPIPreconditions.verifyNotNull;

import java.io.File;

import javax.annotation.Nullable;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.util.AutoIRIMapper;
import org.semanticweb.owlapi.vocab.Namespaces;
import org.semanticweb.owlapi.vocab.OWLRDFVocabulary;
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
	
	public static final String DEFAULT_CATALOG_FILE_NAME = "catalog-v001.xml";

	private static final long serialVersionUID = -7726458402373042480L;
	
	@Nullable
	private transient File currentFile;

	private boolean foundRDFTag = false;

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
	 * @see #endElement(String, String, String)
	 */
	@Override
	public void startElement(@Nullable String uri, @Nullable String localName,
	    @Nullable String qName, @Nullable Attributes attributes) throws SAXException {
	    String tag = uri + localName;
	    if (OWLXMLVocabulary.ONTOLOGY.toString().equals(tag)) {
	    	// add version iri before we call superclass
	    	IRI ontologyIRI = versionIRI(attributes);
            if (ontologyIRI != null) {
                addMapping(ontologyIRI, verifyNotNull(currentFile));
            }
	    } else if ((Namespaces.RDF.getPrefixIRI() + Namespaces.RDF.name()).equals(tag)) {
	    	// We found an rdf:RDF tag. Activate flag,
	    	// so that we can skip superclass' request to halt the parsing after owl:Ontology is processed.
	    	// Later, we'll eventually find owl:Ontology tag and owl:versionIRI tag inside, 
	    	// so we shall wait until SAX parses both of them.
	    	setHasRDFTag(true);
	    } else if (OWLRDFVocabulary.OWL_VERSION_IRI.toString().equals(tag)) {
	    	// we found a owl:versionIRI tag.
	    	// this is likely to be "inside" (i.e., parsed after) a owl:Ontology tag. 
	    	// This is why we needed to make sure the superclass won't immediately 
	    	// halt the parsing after owl:Ontology was processed.
	    	IRI ontologyIRI = versionIRI(attributes);
            if (ontologyIRI != null) {
            	// add version iri before we call superclass
                addMapping(ontologyIRI, verifyNotNull(currentFile));
            }
            // Now we can halt, because the processing of owl:Ontology tag is 
            // supposed to be complete at this point
            // (beyond this point, there is no more tag declaring ontology version IRI).
            throw new SAXException("Halting SAX parser after processing version IRI tag: " + tag);
	    }
	    try {
	    	super.startElement(uri, localName, qName, attributes);
		} catch (SAXException e) {
			// the method in superclass has requested to halt parsing...
			// If this is RDF, we may still have a ontologyIRI tag inside Ontology tag, 
			// so only halt if this is not in the context of RDF 
			if (!hasRDFTag()) {
				// simply pass it to caller.
				throw e;
			}
			// Note: if we don't find owl:versionIRI, then #endElement will halt the parsing.
		}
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
        	ontURI = attributes.getValue(Namespaces.RDF.toString(), "resource");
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
		if (file.getName().endsWith(DEFAULT_CATALOG_FILE_NAME)) {
			// ignore protege catalog file in this IRI mapper
			return;
		}
		this.currentFile = file;
		setHasRDFTag(false);	// indicate that we didn't find rdf:RDF tag yet
		super.parseIfExtensionSupported(file);
	}

	/**
	 * Make sure we won't parse anything beyond 
	 * the closing owl:Ontology tag,
	 * because {@link #startElement(String, String, String, Attributes)}
	 * is canceling a halt request from superclass (by catching {@link SAXException}),
	 * so parsing may continue if owl:versionIRI tag is not found.
	 * @see #startElement(String, String, String, Attributes)
	 */
	@Override
	public void endElement(String uri, String localName, String qName) throws SAXException {
		String tag = uri + localName;
		if (OWLXMLVocabulary.ONTOLOGY.toString().equals(tag)) {
	    	// halt immediately, to avoid overhead of unnecessary parsing
	    	throw new SAXException("Halt pre-parsing of " + currentFile + " on closing tag: " + tag);
	    }
		super.endElement(uri, localName, qName);
	}


	/**
	 * @return  whether rdf:RDF
	 * tag was found when {@link #startElement(String, String, String, Attributes)}
	 * was called.
	 * @see 
	 */
	public boolean hasRDFTag() {
		return foundRDFTag;
	}


	/**
	 * @param foundRDFTag the foundRDFTag to set
	 */
	public void setHasRDFTag(boolean foundRDFTag) {
		this.foundRDFTag = foundRDFTag;
	}


}
