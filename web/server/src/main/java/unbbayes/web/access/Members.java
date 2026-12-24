package unbbayes.web.access;

import java.util.Optional;
import java.util.UUID;

/** Who joined a network, as the {@link Authorizer} asks for it (login ADR docs/design/web-login.md §5, #1349). */
@FunctionalInterface
public interface Members {

	/** This account's membership of a private network; empty if it has none. */
	Optional<LinkGrants.Grant> find(String networkId, UUID user);
}
