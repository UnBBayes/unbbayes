package unbbayes.io;

/**
 * This is a wrapper of {@link CountCompatibleNetIO} so that settings and
 * requirements that are specific to UnBBayes plug-in infrastructure can be
 * implemented here instead of in the original class.
 * 
 * @author cardialfly
 */
public class CountCompatibleNetIOPluginWrapper extends CountCompatibleNetIO {

	/**
	 * Default constructor shall be public to allow instantiation from the
	 * plug-in infrastructure. Forced count tables will be disabled.
	 * 
	 * @see #setForceCountTables(boolean)
	 */
	public CountCompatibleNetIOPluginWrapper() {
		this.setForceCountTables(false);
	}

}
