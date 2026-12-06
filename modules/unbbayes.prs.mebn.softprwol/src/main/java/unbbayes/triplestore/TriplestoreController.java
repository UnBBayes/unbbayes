package unbbayes.triplestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import unbbayes.gui.mebn.extension.kb.triplestore.DatabaseStatusObserver;
import unbbayes.triplestore.exception.InvalidQuerySintaxException;
import unbbayes.triplestore.exception.TriplestoreException;
import unbbayes.triplestore.exception.TriplestoreQueryEvaluationException;
import unbbayes.util.Debug;
import unbbayes.util.Parameters;
import unbbayes.util.ResourceController;

public class TriplestoreController implements DatabaseStatusObservable {	

	Triplestore triplestore = null;
	Parameters params = null; 
	
	private List<DatabaseStatusObserver> listenerList = 
			new ArrayList<DatabaseStatusObserver>(); 
	
	public TriplestoreController(){
		
	}
	
	public void startConnection(Parameters params) throws TriplestoreException{
		
		this.params = params; 
		
		// Do not raise the JAXP entity expansion limit here (issue #343): it is a JVM-wide system
		// property, so raising it weakened every XML parser in UnBBayes. Query results come back
		// from the remote repository as SPARQL results (binary or XML), which declare no entities,
		// so the JDK default limit does not apply to them.

		long initializationStart = System.currentTimeMillis();

		
		//Disconnect previous connection 
		if(triplestore != null){
			if(triplestore.isConnected()){
				triplestore.shutdown();
				notifyListeners(); 
			}
		}
		
		// The ontologies and datasets specified in the 'import' parameter
		// of the Sesame configuration file are loaded during initialization.
		// Thus, for large datasets the initialization could take
		// considerable time.
		triplestore = new SAILTriplestore(params);
		Boolean connected = triplestore.connectRemoteRepository(); 

		if(connected){
			Debug.println("Connection Succesfull!");
		}else{
			Debug.println("Fail trying connect to database.");
		}

		notifyListeners(); 

	}
	
	public boolean isConnected(){
		if(triplestore != null){
			return triplestore.isConnected();
		}else{
			return false; 
		}
	}
	
	public void stopConnection() throws TriplestoreException{
		
		if (triplestore != null){
			triplestore.shutdown();
		}
		
	}
	
	/**
	 * Checks that a triplestore is connected before a query (#606). Without this check, a query in the MEBN
	 * editor before Connect ended in a NullPointerException.
	 *
	 * @throws IllegalStateException if no triplestore is connected; its message says how to connect, in the
	 *         user's language. It is unchecked on purpose: the knowledge base catches the triplestore's checked
	 *         exceptions and goes on with no answer, while this one has to reach the Query dialog.
	 */
	public void checkConnected() {
		if (!isConnected()) {
			ResourceBundle resource = ResourceController.newInstance().getBundle(
					unbbayes.gui.mebn.extension.kb.triplestore.resources.Resources.class.getName(),
					Locale.getDefault(), getClass().getClassLoader());
			throw new IllegalStateException(resource.getString("NotConnected"));
		}
	}

	/**
	 * Prints the namespaces of the connected repository.
	 *
	 * @throws IllegalStateException if no triplestore is connected
	 * @throws Exception if the repository fails
	 */
	public void iterateNamespaces() throws Exception{
		checkConnected();
		triplestore.iterateNamespaces();
	}
	
	/**
	 * @param query a SPARQL SELECT query
	 * @return the rows of the result
	 * @throws IllegalStateException if no triplestore is connected
	 */
	public List<String[]> executeSelectQuery(String query) throws InvalidQuerySintaxException, TriplestoreException, TriplestoreQueryEvaluationException{
		checkConnected();
		List<String[]> list = triplestore.executeSelectQuery(query); 
		return list; 
	}
	
	public Triplestore getTriplestore() {
		return triplestore;
	}

	public void setTriplestore(Triplestore triplestore) {
		this.triplestore = triplestore;
	}
	
	/**
	 * @param query a SPARQL ASK query
	 * @return its answer
	 * @throws IllegalStateException if no triplestore is connected
	 */
	public boolean executeAskQuery(String query) throws InvalidQuerySintaxException, TriplestoreQueryEvaluationException, TriplestoreException{
		checkConnected();
		return triplestore.executeAskQuery(query); 
	}
	

	@Override
	public void atach(DatabaseStatusObserver observer) {
		this.listenerList.add(observer); 
	}

	@Override
	public void detach(DatabaseStatusObserver observer) {
		this.listenerList.remove(observer); 
	}

	@Override
	public void notifyListeners() {
		for(DatabaseStatusObserver o: this.listenerList){
			o.update(this.isConnected());
		}
	}
	
}

