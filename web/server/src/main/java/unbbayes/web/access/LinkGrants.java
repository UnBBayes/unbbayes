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
	 * @param role   what it allows now
	 * @param ends   when it ends by itself; null for a member, who stays until the owner removes them
	 * @param by     the network's owner; for a caller with an account only, see {@link Owner}
	 * @param member whether it is a membership
	 * @param given  the role the owner gave; {@code role} is less while only the owner may edit (#3888)
	 */
	record Grant(String id, Role role, Instant ends, Owner by, boolean member, Role given) {

		/** A grant that allows what the owner gave. */
		Grant(String id, Role role, Instant ends, Owner by, boolean member) {
			this(id, role, ends, by, member, role);
		}

		/** A link's grant. */
		Grant(String id, Role role, Instant ends, Owner by) {
			this(id, role, ends, by, false);
		}

		/** The same grant while only the owner may edit. */
		Grant heldBack() {
			return new Grant(id, Role.VIEWER, ends, by, member, given);
		}

		/** Whether it would allow more if the owner had not switched editing off for everybody else. */
		public boolean isHeldBack() {
			return role != given;
		}
	}

	/**
	 * Whose network it is. Names can be chosen freely, so the providers they sign in with belong to it. Never send it to
	 * somebody without an account (docs/design/web-sign-in-ux.md §8, #3434).
	 *
	 * @param displayName the name they chose
	 * @param providers   the ids of all the providers they sign in with
	 */
	record Owner(String displayName, java.util.List<String> providers) {
	}

	/**
	 * What one of these holders may do with a private network now, by a link that is neither revoked nor over; the most
	 * that several links allow.
	 */
	Optional<Grant> find(String networkId, Set<String> holders);
}
