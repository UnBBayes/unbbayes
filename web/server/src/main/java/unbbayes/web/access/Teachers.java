package unbbayes.web.access;

import java.util.UUID;

/** Who is the teacher of a network that a student has for homework (#3892). */
@FunctionalInterface
public interface Teachers {

	/** Whether this network is a copy of a homework that this account gave, and whose list is still there. */
	boolean teaches(UUID user, String networkId);
}
