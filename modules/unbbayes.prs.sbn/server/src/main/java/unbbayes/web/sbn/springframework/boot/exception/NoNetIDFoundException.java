package unbbayes.web.sbn.springframework.boot.exception;

/**
 * This is just a custom {@link IllegalArgumentException} about network IDs.
 * 
 * @author Shou Matsumoto
 *
 */
public class NoNetIDFoundException extends IllegalArgumentException {

	private static final long serialVersionUID = 4189690382711056194L;

	/**
	 * This is just a custom {@link IllegalArgumentException} about network IDs.
	 * 
	 * @param netID : the network ID that was not found
	 */
	public NoNetIDFoundException(String netID) {
		super(buildMessage(netID));
	}

	/**
	 * This is just a custom {@link IllegalArgumentException} about network IDs.
	 * 
	 * @param networkID : the network ID that was not found
	 * @param cause
	 */
	public NoNetIDFoundException(String networkID, Throwable cause) {
		super(buildMessage(networkID), cause);
	}

	private static String buildMessage(String netID) {
		return "The network ID '" + netID + "' was not found. Please access '/load?path=[FILE]'";
	}
}
