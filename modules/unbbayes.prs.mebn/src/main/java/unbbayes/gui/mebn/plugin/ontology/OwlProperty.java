package unbbayes.gui.mebn.plugin.ontology;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.Icon;

/**
 * An OWL property, without the classes of an OWL library: the plug-ins that store models in ontologies don't use the same one.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public final class OwlProperty {

	/** What a property leads to. */
	public enum Kind {
		/** To another thing. */
		OBJECT,
		/** To a value, such as a number. */
		DATA,
		/** Such as <code>rdf:type</code>. */
		OTHER
	}

	private static final String RDF_TYPE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";

	/** The ontologies that are part of PR-OWL itself, and not of what a model is about. */
	private static final List<String> PROWL_ITSELF = Collections.unmodifiableList(Arrays.asList("http://www.pr-owl.org/pr-owl2.owl",
			"http://www.pr-owl.org/pr-owl2rl.owl",
			"http://www.pr-owl.org/pr-owl.owl", "http://www.pr-owl.org/pr-owl2-decision.owl", "http://www.pr-owl.org/pr-owl-decision.owl",
			"http://www.pr-owl.org/pr-owl1-decision.owl"));

	/** The words of OWL and RDFS themselves, which a file may name in its axioms: owl:topObjectProperty, rdfs:range. */
	private static final List<String> OWL_ITSELF = Collections.unmodifiableList(Arrays.asList("http://www.w3.org/2002/07/owl",
			"http://www.w3.org/2000/01/rdf-schema", "http://www.w3.org/1999/02/22-rdf-syntax-ns"));

	private final String address;
	private final Kind kind;
	private final Icon icon;

	/**
	 * @param address the property's IRI
	 * @param icon    shown before its name, or null
	 */
	public OwlProperty(String address, Kind kind, Icon icon) {
		this.address = address;
		this.kind = kind;
		this.icon = icon;
	}

	/** @return <code>rdf:type</code>, which is no property of an ontology but can hold facts too */
	public static OwlProperty rdfType(Icon icon) {
		return new OwlProperty(RDF_TYPE, Kind.OTHER, icon);
	}

	/** @return the property's IRI */
	public String getAddress() {
		return address;
	}

	public Kind getKind() {
		return kind;
	}

	public Icon getIcon() {
		return icon;
	}

	/** @return the last part of the address, which is what people call the property by */
	public String getName() {
		return nameOf(address);
	}

	static String nameOf(String address) {
		if (RDF_TYPE.equals(address)) {
			return "rdf:type";
		}
		String name = address.substring(Math.max(address.lastIndexOf('#'), address.lastIndexOf('/')) + 1);
		return name.isEmpty() ? address : name;
	}

	/** @return whether it is one of PR-OWL's own, such as <i>hasArgument</i> */
	boolean isProwlItself() {
		return isIn(PROWL_ITSELF);
	}

	/** @return whether it is a word of OWL or RDFS, which holds no facts of a model; <code>rdf:type</code> does */
	boolean isOwlItself() {
		return isIn(OWL_ITSELF) && !RDF_TYPE.equals(address);
	}

	/** @return whether an ontology is part of PR-OWL itself, which a model can't do without */
	static boolean isProwlOntology(String address) {
		return PROWL_ITSELF.contains(address);
	}

	private boolean isIn(List<String> ontologies) {
		for (String ontology : ontologies) {
			if (address.startsWith(ontology + "#") || address.startsWith(ontology + "/")) {
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof OwlProperty && ((OwlProperty) other).address.equals(address) && ((OwlProperty) other).kind == kind;
	}

	@Override
	public int hashCode() {
		return address.hashCode();
	}

	@Override
	public String toString() {
		return address;
	}
}
