package unbbayes.io.msbn.resources;

import java.util.ArrayList;

import unbbayes.io.resources.IoResources_pt;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.io.msbn package. Localization = portuguese.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 02/14/2010
 */
public class Resources_pt extends IoResources_pt {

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
	 * The resources
	 */
	static final Object[][] contents =
	{	
		{"netFileFilterSaveMSBN","Selecione uma pasta (MSBN)"},

	};

}
