package unbbayes.web.editing;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import unbbayes.web.auth.Caller;

/**
 * How many editors each person and each address has open (#1263, #3592). A school often has one address for everybody, so
 * a person is counted by what is their own, and the address only has a higher limit, which holds for all of them
 * together: a new cookie is a new guest, so the limit per person alone would stop nobody. All editors of the server have a
 * limit too, so that there is always room for pages and other requests.
 */
final class OpenEditors {

	/** Why an editor may not open. */
	enum Refusal {
		/** This person has too many open. */
		PERSON,
		/** All the people behind this address together have too many open. */
		ADDRESS,
		/** The whole server has as many open as it may. */
		SERVER
	}

	/** One open editor's place. Giving it back twice frees it once. */
	final class Place {
		private final String person;
		private final String address;
		private boolean free;

		private Place(String person, String address) {
			this.person = person;
			this.address = address;
		}

		void free() {
			synchronized (this) {
				if (free) {
					return;
				}
				free = true;
			}
			leave(person);
			leave(address);
			leave(ALL);
		}

		/**
		 * Gives this place to a new connection of the same page (#3809). Nobody else can get it in between, and nothing is
		 * counted twice. From another address it counts there from now on, if there is room.
		 *
		 * @return the new connection's place, or why there is none, and then this one keeps its own; null if it was free already
		 */
		synchronized Answer handOver(String client) {
			if (free) {
				return null;
			}
			String from = "address:" + client;
			if (!from.equals(address)) {
				if (!enter(from, perAddress)) {
					return new Answer(null, Refusal.ADDRESS);
				}
				leave(address);
			}
			free = true;
			return new Answer(new Place(person, from), null);
		}
	}

	/** What {@link #open} answers: a place, or why there is none. */
	record Answer(Place place, Refusal refusal) {
	}

	/** What every editor is counted by; no person's or address's key looks like it. */
	private static final String ALL = "all";

	private final int perPerson;
	private final int perAddress;
	private final int altogether;
	private final ConcurrentMap<String, Integer> open = new ConcurrentHashMap<>();

	OpenEditors(int perPerson, int perAddress, int altogether) {
		this.perPerson = perPerson;
		this.perAddress = perAddress;
		this.altogether = altogether;
	}

	/**
	 * What one person is counted by, wherever they are: their account, a guest's cookie, or the cookie of a browser that
	 * opened a share link. Never the link itself, which a whole class may have opened.
	 *
	 * @param caller who connects, before {@code Authorizer.on} makes them a link's holder
	 * @return null for a visitor with nothing of their own, as everybody is with sign-in off: only the address counts
	 */
	static String personOf(Caller caller) {
		return switch (caller.kind()) {
		case USER -> "user:" + caller.principalId();
		case GUEST -> "guest:" + caller.principalId();
		default -> caller.holders().isEmpty() ? null : "browser:" + caller.holders().iterator().next();
		};
	}

	/**
	 * Takes a place for one more editor.
	 *
	 * @param person  from {@link #personOf}, may be null
	 * @param address the client's address
	 */
	Answer open(String person, String address) {
		if (!enter(person, perPerson)) {
			return new Answer(null, Refusal.PERSON);
		}
		String from = "address:" + address;
		if (!enter(from, perAddress)) {
			leave(person);
			return new Answer(null, Refusal.ADDRESS);
		}
		if (!enter(ALL, altogether)) {
			leave(person);
			leave(from);
			return new Answer(null, Refusal.SERVER);
		}
		return new Answer(new Place(person, from), null);
	}

	private boolean enter(String key, int most) {
		if (key == null) {
			return true;
		}
		boolean[] entered = new boolean[1];
		open.compute(key, (k, n) -> {
			int now = n == null ? 0 : n;
			entered[0] = now < most;
			return entered[0] ? Integer.valueOf(now + 1) : n;
		});
		return entered[0];
	}

	private void leave(String key) {
		if (key != null) {
			open.computeIfPresent(key, (k, n) -> n <= 1 ? null : n - 1);
		}
	}

	/** How many counts are kept: of people, of addresses, and the one of all editors. For tests. */
	int size() {
		return open.size();
	}
}
