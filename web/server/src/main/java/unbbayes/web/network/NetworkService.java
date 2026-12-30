package unbbayes.web.network;

import java.io.File;
import java.io.IOException;
import java.util.zip.GZIPOutputStream;
import java.util.zip.GZIPInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.convert.ConversionException;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;
import unbbayes.actions.Action;
import unbbayes.actions.ActionException;
import unbbayes.actions.ActionRegistry;
import unbbayes.web.WebActions;
import unbbayes.web.auth.AuthMode;
import unbbayes.actions.ActionResult;
import unbbayes.actions.FileAccess;
import unbbayes.actions.NetworkSession;
import unbbayes.actions.SessionUndoManager;
import unbbayes.io.LoadWarning;
import unbbayes.web.limits.AccountLimits;
import unbbayes.web.limits.ClientAddress;
import unbbayes.web.limits.RateLimiter;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.web.CoreSetup;
import unbbayes.web.limits.Limits;

/**
 * Runs ops on networks (design: docs/design/web-platform.md, D7 and D8; issue #745).
 * <p>
 * Each open network has one single-thread executor with a bounded queue, so the ops of one
 * network run one at a time and in order, while different networks run in parallel (the
 * static buffers are off, see {@link CoreSetup}). An op runs through the core's action layer:
 * <ul>
 * <li>an edit that succeeds is appended to the {@link OpLog} as the next version, and is
 * acknowledged only after the append returns;</li>
 * <li>an edit that fails changes nothing (the action layer guarantees it) and is not
 * logged;</li>
 * <li>a read-only action (query, describe_network, ...) is not logged and keeps the version;</li>
 * <li>an edit resent with the same author and client op id returns its first answer;</li>
 * <li>a full queue answers {@link OpResult.Status#BUSY busy}.</li>
 * </ul>
 * A network that is not open is loaded on its first op: its latest {@link Snapshot}, if any,
 * then the ops logged after it (issue #746). Every {@code snapshotEvery} versions the service
 * takes a new snapshot, after the op is committed; a snapshot that cannot be taken or loaded only
 * costs time, since the whole log is always kept.
 * REST, WebSocket and MCP (issue #715, slices 4, 5 and 7) all call this class.
 */
@Service
public class NetworkService {

	/** The author of ops sent without one: there are no logins yet. */
	public static final String ANONYMOUS = "anonymous";

	/** The network's queue is full. */
	public static final String BUSY = "busy";
	/** No network has this id. */
	public static final String UNKNOWN_NETWORK = "unknown_network";
	/** The op is malformed: no action, no client op id, or a base version that is not valid. */
	public static final String INVALID_OP = "invalid_op";
	/** The action exists but the service does not run it. */
	public static final String NOT_ALLOWED = "not_allowed";
	/** The op ran but could not be written to the log, so it was taken back. */
	public static final String NOT_COMMITTED = "not_committed";
	/** The network's log could not be replayed. */
	public static final String LOAD_FAILED = "load_failed";
	/** The network is closing, or the service is shutting down. */
	public static final String CLOSED = "closed";
	/** The server already has as many networks as it keeps (#1263). */
	public static final String NETWORK_LIMIT = "network_limit";
	/** A client sent more than the rate limit allows (#1263). */
	public static final String RATE_LIMITED = "rate_limited";
	/** An edit's expected version (REST {@code If-Match}) is no longer the network's (#1465). */
	public static final String STALE_VERSION = "stale_version";
	/**
	 * A REST edit's Idempotency-Key was already used for a different action or arguments on this network
	 * (#1465): refused, so a reused key never silently drops the second edit.
	 */
	public static final String IDEMPOTENCY_KEY_REUSED = "idempotency_key_reused";
	/** Deleting networks is turned off on this server ({@code unbbayes.web.allow-delete=false}, #1261). */
	public static final String DELETES_DISABLED = "deletes_disabled";
	/** The network was deleted; its owner can still restore it (#1283). */
	public static final String DELETED_NETWORK = "deleted_network";
	/** Something only a signed-in caller may do (login ADR §4); signing in lifts it, so no credential was wrong (#1349). */
	public static final String LOGIN_REQUIRED = "login_required";
	/** The caller may see this network, but does not have the role this needs (login ADR §5, #1349). */
	public static final String FORBIDDEN_ROLE = "forbidden_role";
	/** Delete or restore without the network's owner token (#1283). */
	public static final String NOT_OWNER = "not_owner";
	/** Delete of an example's copy that nobody edited (#1283). */
	public static final String EXAMPLE_COPY = "example_copy";
	/** Restore of a network that is not deleted (#1283). */
	public static final String NOT_DELETED = "not_deleted";
	/** A network's op log is as long as one may be (#1263). */
	public static final String OP_LIMIT = "op_limit";
	/** The op logs hold as much as the server may store (#1263). */
	public static final String STORAGE_LIMIT = "storage_limit";

	/**
	 * Actions refused as ops. Files on the server are not the client's: import and export
	 * come with REST (#715, slice 4). Undo and redo of the session take back the latest edit
	 * of anyone, while the design (D4) undoes the author's own latest op, with inverse
	 * actions (#613).
	 */
	public static final Set<String> REFUSED = Set.of("open_network", "save_network", "undo", "redo", NetworkService.IMPORT);

	/**
	 * Actions that make a network. On one that exists they would replace all of it, its name too, which is not an edit of
	 * it (#2957). REST never takes them as an action on a network; the WebSocket refuses them with sign-in on.
	 */
	public static final Set<String> NOT_ON_A_NETWORK = Set.of("new_network", "create_network");

	/**
	 * The op that {@link #importNetwork} logs as a network's first version: the file's name and its
	 * bytes in base64, so a replay reads the same file again (#747). Clients cannot send it.
	 */
	public static final String IMPORT = "import_network";

	/** How many rejected ops each network remembers for resends. */
	static final int REMEMBERED_REJECTIONS = 1000;

	/**
	 * Default for the most nodes a network may have here, {@code unbbayes.web.max-nodes}: above the
	 * action layer's own default (200, kept small for the assistant), so the desktop's larger
	 * networks open in the web too (#960).
	 */
	public static final int DEFAULT_MAX_NODES = 1000;

	private final OpLog oplog;
	/** In the args of a homework copy's import op: {@link Given#content}, compressed. */
	private static final String SNAPSHOT = "snapshot";

	private static final Logger log = LoggerFactory.getLogger(NetworkService.class);
	private final SnapshotStore snapshots;
	private final NetworkSnapshots codec;
	private final int snapshotEvery;
	/** The core's actions without the refused ones, so not even a batch can reach those (#749). */
	private final ActionRegistry actions = WebActions.registry();
	private final int queueCapacity;
	private final int maxNodes;
	private final FileAccess noFiles;
	private final List<Consumer<OpRecord>> listeners = new CopyOnWriteArrayList<>();
	private final List<Consumer<String>> deleteListeners = new CopyOnWriteArrayList<>();
	private final List<Consumer<String>> accessListeners = new CopyOnWriteArrayList<>();
	private final List<BiConsumer<String, Boolean>> editingListeners = new CopyOnWriteArrayList<>();
	private final ConcurrentHashMap<String, OpenNetwork> open = new ConcurrentHashMap<>();
	private volatile boolean shutDown;
	private final Limits limits;
	/** How long a client's action may fit soft evidence on several nodes (#3886). */
	private volatile Duration softEvidenceLimit = NetworkSession.DEFAULT_SOFT_EVIDENCE_LIMIT;
	/** How fast one account may create or import networks (#1263). */
	private final RateLimiter creations;
	/** The same for everybody without an account behind one address: a class at once, then the same rate (#3592). */
	private final RateLimiter addressCreations;
	/** The limits per guest and per account (#1348); only a server with sign-in on has any of them. */
	private volatile AccountLimits accounts;
	/** How fast one guest may create or import networks (#1348), besides the rate of their address. */
	private volatile RateLimiter guestCreations;
	/** Held while an owner's networks are counted and one is added, so two at once cannot both be the last one allowed. */
	private final Object[] ownerLocks = java.util.stream.Stream.generate(Object::new).limit(64).toArray();
	/** As {@link #ownerLocks}, held while a gallery model is copied (#1339): until the copy's first op is logged. */
	private final Object[] copyLocks = java.util.stream.Stream.generate(Object::new).limit(64).toArray();
	/** How fast one client may delete networks (#1261): the same rate as creating them. */
	private final RateLimiter deletions;
	/** How long a deleted network can be restored before the purge (#1283). */
	private volatile Duration retention = Duration.ofDays(7);
	/** SHA-256 of the operator's admin token (#1283); null when there is none. */
	private volatile String adminHash;
	private final SecureRandom random = new SecureRandom();
	/** The value of {@code unbbayes.web.allow-delete} that turns deleting on together with sign-in (#3434). */
	static final String WITH_SIGN_IN = "with-sign-in";

	/** Whether networks may be deleted at all (#1261); a public server with no sign-in turns it off. */
	private volatile boolean allowDelete = true;

	/** The clock for idle times, in milliseconds; tests replace it. */
	private volatile LongSupplier clock = System::currentTimeMillis;
	/** Unloads idle networks (#1263); a daemon thread, stopped at shutdown. */
	private final ScheduledExecutorService sweeper = Executors.newSingleThreadScheduledExecutor(runnable -> {
		Thread thread = new Thread(runnable, "network-sweeper");
		thread.setDaemon(true);
		return thread;
	});

	/** One open network. Its session, version and remembered rejections belong to its executor's thread. */
	private static final class OpenNetwork {
		final String id;
		final ThreadPoolExecutor executor;
		/** Null until loaded, and again after a failed commit, so the next op reloads from the log. */
		NetworkSession session;
		long version;
		/** Whether it was a guest's when it was loaded: then a guest's limits apply to it (#1348). */
		boolean guests;
		/** While only the owner may edit the network (#3888): the author their edits have. Null while everybody may as their role says. */
		String onlyAuthor;
		/** When the network was last used (service clock, ms): the order of unloading (#1263). */
		volatile long lastUsed;
		/**
		 * Ops submitted and not yet finished (#1263): exact, unlike {@code getActiveCount()}, so the
		 * sweep never unloads a network with work in hand, and never skips one that is really idle.
		 */
		final AtomicInteger inFlight = new AtomicInteger();
		/** Down once the network is closed and out of {@link NetworkService#open}: the next op opens it again (#3737). */
		final CountDownLatch closed = new CountDownLatch(1);
		final Map<String, OpResult> rejections = new LinkedHashMap<>(16, 0.75f, false) {
			private static final long serialVersionUID = 1L;

			@Override
			protected boolean removeEldestEntry(Map.Entry<String, OpResult> eldest) {
				return size() > REMEMBERED_REJECTIONS;
			}
		};

		OpenNetwork(String id, int queueCapacity, long now) {
			this.id = id;
			this.lastUsed = now; // else a new network would look like the one not used for the longest time
			this.executor = executor(id, queueCapacity);
		}
	}

	/**
	 * The executor of one network. Its thread is there from the start: with a thread that starts with the first op, an
	 * op queued while that one is refused by a {@code shutdown()} is never run, and nobody hears of it (#3737).
	 */
	static ThreadPoolExecutor executor(String id, int queueCapacity) {
		ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
				new ArrayBlockingQueue<>(queueCapacity), runnable -> {
					Thread thread = new Thread(runnable, "network-" + id);
					thread.setDaemon(true);
					return thread;
				}, new ThreadPoolExecutor.AbortPolicy());
		executor.prestartCoreThread();
		return executor;
	}

	/** Thrown on an executor's thread when a network cannot be loaded. */
	private static final class LoadException extends Exception {
		private static final long serialVersionUID = 1L;

		LoadException(String message) {
			super(message);
		}
	}

	/**
	 * A service that takes no snapshots: networks load from their whole log.
	 *
	 * @param log           where accepted ops go
	 * @param coreSetup     taken so the static buffers are off before any network runs
	 * @param queueCapacity how many ops may wait for each network before it answers busy
	 */
	public NetworkService(OpLog log, CoreSetup coreSetup, int queueCapacity) {
		this(log, new InMemorySnapshotStore(), coreSetup, queueCapacity, 0);
	}

	/**
	 * A service with the default node limit, {@link #DEFAULT_MAX_NODES}.
	 *
	 * @param log           where accepted ops go
	 * @param snapshots     where snapshots go
	 * @param coreSetup     taken so the static buffers are off before any network runs
	 * @param queueCapacity how many ops may wait for each network before it answers busy
	 * @param snapshotEvery take a snapshot when the version is a multiple of this; 0 for never
	 */
	public NetworkService(OpLog log, SnapshotStore snapshots, CoreSetup coreSetup, int queueCapacity,
			int snapshotEvery) {
		this(log, snapshots, coreSetup, queueCapacity, snapshotEvery, DEFAULT_MAX_NODES);
	}

	/**
	 * @param log           where accepted ops go
	 * @param snapshots     where snapshots go
	 * @param coreSetup     taken so the static buffers are off before any network runs
	 * @param queueCapacity how many ops may wait for each network before it answers busy
	 * @param snapshotEvery take a snapshot when the version is a multiple of this; 0 for never
	 * @param maxNodes      the most nodes a network may have (imported, built or opened)
	 */
	public NetworkService(OpLog log, SnapshotStore snapshots, CoreSetup coreSetup, int queueCapacity,
			int snapshotEvery, int maxNodes) {
		this(log, snapshots, coreSetup, queueCapacity, snapshotEvery, maxNodes, Limits.DEFAULTS);
	}

	/**
	 * @param log           where accepted ops go
	 * @param snapshots     where snapshots go
	 * @param coreSetup     taken so the static buffers are off before any network runs
	 * @param queueCapacity how many ops may wait for each network before it answers busy
	 * @param snapshotEvery take a snapshot when the version is a multiple of this; 0 for never
	 * @param maxNodes      the most nodes a network may have (imported, built or opened)
	 * @param limits        the safety limits (#1263)
	 */
	@Autowired
	public NetworkService(OpLog log, SnapshotStore snapshots, CoreSetup coreSetup,
			@Value("${unbbayes.web.queue-capacity:64}") int queueCapacity,
			@Value("${unbbayes.web.snapshot-every:100}") int snapshotEvery,
			@Value("${unbbayes.web.max-nodes:" + DEFAULT_MAX_NODES + "}") int maxNodes, Limits limits) {
		this.limits = limits;
		setAccountLimits(AccountLimits.DEFAULTS);
		// createPerMinute at once, then that many a minute, per client (#1263)
		this.creations = new RateLimiter(limits.createPerMinute() / 60.0, limits.createPerMinute());
		this.addressCreations = new RateLimiter(limits.createPerMinute() / 60.0, limits.addressCreateBurst());
		this.deletions = new RateLimiter(limits.createPerMinute() / 60.0, limits.createPerMinute());
		if (maxNodes < 1) {
			throw new IllegalArgumentException("maxNodes must be at least 1");
		}
		this.maxNodes = maxNodes;
		if (queueCapacity < 1) {
			throw new IllegalArgumentException("queueCapacity must be at least 1");
		}
		if (snapshotEvery < 0) {
			throw new IllegalArgumentException("snapshotEvery must be 0 (never) or more");
		}
		this.oplog = log;
		this.snapshots = snapshots;
		// its own full registry: snapshots go through open_network, which the service refuses as an op
		// and may leave out of its own registry (#749)
		this.codec = new NetworkSnapshots(ActionRegistry.standard());
		this.snapshotEvery = snapshotEvery;
		this.queueCapacity = queueCapacity;
		this.noFiles = emptyFolder();
		// unload idle networks, and the least recently used above the cap (#1263). Every minute, so nothing here may ask the
		// database, or it could never sleep while a tab is open (#3875); what does is in HourlyCleanUp
		sweeper.scheduleWithFixedDelay(() -> {
			try {
				sweep(clock.getAsLong());
			} catch (RuntimeException e) {
				this.log().warn("sweeping idle networks failed", e);
			}
		}, 1, 1, TimeUnit.MINUTES);
	}

	/** For tests: how long a client's action may fit soft evidence, see {@link NetworkSession#setSoftEvidenceLimit}. */
	void setSoftEvidenceLimit(Duration limit) {
		softEvidenceLimit = limit;
	}

	private Logger log() {
		return log;
	}

	/** Sets the limits per guest and per account ({@code unbbayes.web.limits.guest.*} and {@code .user.*}, #1348). */
	@Autowired
	public final void setAccountLimits(AccountLimits accounts) {
		this.accounts = accounts;
		int perMinute = accounts.guest().createPerMinute();
		this.guestCreations = new RateLimiter(perMinute / 60.0, perMinute);
	}

	/** The most nodes a network may have here, a guest's aside. */
	public int maxNodes() {
		return maxNodes;
	}

	/** The most table cells a compile may need here, a guest's aside. */
	public long maxCompileCells() {
		return limits.compileCells();
	}

	/**
	 * A file access that allows only an empty, read-only folder: a second fence behind
	 * {@link #REFUSED}, should a file action slip through.
	 */
	private static FileAccess emptyFolder() {
		try {
			File folder = Files.createTempDirectory("unbbayes-web-nofiles-").toFile();
			folder.setWritable(false, false);
			folder.deleteOnExit();
			return FileAccess.within(List.of(folder));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	// ------------------------------------------------------------------------------------
	// API

	/** Creates an empty network at version 0 and returns its id. Its first op is usually {@code new_network}. */
	public String create() {
		return create(null);
	}

	/**
	 * Creates an empty network for {@code client}, within its creation rate (#1263). Every way in
	 * that creates networks for someone outside (REST, MCP) passes the client here, so the limit
	 * holds whatever the URL looked like.
	 *
	 * @param client the client's address ({@link #clientOf}); null for the server's own use, which
	 *               is not rate-limited
	 * @throws LimitExceededException with {@link #RATE_LIMITED}, {@link #NETWORK_LIMIT} or {@link #STORAGE_LIMIT}
	 */
	public String create(String client) {
		return create(client, Ownership.LEGACY);
	}

	/**
	 * As {@link #create(String)}, for this owner (#1349), within what a guest or an account may have (#1348).
	 *
	 * @throws LimitExceededException also with {@link #LOGIN_REQUIRED} for a guest who has as many as they may
	 */
	public String create(String client, Ownership ownership) {
		checkOwned(ownership); // before the rate: waiting would not help
		checkCreationRate(client, ownership);
		return createChecked(ownership);
	}

	/** Who a request's client is for the limits: see {@link ClientAddress}. */
	public String clientOf(String remoteAddress, String forwardedFor) {
		return ClientAddress.of(remoteAddress, forwardedFor, limits.trustProxy());
	}

	/**
	 * Refuses a creation that comes too fast (#1263): from one address, or for an account from that account, so that a
	 * classroom behind one address does not share its rate. A guest has a rate of their own and their address's (#1348),
	 * since a new cookie is a new guest.
	 */
	private void checkCreationRate(String client, Ownership ownership) {
		if (client == null) {
			return;
		}
		if (ownership.ownerUser() != null) {
			checkRate(creations, "user:" + ownership.ownerUser(), limits.createPerMinute(), "with this account");
			return;
		}
		if (ownership.ownerGuest() != null) {
			checkRate(guestCreations, ownership.ownerGuest(), accounts.guest().createPerMinute(), "from this browser");
		}
		checkRate(addressCreations, client, limits.createPerMinute(), "from this address");
	}

	private static void checkRate(RateLimiter limiter, String key, int perMinute, String where) {
		long wait = limiter.tryAcquire(key);
		if (wait > 0) {
			long seconds = (wait + 999) / 1000;
			throw new LimitExceededException(RATE_LIMITED, "too many networks created or imported " + where
					+ " (the limit is " + perMinute + " a minute)", "Try again in " + seconds + " s.", wait);
		}
	}

	private String createChecked(Ownership ownership) {
		return createChecked(ownership, true);
	}

	/** @param counted false for a network that doesn't count towards what its owner may keep */
	private String createChecked(Ownership ownership, boolean counted) {
		synchronized (lockOf(ownership)) {
			if (counted) {
				checkOwned(ownership);
			}
			checkRoomForNetwork();
			String id = UUID.randomUUID().toString();
			oplog.create(id, ownership);
			return id;
		}
	}

	/** The lock for an owner's number of networks. It holds within this server, and there is one (login ADR §2). */
	private Object lockOf(Ownership ownership) {
		return ownership.needsToken() ? new Object() : ownerLocks[Math.floorMod(ownership.hashCode(), ownerLocks.length)];
	}

	/** Refuses another network to a guest or an account who has as many as they may (#1348). */
	private void checkOwned(Ownership ownership) {
		if (ownership.needsToken()) {
			return;
		}
		int most = ownership.ownerUser() != null ? accounts.userNetworks() : accounts.guest().networks();
		if (oplog.countOwned(ownership) < most) {
			return;
		}
		if (ownership.ownerUser() != null) {
			throw new LimitExceededException(NETWORK_LIMIT, "you already have " + most + " networks, the most an account keeps",
					"Delete one first.");
		}
		throw LimitExceededException.forGuest(GuestLimit.NETWORKS, "a guest can keep " + most + " networks at a time",
				isDeleteAllowed() ? "Sign in to keep more, or delete one first." : "Sign in to keep more.");
	}

	/**
	 * Refuses a new network when the server has as many as it keeps, or stores as much as it may
	 * (#1263).
	 *
	 * @throws LimitExceededException with {@link #NETWORK_LIMIT} or {@link #STORAGE_LIMIT}
	 */
	private void checkRoomForNetwork() {
		long count = oplog.count();
		if (count >= limits.networks()) {
			throw new LimitExceededException(NETWORK_LIMIT,
					"this server already has " + count + " networks, the most it keeps",
					allowDelete ? "Delete some networks."
							: "Deleting is turned off here, so ask whoever runs this server to raise unbbayes.web.limits.networks.");
		}
		checkStorage();
	}

	/** @throws LimitExceededException with {@link #STORAGE_LIMIT} when the op logs hold as much as allowed */
	private void checkStorage() {
		long stored = oplog.storedBytes();
		if (stored >= limits.storageBytes()) {
			throw new LimitExceededException(STORAGE_LIMIT, "this server already stores " + stored
					+ " bytes of edits, the most it keeps", "Delete some networks.");
		}
	}

	/**
	 * Runs an op on a network's executor. The future always completes normally: failures come
	 * back as a rejected or busy {@link OpResult}.
	 */
	public CompletableFuture<OpResult> submit(String networkId, Op op) {
		String clientOpId = op == null ? null : op.clientOpId();
		return onExecutor(networkId, clientOpId, net -> apply(net, op));
	}

	/**
	 * As {@link #submit}, for an edit from the editor (#3809): one that is logged already under another author is not made
	 * again. A browser keeps the edits that had no answer when its page was left, and makes them again later, perhaps after
	 * somebody signed in. The first copy can still be on its way then, so it can also arrive after the second.
	 * <p>
	 * Everybody who has the network open sees the ids of its edits, so the id alone does not prove that it is the same edit:
	 * the action and the arguments must be the same too. The log keeps the first author.
	 */
	public CompletableFuture<OpResult> submitFromEditor(String networkId, Op op) {
		String clientOpId = op == null ? null : op.clientOpId();
		return onExecutor(networkId, clientOpId, net -> {
			if (clientOpId != null && !clientOpId.isBlank() && !isReadOnly(op.action()) && logged(net, op).isEmpty()) {
				Optional<OpRecord> others = oplog.findByIds(net.id, List.of(clientOpId)).stream()
						.filter(record -> sameCall(record, op)).findFirst();
				if (others.isPresent()) {
					return firstResult(net, others.get());
				}
			}
			return apply(net, op);
		});
	}

	/**
	 * Which of these edits are logged, by their ids and whoever made them (#3809). It is asked on the network's executor, so
	 * every edit that arrived before the question counts. The ids are enough here: each is 128 random bits, and only somebody
	 * who saw the logged edit can know it.
	 *
	 * @return accepted, with the ids that are logged as {@code data.logged}
	 */
	public CompletableFuture<OpResult> whichAreLogged(String networkId, String clientOpId, Collection<String> ids) {
		return onExecutor(networkId, clientOpId, net -> {
			JSONArray logged = new JSONArray(oplog.findByIds(net.id, ids).stream().map(OpRecord::clientOpId).distinct().toList());
			return OpResult.accepted(net.id, net.version, clientOpId, false,
					new JSONObject().put("ok", true).put("data", new JSONObject().put("logged", logged)));
		});
	}

	/** The answer that a logged edit got when it was made, for a resend. */
	private static OpResult firstResult(OpenNetwork net, OpRecord record) {
		return OpResult.accepted(net.id, record.version(), record.clientOpId(), true, new JSONObject(record.result()))
				.asDuplicate();
	}

	/**
	 * Runs an edit only if the network is still at {@code expectedVersion} (REST v1's {@code If-Match},
	 * #1465), checked on the network's executor so no other edit can slip in between. A replay of an
	 * edit already logged under the same author and clientOpId returns its first result, whatever the
	 * version now, so a retry after a lost answer never fails as stale.
	 *
	 * @param expectedVersion the version the caller saw; negative for no check ({@code If-Match: *})
	 */
	public CompletableFuture<OpResult> submitIfVersion(String networkId, Op op, long expectedVersion) {
		String clientOpId = op == null ? null : op.clientOpId();
		return onExecutor(networkId, clientOpId, net -> {
			Optional<OpRecord> logged = op == null ? Optional.empty() : logged(net, op);
			if (logged.isPresent() && !sameCall(logged.get(), op)) {
				return OpResult.rejected(net.id, net.version, clientOpId, IDEMPOTENCY_KEY_REUSED,
						"this Idempotency-Key was used for " + logged.get().action() + " with other arguments (version "
								+ logged.get().version() + ")",
						"Send a new UUID for a new edit; reuse a key only to retry the very same call.");
			}
			if (expectedVersion >= 0 && net.version != expectedVersion && logged.isEmpty()) {
				return OpResult.rejected(net.id, net.version, clientOpId, STALE_VERSION,
						"the network is at version " + net.version + ", not " + expectedVersion,
						"Read it again (its ETag is its version) and retry, or send the edit without If-Match.");
			}
			return apply(net, op);
		});
	}

	/** The logged op with this op's author and clientOpId, if there is one. */
	private Optional<OpRecord> logged(OpenNetwork net, Op op) {
		String author = op.author() == null || op.author().isBlank() ? ANONYMOUS : op.author();
		return op.clientOpId() == null || op.clientOpId().isBlank() ? Optional.empty()
				: oplog.find(net.id, author, op.clientOpId());
	}

	/** Whether a logged op is the same call as this one: the same action and the same arguments. */
	static boolean sameCall(OpRecord record, Op op) {
		if (!Objects.equals(record.action(), op.action())) {
			return false;
		}
		JSONObject recorded = record.args() == null ? new JSONObject() : new JSONObject(record.args());
		return recorded.similar(op.args() == null ? new JSONObject() : op.args());
	}

	/**
	 * Runs a read-only action on the network as it was at {@code version}, by replaying its log
	 * up to that version on a scratch session. The open network is not touched.
	 */
	public CompletableFuture<OpResult> readAt(String networkId, long version, String action, JSONObject args) {
		return onExecutor(networkId, null, net -> {
			Action found = actions.get(action);
			if (found == null || !found.isReadOnly()) {
				return OpResult.rejected(net.id, net.version, null, INVALID_OP,
						"readAt runs only read-only actions, and " + action + " is not one", null);
			}
			if (version < 0 || version > net.version) {
				return OpResult.rejected(net.id, net.version, null, INVALID_OP,
						"version " + version + " is not between 0 and " + net.version, null);
			}
			Ran ran = run(net, replay(net.id, version), action, args);
			return ran.result().isOk() ? OpResult.accepted(net.id, version, null, false, ran.result().toJSON())
					: ran.rejected(net.id, version, null);
		});
	}

	/**
	 * Imports a network from a file's bytes as a new network (#747): reads it first, so a file that
	 * cannot be read creates nothing, then logs it as version 1 ({@link #IMPORT}). The accepted
	 * result's data is describe_network's, plus the reader's {@code warnings}.
	 *
	 * @param author   who imports it; anonymous when null
	 * @param fileName the client's file name: .net (Hugin), .net.gz, .dne (Netica) or .xml (XMLBIF)
	 * @param content  the file's bytes
	 */
	public CompletableFuture<OpResult> importNetwork(String author, String fileName, byte[] content) {
		return importNetwork(author, fileName, content, null);
	}

	/**
	 * As {@link #importNetwork(String, String, byte[])}, within {@code client}'s creation rate (#1263).
	 *
	 * @param client the client's address; null for the server's own use
	 * @throws LimitExceededException with {@link #RATE_LIMITED}, {@link #NETWORK_LIMIT} or {@link #STORAGE_LIMIT}
	 */
	public CompletableFuture<OpResult> importNetwork(String author, String fileName, byte[] content, String client) {
		return importNetwork(author, fileName, content, client, null);
	}

	/** What an example's id may look like: the start page's ids, such as {@code asia}. */
	static final java.util.regex.Pattern EXAMPLE_ID = java.util.regex.Pattern.compile("[a-z0-9][a-z0-9-]{0,39}");

	/**
	 * As {@link #importNetwork(String, String, byte[], String)}, for one of the start page's
	 * examples (#1260): the copy is recorded with the example's id in its import op
	 * ({@code args.example}), which marks it as an example's copy (an unedited one cannot be deleted, #1283).
	 *
	 * <p>Every import makes a network of its own. Until #1879 an import naming an example reused
	 * the newest unedited copy of it for everyone, so strangers opening Chest clinic shared one network:
	 * their evidence and edits showed in each other's editors. The start page now reopens the
	 * visitor's own copy, which only that browser knows.
	 *
	 * @param example the example's id, matching {@link #EXAMPLE_ID} (a malformed one is rejected
	 *                with invalid_arguments); null for an ordinary import
	 */
	public CompletableFuture<OpResult> importNetwork(String author, String fileName, byte[] content, String client,
			String example) {
		return importNetwork(author, fileName, content, client, example, Ownership.LEGACY);
	}

	/** As {@link #importNetwork(String, String, byte[], String, String)}, for this owner (#1349). */
	public CompletableFuture<OpResult> importNetwork(String author, String fileName, byte[] content, String client,
			String example, Ownership ownership) {
		return importNetwork(author, fileName, content, client, example, ownership, null);
	}

	/**
	 * What a copy of a gallery model adds to its file (#1339): the version it is, the model's name, and its starting
	 * findings, each {@code {"node": ..., "finding": ...}}. All of it is in the one op that makes the copy.
	 */
	public record FromGallery(String ref, String name, JSONArray evidence) {
	}

	private CompletableFuture<OpResult> importNetwork(String author, String fileName, byte[] content, String client,
			String example, Ownership ownership, FromGallery model) {
		if (example != null) {
			if (!EXAMPLE_ID.matcher(example).matches()) {
				return CompletableFuture.completedFuture(OpResult.rejected(null, -1, null,
						ActionException.INVALID_ARGUMENTS, "example must be a short id such as asia", null));
			}
		}
		AccountLimits.Guest guest = ownership.ownerGuest() == null ? null : accounts.guest();
		if (guest != null && content.length > guest.importBytes()) {
			throw LimitExceededException.forGuest(GuestLimit.IMPORT, "the file has " + content.length
					+ " bytes; a guest can import up to " + guest.importBytes(), "Sign in to import larger files.");
		}
		checkOwned(ownership);
		checkCreationRate(client, ownership);
		NetworkFiles.Loaded loaded;
		try {
			loaded = NetworkFiles.read(fileName, content, maxNodes);
		} catch (ActionException e) {
			return CompletableFuture.completedFuture(
					OpResult.rejected(null, -1, null, e.getCode(), e.getMessage(), e.getHint()));
		}
		if (guest != null && loaded.network().getNodeCount() > guest.nodes()) {
			throw tooManyNodes(guest);
		}
		if (model != null && !model.evidence().isEmpty()) {
			loaded = new NetworkFiles.Loaded(loaded.network(), loaded.warnings(), model.evidence());
		}
		NetworkFiles.Loaded read = loaded;
		String id = createChecked(ownership);
		String by = author == null || author.isBlank() ? ANONYMOUS : author;
		String clientOpId = "import-" + id;
		JSONObject args = new JSONObject().put("fileName", fileName).put("content",
				Base64.getEncoder().encodeToString(content));
		if (example != null) {
			args.put("example", example);
		}
		if (model != null) {
			args.put("name", model.name()).put("gallery", model.ref());
			oplog.setFromGallery(id, model.ref());
		}
		return onExecutor(id, clientOpId, net -> {
			if (net.version != 0) {
				return OpResult.rejected(net.id, net.version, clientOpId, INVALID_OP,
						"network " + net.id + " is not empty", null);
			}
			NetworkSession session = newSession(read.network());
			if (model != null) {
				actions.run(session, "rename_network", new JSONObject().put("name", model.name()));
			}
			net.guests = guest != null;
			if (enterFileEvidence(net, session, read)) {
				args.put("evidence", read.evidence());
			}
			ActionResult described = actions.run(session, "describe_network", new JSONObject());
			if (!described.isOk()) {
				return OpResult.rejected(net.id, net.version, clientOpId, described);
			}
			JSONObject result = described.toJSON().put("action", IMPORT);
			result.getJSONObject("data").put("warnings", read.warnings());
			result.put("summary", "Imported " + (model == null ? fileName : model.name()) + ": " + read.network().getNodeCount() + " nodes and "
					+ read.network().getEdges().size() + " arcs.");
			OpRecord record = new OpRecord(net.id, 1, by, clientOpId, 0, IMPORT, args.toString(), result.toString(),
					Instant.now());
			try {
				oplog.append(record);
			} catch (RuntimeException e) {
				log.warn("network {}: the import could not be logged", net.id, e);
				return OpResult.rejected(net.id, net.version, clientOpId, NOT_COMMITTED,
						"the import could not be saved", "Import the file again.");
			}
			net.session = session;
			net.version = 1;
			return OpResult.accepted(net.id, 1, clientOpId, true, result);
		});
	}

	/**
	 * A copy of a gallery model, or the caller's untouched one (#1339).
	 *
	 * @param result accepted when the copy is there; its data is describe_network's only when it was made now
	 * @param made   false if the caller already had an untouched copy of this version
	 */
	public record Copied(OpResult result, boolean made) {
	}

	/**
	 * Copies a gallery model for this owner (#1339). A guest or an account who has an untouched copy of the same version
	 * gets that one back, and a guest's days start again. Else the limits are checked and the copy is made with one op. One
	 * owner's requests run one at a time, so clicking twice makes one copy. Without an owner (sign-in off) nothing is
	 * reused: the server doesn't know whose copy is whose.
	 *
	 * @param reuse false to make another copy although the caller has an untouched one
	 * @throws LimitExceededException as {@link #importNetwork(String, String, byte[], String, String, Ownership)}
	 */
	public Copied copy(String author, String fileName, byte[] content, FromGallery model, String client, Ownership ownership,
			boolean reuse) {
		Object lock = ownership.needsToken() ? new Object()
				: copyLocks[Math.floorMod(ownership.hashCode(), copyLocks.length)];
		synchronized (lock) {
			if (reuse) {
				Optional<OpLog.Copy> had = oplog.copies(ownership).stream()
						.filter(copy -> copy.from().equals(model.ref()) && copy.untouched()).findFirst();
				if (had.isPresent()) {
					String id = had.get().networkId();
					oplog.keep(id, Instant.ofEpochMilli(clock.getAsLong()));
					return new Copied(OpResult.accepted(id, 1, null, false, new JSONObject()), false);
				}
			}
			OpResult result = importNetwork(author, fileName, content, client, null, ownership, model).join();
			// a copy that could not be saved must not stay: empty, it would count against a guest and never be found again
			if (!result.isAccepted() && result.networkId() != null) {
				close(result.networkId());
				oplog.delete(result.networkId());
			}
			return new Copied(result, true);
		}
	}

	/**
	 * A new network of this owner's, made of what a homework keeps (#3892): a student's copy. A guest's copy doesn't count
	 * towards the networks a guest may keep. Its one op holds what was kept of the network, compressed, which also says
	 * where the numbers of its tables came from.
	 *
	 * @param author who the op is by
	 * @throws LimitExceededException if it is too soon, or there is no room
	 */
	public OpResult copyGiven(String author, Given given, String client, Ownership ownership) {
		checkCreationRate(client, ownership);
		NetworkSession session;
		try {
			session = openGiven(given.content());
		} catch (NetworkSnapshots.SnapshotException e) {
			log.warn("a homework's network can't be read: {}", e.getMessage());
			return OpResult.rejected(null, -1, null, ActionException.UNSUPPORTED_FORMAT,
					"the network of this homework can't be opened", null);
		}
		String id = createChecked(ownership, ownership.ownerGuest() == null);
		if (given.fromGallery() != null) {
			oplog.setFromGallery(id, given.fromGallery()); // the copy keeps the model's source and licence (design §2)
		}
		String clientOpId = "import-" + id;
		// kept once and compressed: a large network as text takes megabytes, and each student's copy holds it
		JSONObject args = new JSONObject().put("name", given.name())
				.put(SNAPSHOT, Base64.getEncoder().encodeToString(gzip(given.content())));
		OpResult result = onExecutor(id, clientOpId, net -> {
			net.guests = ownership.ownerGuest() != null;
			ActionResult described = actions.run(session, "describe_network", new JSONObject());
			if (!described.isOk()) {
				return OpResult.rejected(net.id, net.version, clientOpId, described);
			}
			JSONObject answer = described.toJSON().put("action", IMPORT);
			answer.put("summary", "Started a copy of " + given.name() + ".");
			try {
				oplog.append(new OpRecord(net.id, 1, author, clientOpId, 0, IMPORT, args.toString(), answer.toString(),
						Instant.ofEpochMilli(clock.getAsLong())));
			} catch (RuntimeException e) {
				log.warn("network {}: the copy could not be logged", net.id, e);
				return OpResult.rejected(net.id, net.version, clientOpId, NOT_COMMITTED, "the copy could not be saved",
						"Start again.");
			}
			net.session = session;
			net.version = 1;
			return OpResult.accepted(net.id, 1, clientOpId, true, answer);
		}).join();
		// a copy that could not be saved must not stay
		if (!result.isAccepted()) {
			close(id);
			oplog.delete(id);
		}
		return result;
	}

	/** The live copies of gallery models that this guest or account has (#1339), the most recently changed first. */
	public List<OpLog.Copy> copies(Ownership owner) {
		return oplog.copies(owner);
	}

	/** The gallery model's version the network was copied from (#1339); empty if it is not a copy. */
	public Optional<String> fromGallery(String networkId) {
		return oplog.fromGallery(networkId);
	}

	/**
	 * What a file and its starting findings look like and answer, without making a network (#1339): for a gallery model's
	 * read-only page. Each action runs on one fresh session, with the findings entered.
	 *
	 * @param calls each a read-only action's name with its arguments
	 * @return each action's answer, in the calls' order
	 * @throws IllegalStateException if the file can't be read or an action refuses: a model that we ship does neither
	 */
	public List<JSONObject> describeFile(String fileName, byte[] content, FromGallery model,
			List<Map.Entry<String, JSONObject>> calls) {
		try {
			NetworkSession session = newSession(NetworkFiles.read(fileName, content, Integer.MAX_VALUE).network());
			ok(model, "rename_network", actions.run(session, "rename_network", new JSONObject().put("name", model.name())));
			if (!model.evidence().isEmpty()) {
				ok(model, "set_evidence", setEvidence(model.evidence(), each -> actions.run(session, "set_evidence", each)));
			}
			return calls.stream()
					.map(call -> ok(model, call.getKey(), actions.run(session, call.getKey(), call.getValue())).toJSON())
					.toList();
		} catch (ActionException e) {
			throw new IllegalStateException(model.ref() + " can't be read: " + e.getMessage(), e);
		}
	}

	private static ActionResult ok(FromGallery model, String action, ActionResult result) {
		if (!result.isOk()) {
			throw new IllegalStateException(model.ref() + ": " + action + " answered " + result.getError().getMessage());
		}
		return result;
	}

	/**
	 * Exports a network's current version as a file (#747). The accepted result's data has the
	 * file's {@code fileName}, its {@code format} and its bytes in base64 under {@code content};
	 * the result's version is the version exported. Evidence is not exported.
	 *
	 * @param format {@code net} (Hugin) or {@code xml} (XMLBIF)
	 */
	public CompletableFuture<OpResult> exportNetwork(String networkId, String format) {
		return onExecutor(networkId, null, net -> {
			try {
				ProbabilisticNetwork network = net.session.requireNetwork();
				byte[] content = NetworkFiles.write(network, format);
				String fileName = NetworkFiles.fileName(network, format);
				JSONObject data = new JSONObject().put("fileName", fileName).put("format", format).put("content",
						Base64.getEncoder().encodeToString(content));
				JSONObject result = new JSONObject().put("ok", true).put("action", "export_network")
						.put("summary", "Exported " + network.getName() + " as " + fileName + ".").put("data", data)
						.put("undoable", false);
				return OpResult.accepted(net.id, net.version, null, false, result);
			} catch (ActionException e) {
				return OpResult.rejected(net.id, net.version, null, e.getCode(), e.getMessage(), e.getHint());
			}
		});
	}

	/**
	 * A network as it is given as homework (#3892).
	 *
	 * @param name        its name
	 * @param content     all of it but the evidence, for {@link #openGiven}
	 * @param fromGallery the gallery model it is a copy of, as id@version; null for any other
	 */
	public record Given(String name, byte[] content, String fromGallery) {
	}

	/** The largest network that can be given as homework: a copy without an account then has room for more. */
	static final int GIVEN_NODES = 40;
	static final long GIVEN_CELLS = 1_000_000;

	/**
	 * The network as it is now, to be kept with a homework: a snapshot of it without the evidence, and with what a .net
	 * file doesn't hold, where the numbers of its tables came from.
	 * <p>
	 * It fails with an {@link ActionException}: {@link ActionException#TOO_LARGE} if the network has more than
	 * {@value #GIVEN_NODES} nodes or {@value #GIVEN_CELLS} cells; {@link ActionException#UNSUPPORTED_FORMAT} if it can't
	 * be kept as its owner sees it.
	 */
	public CompletableFuture<Given> given(String networkId) {
		CompletableFuture<Given> ret = new CompletableFuture<>();
		onExecutor(networkId, null, net -> {
			try {
				// first, and cheap: what comes next takes memory in proportion to the tables, of which an open network may
				// have many times what a homework may
				requireGivable(net.session);
				// a session of its own, from the whole log: a snapshot holds no table sources
				NetworkSession copy = replay(networkId, newSession(), 0, net.version);
				requireGivable(copy); // the log may hold more than the open network does
				// what is given must be what the owner sees, which may have been loaded from a snapshot
				if (!withoutEvidence(copy).equals(withoutEvidence(net.session))) {
					ret.completeExceptionally(notAsSeen());
				} else {
					ret.complete(keep(copy, fromGallery(networkId).orElse(null)));
				}
			} catch (LoadException e) {
				log.warn("network {}: its log no longer replays, so it can't be given as homework: {}", networkId,
						e.getMessage());
				ret.completeExceptionally(notAsSeen());
			} catch (ActionException | IOException | RuntimeException e) {
				ret.completeExceptionally(e);
			}
			return OpResult.accepted(net.id, net.version, null, false, new JSONObject());
		}).whenComplete((result, failure) -> {
			// the network wasn't there, or was busy: the work above never ran
			if (failure != null) {
				ret.completeExceptionally(failure);
			} else if (!result.isAccepted()) {
				ret.completeExceptionally(new ActionException(result.code(), result.message(), result.hint()));
			}
		});
		return ret;
	}

	private static String withoutEvidence(NetworkSession session) {
		return NetworkSnapshots.fingerprint(session).lines().filter(line -> !line.startsWith("evidence "))
				.collect(Collectors.joining("\n"));
	}

	private static ActionException notAsSeen() {
		return new ActionException(ActionException.UNSUPPORTED_FORMAT,
				"this network can't be kept as you see it, so it can't be given as homework",
				"Export it, import the file as a new network, and give that one.");
	}

	/** Refuses a network with more nodes, or more cells in its tables, than a homework may have, from its sizes alone. */
	private static void requireGivable(NetworkSession session) throws ActionException {
		ProbabilisticNetwork network = session.requireNetwork();
		if (network.getNodeCount() > GIVEN_NODES) {
			throw new ActionException(ActionException.TOO_LARGE, "a network with more than " + GIVEN_NODES
					+ " nodes can't be given as homework", "This one has " + network.getNodeCount() + ".");
		}
		long cells = 0;
		for (Node node : network.getNodes()) {
			if (node instanceof IRandomVariable variable && variable.getProbabilityFunction() instanceof PotentialTable table) {
				cells += table.tableSize();
			}
		}
		if (cells > GIVEN_CELLS) {
			throw tooManyCells();
		}
	}

	private static ActionException tooManyCells() {
		return new ActionException(ActionException.TOO_LARGE, "a network whose tables have more than " + GIVEN_CELLS
				+ " cells can't be given as homework", "Use fewer parents per node or fewer states.");
	}

	/** What {@link #given} keeps of {@code session}, which it changes. */
	private Given keep(NetworkSession session, String fromGallery) throws ActionException, IOException {
		ProbabilisticNetwork network = session.requireNetwork();
		actions.run(session, "clear_evidence", new JSONObject());
		fit(session, GIVEN_NODES, Math.min(GIVEN_CELLS, limits.compileCells()));
		ActionResult compiled = actions.run(session, "compile", new JSONObject());
		if (!compiled.isOk() && ActionException.TOO_LARGE.equals(compiled.getError().getCode())) {
			throw tooManyCells();
		}
		String content = codec.encodeWithSources(session, this::newSession);
		if (content == null) {
			throw new ActionException(ActionException.UNSUPPORTED_FORMAT,
					"this network can't be kept as it is, so it can't be given as homework", null);
		}
		return new Given(network.getName(), content.getBytes(StandardCharsets.UTF_8), fromGallery);
	}

	/**
	 * A new session on a network that was kept with a homework.
	 *
	 * @throws NetworkSnapshots.SnapshotException if it can't be read
	 */
	NetworkSession openGiven(byte[] content) throws NetworkSnapshots.SnapshotException {
		return codec.decode(new String(content, StandardCharsets.UTF_8), newSession());
	}

	/**
	 * A network as the home page lists it (#904).
	 *
	 * @param id         the network's id
	 * @param name       its name: from its latest rename_network (#1262), else the op that started it
	 * @param version    its latest version: how many edits it has had
	 * @param created    when it was created
	 * @param lastChange when it last changed
	 * @param role       what the caller may do there, viewer or editor, if it is somebody else's and they joined it (#1349);
	 *                   else null, and left out
	 * @param by         the display name of that network's owner; null and left out together with {@code role}
	 * @param byProviders the ids of the providers that the owner signs in with, because anybody can choose any name; null
	 *                   and left out together with {@code role}
	 * @param deletedAt  when it was deleted, for one that can still be restored (#3434); else null, and left out
	 * @param restorableUntil until when it can be restored; null and left out together with {@code deletedAt}
	 * @param onlyOwnerEdits true while nobody but the caller, its owner, may edit it (#3888); else null, and left out
	 * @param given true while the caller, its owner, has not yet seen that it was handed over to them (#3825); else null,
	 *              and left out
	 */
	public record Listed(String id, String name, long version, Instant created, Instant lastChange,
			@JsonInclude(JsonInclude.Include.NON_NULL) String role,
			@JsonInclude(JsonInclude.Include.NON_NULL) String by,
			@JsonInclude(JsonInclude.Include.NON_NULL) List<String> byProviders,
			@JsonInclude(JsonInclude.Include.NON_NULL) Instant deletedAt,
			@JsonInclude(JsonInclude.Include.NON_NULL) Instant restorableUntil,
			@JsonInclude(JsonInclude.Include.NON_NULL) Boolean onlyOwnerEdits,
			@JsonInclude(JsonInclude.Include.NON_NULL) Boolean given) {
	}

	/** The network as its new owner's list has it while the handover is new to them (#3825). */
	public static Listed given(Listed network) {
		return new Listed(network.id(), network.name(), network.version(), network.created(), network.lastChange(), network.role(),
				network.by(), network.byProviders(), network.deletedAt(), network.restorableUntil(), network.onlyOwnerEdits(), true);
	}

	/** This network, which the caller joined, with their role there and who owns it. */
	public static Listed joined(Listed network, String role, String by, List<String> byProviders) {
		return new Listed(network.id(), network.name(), network.version(), network.created(), network.lastChange(), role, by, byProviders,
				network.deletedAt(), network.restorableUntil(), null, network.given()); // the role is what the owner gave, as in the Share dialog
	}

	private Listed listed(OpLog.Entry e) {
		return new Listed(e.networkId(), nameOf(e.named()), e.version(), e.created(), e.lastChange(), null, null, null, e.deletedAt(),
				e.deletedAt() == null ? null : e.deletedAt().plus(retention), e.onlyOwnerEdits() ? true : null, null);
	}

	/**
	 * The networks, the most recently changed first, at most {@code limit}. Read from the log
	 * alone, so no network is opened. What it lists depends on {@link ListMode}.
	 */
	public List<Listed> list(int limit) {
		return list(limit, oplog::list);
	}

	/**
	 * As {@link #list}, without the networks made while sign-in was on (#2968): what everyone may see when it is off,
	 * whatever {@link ListMode} says.
	 */
	public List<Listed> listLegacy(int limit) {
		return list(limit, oplog::listLegacy);
	}

	private List<Listed> list(int limit, java.util.function.IntFunction<List<OpLog.Entry>> entries) {
		List<Listed> listed = new ArrayList<>();
		if (listMode == ListMode.NONE) {
			return listed;
		}
		// gallery (#1882): there is no curated gallery yet (web-1.3.0), and a visitor's own unedited
		// example copy is not a gallery model: listing it handed every visitor's network id to every
		// other visitor, who could then edit it under its owner. Until curated models exist, gallery
		// lists nothing; a browser's own networks come from its local storage
		if (listMode == ListMode.GALLERY) {
			return listed;
		}
		for (OpLog.Entry e : entries.apply(limit)) {
			listed.add(listed(e));
			if (listed.size() >= limit) {
				break;
			}
		}
		return listed;
	}

	/**
	 * Which networks {@link #list} shows ({@code unbbayes.web.list-networks}, #1332). With no login a
	 * network is as private as its id, so a public instance must not hand every id out.
	 */
	public enum ListMode {
		/** Every network: for your own computer or a private network (the default). */
		ALL,
		/** Curated gallery models only; none exist before web-1.3.0 (#1882), so it lists nothing. Every network is reachable by its id. */
		GALLERY,
		/** No network: all are reachable by id only. */
		NONE
	}

	private volatile ListMode listMode = ListMode.ALL;

	/** Sets what the network list shows ({@code unbbayes.web.list-networks}: all, gallery or none; default all). */
	@Value("${unbbayes.web.list-networks:all}")
	public void setListNetworks(String mode) {
		try {
			this.listMode = ListMode.valueOf(mode.trim().toUpperCase(java.util.Locale.ROOT));
		} catch (IllegalArgumentException e) {
			// a typo must not publish every network: fail closed, to the narrowest list
			log.warn("unbbayes.web.list-networks={} is not all, gallery or none; listing none", mode);
			this.listMode = ListMode.NONE;
		}
	}

	/** What the network list shows now. */
	public ListMode listMode() {
		return listMode;
	}

	/** The name an op gave a network (its first op, or a rename_network); null if it has none. */
	static String nameOf(OpRecord first) {
		if (first == null) {
			return null;
		}
		try {
			// an import and a rename take the name from the result: the file's, or the trimmed one
			if ((IMPORT.equals(first.action()) || OpLog.RENAME.equals(first.action())) && first.result() != null) {
				JSONObject data = new JSONObject(first.result()).optJSONObject("data");
				return data == null ? null : data.optString("name", null);
			}
			if (first.args() != null) {
				return new JSONObject(first.args()).optString("name", null);
			}
		} catch (RuntimeException e) {
			log.debug("network {}: no name in its first op", first.networkId(), e);
		}
		return null;
	}

	/**
	 * The networks an account owns (#1349), the most recently changed first, at most {@code limit}. They are the
	 * caller's own, so {@link ListMode} does not apply.
	 */
	public List<Listed> listOwned(UUID user, int limit) {
		return oplog.listOwned(user, limit).stream()
				.map(this::listed).toList();
	}

	/** As {@link #listOwned(UUID, int)}, for the networks of others the account is a member of (#1349), without its role. */
	public List<Listed> listJoined(UUID user, int limit) {
		return oplog.listJoined(user, limit).stream().map(this::listed).toList();
	}

	/** As {@link #listOwned(UUID, int)}, for a guest (#1348). */
	public List<Listed> listOwnedByGuest(String principal, int limit) {
		return oplog.listOwnedByGuest(principal, limit).stream()
				.map(this::listed).toList();
	}

	/**
	 * The networks of this account or guest that were deleted and can still be restored (#3434), the most recently deleted
	 * first. One past its time is left out, even if the purge has not come to it yet.
	 */
	public List<Listed> listDeleted(Ownership owner, int limit) {
		return oplog.listDeleted(owner, Instant.ofEpochMilli(clock.getAsLong()).minus(retention), limit).stream()
				.map(this::listed).toList();
	}

	/** How many live networks this guest has (#1348). */
	public long guestNetworkCount(String principal) {
		return oplog.countOwned(Ownership.ofGuest(principal));
	}

	/** Who the network belongs to (#1349), deleted or not; empty if there is no such network. */
	public Optional<Ownership> ownership(String networkId) {
		return networkId == null ? Optional.empty() : oplog.ownership(networkId);
	}

	/** The accepted ops after {@code version}, in order; empty for an unknown network. */
	public List<OpRecord> opsAfter(String networkId, long version) {
		return oplog.read(networkId, version);
	}

	/**
	 * Gives a network to an account (#1349), if it still belongs to {@code from}; its owner token stops working. Whether
	 * the account may have it is for the caller to check.
	 *
	 * @param evenDeleted whether a deleted network may be claimed too, which restores it
	 * @return false if it was given away, deleted or purged in the meantime
	 */
	public boolean claim(String networkId, Ownership from, UUID user, boolean evenDeleted) {
		boolean claimed = oplog.claim(networkId, from, user, evenDeleted);
		if (claimed) {
			accessChanged(networkId);
		}
		return claimed;
	}

	/** Whether nobody but its owner may edit the network now (#3888). */
	public boolean isOnlyOwnerEdits(String networkId) {
		return networkId != null && oplog.isOnlyOwnerEdits(networkId);
	}

	/**
	 * Switches editing off or on for everybody but the owner (#3888). It takes its turn among the network's edits: those
	 * accepted before it stay, and one that was allowed when it arrived but comes after it is refused. The listeners are
	 * told in the same turn. Whether the caller may do it is for them to check.
	 *
	 * @return an accepted result once it counts; rejected for a network that no account owns
	 */
	public CompletableFuture<OpResult> setOnlyOwnerEdits(String networkId, boolean onlyOwner) {
		return onExecutor(networkId, null, net -> {
			if (!oplog.setOnlyOwnerEdits(networkId, onlyOwner)) {
				return OpResult.rejected(networkId, net.version, null, UNKNOWN_NETWORK, "no network " + networkId + " of an account", null);
			}
			net.onlyAuthor = onlyAuthor(networkId);
			for (BiConsumer<String, Boolean> listener : editingListeners) {
				try {
					listener.accept(networkId, onlyOwner);
				} catch (RuntimeException e) {
					log.warn("network {}: a listener failed on switching who edits", networkId, e);
				}
			}
			return OpResult.accepted(networkId, net.version, null, false, null);
		});
	}

	/** Called on the network's executor after {@link #setOnlyOwnerEdits}, with whether only the owner may edit now. */
	public void addEditingListener(BiConsumer<String, Boolean> listener) {
		editingListeners.add(listener);
	}

	/** The author whose edits are the only ones allowed now, as the log says; null if there is no such limit. */
	private String onlyAuthor(String networkId) {
		return !oplog.isOnlyOwnerEdits(networkId) ? null
				: oplog.ownership(networkId).map(Ownership::ownerUser).map(Ownership::authorOf).orElse(null);
	}

	/** Why an edit is refused while only the owner may edit (#3888). */
	public static LimitExceededException onlyOwnerEdits() {
		return new LimitExceededException(FORBIDDEN_ROLE, "the owner has switched editing off for everybody else",
				"Wait until the owner switches it on again, or work in a copy.");
	}

	/** Says that somebody may no longer open a network, for example because a share link was revoked (#1349). */
	public void accessChanged(String networkId) {
		accessListeners.forEach(listener -> listener.accept(networkId));
	}

	/** Called with a network's id after who may open it changed, so that open editors can be checked again (#1349). */
	public void addAccessListener(Consumer<String> listener) {
		accessListeners.add(listener);
	}

	/** True for an action this service runs that changes nothing. */
	public boolean isReadOnly(String action) {
		Action found = action == null ? null : actions.get(action);
		return found != null && found.isReadOnly();
	}

	/** The network's latest version, from the log; 0 for an unknown network. */
	public long version(String networkId) {
		return oplog.latestVersion(networkId);
	}

	/** True if a network with this id was created. */
	public boolean exists(String networkId) {
		return networkId != null && oplog.exists(networkId);
	}

	/** True if the network was deleted and can still be restored (#1283). */
	public boolean isDeleted(String networkId) {
		return networkId != null && oplog.deletedAt(networkId).isPresent();
	}

	/**
	 * Adds a listener told of every accepted, logged op, whichever API sent it. It runs on the
	 * network's executor right after the op is committed, so a network's ops reach it one at a
	 * time and in version order. It must return quickly and never block; an exception it
	 * throws is logged and ignored.
	 */
	public void addListener(Consumer<OpRecord> listener) {
		listeners.add(listener);
	}

	/** Called with a network's id after it is deleted (#1261): the editing handler closes its sockets. */
	public void addDeleteListener(Consumer<String> listener) {
		deleteListeners.add(listener);
	}

	/** What {@link #atCurrentVersion} runs between two ops. */
	public interface AtVersion {
		/**
		 * @param version the network's current version
		 * @param state   computes the network's state ({@link #state}) at that version, if needed
		 */
		void run(long version, Supplier<JSONObject> state);
	}

	/**
	 * Runs {@code work} on the network's executor, between two ops, with the network's current
	 * version. Nothing is accepted on the network while it runs, so work that reads the log or
	 * the state up to that version and then starts listening misses no op and sees none twice.
	 * It must be quick and never block. Busy, unknown and closing networks come back as the
	 * {@link OpResult} of a rejected or busy op; otherwise an accepted, unlogged result with the
	 * version.
	 */
	public CompletableFuture<OpResult> atCurrentVersion(String networkId, AtVersion work) {
		return onExecutor(networkId, null, net -> {
			work.run(net.version, () -> NetworkState.of(actions, net.session, net.id, net.version));
			return OpResult.accepted(net.id, net.version, null, false, null);
		});
	}

	/**
	 * The network's whole state at its current version, as one JSON document (see
	 * {@link NetworkState}), in the result of an accepted, unlogged op.
	 */
	public CompletableFuture<OpResult> state(String networkId) {
		return onExecutor(networkId, null, net -> OpResult.accepted(net.id, net.version, null, false,
				NetworkState.of(actions, net.session, net.id, net.version)));
	}

	/** True if the network is open (loaded in memory). */
	public boolean isOpen(String networkId) {
		return open.containsKey(networkId);
	}

	/**
	 * Closes a network: lets its queued ops finish, then frees it. Its log stays, so the next op
	 * opens it again.
	 */
	public void close(String networkId) {
		OpenNetwork net = open.get(networkId);
		if (net != null) {
			close(net);
		}
	}

	private void close(OpenNetwork net) {
		try {
			stop(net);
		} finally {
			open.remove(net.id, net);
			net.closed.countDown();
		}
	}

	/**
	 * Deletes a network (#1261, #1283) for the server's own use: no owner token, no rate limit. See
	 * {@link #delete(String, String, String)}.
	 *
	 * @return false if there was no such live network
	 */
	public boolean delete(String networkId) {
		if (!allowDelete) {
			throw disabled();
		}
		return softDelete(networkId);
	}

	/**
	 * Deletes a network for a client (#1261, #1283). The delete is soft: the network disappears from
	 * the list and its editors are closed (the delete listeners), but it can be {@link #restore
	 * restored} until the purge, {@code unbbayes.web.delete.retention} later (7 days by default),
	 * removes its log and snapshots for good. Only the holder of the network's owner token (or the
	 * operator's admin token) may delete it, and an example's copy that nobody edited may not be
	 * deleted at all: everyone who opens that example may be using it.
	 *
	 * @param client     the client's address ({@link #clientOf}), for the delete rate; null for none
	 * @param ownerToken the token {@link #issueOwnerToken} gave when the network was made
	 * @return false if there is no such network
	 * @throws LimitExceededException with {@link #DELETES_DISABLED}, {@link #RATE_LIMITED},
	 *                                {@link #DELETED_NETWORK}, {@link #NOT_OWNER} or {@link #EXAMPLE_COPY}
	 */
	public boolean delete(String networkId, String client, String ownerToken) {
		return delete(networkId, client, ownerToken, false);
	}

	/**
	 * As {@link #delete(String, String, String)}, for a caller already known to be the network's owner by their
	 * account or guest principal (#1349), so with no token. The example-copy rule does not apply: the copy is theirs alone.
	 */
	public boolean deleteAsOwner(String networkId, String client) {
		return delete(networkId, client, null, true);
	}

	private boolean delete(String networkId, String client, String ownerToken, boolean asOwner) {
		if (!allowDelete) {
			throw disabled();
		}
		if (client != null) {
			long wait = deletions.tryAcquire(client);
			if (wait > 0) {
				long seconds = (wait + 999) / 1000;
				throw new LimitExceededException(RATE_LIMITED, "too many networks deleted from this address (the limit is "
						+ limits.createPerMinute() + " a minute)", "Try again in " + seconds + " s.", wait);
			}
		}
		if (networkId == null) {
			return false;
		}
		if (!oplog.exists(networkId)) {
			if (oplog.deletedAt(networkId).isPresent()) {
				throw gone(networkId);
			}
			return false;
		}
		if (asOwner) {
			return softDelete(networkId);
		}
		checkOwner(networkId, ownerToken);
		if (isUneditedExampleCopy(networkId)) {
			throw new LimitExceededException(EXAMPLE_COPY, "this is an example's copy that nobody has edited yet",
					"Others opening the example may be using it. Edit it first, or just leave it.");
		}
		return softDelete(networkId);
	}

	/**
	 * Brings back a network deleted less than the retention ago (#1283), as it was: same version,
	 * ops and snapshots. Its owner token is needed, as for delete.
	 *
	 * @return false if there is no such network (never made, or purged already)
	 * @throws LimitExceededException with {@link #NOT_DELETED} or {@link #NOT_OWNER}
	 */
	public boolean restore(String networkId, String ownerToken) {
		return restore(networkId, ownerToken, false);
	}

	/**
	 * As {@link #restore(String, String)}, for the network's owner by account or guest principal (#1349), if they have
	 * room for one more (#1348).
	 */
	public boolean restoreAsOwner(String networkId) {
		Ownership ownership = ownership(networkId).orElse(Ownership.LEGACY);
		synchronized (lockOf(ownership)) {
			// a guest's copy of a homework doesn't count, so it can always be restored (#3892)
			if (isDeleted(networkId) && !(ownership.ownerGuest() != null && oplog.isHomeworkCopy(networkId))) {
				checkOwned(ownership);
			}
			return restore(networkId, null, true);
		}
	}

	private boolean restore(String networkId, String ownerToken, boolean asOwner) {
		if (networkId == null) {
			return false;
		}
		if (oplog.exists(networkId)) {
			throw new LimitExceededException(NOT_DELETED, "network " + networkId + " is not deleted", null);
		}
		if (oplog.deletedAt(networkId).isEmpty()) {
			return false;
		}
		if (!asOwner) {
			checkOwner(networkId, ownerToken);
		}
		return oplog.restore(networkId, Instant.ofEpochMilli(clock.getAsLong()));
	}

	/**
	 * Makes the network's owner token (#1283): 128 random bits, returned once. Only its SHA-256 is
	 * kept, so the token cannot be read back from the server or its database.
	 */
	public String issueOwnerToken(String networkId) {
		byte[] bits = new byte[16];
		random.nextBytes(bits);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bits);
		oplog.setOwnerHash(networkId, sha256(token));
		return token;
	}

	/** Refuses a delete or restore without the owner's (or the operator's) token, in constant time. */
	private void checkOwner(String networkId, String token) {
		if (!holdsOwnerToken(networkId, token) & !isOperatorToken(token)) {
			throw new LimitExceededException(NOT_OWNER, "only whoever made this network may delete or restore it",
					"Delete it from the browser that made it.");
		}
	}

	/** Whether this is the network's owner token (#1283), compared in constant time. */
	public boolean holdsOwnerToken(String networkId, String token) {
		return token != null && !token.isEmpty() && networkId != null && same(token, oplog.ownerHash(networkId).orElse(null));
	}

	/** Whether this is the operator's admin token ({@code unbbayes.web.admin-token}), compared in constant time. */
	public boolean isOperatorToken(String token) {
		return token != null && !token.isEmpty() && same(token, adminHash);
	}

	private static boolean same(String token, String hash) {
		return hash != null && MessageDigest.isEqual(sha256(token).getBytes(StandardCharsets.US_ASCII),
				hash.getBytes(StandardCharsets.US_ASCII));
	}

	/** True for an imported copy of an example (import arg {@code example}) still at version 1. */
	private boolean isUneditedExampleCopy(String networkId) {
		return oplog.latestVersion(networkId) == 1 && startedAsExampleCopy(networkId);
	}

	/** True if the network's first op is an import of an example. The delete guard is the only caller (#1882). */
	private boolean startedAsExampleCopy(String networkId) {
		List<OpRecord> first = oplog.read(networkId, 0);
		return !first.isEmpty() && IMPORT.equals(first.get(0).action()) && first.get(0).args() != null
				&& !new JSONObject(first.get(0).args()).optString("example", "").isEmpty();
	}

	private static String sha256(String text) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static LimitExceededException disabled() {
		return new LimitExceededException(DELETES_DISABLED, "deleting networks is turned off on this server",
				"Ask whoever runs the server; it is off because there is no sign-in yet.");
	}

	private LimitExceededException gone(String networkId) {
		return new LimitExceededException(DELETED_NETWORK, "network " + networkId + " was deleted",
				"Whoever deleted it can restore it from the start page for " + retention.toDays() + " days.");
	}

	/** Marks it deleted, closes its editors, and purges it now when the retention is zero. */
	private boolean softDelete(String networkId) {
		if (networkId == null || !oplog.exists(networkId)) {
			return false;
		}
		close(networkId);
		boolean deleted = oplog.markDeleted(networkId, Instant.ofEpochMilli(clock.getAsLong()));
		// an op that arrived meanwhile may have reopened it: unload that too, so the next op finds it deleted
		close(networkId);
		if (deleted) {
			afterDelete(networkId);
		}
		return deleted;
	}

	/**
	 * Does what follows a soft delete that the store has already made, for one that came with its owner's account (#3824):
	 * unloads the network and closes its editors, as after {@link #delete(String)}.
	 */
	public void deletedInStore(String networkId) {
		close(networkId);
		afterDelete(networkId);
	}

	/** Closes the editors of a network just deleted, and purges it when the retention is zero. */
	private void afterDelete(String networkId) {
		for (Consumer<String> listener : deleteListeners) {
			try {
				listener.accept(networkId);
			} catch (RuntimeException e) {
				log.warn("network {}: a delete listener failed", networkId, e);
			}
		}
		if (retention.isZero()) {
			// anything deleted up to now; a finite cutoff, which every store can hold
			purge(networkId, Instant.ofEpochMilli(clock.getAsLong() + 1));
		}
	}

	/**
	 * Deletes every guest's network that nobody has edited or restored for as long as a guest's is kept (#1348). It is a
	 * soft delete, so the guest can restore it until the purge. It does not depend on {@link #isDeleteAllowed}, which is
	 * about what clients may do.
	 *
	 * @return how many it deleted
	 */
	public int expireGuestNetworks() {
		Instant now = Instant.ofEpochMilli(clock.getAsLong());
		return expire(Ownership.State.GUEST, now.minus(accounts.guest().keptFor()), now);
	}

	/**
	 * Deletes the networks from before accounts that nobody claimed (#1349), once the grace period has been over for as
	 * long as a guest's network is kept, and only those not edited or restored for that long either. It is a soft delete:
	 * the owner token's holder can claim the network until the purge.
	 *
	 * @param graceEnd when the grace period ends or ended
	 * @return how many it deleted
	 */
	public int expireLegacyNetworks(Instant graceEnd) {
		Instant now = Instant.ofEpochMilli(clock.getAsLong());
		return now.isAfter(legacyNetworksDeletedFrom(graceEnd))
				? expire(Ownership.State.LEGACY, now.minus(accounts.guest().keptFor()), now) : 0;
	}

	/**
	 * From when {@link #expireLegacyNetworks} deletes networks that nobody claimed.
	 *
	 * @param graceEnd when the grace period ends or ended
	 */
	public Instant legacyNetworksDeletedFrom(Instant graceEnd) {
		return graceEnd.plus(accounts.guest().keptFor());
	}

	private int expire(Ownership.State state, Instant cutoff, Instant now) {
		int expired = 0;
		for (String id : oplog.unchangedSince(state, cutoff)) {
			try {
				if (oplog.expire(id, state, cutoff, now)) {
					close(id);
					afterDelete(id);
					expired++;
				}
			} catch (RuntimeException e) {
				log.warn("network {}: an unused network could not be deleted; it is tried again later", id, e);
			}
		}
		return expired;
	}

	/**
	 * Removes a network deleted before {@code cutoff}, its log and snapshots, for good (#1283). The
	 * log decides atomically whether it is still deleted (#1286): a network restored after the
	 * purge listed it is kept, and so are its snapshots, which go only after the log.
	 */
	private void purge(String networkId, Instant cutoff) {
		if (oplog.purgeDeletedBefore(networkId, cutoff)) {
			snapshots.delete(networkId);
		}
	}

	/** Purges the networks deleted more than the retention ago (#1283); {@link NetworkPurge} asks for it once an hour. */
	void purgeExpired() {
		purgeExpired(clock.getAsLong());
	}

	/** As {@link #purgeExpired()}, at the time {@code now}. */
	void purgeExpired(long now) {
		Instant cutoff = Instant.ofEpochMilli(now).minus(retention);
		for (String id : oplog.deletedBefore(cutoff)) {
			try {
				purge(id, cutoff);
			} catch (RuntimeException | Error e) {
				log.warn("network {}: the purge failed; it is tried again later", id, e);
			}
		}
	}

	/** How long a deleted network can be restored ({@code unbbayes.web.delete.retention}, #1283). */
	@Value("${unbbayes.web.delete.retention:P7D}")
	public void setRetention(Duration retention) {
		if (retention.isNegative()) {
			throw new IllegalArgumentException("unbbayes.web.delete.retention must not be negative");
		}
		this.retention = retention;
	}

	/** How many whole days a deleted network can be restored (#1283), for the start page's wording. */
	public long retentionDays() {
		return retention.toDays();
	}

	/** The operator's token, which may delete or restore any network ({@code unbbayes.web.admin-token}); empty for none. */
	@Value("${unbbayes.web.admin-token:}")
	public void setAdminToken(String token) {
		this.adminHash = token == null || token.isBlank() ? null : sha256(token);
	}

	/**
	 * Unloads the networks that are idle (#1263): every one not used for {@code idleMinutes}, and
	 * the least recently used while more than {@code openNetworks} are open. A network with ops
	 * waiting or running is left alone. Unloading is transparent: the log stays, and the next op
	 * reloads the network from it (and its latest snapshot).
	 *
	 * @param now the service clock's time, in milliseconds
	 */
	void sweep(long now) {
		long idleMillis = limits.idleMinutes() * 60_000L;
		List<OpenNetwork> quiet = new ArrayList<>();
		for (OpenNetwork net : open.values()) {
			if (net.inFlight.get() == 0) {
				quiet.add(net);
			}
		}
		quiet.sort((a, b) -> Long.compare(a.lastUsed, b.lastUsed));
		int excess = open.size() - limits.openNetworks();
		for (OpenNetwork net : quiet) {
			boolean old = now - net.lastUsed >= idleMillis;
			if (old || excess > 0) {
				if (!old) {
					excess--;
				}
				close(net.id);
			}
		}
	}

	/** For tests: waits until the background sweeps already asked for have run. */
	void awaitSweeps() throws Exception {
		sweeper.submit(() -> { }).get(60, TimeUnit.SECONDS);
	}

	/**
	 * Reads {@code unbbayes.web.allow-delete}: {@code true} (the default), {@code false}, or {@value #WITH_SIGN_IN}, which a
	 * public server uses: without accounts nobody may delete there, with them everyone may delete their own (#3434).
	 */
	@Autowired
	void setAllowDelete(@Value("${unbbayes.web.allow-delete:true}") String allow,
			@Value("${unbbayes.web.auth.mode:off}") String authMode) {
		String value = allow.strip();
		if (WITH_SIGN_IN.equalsIgnoreCase(value)) {
			setAllowDelete(AuthMode.parse(authMode) == AuthMode.ON);
			return;
		}
		try {
			setAllowDelete(Boolean.TRUE.equals(DefaultConversionService.getSharedInstance().convert(value, Boolean.class)));
		} catch (ConversionException e) {
			throw new IllegalArgumentException("unbbayes.web.allow-delete must be true, false or " + WITH_SIGN_IN + ", not \""
					+ allow + "\"", e);
		}
	}

	/** Turns deleting networks on or off (#1261). */
	public void setAllowDelete(boolean allowDelete) {
		this.allowDelete = allowDelete;
	}

	/** Whether networks may be deleted here (#1261); the start page hides Delete when not. */
	public boolean isDeleteAllowed() {
		return allowDelete;
	}

	/**
	 * How many networks the server holds, deleted ones awaiting the purge included: the number the
	 * network limit is checked against (#2154). /api/info shows it so a test run can see whether it
	 * left networks behind.
	 */
	public long networkCount() {
		return oplog.count();
	}

	/** The most networks this server keeps ({@code unbbayes.web.limits.networks}). */
	public long networkLimit() {
		return limits.networks();
	}

	/** For tests: replaces the clock that times idle networks. */
	void setClock(LongSupplier clock) {
		this.clock = clock;
	}

	/** Closes every network. */
	@PreDestroy
	public void shutdown() {
		shutDown = true;
		sweeper.shutdownNow();
		open.values().forEach(this::close);
		open.clear();
	}

	// ------------------------------------------------------------------------------------
	// executors

	private interface Task {
		OpResult run(OpenNetwork net) throws LoadException;
	}

	/** How long an op waits for its network to finish closing, in seconds. A network with ops in hand is not unloaded, so it is quick. */
	private static final int CLOSING_SECONDS = 5;

	private CompletableFuture<OpResult> onExecutor(String networkId, String clientOpId, Task task) {
		return onExecutor(networkId, clientOpId, task, true);
	}

	/**
	 * @param again whether to wait and try once more if the network is just being unloaded (#3737). The caller's thread
	 *              waits, so that the ops of one client keep their order.
	 */
	private CompletableFuture<OpResult> onExecutor(String networkId, String clientOpId, Task task, boolean again) {
		if (shutDown) {
			return CompletableFuture.completedFuture(
					OpResult.rejected(networkId, -1, clientOpId, CLOSED, "the service is shutting down", null));
		}
		OpenNetwork net = networkId == null ? null : open.computeIfAbsent(networkId, this::openOrNull);
		if (net == null) {
			if (networkId != null && oplog.deletedAt(networkId).isPresent()) {
				return CompletableFuture.completedFuture(OpResult.rejected(networkId, -1, clientOpId, DELETED_NETWORK,
						"network " + networkId + " was deleted", gone(networkId).getHint()));
			}
			return CompletableFuture.completedFuture(OpResult.rejected(networkId, -1, clientOpId, UNKNOWN_NETWORK,
					"no network " + networkId, "Create the network first."));
		}
		net.lastUsed = clock.getAsLong();
		if (open.size() > limits.openNetworks() && !shutDown) {
			// over the cap: unload the least recently used, off this thread (closing waits for queued ops)
			sweeper.execute(() -> sweep(clock.getAsLong()));
		}
		CompletableFuture<OpResult> future = new CompletableFuture<>();
		try {
			net.inFlight.incrementAndGet();
			net.executor.execute(() -> {
				OpResult result;
				try {
					result = guarded(net, clientOpId, () -> {
						ensureLoaded(net);
						return task.run(net);
					});
				} finally {
					// before completing, so whoever awaits the result sees the network idle
					net.inFlight.decrementAndGet();
				}
				future.complete(result);
			});
		} catch (RejectedExecutionException e) {
			net.inFlight.decrementAndGet();
			if (again && net.executor.isShutdown() && awaitClosed(net)) {
				return onExecutor(networkId, clientOpId, task, false);
			}
			future.complete(net.executor.isShutdown()
					? OpResult.rejected(networkId, -1, clientOpId, CLOSED, "the network is closing",
							"Send the op again: the network reopens.")
					: OpResult.busy(networkId, clientOpId,
							"network " + networkId + " already has " + queueCapacity + " ops waiting"));
		}
		return future;
	}

	/** Waits until a network that is closing is closed; false if that takes too long. */
	private static boolean awaitClosed(OpenNetwork net) {
		try {
			return net.closed.await(CLOSING_SECONDS, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	private interface Body {
		OpResult run() throws LoadException;
	}

	/** Runs {@code body}, turning a failed load or a bug into a rejection. */
	private OpResult guarded(OpenNetwork net, String clientOpId, Body body) {
		try {
			return body.run();
		} catch (LoadException e) {
			if (!existsQuietly(net.id)) {
				// deleted between opening and loading (#1261)
				return OpResult.rejected(net.id, -1, clientOpId, UNKNOWN_NETWORK, "network " + net.id + " was deleted",
						null);
			}
			return OpResult.rejected(net.id, -1, clientOpId, LOAD_FAILED, e.getMessage(), null);
		} catch (RuntimeException e) {
			net.session = null; // the next op reloads from the log
			log.warn("network {}: op failed unexpectedly", net.id, e);
			return OpResult.rejected(net.id, net.version, clientOpId, "internal",
					"the server failed to run the op", "Send it again; if it keeps failing, report it.");
		}
	}

	/** Whether the network is still in the log; true when the log cannot say, so errors keep their own code. */
	private boolean existsQuietly(String networkId) {
		try {
			return oplog.exists(networkId);
		} catch (RuntimeException e) {
			return true;
		}
	}

	private OpenNetwork openOrNull(String networkId) {
		return oplog.exists(networkId) ? new OpenNetwork(networkId, queueCapacity, clock.getAsLong()) : null;
	}

	private static void stop(OpenNetwork net) {
		net.executor.shutdown();
		try {
			if (!net.executor.awaitTermination(30, TimeUnit.SECONDS)) {
				net.executor.shutdownNow();
			}
		} catch (InterruptedException e) {
			net.executor.shutdownNow();
			Thread.currentThread().interrupt();
		}
	}

	/** For tests: the actions ops can run. */
	ActionRegistry actions() {
		return actions;
	}

	/** For tests: true while the network is being closed and takes no more ops. */
	boolean isClosing(String networkId) {
		OpenNetwork net = open.get(networkId);
		return net != null && net.executor.isShutdown();
	}

	/** For tests: runs {@code work} on the network's executor, as an op would. */
	CompletableFuture<Void> runOnExecutor(String networkId, Runnable work) {
		OpenNetwork net = open.computeIfAbsent(networkId, this::openOrNull);
		if (net == null) {
			throw new IllegalArgumentException("no network " + networkId);
		}
		return CompletableFuture.runAsync(work, net.executor);
	}

	// ------------------------------------------------------------------------------------
	// on a network's executor

	private NetworkSession newSession() {
		return newSession(null);
	}

	/** A session on {@code network} (null for none), with no file and no file access. */
	private NetworkSession newSession(ProbabilisticNetwork network) {
		NetworkSession session = new NetworkSession(network, new SessionUndoManager(), null);
		fit(session, maxNodes, limits.compileCells());
		session.setFileAccess(noFiles);
		// ops are logged as sent and replayed later, maybe by newer code: find nodes by exact name only (#749)
		session.setExactNodeNames(true);
		// ops that were accepted run again on it: on a busy server a time limit could refuse one, and the network
		// would no longer load. What a client asks for has the limit, see run() (#3886)
		session.setSoftEvidenceLimit(Duration.ZERO);
		return session;
	}

	/**
	 * Enters the evidence a file was saved with (#4119), if its findings are possible together and the network can be
	 * calculated here. The check runs here, once, and not at the first query as in the desktop app: a query isn't logged, so
	 * evidence that it took back would come back when the network is loaded again.
	 *
	 * @return whether it was entered; if it was left out, the warning says so and why
	 */
	private boolean enterFileEvidence(OpenNetwork net, NetworkSession session, NetworkFiles.Loaded loaded) {
		if (loaded.evidence().isEmpty()) {
			return false;
		}
		// through run(), so that a guest's import keeps to what a guest may compile
		ActionResult result = setEvidence(loaded.evidence(), args -> run(net, session, "set_evidence", args).result());
		if (result.isOk()) {
			result = run(net, session, "query", new JSONObject()).result();
		}
		if (result.isOk()) {
			String nodes = String.join(", ", session.getEvidence().keySet());
			sayOfEvidence(loaded, LoadWarning.DNE_EVIDENCE_ENTERED,
					"The file has evidence for " + nodes + ". It is entered, so the answers count it. Clear evidence takes it out.",
					"O arquivo tem evidência para " + nodes + ". Ela foi inserida e conta nas respostas. Limpar evidências a retira.");
			return true;
		}
		actions.run(session, "clear_evidence", new JSONObject());
		// the core's own sentence is in English only; in Portuguese the two reasons we know are named, and no other is guessed
		String why = switch (result.getError().getCode()) {
			case ActionException.IMPOSSIBLE_EVIDENCE -> "ela é impossível nesta rede.";
			case ActionException.TOO_LARGE -> "a rede é grande demais para ser calculada aqui.";
			default -> "a rede não pôde ser calculada.";
		};
		sayOfEvidence(loaded, LoadWarning.DNE_EVIDENCE_LEFT_OUT,
				"The evidence of the file was not entered, so the answers do not count it: " + result.getError().getMessage() + ".",
				"A evidência do arquivo não foi inserida, então as respostas não a contam: " + why);
		return false;
	}

	/** Puts what happened here in the place of the reader's message, which speaks of the desktop app's Compile. */
	private static void sayOfEvidence(NetworkFiles.Loaded loaded, String code, String message, String messagePt) {
		for (int i = 0; i < loaded.warnings().length(); i++) {
			JSONObject warning = loaded.warnings().getJSONObject(i);
			if (LoadWarning.DNE_EVIDENCE_ENTERED.equals(warning.getString("code"))) {
				warning.put("code", code).put("message", message).put("messagePt", messagePt);
			}
		}
	}

	/** Enters findings one by one, which keeps their order; stops at the first that is refused. */
	private static ActionResult setEvidence(JSONArray findings, java.util.function.Function<JSONObject, ActionResult> act) {
		ActionResult result = null;
		for (int i = 0; i < findings.length() && (result == null || result.isOk()); i++) {
			JSONObject each = findings.getJSONObject(i);
			result = act.apply(new JSONObject().put("evidence", new JSONObject().put(each.getString("node"), each.get("finding"))));
		}
		return result;
	}

	private static byte[] gzip(byte[] bytes) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (GZIPOutputStream zip = new GZIPOutputStream(out)) {
			zip.write(bytes);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return out.toByteArray();
	}

	private static byte[] gunzip(byte[] bytes) {
		try (GZIPInputStream zip = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
			return zip.readAllBytes();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Reads the network an {@link #IMPORT} op logged, with the evidence it entered: none in an op from before #4119. */
	private NetworkSession imported(OpRecord record) throws LoadException {
		JSONObject args = new JSONObject(record.args());
		if (args.has(SNAPSHOT)) { // a homework copy (#3892)
			try {
				return openGiven(gunzip(Base64.getDecoder().decode(args.getString(SNAPSHOT))));
			} catch (NetworkSnapshots.SnapshotException | UncheckedIOException e) {
				throw new LoadException("network " + record.networkId() + ": what its homework gave no longer reads: "
						+ e.getMessage());
			}
		}
		try {
			NetworkSession session = newSession(NetworkFiles.read(args.getString("fileName"),
					Base64.getDecoder().decode(args.getString("content")), Integer.MAX_VALUE).network());
			if (args.has("gallery")) {
				actions.run(session, "rename_network", new JSONObject().put("name", args.getString("name")));
			}
			JSONArray evidence = args.optJSONArray("evidence");
			ActionResult result = evidence == null ? null
					: setEvidence(evidence, each -> actions.run(session, "set_evidence", each));
			if (result != null && !result.isOk()) {
				// a network always opens: without the file's evidence, if a later version can't enter it any more
				log.warn("network {}: the evidence of the file imported at version {} no longer applies: {}", record.networkId(),
						record.version(), result.getError().getMessage());
				actions.run(session, "clear_evidence", new JSONObject());
			}
			return session;
		} catch (ActionException e) {
			throw new LoadException("network " + record.networkId() + ": the imported file of version "
					+ record.version() + " no longer reads: " + e.getMessage());
		}
	}

	/**
	 * A new session at {@code version}: the latest snapshot not above it, then the logged ops up to
	 * it. If the snapshot cannot be loaded, the whole log is replayed instead.
	 */
	private NetworkSession replay(String networkId, long version) throws LoadException {
		Optional<Snapshot> snapshot = Optional.empty();
		try {
			snapshot = snapshots.latestAtOrBefore(networkId, version)
					.filter(s -> NetworkSnapshots.reads(s.format()));
		} catch (RuntimeException e) {
			log.warn("network {}: cannot read its snapshots, replaying its whole log: {}", networkId, e.getMessage());
		}
		if (snapshot.isPresent()) {
			try {
				NetworkSession session = codec.decode(snapshot.get().content(), newSession());
				return replay(networkId, session, snapshot.get().version(), version);
			} catch (NetworkSnapshots.SnapshotException | LoadException e) {
				log.warn("network {}: snapshot at version {} did not load, replaying its whole log: {}", networkId,
						snapshot.get().version(), e.getMessage());
			}
		}
		return replay(networkId, newSession(), 0, version);
	}

	/** Applies the logged ops after {@code from} and up to {@code version} to {@code session}. */
	private NetworkSession replay(String networkId, NetworkSession session, long from, long version)
			throws LoadException {
		for (OpRecord record : oplog.read(networkId, from)) {
			if (record.version() > version) {
				break;
			}
			if (IMPORT.equals(record.action())) {
				session = imported(record);
				continue;
			}
			ActionResult result = actions.run(session, record.action(),
					record.args() == null ? null : new JSONObject(record.args()));
			if (!result.isOk()) {
				throw new LoadException("network " + networkId + ": op " + record.version() + " (" + record.action()
						+ ") no longer applies: " + result.getError().getMessage());
			}
		}
		return session;
	}

	private void ensureLoaded(OpenNetwork net) throws LoadException {
		if (net.session == null) {
			long latest = oplog.latestVersion(net.id);
			net.session = replay(net.id, latest);
			net.version = latest;
			net.guests = oplog.ownership(net.id).filter(o -> o.ownerGuest() != null).isPresent();
			net.onlyAuthor = onlyAuthor(net.id);
		}
	}

	/**
	 * What an action answered.
	 *
	 * @param met the guest's limit it met (#1348); null if none
	 */
	private record Ran(ActionResult result, LimitExceededException met) {
		OpResult rejected(String networkId, long version, String clientOpId) {
			return met == null ? OpResult.rejected(networkId, version, clientOpId, result)
					: OpResult.rejected(networkId, version, clientOpId, met);
		}
	}

	/**
	 * Runs a client's action, on a guest's network within a guest's limits (#1348). Loading a network runs its logged ops
	 * without them, so one that is over a limit lowered since still loads.
	 */
	private Ran run(OpenNetwork net, NetworkSession session, String action, JSONObject args) {
		session.setSoftEvidenceLimit(softEvidenceLimit);
		if (net.guests) {
			AccountLimits.Guest guest = accounts.guest();
			fit(session, Math.min(guest.nodes(), maxNodes), Math.min(guest.compileCells(), limits.compileCells()));
			ActionResult result = actions.run(session, action, args);
			GuestLimit met = GuestLimit.metBy(result.getError());
			if (met == null) {
				return new Ran(result, null);
			}
			if (oplog.ownership(net.id).filter(o -> o.ownerGuest() != null).isPresent()) {
				return new Ran(result, met == GuestLimit.NODES ? tooManyNodes(guest)
						: LimitExceededException.forGuest(met, "this network's tables would have more than "
								+ guest.compileCells() + " cells, the most a guest can compile",
								"Sign in to compile larger networks, or use fewer parents per node or fewer states."));
			}
			net.guests = false; // an account has claimed it since it was loaded; the refused action changed nothing
		}
		fit(session, maxNodes, limits.compileCells());
		return new Ran(actions.run(session, action, args), null);
	}

	/** Sets how large the session's network may be. */
	private static void fit(NetworkSession session, int nodes, long cells) {
		session.setMaxNodes(nodes);
		// refuse a compile whose tree would not fit, before allocating it (#1263)
		session.setMaxEstimatedCells(cells);
		session.setMaxCliqueEntries(cells);
	}

	private static LimitExceededException tooManyNodes(AccountLimits.Guest guest) {
		return LimitExceededException.forGuest(GuestLimit.NODES, "a guest's network can have up to " + guest.nodes() + " nodes",
				"Sign in to build larger networks.");
	}

	private static String key(String author, String clientOpId) {
		return author + '\u0000' + clientOpId;
	}

	private OpResult apply(OpenNetwork net, Op op) {
		if (op == null || op.action() == null || op.action().isBlank()) {
			return OpResult.rejected(net.id, net.version, op == null ? null : op.clientOpId(), INVALID_OP,
					"the op names no action", null);
		}
		String clientOpId = op.clientOpId();
		if ("batch".equals(op.action()) && op.args() != null && op.args().has("actions")
				&& !(op.args().opt("actions") instanceof JSONArray)) {
			// the core may accept other forms, such as the list as JSON text (#656); refusing
			// them keeps the check below in step with what the batch actually runs
			return OpResult.rejected(net.id, net.version, clientOpId, INVALID_OP,
					"a batch's 'actions' must be a JSON array", "Send the calls as an array of objects.");
		}
		String refused = refusedAction(op);
		if (refused != null) {
			return OpResult.rejected(net.id, net.version, clientOpId, NOT_ALLOWED,
					refused + " is not allowed here",
					refused.endsWith("_network") ? "Import and export networks through the service's API."
							: "Undo is not available yet on shared networks.");
		}
		Action action = actions.get(op.action());
		if (action != null && action.isReadOnly()) {
			Ran ran = run(net, net.session, op.action(), op.args());
			return ran.result().isOk() ? OpResult.accepted(net.id, net.version, clientOpId, false, ran.result().toJSON())
					: ran.rejected(net.id, net.version, clientOpId);
		}

		// an edit (or an unknown action, which the action layer rejects)
		if (clientOpId == null || clientOpId.isBlank()) {
			return OpResult.rejected(net.id, net.version, clientOpId, INVALID_OP, "an edit needs a clientOpId",
					"Give each op a new id, e.g. a UUID, and reuse it only to resend that op.");
		}
		String author = op.author() == null || op.author().isBlank() ? ANONYMOUS : op.author();
		Optional<OpRecord> logged = oplog.find(net.id, author, clientOpId);
		if (logged.isPresent()) {
			return firstResult(net, logged.get());
		}
		OpResult rejectedBefore = net.rejections.get(key(author, clientOpId));
		if (rejectedBefore != null) {
			return rejectedBefore.asDuplicate();
		}
		if (net.onlyAuthor != null && !author.equals(net.onlyAuthor) && !author.equals(Ownership.OPERATOR)) {
			// it was allowed when it arrived, and the switch came first (#3888). Not remembered: it may be sent again later
			LimitExceededException e = onlyOwnerEdits();
			return OpResult.rejected(net.id, net.version, clientOpId, e.getCode(), e.getMessage(), e.getHint());
		}
		if (op.baseVersion() < 0 || op.baseVersion() > net.version) {
			return OpResult.rejected(net.id, net.version, clientOpId, INVALID_OP,
					"baseVersion " + op.baseVersion() + " is not between 0 and " + net.version,
					"Send the version of the network the op was made on.");
		}

		if (net.version >= limits.opsPerNetwork()) {
			return OpResult.rejected(net.id, net.version, clientOpId, OP_LIMIT,
					"this network's log already has " + net.version + " ops, the most one network keeps",
					"Export the network, then import the file as a new network.");
		}
		try {
			checkStorage();
		} catch (LimitExceededException e) {
			return OpResult.rejected(net.id, net.version, clientOpId, e.getCode(), e.getMessage(), e.getHint());
		}

		Ran ran = run(net, net.session, op.action(), op.args());
		ActionResult result = ran.result();
		if (!result.isOk()) {
			OpResult rejected = ran.rejected(net.id, net.version, clientOpId);
			net.rejections.put(key(author, clientOpId), rejected);
			return rejected;
		}
		long version = net.version + 1;
		JSONObject resultJson = result.toJSON();
		OpRecord record = new OpRecord(net.id, version, author, clientOpId, op.baseVersion(), op.action(),
				op.args() == null ? null : op.args().toString(), resultJson.toString(), Instant.now());
		try {
			oplog.append(record);
		} catch (RuntimeException e) {
			// the session has an edit the log does not: drop it, the next op reloads from the log
			net.session = null;
			if (!existsQuietly(net.id)) {
				// deleted while this op ran (#1261): say so, not "could not be saved"
				return OpResult.rejected(net.id, -1, clientOpId, UNKNOWN_NETWORK, "network " + net.id + " was deleted",
						null);
			}
			log.warn("network {}: op {} could not be logged", net.id, version, e);
			return OpResult.rejected(net.id, net.version, clientOpId, NOT_COMMITTED,
					"the op could not be saved, so it was not applied", "Send the op again.");
		}
		net.version = version;
		for (Consumer<OpRecord> listener : listeners) {
			try {
				listener.accept(record);
			} catch (RuntimeException e) {
				log.warn("network {}: a listener failed on op {}", net.id, version, e);
			}
		}
		if (snapshotEvery > 0 && version % snapshotEvery == 0) {
			takeSnapshot(net);
		}
		return OpResult.accepted(net.id, version, clientOpId, true, resultJson);
	}

	/**
	 * Stores a snapshot of the open network at its current version. It runs after the op is
	 * committed, so a failure here is only logged: the op stands, and loads replay more ops.
	 */
	private void takeSnapshot(OpenNetwork net) {
		try {
			String content = codec.encode(net.session, this::newSession);
			if (content == null) {
				log.info("network {}: version {} does not survive a snapshot; it loads from its log", net.id,
						net.version);
				return;
			}
			snapshots.save(new Snapshot(net.id, net.version, NetworkSnapshots.FORMAT, content, Instant.now()));
		} catch (IOException | RuntimeException e) {
			log.warn("network {}: no snapshot at version {}: {}", net.id, net.version, e.getMessage());
		}
	}

	/** For tests: takes a snapshot of the network now, on its executor. */
	CompletableFuture<Void> snapshotNow(String networkId) {
		OpenNetwork net = open.get(networkId);
		if (net == null) {
			throw new IllegalArgumentException("network " + networkId + " is not open");
		}
		return CompletableFuture.runAsync(() -> {
			try {
				ensureLoaded(net);
			} catch (LoadException e) {
				throw new IllegalStateException(e.getMessage());
			}
			takeSnapshot(net);
		}, net.executor);
	}

	/** The refused action that {@code op} would run, at the top or inside a batch; null if none. */
	private static String refusedAction(Op op) {
		return actionIn(REFUSED, op);
	}

	/** The action of {@code actions} that {@code op} would run, at the top or inside a batch; null if none. */
	public static String actionIn(Set<String> actions, Op op) {
		if (op.action() != null && actions.contains(op.action())) {
			return op.action();
		}
		if ("batch".equals(op.action()) && op.args() != null) {
			JSONArray calls = op.args().optJSONArray("actions");
			for (int i = 0; calls != null && i < calls.length(); i++) {
				JSONObject call = calls.optJSONObject(i);
				String name = call == null ? null : call.optString("action", null);
				if (name != null && actions.contains(name)) {
					return name;
				}
			}
		}
		return null;
	}
}
