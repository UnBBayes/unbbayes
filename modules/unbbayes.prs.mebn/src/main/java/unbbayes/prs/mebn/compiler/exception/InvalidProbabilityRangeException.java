package unbbayes.prs.mebn.compiler.exception;

import java.util.ResourceBundle;


public class InvalidProbabilityRangeException extends
		InconsistentTableSemanticsException {

	private static final long serialVersionUID = -3141592653589793238L;
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.prs.mebn.compiler.resources.Resources.class.getName());

	public InvalidProbabilityRangeException() {
		super(resource.getString("InvalidProbabilityRange"));
	}
	
	public InvalidProbabilityRangeException(String msg) {
		super(msg + " : " + resource.getString("InvalidProbabilityRange"));
		// TODO Auto-generated constructor stub
	}

	public InvalidProbabilityRangeException(String msg, Throwable cause) {
		super(msg + " : " + resource.getString("InvalidProbabilityRange"), cause);
		// TODO Auto-generated constructor stub
	}
	
	public InvalidProbabilityRangeException(Throwable cause) {
		super(resource.getString("InvalidProbabilityRange"), cause);
	}

}
