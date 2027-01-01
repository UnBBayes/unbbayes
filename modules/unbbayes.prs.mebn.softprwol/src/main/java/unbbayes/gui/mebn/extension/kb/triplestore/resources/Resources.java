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
		{"NotConnectedHeadline" , "UnBBayes isn't connected to a triplestore."},
		{"NotConnectedFacts" , "The facts of this model are there."},
		{"ConnectLink" , "Connect\u2026"},
		{"UncheckableHeadline" , "The triplestore can''t check a condition of {0}."},
		{"NoWayToAsk" , "It has no way to ask this condition."},
		{"NoWayToAskFor" , "It has no way to ask for {0}."},
		{"OperatorImplies" , "\u2192 (implies)"},
		{"OperatorIff" , "\u2194 (if and only if)"},
		{"OperatorForAll" , "\u2200 (for all)"},
		{"OperatorExists" , "\u2203 (there is)"},
		{"OperatorNot" , "\u00ac in front of more than a node or a comparison"},
		{"ImpliesHelp" , "If both sides must be true, write them as two conditions, without \u2192."},
		{"TriplestoreCanCheck" , "A triplestore can check a yes-or-no node, or = between two things, with or without \u00ac in front. \u2227 and \u2228 can join them."},
		{"NotConnected" , "Connect to a triplestore first: in MEBN Options, Knowledge Base tab, choose Triplestore Reasoner, enter the database URL and the repository name, and click Connect."},
		
	};

}
