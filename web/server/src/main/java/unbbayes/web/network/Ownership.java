package unbbayes.web.network;

import java.util.Objects;
import java.util.UUID;

/**
 * Who a network belongs to (login ADR docs/design/web-login.md §3, #1349). What each state lets a caller do is
 * {@code Authorizer}'s to decide.
 *
 * @param state      the network's state
 * @param ownerUser  the owning account; set exactly for {@link State#PRIVATE}
 * @param ownerGuest the owning guest principal (the hex SHA-256 of the guest cookie); only for {@link State#GUEST},
 *                   where null means that no guest holds it and only its owner token opens it
 */
public record Ownership(State state, UUID ownerUser, String ownerGuest) {

	/** The states a network can be in. */
	public enum State {
		/** Made without accounts: whoever has the id may read and edit it. What every network made with {@code auth.mode=off} is. */
		LEGACY,
		/** Made by a guest: only that guest's. */
		GUEST,
		/** Owned by an account. */
		PRIVATE
	}

	/** A network anyone with its id may open. */
	public static final Ownership LEGACY = new Ownership(State.LEGACY, null, null);

	/** A network with no principal: only the holder of its owner token may read it, until someone claims it. */
	public static final Ownership TOKEN_ONLY = new Ownership(State.GUEST, null, null);

	/** The author of what the operator does with their token, on any network; no client can take the name either. */
	public static final String OPERATOR = "admin";

	public Ownership {
		Objects.requireNonNull(state, "state");
		boolean fits = switch (state) {
			case LEGACY -> ownerUser == null && ownerGuest == null;
			case GUEST -> ownerUser == null;
			case PRIVATE -> ownerUser != null && ownerGuest == null;
		};
		if (!fits) {
			throw new IllegalArgumentException("these owners do not fit a " + state + " network");
		}
	}

	/**
	 * The author an account's edits are logged under (login ADR §2). A client can't take such a name: with sign-in on the
	 * server says who the author is.
	 */
	public static String authorOf(UUID user) {
		return "user:" + user;
	}

	/** A network owned by an account. */
	public static Ownership ofUser(UUID user) {
		return new Ownership(State.PRIVATE, Objects.requireNonNull(user, "user"), null);
	}

	/** A network owned by a guest principal. */
	public static Ownership ofGuest(String principal) {
		if (principal == null || principal.isBlank()) {
			throw new IllegalArgumentException("a guest's network needs the guest's principal");
		}
		return new Ownership(State.GUEST, null, principal);
	}

	/** True if no account or guest holds the network, so its maker needs an owner token (#1283) to prove it is theirs. */
	public boolean needsToken() {
		return ownerUser == null && ownerGuest == null;
	}
}
