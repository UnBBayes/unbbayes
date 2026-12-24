package unbbayes.gui.mebn.extension.kb.triplestore.resources;

import java.util.ArrayList;

/**
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 */
public class Resources extends unbbayes.gui.mebn.resources.Resources {

	
	/** 
	 *  Override getContents and provide an array, where each item in the array is a pair
	 *	of objects. The first element of each pair is a String key,
	 *	and the second is the value associated with that key.
	 *
	 * @return The resources' contents
	 */
	public Object[][] getContents() {
		ArrayList<Object[]> list = new ArrayList<Object[]>();
		for (Object[] objects : super.getContents()) {
			list.add(objects);
		}
		for (Object[] objects2 : this.contents) {
			list.add(objects2);
		}
		return list.toArray(new Object[0][0]);
	}
	
	/**
	 * The particular resources for this class
	 */
	static final Object[][] contents =
	{	
		{"Message" , "Message"},
		{"Error" , "Error"},
		
		{"ConnectionError" , "Couldn't connect to the triplestore. Check the URL and the repository name."},
		{"ConnectionErrorDetails" , "The system says: {0}"},
		{"ConnectionSuccessfull" , "Connected."},
		// the options (#2217)
		{"DatabaseURL" , "Database URL"},
		{"RepositoryName" , "Repository name"},
		{"Connect" , "Connect"},
		// #2879: the Knowledge base button of the MEBN 2.0 editor
		{"TriplestoreConnected" , "Triplestore: connected"},
		{"TriplestoreNotConnected" , "Triplestore: not connected"},
		// #606: a query before Connect
		{"NotConnected" , "Connect to a triplestore first: in MEBN Options, Knowledge Base tab, choose Triplestore Reasoner, enter the database URL and the repository name, and click Connect."},
		
	};

}
