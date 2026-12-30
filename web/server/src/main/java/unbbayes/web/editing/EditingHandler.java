package unbbayes.web.editing;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;
import unbbayes.web.access.Authorizer;
import unbbayes.web.access.Authorizer.Need;
import unbbayes.web.access.GivenNetworks;
import unbbayes.web.access.LinkGrants;
import unbbayes.web.auth.Caller;
import unbbayes.web.auth.CallerFilter;
import unbbayes.web.auth.ReservedAuthors;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

import unbbayes.web.limits.ClientAddress;
import unbbayes.web.limits.Limits;
import unbbayes.web.network.LimitExceededException;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;
import unbbayes.web.network.OpRecord;
import unbbayes.web.network.OpResult;

/**
 * The editing protocol over WebSocket (design: docs/design/web-platform.md, "How an edit flows";
 * issue #755). One connection edits one network: {@code /ws/networks/{id}?since=v&author=a}.
 * <p>
 * Server to client, all JSON with a {@code type}:
 * <ul>
 * <li>{@code state}: the network's whole state at {@code version} (see
 * {@code NetworkService.state}), sent on connect when {@code since} is 0 or missing.</li>
 * <li>{@code op}: an accepted op, {@code {version, author, clientOpId, action, args}}. Sent for
 * the ops after {@code since} on connect when {@code since} is above 0, then for every op another client (or REST, or MCP)
 * gets accepted, each once and in version order: the replay and the join run on the network's
 * executor, between two ops.</li>
 * <li>{@code ready}: the replay is done; {@code version} is the latest at that moment. With {@code renameNeedsToken: true}
 * this client may rename the network only with its owner token (#2972). With {@code guest: true} the network is a guest's,
 * with a guest's limits (#1348). With {@code legacy: true} it was made before accounts and opens for everyone with its
 * link; it is missing with sign-in off (#1349). {@code linkEnds}, a time such as {@code 2030-01-31T00:00:00Z}, is when a network made
 * before accounts stops opening by its link (#1349); it is missing for any other network, and while no end is set.
 * {@code shared: {role, member, by, byProviders}} says that the network is somebody else's, opened by a share link or,
 * with {@code member: true}, joined: {@code role} is {@code viewer}, who may not edit, or {@code editor}. {@code by} is its
 * owner's display name and {@code byProviders} the ids of the providers they sign in with; both are missing for somebody
 * without an account (#3434). With {@code onlyOwnerEdits: true} the owner has switched editing off for everybody else
 * (#3888): the owner is told, and whoever could edit without that, whose {@code role} is {@code viewer} now. Somebody who may
 * only view anyway isn't.</li>
 * <li>{@code editing}: {@code {onlyOwnerEdits, role}}, the same while the network is open, each time the owner switches it. It
 * says how it is now, between the ops before the switch and those after it. {@code role} is missing for the owner.</li>
 * <li>{@code accepted}, {@code rejected} or {@code busy}: the answer to this client's own op,
 * {@link OpResult#toJSON()} plus the type. The client's own ops are not echoed as {@code op}.</li>
 * <li>{@code beliefs}: every chance node's posteriors with the {@code version} they were
 * computed for, sent on connect and, debounced, after edits; or {@code error} when the network
 * cannot be queried (e.g. it has no nodes yet).</li>
 * <li>{@code error}: a message this handler could not read.</li>
 * </ul>
 * Client to server: {@code {type: "op", clientOpId, baseVersion, action, args}}. An op that renames a network made before
 * accounts also carries {@code ownerToken}: in the message, never in the URL, where it would be logged (#2972). It is
 * checked and dropped: it is not part of the op, so the log and the other clients never see it.
 * <p>
 * An op is made once, whoever its author is by now: it is known by its id, its action and its arguments (#3809).
 * <p>
 * Also {@code {type: "logged", clientOpId, ids}}: which of the edits with these ids the network has. The answer is an
 * {@code accepted} with {@code result.data.logged}, in order with the network's edits. {@code ready} has
 * {@code logged: true} if the server answers it.
 * <p>
 * With {@code pieces=1} in the connection's address, a message of more than 64 kB comes in pieces (#3809): text messages that
 * start with {@code +}, or with {@code .} for the last one, followed by the next part of the message's text. The client puts
 * them together and answers each with {@code {type: "piece"}}, which doesn't count as an edit. A whole message always
 * starts with <code>{</code>. Without {@code pieces=1} every message comes whole.
 * <p>
 * With {@code page=<random id>} the server sends {@code {type: "alive"}} as soon as the connection is open and then every 20
 * seconds, and {@code ready} has {@code alive: true}, so that the page notices a connection that went silent (#3809). A new
 * connection of the same page, person and network takes the place of the old one, which is closed.
 * <p>
 * Each client has its own outbound queue and sending thread ({@link Outbox}), so a client that
 * stops reading never holds up the network's executor. The queue is bounded; a client too slow
 * to drain it is disconnected and catches up by reconnecting with its last version.
 */
@Component
public class EditingHandler extends TextWebSocketHandler {

	/** Close code for an unknown network, with {@code auth.mode=off}; else see {@link #SIGN_IN} and {@link #NO_ACCESS}. */
	public static final int UNKNOWN_NETWORK = 4404;
	/** Close code when nobody is signed in and the network is not open to them, or there is none (#1349). */
	public static final int SIGN_IN = 4401;
	/**
	 * Close code when a signed-in caller may not open this network, or no longer, or there is none; and when the share link
	 * that had opened it is over (#1349).
	 */
	public static final int NO_ACCESS = 4403;
	/** Close code when the network is busy or closing: reconnect in a moment. */
	public static final int TRY_AGAIN_LATER = 1013;
	/** Close code for a malformed connection URI. */
	public static final int BAD_REQUEST = 4400;
	/** Close code when this person has as many editors open as one may (#3592): there is room again when they close one. */
	public static final int TOO_MANY_OF_YOURS = 4429;
	/** Close code when all the people behind this address together have as many editors open as they may (#3592). */
	public static final int TOO_MANY_HERE = 4430;
	/** Close code when the whole server has as many editors open as it may (#3592). */
	public static final int SERVER_FULL = 4431;
	/** Close code when the network was deleted while open (#1261): do not reconnect. */
	public static final int DELETED = 4410;

	/** The type of the question which edits are logged, and the field of {@code ready} that says it is answered (#3809). */
	private static final String LOGGED = "logged";
	/** In the connection's address: the page takes long messages in pieces, see {@link Outbox}. */
	private static final String PIECES_ASKED = "pieces";
	/** The type of the message with which a page confirms a piece. */
	private static final String PIECE = "piece";
	/** In the connection's address: the random id of the page, see {@link #placeFor}. */
	private static final String PAGE = "page";
	/** What such an id looks like. Anything else is ignored, and the page is treated like one without an id. */
	private static final Pattern PAGE_ID = Pattern.compile("[A-Za-z0-9-]{16,64}");
	/** The {@link Page} this socket belongs to; missing for a client that doesn't name its page. */
	private static final String OF_PAGE = "ofPage";
	/** Set on a socket once its page has a newer one: nothing is taken from it any more. */
	private static final String REPLACED = "replaced";
	private static final String OUT = "out";
	private static final String NETWORK = "network";
	private static final String AUTHOR = "author";
	/** Set on the socket of a homework's teacher who only looks. */
	private static final String LOOKING = "looking";
	/** What such a socket is told an edit is by. */
	private static final String STUDENT = "student";
	private static final String PENDING = "pending";
	private static final String CLIENT = "client";
	/** What this person is counted by, see {@link OpenEditors#personOf}; missing for a visitor with nothing of their own. */
	private static final String PERSON = "person";
	/** The {@link OpenEditors.Place} this socket takes. */
	private static final String PLACE = "place";
	/** When the client last showed that it is there, from {@link System#nanoTime}. */
	private static final String HEARD = "heard";
	/** The pieces so far of a long message, while more are to come. */
	private static final String PIECES = "pieces";
	/** When the share link that opened this socket ends, an Instant; missing for a socket no link opened. */
	private static final String LINK_ENDS = "linkEnds";
	/** Session attribute: the role that the owner gave an editor of a shared network, as it was told; see {@link LinkGrants.Grant#given}. */
	private static final String GIVEN_ROLE = "givenRole";

	private final NetworkService service;
	private final Authorizer authorizer;
	private final SignedInSockets signedIn;
	private final long debounceMillis;
	private final int sendTimeLimitMillis;
	private final int bufferSizeLimit;
	private final Limits limits;
	/** How fast each person and each address may edit, together with their calls over REST. */
	private final EditRates rates;
	/** How many editors each person and each address has open (#1263, #3592). */
	private final OpenEditors openEditors;
	/** Every open socket that has a place, to ask whether its client is still there. */
	private final Set<WebSocketSession> sockets = ConcurrentHashMap.newKeySet();
	/** A page of one person with one network open; {@code person} is null for somebody with nothing of their own. */
	private record Page(String id, String person, String networkId) {
	}

	/** The newest socket of every page that names itself, while it has a place (#3809). */
	private final Map<Page, WebSocketSession> pages = new ConcurrentHashMap<>();
	private final Map<String, Set<Outbox>> rooms = new ConcurrentHashMap<>();
	/** The last state sent of each network that is open somewhere, see {@link #stateText}. */
	private final Map<String, StateText> states = new ConcurrentHashMap<>();
	/** Whether {@link #closeAfterGrace} has run after the end of the grace period; only the scheduler's thread uses it. */
	private boolean graceHandled;
	private final Map<String, AtomicBoolean> beliefsPending = new ConcurrentHashMap<>();
	private final ScheduledExecutorService scheduler = timer("beliefs-debounce");
	/**
	 * Only for asking the clients whether they are there and telling them that the server is. The other timer also asks the
	 * database: if that hangs, these must go on, or every page would connect again (#3809).
	 */
	private final ScheduledExecutorService pulse = timer("ws-pulse");

	private static ScheduledExecutorService timer(String name) {
		return Executors.newSingleThreadScheduledExecutor(runnable -> {
			Thread thread = new Thread(runnable, name);
			thread.setDaemon(true);
			return thread;
		});
	}

	/** Which networks were handed over to their owner; null without sign-in. */
	private GivenNetworks given;

	@Autowired(required = false)
	void setGivenNetworks(GivenNetworks given) {
		this.given = given;
	}

	/**
	 * @param service             where ops run
	 * @param authorizer          who may open and edit a network, asked on connecting and again for every op
	 * @param signedIn            closes the sockets of whoever signs out
	 * @param debounceMillis      how long after an edit the beliefs are recomputed; edits in
	 *                            that window share one computation
	 * @param sendTimeLimitMillis how long a send to one client may take before it is disconnected
	 * @param bufferSizeLimit     how many bytes may wait for one client before it is disconnected
	 */
	public EditingHandler(NetworkService service, Authorizer authorizer, SignedInSockets signedIn,
			@Value("${unbbayes.web.beliefs-debounce-ms:100}") long debounceMillis,
			@Value("${unbbayes.web.ws-send-time-limit-ms:10000}") int sendTimeLimitMillis,
			@Value("${unbbayes.web.ws-buffer-size-limit:524288}") int bufferSizeLimit, Limits limits,
			EditRates rates) {
		this.rates = rates;
		this.limits = limits;
		this.openEditors = new OpenEditors(limits.connectionsPerClient(), limits.connectionsPerAddress(), limits.connections());
		this.service = service;
		this.authorizer = authorizer;
		this.signedIn = signedIn;
		this.debounceMillis = debounceMillis;
		this.sendTimeLimitMillis = sendTimeLimitMillis;
		this.bufferSizeLimit = bufferSizeLimit;
		service.addListener(this::accepted);
		service.addDeleteListener(this::deleted);
		service.addAccessListener(this::accessChanged);
		service.addEditingListener(this::editingSwitched);
	}

	/**
	 * A network was deleted (#1261): every editor that has it open is closed with {@link #DELETED},
	 * so it shows "This network was deleted" instead of reconnecting.
	 */
	private void deleted(String networkId) {
		Set<Outbox> room = rooms.remove(networkId);
		states.remove(networkId);
		beliefsPending.remove(networkId);
		if (room == null) {
			return;
		}
		for (Outbox out : room) {
			close(out.session(), new CloseStatus(DELETED, "this network was deleted"));
		}
	}

	/**
	 * Who may open a network changed (#1349): everyone who has it open and may no longer is disconnected now, not at
	 * their next edit, so that they stop seeing the edits of others.
	 */
	private void accessChanged(String networkId) {
		for (Outbox out : rooms.getOrDefault(networkId, Set.of())) {
			disconnectWithoutAccess(networkId, out);
		}
	}

	/**
	 * The owner switched editing off or on for everybody else (#3888). Whoever it concerns is told and stays connected: a class
	 * behind one address would otherwise come back all at once. It runs on the network's executor, so a socket that is just
	 * joining gets either this message or a {@code ready} that says the same. It asks no database: the role is the one the
	 * socket was told, and {@link #accessChanged} disconnects a socket whose given role changes.
	 */
	private void editingSwitched(String networkId, boolean onlyOwner) {
		for (Outbox out : rooms.getOrDefault(networkId, Set.of())) {
			Object given = out.session().getAttributes().get(GIVEN_ROLE);
			if (given != LinkGrants.Role.VIEWER && !out.session().getAttributes().containsKey(LOOKING)) {
				JSONObject message = new JSONObject().put("type", "editing").put("networkId", networkId).put("onlyOwnerEdits", onlyOwner);
				if (given != null) { // else the owner
					message.put("role", (onlyOwner ? LinkGrants.Role.VIEWER : LinkGrants.Role.EDITOR).wire());
				}
				send(out, message);
			}
		}
	}

	/** How often to look whether the grace period is over; a test makes it shorter. */
	@Value("${unbbayes.web.grace-check-ms:60000}")
	private long graceCheckMillis = 60_000;

	/** Looks every minute, not once at the date: a timer that long is wrong after the computer slept. */
	@PostConstruct
	void watchEnds() {
		scheduler.scheduleWithFixedDelay(this::closeAfterGrace, graceCheckMillis, graceCheckMillis, TimeUnit.MILLISECONDS);
		scheduler.scheduleWithFixedDelay(this::closeAfterLinks, graceCheckMillis, graceCheckMillis, TimeUnit.MILLISECONDS);
		pulse.scheduleWithFixedDelay(this::closeSilent, pingMillis, pingMillis, TimeUnit.MILLISECONDS);
	}

	/** How often to ask each client whether it is still there; a test makes it shorter. */
	@Value("${unbbayes.web.ws-ping-ms:20000}")
	private long pingMillis = 20_000;

	/**
	 * Asks every client whether it is there, and closes those that have said nothing for three rounds (#3592). A laptop
	 * that is shut or loses its Wi-Fi sends no goodbye, and its place would stay taken until the computer's network code
	 * gives up, which can take many minutes. A browser answers a ping by itself, in a background tab too.
	 */
	private void closeSilent() {
		long now = System.nanoTime();
		for (WebSocketSession session : sockets) {
			if (now - (Long) session.getAttributes().get(HEARD) > 3 * pingMillis * 1_000_000L) {
				// the place first: closing waits for a client that isn't there
				free(session);
				Thread.ofVirtual().name("close-silent").start(() -> close(session, CloseStatus.SESSION_NOT_RELIABLE));
			} else if (session.getAttributes().get(OUT) instanceof Outbox out) {
				out.ping();
				if (session.getAttributes().containsKey(OF_PAGE)) {
					out.alive();
				}
			}
		}
	}

	/** How long a page may confirm none of the pieces that are on their way; a test makes it shorter. */
	@Value("${unbbayes.web.ws-confirm-limit-ms:60000}")
	private long confirmLimitMillis = 60_000;

	@Override
	protected void handlePongMessage(WebSocketSession session, PongMessage message) {
		heard(session);
	}

	private static void heard(WebSocketSession session) {
		session.getAttributes().put(HEARD, System.nanoTime());
	}

	/** Gives back the socket's place, if it still has one. */
	private void free(WebSocketSession session) {
		sockets.remove(session);
		if (session.getAttributes().get(PLACE) instanceof OpenEditors.Place place) {
			place.free();
		}
		if (session.getAttributes().get(OF_PAGE) instanceof Page page) {
			pages.remove(page, session); // after its place is free, or the page could find no room; a newer one stays
		}
	}

	/**
	 * Closes the editors that a share link had opened when it ends (#1349); an op already closes the one that sends it. The
	 * times are kept with the sockets, so that this asks the database only when one has come.
	 */
	private void closeAfterLinks() {
		Instant now = Instant.now();
		rooms.forEach((networkId, room) -> {
			for (Outbox out : room) {
				if (out.session().getAttributes().get(LINK_ENDS) instanceof Instant ends && !now.isBefore(ends)
						&& !disconnectWithoutAccess(networkId, out)) {
					// still allowed: the link was opened again, or another one was. The next op or revocation asks again, and
					// so does this in a minute
					renewLinkEnd(networkId, out);
				}
			}
		});
	}

	private void renewLinkEnd(String networkId, Outbox out) {
		try {
			authorizer.sharedWith(callerOf(out.session()), networkId)
					.ifPresent(grant -> keepEnd(out.session(), grant));
		} catch (RuntimeException e) {
			// the old time stays, so the next round looks again
		}
	}

	/** Keeps when this way in ends; a membership has no end. */
	private static void keepEnd(WebSocketSession session, LinkGrants.Grant grant) {
		if (grant.ends() == null) {
			session.getAttributes().remove(LINK_ENDS);
		} else {
			session.getAttributes().put(LINK_ENDS, grant.ends());
		}
	}

	/**
	 * Whether the owner gave this socket's caller another role than it was told. Switching editing off for everybody else
	 * (#3888) is no such change: the roles stay, and {@link #editingSwitched} tells the sockets.
	 */
	private boolean hasAnotherRole(String networkId, Outbox out) {
		Object told = out.session().getAttributes().get(GIVEN_ROLE);
		// no grant any more is another role too: the network was handed over to them, so they own it now (#3825)
		return told != null && authorizer.sharedWith(callerOf(out.session()), networkId).filter(now -> now.given() == told).isEmpty();
	}

	/**
	 * Once the grace period of networks from before accounts is over (#1349), closes the editors their link had opened.
	 * Until this runs, an op already closes the one that sends it.
	 */
	private void closeAfterGrace() {
		if (graceHandled || !authorizer.isGraceOver()) {
			return;
		}
		graceHandled = true; // whoever connects from now on is refused
		rooms.keySet().forEach(this::accessChanged);
	}

	/**
	 * Also disconnects an editor whose role changed: it connects again, and is told the new one.
	 *
	 * @return true if the client was disconnected
	 */
	private boolean disconnectWithoutAccess(String networkId, Outbox out) {
		Caller caller = callerOf(out.session());
		CloseStatus why;
		try {
			// asked once, so that a change in between can't look like another role
			boolean reads = authorizer.may(caller, networkId, Need.READ, null);
			if (reads || authorizer.may(caller, networkId, Need.LOOK, null)) {
				// a teacher who only looked and can now do more, or the other way round, connects again, as for another role
				if (!hasAnotherRole(networkId, out) && reads != out.session().getAttributes().containsKey(LOOKING)) {
					return false;
				}
				why = new CloseStatus(TRY_AGAIN_LATER, "your role on this network changed");
			} else {
				why = noAccess(caller);
			}
		} catch (RuntimeException e) {
			// not known: nobody looks again, so it may not stay. The client reconnects, and is checked then. The others
			// in the room must be checked all the same
			why = new CloseStatus(TRY_AGAIN_LATER, "cannot check the access");
		}
		CloseStatus status = why;
		leave(networkId, out);
		// a close waits for a browser that stopped reading, and nobody else should
		Thread.ofVirtual().name("close-no-access").start(() -> close(out.session(), status));
		return true;
	}

	@PreDestroy
	public void shutdown() {
		scheduler.shutdownNow();
		pulse.shutdownNow();
	}

	// ------------------------------------------------------------------------------------
	// connections

	@Override
	public void afterConnectionEstablished(WebSocketSession session) throws Exception {
		// at most so many open editors per person and per address (#1263, #3592); counted until the connection closes
		String client = clientOf(session);
		session.getAttributes().put(CLIENT, client);
		String person = OpenEditors.personOf(callerOf(session));
		if (person != null) {
			session.getAttributes().put(PERSON, person);
		}
		URI uri = session.getUri();
		String networkId = uri == null ? null : lastSegment(uri.getPath());
		MultiValueMap<String, String> query = uri == null ? new LinkedMultiValueMap<>()
				: UriComponentsBuilder.fromUri(uri).build().getQueryParams();
		OpenEditors.Answer answer = placeFor(session, query.getFirst(PAGE), networkId, person, client);
		if (answer.place() == null) {
			session.close(switch (answer.refusal()) {
			case PERSON -> new CloseStatus(TOO_MANY_OF_YOURS, "you have too many editors open (the limit is " + limits.connectionsPerClient() + ")");
			case ADDRESS -> new CloseStatus(TOO_MANY_HERE, "too many editors are open from this address (the limit is "
					+ limits.connectionsPerAddress() + ")");
			case SERVER -> new CloseStatus(SERVER_FULL, "too many editors are open on this server (the limit is " + limits.connections() + ")");
			});
			return;
		}
		Outbox out = new Outbox(session, sendTimeLimitMillis, bufferSizeLimit, "1".equals(query.getFirst(PIECES_ASKED)),
				confirmLimitMillis);
		session.getAttributes().put(OUT, out);
		if (session.getAttributes().containsKey(REPLACED)) {
			out.dispose(); // its page came back before this was here, so replaced() didn't find it
			return;
		}
		heard(session);
		sockets.add(session);
		if (session.getAttributes().containsKey(OF_PAGE)) {
			out.alive(); // before anything that asks the database, so that the page knows at once that it is connected
		}
		// from here on, someone whom a share link let in is that link's holder
		Caller caller = authorizer.on(callerOf(session), networkId);
		session.getAttributes().put(CallerFilter.ATTRIBUTE, caller);
		if (!authorizer.may(caller, networkId, Need.LOOK, null)) {
			// the same answer whether or not there is such a network, so an id is never confirmed
			session.close(noAccess(caller));
			return;
		}
		if (!service.exists(networkId)) {
			// a deleted network says so (#1283), so the editor offers Restore instead of "not found"
			session.close(service.isDeleted(networkId) ? new CloseStatus(DELETED, "this network was deleted")
					: new CloseStatus(UNKNOWN_NETWORK, "no such network"));
			return;
		}
		// a homework's teacher on a student's copy (#3892): sees it live, and is told nothing about the student
		boolean looking = !authorizer.may(caller, networkId, Need.READ, null);
		if (looking) {
			session.getAttributes().put(LOOKING, true);
		}
		long asked;
		try {
			String given = query.getFirst("since");
			asked = given == null ? 0 : Long.parseLong(given);
		} catch (NumberFormatException e) {
			session.close(new CloseStatus(BAD_REQUEST, "since must be a version number"));
			return;
		}
		long since = asked;
		String author = query.getFirst(AUTHOR);
		// with sign-in on the author is the server's to say, and what the client sent is ignored
		if (!authorizer.enabled() && ReservedAuthors.isReserved(author)) {
			// only the server may use these names (the REST layer's, an account's, the operator's): see ReservedAuthors
			session.close(new CloseStatus(BAD_REQUEST, "that author name is reserved"));
			return;
		}
		session.getAttributes().put(NETWORK, networkId);
		session.getAttributes().put(AUTHOR, authorizer.author(caller,
				authorizer.enabled() || author == null || author.isBlank() ? NetworkService.ANONYMOUS : author));
		session.getAttributes().put(PENDING, ConcurrentHashMap.newKeySet());

		long current = service.version(networkId);
		if (since < 0 || since > current) {
			session.close(new CloseStatus(BAD_REQUEST, "since must be between 0 and " + current));
			return;
		}
		boolean stillSignedIn;
		try {
			stillSignedIn = signedIn.add(session);
		} catch (RuntimeException e) {
			session.close(new CloseStatus(TRY_AGAIN_LATER, "cannot check the sign-in"));
			return;
		}
		if (!stillSignedIn) {
			session.close(new CloseStatus(SIGN_IN, "signed out"));
			return;
		}
		// replay and join on the network's executor, between two ops: no op is missed or sent twice
		OpResult joined = service.atCurrentVersion(networkId, (version, state) -> {
			// past edits are for people who may edit (#3885): anyone else who comes back gets the network as it is now, or
			// nothing if they missed nothing
			long from = since > 0 && (since == version || authorizer.may(caller, networkId, Need.HISTORY, null)) ? since : 0;
			List<String> missed = from == 0 ? null : missed(networkId, from, version);
			if (missed == null) {
				// a client starting from scratch gets the state, not every op since the start
				out.send(stateText(networkId, version, state), Outbox.Kind.STATE);
			} else {
				missed.forEach(out::send);
			}
			rooms.compute(networkId, (id, room) -> {
				Set<Outbox> ret = room == null ? ConcurrentHashMap.newKeySet() : room;
				ret.add(out);
				return ret;
			});
			// Checked after it was added, not before: a socket that closed while this waited for the network was looked for
			// in the room too early, and nothing would ever take it out
			if (out.isOver()) {
				leave(networkId, out);
				return;
			}
			JSONObject ready = new JSONObject().put("type", "ready").put("networkId", networkId).put("version", version)
					.put("maxMessage", maxMessageSize) // so that the page never sends a larger one (#3670)
					.put(LOGGED, true); // so that the page doesn't wait for an answer from an older server (#3809)
			if (session.getAttributes().containsKey(OF_PAGE)) {
				ready.put("alive", true); // so that the page counts the silence only if small messages come (#3809)
			}
			if (looking) {
				ready.put("shared", new JSONObject().put("role", LinkGrants.Role.VIEWER.wire()).put("member", false))
						.put("teacher", true);
				send(out, ready);
				return;
			}
			if (!authorizer.may(caller, networkId, Need.MANAGE, null)) {
				ready.put("renameNeedsToken", true);
			}
			if (service.isOnlyOwnerEdits(networkId) && authorizer.sharedWith(caller, networkId).map(LinkGrants.Grant::isHeldBack).orElse(true)) {
				ready.put("onlyOwnerEdits", true);
			}
			if (service.ownership(networkId).filter(o -> o.ownerGuest() != null).isPresent()) {
				ready.put("guest", true);
			}
			if (given != null && caller.kind() == Caller.Kind.USER && given.is(networkId, UUID.fromString(caller.principalId()))) {
				ready.put("given", true); // handed over to them, and they haven't closed the strip that says so (#3825)
			}
			authorizer.sharedWith(caller, networkId).ifPresent(grant -> {
				keepEnd(session, grant);
				session.getAttributes().put(GIVEN_ROLE, grant.given());
				JSONObject shared = new JSONObject().put("role", grant.role().wire()).put("member", grant.member());
				if (caller.kind() == Caller.Kind.USER) { // a link may be passed on to anyone, the owner's name may not (#3434)
					shared.put("by", grant.by().displayName()).put("byProviders", grant.by().providers());
				}
				ready.put("shared", shared);
			});
			if (authorizer.opensAsLegacy(networkId)) {
				ready.put("legacy", true);
			}
			authorizer.linkEnds(networkId).ifPresent(end -> ready.put("linkEnds", end.toString()));
			send(out, ready);
		}).get(30, TimeUnit.SECONDS);
		// again, now that accessChanged finds this socket: access may have changed since it was checked above
		if (disconnectWithoutAccess(networkId, out)) {
			return;
		}
		if (!joined.isAccepted()) {
			session.close(new CloseStatus(TRY_AGAIN_LATER, joined.code()));
			return;
		}
		sendBeliefs(networkId, out);
	}

	/** The text of a network's state at a version, for as long as somebody still needs it. */
	private record StateText(long version, WeakReference<String> text) {
	}

	/**
	 * The {@code state} message. Everybody who opens the network at the same version shares one text, since a slow client keeps
	 * it for minutes (#3809). It runs on the network's executor, so nobody else makes the same one meanwhile.
	 */
	private String stateText(String networkId, long version, Supplier<JSONObject> state) {
		StateText last = states.get(networkId);
		String ret = last == null || last.version() != version ? null : last.text().get();
		if (ret == null) {
			ret = state.get().put("type", "state").toString();
			states.put(networkId, new StateText(version, new WeakReference<>(ret)));
		}
		return ret;
	}

	/**
	 * The ops that a client which comes back hasn't seen. Null if they are so long that they would take half of what may wait
	 * for a client: it gets the whole network then. A slow client would otherwise be disconnected, ask for the same ops
	 * again, and never get further (#3809).
	 */
	private List<String> missed(String networkId, long from, long version) {
		List<String> ret = new ArrayList<>();
		long length = 0;
		for (OpRecord record : service.opsAfter(networkId, from)) {
			if (record.version() > version) {
				break;
			}
			String text = opMessage(record).toString();
			length += text.length();
			if (length > bufferSizeLimit / 2) {
				return null;
			}
			ret.add(text);
		}
		return ret;
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		free(session);
		Outbox out = (Outbox) session.getAttributes().get(OUT);
		Object networkId = session.getAttributes().get(NETWORK);
		signedIn.remove(session);
		if (out != null) {
			out.dispose();
		}
		if (out != null && networkId != null) {
			leave((String) networkId, out);
		}
	}

	/**
	 * The place of a socket that opens. A page that lost its connection without a goodbye comes back while the server still
	 * counts the old one, and a class whose Wi-Fi failed would find no room because of itself. So a page names itself with a
	 * random id, and a new connection of the same page, the same person and the same network takes over the place of the old
	 * one, which is closed (#3809). Whoever knew the id of somebody without an account could end that page's connection; the
	 * page comes back by itself.
	 */
	private OpenEditors.Answer placeFor(WebSocketSession session, String pageId, String networkId, String person, String client) {
		if (pageId == null || networkId == null || !PAGE_ID.matcher(pageId).matches()) {
			OpenEditors.Answer answer = openEditors.open(person, client);
			keepPlace(session, answer);
			return answer;
		}
		Page page = new Page(pageId, person, networkId);
		OpenEditors.Answer[] answer = new OpenEditors.Answer[1];
		WebSocketSession[] old = new WebSocketSession[1];
		// in one step for each page, so that two connections of one page never both keep a place
		pages.compute(page, (key, before) -> {
			if (before != null && before.getAttributes().get(PLACE) instanceof OpenEditors.Place place) {
				answer[0] = place.handOver(client);
			}
			if (answer[0] == null) {
				answer[0] = openEditors.open(person, client);
			}
			if (answer[0].place() == null) {
				return before;
			}
			keepPlace(session, answer[0]);
			session.getAttributes().put(OF_PAGE, page);
			old[0] = before;
			return session;
		});
		if (old[0] != null) {
			replaced(old[0]);
		}
		return answer[0];
	}

	private static void keepPlace(WebSocketSession session, OpenEditors.Answer answer) {
		if (answer.place() != null) {
			session.getAttributes().put(PLACE, answer.place());
		}
	}

	/** Ends a socket whose page has a newer one: nothing is taken from it or sent to it any more. */
	private void replaced(WebSocketSession old) {
		old.getAttributes().put(REPLACED, true);
		free(old);
		if (old.getAttributes().get(OUT) instanceof Outbox out) {
			out.dispose();
			if (old.getAttributes().get(NETWORK) instanceof String networkId) {
				leave(networkId, out);
			}
		}
		// closing waits for a client that isn't there
		Thread.ofVirtual().name("close-replaced").start(() -> close(old, CloseStatus.NORMAL.withReason("this page has a new connection")));
	}

	private void leave(String networkId, Outbox out) {
		rooms.computeIfPresent(networkId, (id, room) -> {
			room.remove(out);
			if (!room.isEmpty()) {
				return room;
			}
			states.remove(networkId);
			return null;
		});
	}

	/**
	 * The largest message a client may send, in characters: room for a batch or a node with a long description. A larger
	 * one closes the connection with code 1009.
	 */
	@Value("${unbbayes.web.ws-max-message-size:1048576}")
	private int maxMessageSize = 1 << 20;

	/** Long messages come in pieces, so that no connection has to keep room for the longest (#3592). */
	@Override
	public boolean supportsPartialMessages() {
		return true;
	}

	/**
	 * Puts the pieces of a message together. A session's messages come one at a time, so its pieces need no lock.
	 *
	 * @return the whole message, or null while more is to come or once it is too long
	 */
	private String whole(WebSocketSession session, TextMessage piece) {
		StringBuilder before = (StringBuilder) session.getAttributes().get(PIECES);
		if ((before == null ? 0 : before.length()) + piece.getPayload().length() > maxMessageSize) {
			session.getAttributes().remove(PIECES);
			close(session, CloseStatus.TOO_BIG_TO_PROCESS.withReason("a message may have " + maxMessageSize + " characters"));
			return null;
		}
		if (before == null && piece.isLast()) {
			return piece.getPayload();
		}
		if (before == null) {
			before = new StringBuilder();
			session.getAttributes().put(PIECES, before);
		}
		before.append(piece.getPayload());
		if (!piece.isLast()) {
			return null;
		}
		session.getAttributes().remove(PIECES);
		return before.toString();
	}

	@Override
	protected void handleTextMessage(WebSocketSession session, TextMessage message) {
		if (session.getAttributes().containsKey(REPLACED)) {
			return; // the page sends it again on its new connection
		}
		heard(session);
		String text = whole(session, message);
		if (text == null) {
			return;
		}
		Outbox out = (Outbox) session.getAttributes().get(OUT);
		if (out == null || SignedInSockets.ended(session)) {
			return;
		}
		JSONObject json;
		try {
			json = new JSONObject(text);
		} catch (JSONException e) {
			send(out, error("invalid_message", "the message is not a JSON object"));
			return;
		}
		if (PIECE.equals(json.optString("type"))) {
			out.confirmed(); // not an edit, so no limit on edits counts it
			return;
		}
		boolean question = LOGGED.equals(json.optString("type"));
		if (!question && !"op".equals(json.optString("type"))) {
			send(out, error("invalid_message", "unknown message type: " + json.optString("type", null)));
			return;
		}
		String networkId = (String) session.getAttributes().get(NETWORK);
		String author = (String) session.getAttributes().get(AUTHOR);
		// at most so many edits per second (#1263): answer busy, with when to retry
		EditRates.TooFast tooFast = rates.take(callerOf(session).kind(), (String) session.getAttributes().get(PERSON),
				(String) session.getAttributes().get(CLIENT));
		if (tooFast != null) {
			long wait = tooFast.waitMillis();
			String id = json.optString("clientOpId", null);
			send(out, new JSONObject().put("type", "busy").put("status", "busy").put("clientOpId",
					id == null ? JSONObject.NULL : id).put("retryAfterMs", wait).put("error", new JSONObject()
							.put("code", NetworkService.RATE_LIMITED)
							.put("message", "too many edits from " + tooFast.from() + " (the limit is " + tooFast.perSecond() + " a second)")
							.put("hint", "Send the op again in " + wait + " ms.")));
			return;
		}
		@SuppressWarnings("unchecked")
		Set<String> pending = (Set<String>) session.getAttributes().get(PENDING);
		String clientOpId = json.optString("clientOpId", null);
		if (question) {
			tellWhichAreLogged(session, networkId, clientOpId, json.optJSONArray("ids"), out);
			return;
		}
		if (json.has("args") && !json.isNull("args") && json.optJSONObject("args") == null) {
			send(out, new JSONObject().put("type", "rejected").put("status", "rejected").put("clientOpId",
					clientOpId == null ? JSONObject.NULL : clientOpId).put("error", new JSONObject()
							.put("code", NetworkService.INVALID_OP).put("message", "args must be a JSON object")
							.put("hint", JSONObject.NULL)));
			return;
		}
		Op op = new Op(author, clientOpId, json.optLong("baseVersion", 0), json.optString("action", null),
				json.optJSONObject("args"));
		if (!authorized(session, networkId, op, service.isReadOnly(op.action()) ? Need.READ : Authorizer.needOf(op.action(), op.args()),
				json.optString("ownerToken", null), out)) {
			return;
		}
		if (clientOpId != null) {
			pending.add(clientOpId);
		}
		service.submitFromEditor(networkId, op).whenComplete((result, failure) -> {
			if (clientOpId != null) {
				pending.remove(clientOpId);
			}
			answer(out, result);
		});
	}

	private static void answer(Outbox out, OpResult result) {
		if (result != null) {
			send(out, result.toJSON().put("type", result.status().name().toLowerCase()));
		}
	}

	/**
	 * Answers which of these edits the network has (#3809). The browser kept them when its page was left before their answer
	 * came. Whoever may look at the network may ask: the answer says nothing about an edit but that its id is known.
	 */
	private void tellWhichAreLogged(WebSocketSession session, String networkId, String clientOpId, JSONArray ids, Outbox out) {
		if (clientOpId == null || ids == null) {
			send(out, error("invalid_message", "a question needs its clientOpId and the ids it asks for"));
			return;
		}
		if (!authorized(session, networkId, new Op(null, clientOpId, 0, LOGGED, null), Need.READ, null, out)) {
			return;
		}
		List<String> asked = IntStream.range(0, ids.length()).mapToObj(ids::opt).filter(String.class::isInstance)
				.map(String.class::cast).toList();
		service.whichAreLogged(networkId, clientOpId, asked).thenAccept(result -> answer(out, result));
	}

	/**
	 * Whether the caller may still run this op: what they may do can change while they are connected (#1349). Someone who
	 * may no longer read the network is disconnected; someone who only may not do this gets a rejection. With sign-in on,
	 * nobody may replace a network with a new one, its owner included.
	 */
	private boolean authorized(WebSocketSession session, String networkId, Op op, Need need, String token, Outbox out) {
		Caller caller = callerOf(session);
		try {
			authorizer.require(caller, networkId, need, token);
			String making = authorizer.enabled() ? NetworkService.actionIn(NetworkService.NOT_ON_A_NETWORK, op) : null;
			if (making != null) {
				throw new LimitExceededException(NetworkService.NOT_ALLOWED, making + " is not an action on a network",
						"Create a network with POST /api/v1/networks.");
			}
			return true;
		} catch (LimitExceededException e) {
			String code = e.getCode();
			String message = e.getMessage();
			String hint = e.getHint();
			if (NetworkService.UNKNOWN_NETWORK.equals(code)) {
				if (!authorizer.may(caller, networkId, Need.LOOK, null)) {
					close(session, noAccess(caller));
					return false;
				}
				code = NetworkService.FORBIDDEN_ROLE;
				message = "you can look at this copy, not change it";
				hint = null;
			}
			send(out, new JSONObject().put("type", "rejected").put("status", "rejected").put("clientOpId",
					op.clientOpId() == null ? JSONObject.NULL : op.clientOpId()).put("error", new JSONObject()
							.put("code", code).put("message", message).put("hint", hint == null ? JSONObject.NULL : hint)));
			return false;
		}
	}

	private CloseStatus noAccess(Caller caller) {
		if (!authorizer.enabled()) {
			// nobody can sign in, so a network made while sign-in was on (#2968) is as good as missing
			return new CloseStatus(UNKNOWN_NETWORK, "no such network");
		}
		return caller.kind() == Caller.Kind.USER || caller.kind() == Caller.Kind.LINK ? new CloseStatus(NO_ACCESS, "no access to this network")
				: new CloseStatus(SIGN_IN, "sign in to open this network");
	}

	private static void close(WebSocketSession session, CloseStatus status) {
		try {
			session.close(status);
		} catch (IOException | RuntimeException e) {
			// already closing: nothing more to tell it
		}
	}

	private static Caller callerOf(WebSocketSession session) {
		return Authorizer.callerOf(session.getAttributes().get(CallerFilter.ATTRIBUTE));
	}

	// ------------------------------------------------------------------------------------
	// broadcast and beliefs

	/** Called on the network's executor after each accepted op, in version order. */
	private void accepted(OpRecord record) {
		Set<Outbox> room = rooms.get(record.networkId());
		if (room == null || room.isEmpty()) {
			return;
		}
		String message = opMessage(record).toString(); // one text for all, however many are too slow to take it at once
		String unnamed = null;
		for (Outbox out : room) {
			if (isSender(out, record)) {
				continue;
			}
			if (out.session().getAttributes().containsKey(LOOKING)) {
				// the author names the student's account or browser
				unnamed = unnamed != null ? unnamed : opMessage(record).put("author", STUDENT).toString();
				out.send(unnamed);
			} else {
				out.send(message);
			}
		}
		scheduleBeliefs(record.networkId());
	}

	/** True if {@code out} sent this op and is waiting for its answer, which tells it instead. */
	private static boolean isSender(Outbox out, OpRecord record) {
		Map<String, Object> attributes = out.session().getAttributes();
		@SuppressWarnings("unchecked")
		Set<String> pending = (Set<String>) attributes.get(PENDING);
		return record.author().equals(attributes.get(AUTHOR)) && pending != null
				&& pending.contains(record.clientOpId());
	}

	private void scheduleBeliefs(String networkId) {
		AtomicBoolean pending = beliefsPending.computeIfAbsent(networkId, id -> new AtomicBoolean());
		if (pending.compareAndSet(false, true)) {
			scheduler.schedule(() -> {
				pending.set(false);
				sendBeliefs(networkId, null);
			}, debounceMillis, TimeUnit.MILLISECONDS);
		}
	}

	/** Queries every chance node on the network's executor and sends the beliefs to {@code only}, or to all. */
	private void sendBeliefs(String networkId, Outbox only) {
		service.submit(networkId, new Op(null, null, 0, "query", null)).thenAccept(result -> {
			if (result.status() == OpResult.Status.BUSY) {
				scheduleBeliefs(networkId); // try again once the queue drains
				return;
			}
			JSONObject message = new JSONObject().put("type", "beliefs").put("networkId", networkId)
					.put("version", result.version());
			if (result.isAccepted()) {
				JSONObject data = result.result().getJSONObject("data");
				message.put("posteriors", data.get("posteriors"));
				message.put("probabilityOfEvidence", data.opt("probabilityOfEvidence"));
				message.put("evidence", data.opt("evidence"));
				message.put("defaultTables", data.opt("defaultTables"));
			} else {
				message.put("error", result.error());
			}
			String text = message.toString(); // one text for all, as in accepted
			if (only != null) {
				only.send(text, Outbox.Kind.BELIEFS);
			} else {
				Set<Outbox> room = rooms.get(networkId);
				if (room != null) {
					room.forEach(out -> out.send(text, Outbox.Kind.BELIEFS));
				}
			}
		});
	}

	// ------------------------------------------------------------------------------------
	// helpers

	/** The client a connection belongs to, for the limits (#1263). */
	private String clientOf(WebSocketSession session) {
		java.net.InetSocketAddress remote = session.getRemoteAddress();
		return ClientAddress.of(remote == null || remote.getAddress() == null ? null : remote.getAddress().getHostAddress(),
				session.getHandshakeHeaders().getFirst("X-Forwarded-For"), limits.trustProxy());
	}

	private static JSONObject opMessage(OpRecord record) {
		return new JSONObject().put("type", "op").put("networkId", record.networkId()).put("version", record.version())
				.put("author", record.author()).put("clientOpId", record.clientOpId()).put("action", record.action())
				.put("args", record.args() == null ? JSONObject.NULL : new JSONObject(record.args()));
	}

	private static JSONObject error(String code, String message) {
		return new JSONObject().put("type", "error").put("code", code).put("message", message);
	}

	private static String lastSegment(String path) {
		if (path == null) {
			return null;
		}
		int slash = path.lastIndexOf('/');
		String ret = slash < 0 ? path : path.substring(slash + 1);
		return ret.isEmpty() ? null : ret;
	}

	/** Queues a message for a client; never blocks the calling thread. */
	private static void send(Outbox out, JSONObject message) {
		out.send(message.toString());
	}
}
