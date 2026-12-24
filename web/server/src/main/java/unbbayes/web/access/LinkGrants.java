package unbbayes.web.access;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

/** What share links opened, as the {@link Authorizer} asks for it (login ADR docs/design/web-login.md §5, #1349). */
@FunctionalInterface
public interface LinkGrants {

	/** What a link lets its holder do; the owner chooses it when making the link. */
	enum Role {
		/** Open, query and export. */
		VIEWER,
		/** Edit as well; never rename, delete or share. */
		EDITOR;

		/** The role's name in the database and in the API. */
		public String wire() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}

		/** The role of that name; empty for any other text, and for null. */
		public static Optional<Role> of(String wire) {
			return java.util.Arrays.stream(values()).filter(role -> role.wire().equals(wire)).findFirst();
		}
	}

	/**
	 * How somebody has a network that is not theirs: one holder's use of one link, or a {@link Members membership}.
	 *
	 * @param id     the grant's id, which its edits are logged under; a member's edits are logged under their account
	 * @param role   what it allows
	 * @param ends   when it ends by itself; null for a member, who stays until the owner removes them
	 * @param by     the display name of the network's owner
	 * @param member whether it is a membership
	 */
	record Grant(String id, Role role, Instant ends, String by, boolean member) {

		/** A link's grant. */
		Grant(String id, Role role, Instant ends, String by) {
			this(id, role, ends, by, false);
		}
	}

	/**
	 * What one of these holders may do with a private network now, by a link that is neither revoked nor over; the most
	 * that several links allow.
	 */
	Optional<Grant> find(String networkId, Set<String> holders);
}
