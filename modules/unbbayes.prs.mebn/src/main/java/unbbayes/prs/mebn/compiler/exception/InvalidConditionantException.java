package unbbayes.prs.mebn.compiler.exception;

import java.util.ResourceBundle;


public class InvalidConditionantException extends
		InconsistentTableSemanticsException {

	private static final long serialVersionUID = -3141592653589793238L;
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.prs.mebn.compiler.resources.Resources.class.getName());

	public InvalidConditionantException() {
		super(resource.getString("InvalidConditionantFound"));
	}
	
	public InvalidConditionantException(String msg) {
		super(msg + " : " +resource.getString("InvalidConditionantFound"));
		// TODO Auto-generated constructor stub
	}

	public InvalidConditionantException(String msg, Throwable cause) {
		super(msg + " : " +resource.getString("InvalidConditionantFound"), cause);
		// TODO Auto-generated constructor stub
	}
	
	public InvalidConditionantException(Throwable cause) {
		super(resource.getString("InvalidConditionantFound"), cause);
		// TODO Auto-generated constructor stub
	}

}
