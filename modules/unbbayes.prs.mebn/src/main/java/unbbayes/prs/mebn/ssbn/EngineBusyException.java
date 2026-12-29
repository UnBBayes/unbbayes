package unbbayes.prs.mebn.ssbn;

import java.text.MessageFormat;
import java.util.ResourceBundle;

/**
 * Something else is using the MEBN engine, so this action did nothing. The message, in the user's language, names
 * who holds {@link EngineLock}, and can be shown as it is.
 */
public class EngineBusyException extends IllegalStateException {

	private static final long serialVersionUID = 1L;

	private final String holder;

	/** @param holder who has the engine, as given to {@link EngineLock} */
	public EngineBusyException(String holder) {
		super(message(holder));
		this.holder = holder;
	}

	/** @return who has the engine */
	public String getHolder() {
		return holder;
	}

	private static String message(String holder) {
		ResourceBundle resource = unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.controller.mebn.resources.Resources.class.getName());
		return MessageFormat.format(resource.getString("engineBusy"), holder);
	}
}
