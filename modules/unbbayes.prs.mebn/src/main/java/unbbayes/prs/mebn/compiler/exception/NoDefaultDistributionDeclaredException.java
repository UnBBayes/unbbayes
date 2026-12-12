package unbbayes.prs.mebn.compiler.exception;

import java.util.ResourceBundle;

/**
 * @author Shou Matsumoto
 * 
 */
public class NoDefaultDistributionDeclaredException extends InconsistentTableSemanticsException {
	private static final long serialVersionUID = 3141592653589793238L;
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.prs.mebn.compiler.resources.Resources.class.getName());

	/**
	 * The default constructor sets it's message to NoDefaultDistributionDeclared
	 * from resource "unbbayes.prs.mebn.table.resources.Resources"
	 *
	 */
	public NoDefaultDistributionDeclaredException(){
		super(resource.getString("NoDefaultDistributionDeclared"));
	}
	
	
	public NoDefaultDistributionDeclaredException(String msg) {
		super(msg + " : " + resource.getString("NoDefaultDistributionDeclared"));
	}
	
	public NoDefaultDistributionDeclaredException(String msg, Throwable cause) {
		super(msg + " : " + resource.getString("NoDefaultDistributionDeclared"), cause);
	}
	
	public NoDefaultDistributionDeclaredException(Throwable cause) {
		super(resource.getString("NoDefaultDistributionDeclared"), cause);
	}
}
