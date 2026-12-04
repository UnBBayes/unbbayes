package unbbayes.io.mebn.prowl2.owlapi.mapper;

import java.io.File;
import java.net.URL;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.annotation.Nullable;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntologyIRIMapper;

import unbbayes.util.Debug;

/**
 * Maps the IRIs of the PR-OWL 2 ontologies that PR-OWL 2 files import (for example
 * <code>http://www.pr-owl.org/pr-owl-ssbn.owl</code>, which a file saved in PR-OWL2-SSBN format imports, and
 * <code>http://www.pr-owl.org/pr-owl2-base.owl</code>, which that one imports) to the copies shipped with this
 * plug-in, so that saving and loading such files does not download them from www.pr-owl.org (#164).
 * <p>
 * A copy is looked up first as the class-path resource <code>pr-owl/&lt;file name&gt;</code> (the plug-in jar and
 * the plug-in's <code>resources/</code> library both provide it), then as the file
 * <code>pr-owl/&lt;file name&gt;</code> relative to the working directory (the module folder, as
 * {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO} does for <code>pr-owl2.owl</code>).
 * If neither is found, or the IRI is not one of {@link #getLocalFileNames()}, this mapper returns null, so the
 * OWL API falls back to the other mappers and, at last, to the IRI itself (i.e. the online copy).
 * </p>
 * The imports declared in the saved files are not changed: only where the OWL API reads the imported
 * ontologies from.
 */
public class LocalPROWLIRIMapper implements OWLOntologyIRIMapper {

	private static final long serialVersionUID = 1L;

	/** Folder of the local copies, both as a class-path resource folder and relative to the working directory. */
	public static final String LOCAL_FOLDER = "pr-owl/";

	/** Ontology IRI -> name of the local copy in {@link #LOCAL_FOLDER}. */
	private static final Map<IRI, String> LOCAL_FILE_NAMES;
	static {
		Map<IRI, String> map = new LinkedHashMap<IRI, String>();
		map.put(IRI.create("http://www.pr-owl.org/pr-owl-ssbn.owl"), "pr-owl-ssbn.owl");
		map.put(IRI.create("http://www.pr-owl.org/pr-owl2-base.owl"), "pr-owl2-base.owl");
		map.put(IRI.create("http://www.pr-owl.org/pr-owl-decision.owl"), "pr-owl-decision.owl");
		LOCAL_FILE_NAMES = Collections.unmodifiableMap(map);
	}

	private final transient ClassLoader classLoader;

	/**
	 * Looks up the local copies with the class loader of this class (the plug-in's class loader when this runs as
	 * a plug-in).
	 */
	public LocalPROWLIRIMapper() {
		this(LocalPROWLIRIMapper.class.getClassLoader());
	}

	/**
	 * @param classLoader : class loader used to look up the class-path resources <code>pr-owl/&lt;file name&gt;</code>.
	 *                    If null, only the working directory is used.
	 */
	public LocalPROWLIRIMapper(@Nullable ClassLoader classLoader) {
		this.classLoader = classLoader;
	}

	/**
	 * @return ontology IRI -> name of the local copy in {@link #LOCAL_FOLDER}, for the IRIs this mapper resolves.
	 */
	public static Map<IRI, String> getLocalFileNames() {
		return LOCAL_FILE_NAMES;
	}

	/**
	 * @return the IRI of the local copy of the ontology, or null if this mapper does not know the ontology or no
	 *         local copy was found.
	 */
	@Override
	@Nullable
	public IRI getDocumentIRI(IRI ontologyIRI) {
		String fileName = LOCAL_FILE_NAMES.get(ontologyIRI);
		if (fileName == null) {
			return null;
		}
		String path = LOCAL_FOLDER + fileName;
		if (classLoader != null) {
			URL resource = classLoader.getResource(path);
			if (resource != null) {
				return IRI.create(resource);
			}
		}
		File file = new File(path);
		if (file.isFile()) {
			return IRI.create(file.getAbsoluteFile());
		}
		try {
			Debug.println(getClass(), "No local copy of " + ontologyIRI + " (" + path + "); the OWL API will read it from "
					+ ontologyIRI);
		} catch (Throwable t) {
			// Debug is only for logging
		}
		return null;
	}

}
