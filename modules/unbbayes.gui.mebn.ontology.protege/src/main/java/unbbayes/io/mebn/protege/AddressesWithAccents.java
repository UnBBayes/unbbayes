package unbbayes.io.mebn.protege;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Set;

import org.semanticweb.HermiT.datatypes.DatatypeHandler;
import org.semanticweb.HermiT.datatypes.DatatypeRegistry;
import org.semanticweb.HermiT.datatypes.MalformedLiteralException;
import org.semanticweb.HermiT.datatypes.UnsupportedFacetException;
import org.semanticweb.HermiT.datatypes.ValueSpaceSubset;
import org.semanticweb.HermiT.datatypes.anyuri.AnyURIDatatypeHandler;
import org.semanticweb.HermiT.model.DatatypeRestriction;

/**
 * Lets HermiT 1.3.1 read addresses (<code>xsd:anyURI</code>) that have letters such as &ccedil; and &atilde; (#4220).
 * <p>
 * XML Schema allows them, but HermiT's own {@link AnyURIDatatypeHandler} knows ASCII only and refuses the whole ontology.
 * A PR-OWL 2 file has many such addresses, because it names its entities by the path of the file. This handler gives
 * HermiT's the escaped form of the same address, <code>S%C3%A3o</code> for <code>S&atilde;o</code>. That form stays inside
 * the reasoner: the names in the model and in a saved file don't change.
 */
public final class AddressesWithAccents extends DatatypeRegistry {

	private AddressesWithAccents() {
		// static helper only
	}

	/** Call it before HermiT starts; again does no harm. {@link #registerDatatypeHandler} can't replace a handler, so this does it. */
	public static void allow() {
		synchronized (s_handlersByDatatypeURI) {
			Handler handler = new Handler();
			for (String datatype : handler.getManagedDatatypeURIs()) {
				if (!(s_handlersByDatatypeURI.get(datatype) instanceof Handler)) {
					s_handlersByDatatypeURI.put(datatype, handler);
				}
			}
		}
	}

	/** HermiT's own handler, with the address escaped before it is read. */
	private static final class Handler implements DatatypeHandler {

		private final DatatypeHandler hermit = new AnyURIDatatypeHandler();

		@Override
		public Object parseLiteral(String lexicalForm, String datatypeURI) throws MalformedLiteralException {
			String escaped;
			try {
				escaped = new URI(lexicalForm).toASCIIString();
			} catch (URISyntaxException e) {
				escaped = lexicalForm; // not an address: HermiT's own error says so
			}
			return hermit.parseLiteral(escaped, datatypeURI);
		}

		@Override
		public Set<String> getManagedDatatypeURIs() {
			return hermit.getManagedDatatypeURIs();
		}

		@Override
		public void validateDatatypeRestriction(DatatypeRestriction restriction) throws UnsupportedFacetException {
			hermit.validateDatatypeRestriction(restriction);
		}

		@Override
		public ValueSpaceSubset createValueSpaceSubset(DatatypeRestriction restriction) {
			return hermit.createValueSpaceSubset(restriction);
		}

		@Override
		public ValueSpaceSubset conjoinWithDR(ValueSpaceSubset subset, DatatypeRestriction restriction) {
			return hermit.conjoinWithDR(subset, restriction);
		}

		@Override
		public ValueSpaceSubset conjoinWithDRNegation(ValueSpaceSubset subset, DatatypeRestriction restriction) {
			return hermit.conjoinWithDRNegation(subset, restriction);
		}

		@Override
		public boolean isSubsetOf(String subset, String superset) {
			return hermit.isSubsetOf(subset, superset);
		}

		@Override
		public boolean isDisjointWith(String datatype1, String datatype2) {
			return hermit.isDisjointWith(datatype1, datatype2);
		}
	}
}
