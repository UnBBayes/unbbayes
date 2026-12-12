package unbbayes.triplestore;

import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.openrdf.model.Literal;
import org.openrdf.model.URI;
import org.openrdf.model.Value;
import org.openrdf.query.Binding;
import org.openrdf.query.BindingSet;
import org.openrdf.query.QueryLanguage;
import org.openrdf.query.TupleQueryResult;
import org.openrdf.repository.RepositoryConnection;
import org.openrdf.repository.sail.SailRepository;
import org.openrdf.rio.RDFFormat;
import org.openrdf.sail.memory.MemoryStore;

import unbbayes.triplestore.exception.InvalidQuerySintaxException;
import unbbayes.triplestore.exception.TriplestoreException;
import unbbayes.triplestore.exception.TriplestoreQueryEvaluationException;

/**
 * A {@link Triplestore} in memory, for tests that must not need a GraphDB server (#606).
 * <p>
 * It is a Sesame {@link MemoryStore} loaded from RDF files, and it returns query results as {@link SAILTriplestore}
 * does: IRIs as full strings, literals as their labels, in the order of the bindings. It has no reasoner, but it adds
 * the one OWL 2 RL inference the knowledge base relies on: every individual is the same as itself (rule eq-ref),
 * because the knowledge base writes {@code x = y} in a context node as {@code x owl:sameAs y}. Without it,
 * {@code not(enterprise1 = enterprise2)} holds for an enterprise and itself. The PR-OWL 2 RL tutorial's data states
 * every other fact the queries ask for, so the answers are those of a GraphDB repository with the OWL 2 RL rule set
 * (checked on GraphDB 10.8 for the tutorial, #606).
 */
public class MemoryTriplestore implements Triplestore {

	private final SailRepository repository;
	private final RepositoryConnection connection;
	private boolean connected = true;

	/**
	 * Creates the store and loads the files into it.
	 *
	 * @param files RDF files: {@code .ttl} is read as Turtle, anything else as RDF/XML
	 * @throws Exception if a file cannot be read or parsed
	 */
	public MemoryTriplestore(File... files) throws Exception {
		repository = new SailRepository(new MemoryStore());
		repository.initialize();
		connection = repository.getConnection();
		for (File file : files) {
			RDFFormat format = file.getName().endsWith(".ttl") ? RDFFormat.TURTLE : RDFFormat.RDFXML;
			connection.add(file, file.toURI().toString(), format);
		}
		// eq-ref, as GraphDB applies it: x owl:sameAs x for every IRI that has a type
		connection.prepareUpdate(QueryLanguage.SPARQL,
				"INSERT { ?x <http://www.w3.org/2002/07/owl#sameAs> ?x } WHERE { ?x a ?type . FILTER isIRI(?x) }")
				.execute();
	}

	/** Parameters are ignored: the store is always the same. */
	@Override
	public void setParameterValue(String parameter, String value) {
	}

	/** @return {@code memory:} */
	@Override
	public String getRepositoryURI() {
		return "memory:";
	}

	/** @return true: the store is ready as soon as it is created */
	@Override
	public boolean connectRemoteRepository() throws TriplestoreException {
		connected = true;
		return true;
	}

	/** @return false after {@link #shutdown()} */
	@Override
	public boolean isConnected() {
		return connected;
	}

	/** Closes the store. */
	@Override
	public void shutdown() throws TriplestoreException {
		try {
			connection.close();
			repository.shutDown();
		} catch (Exception e) {
			throw new TriplestoreException(e.getMessage());
		}
		connected = false;
	}

	/** Does nothing: there is nothing to print. */
	@Override
	public void iterateNamespaces() throws Exception {
	}

	/**
	 * @param query a SPARQL SELECT query
	 * @return one array per row, as {@link SAILTriplestore#executeSelectQuery(String)} returns
	 */
	@Override
	public List<String[]> executeSelectQuery(String query) throws InvalidQuerySintaxException, TriplestoreException,
			TriplestoreQueryEvaluationException {
		List<String[]> rows = new ArrayList<String[]>();
		try {
			TupleQueryResult result = connection.prepareTupleQuery(QueryLanguage.SPARQL, query).evaluate();
			while (result.hasNext()) {
				BindingSet tuple = result.next();
				List<String> row = new ArrayList<String>();
				for (Iterator<Binding> it = tuple.iterator(); it.hasNext();) {
					Value value = it.next().getValue();
					row.add(value instanceof URI ? value.toString() : ((Literal) value).getLabel());
				}
				rows.add(row.toArray(new String[row.size()]));
			}
			result.close();
		} catch (org.openrdf.query.MalformedQueryException e) {
			throw new InvalidQuerySintaxException(e.getMessage());
		} catch (Exception e) {
			throw new TriplestoreQueryEvaluationException(e.getMessage());
		}
		return rows;
	}

	/**
	 * @param query a SPARQL ASK query
	 * @return its answer
	 */
	@Override
	public boolean executeAskQuery(String query) throws InvalidQuerySintaxException, TriplestoreException,
			TriplestoreQueryEvaluationException {
		try {
			return connection.prepareBooleanQuery(QueryLanguage.SPARQL, query).evaluate();
		} catch (org.openrdf.query.MalformedQueryException e) {
			throw new InvalidQuerySintaxException(e.getMessage());
		} catch (Exception e) {
			throw new TriplestoreQueryEvaluationException(e.getMessage());
		}
	}
}
