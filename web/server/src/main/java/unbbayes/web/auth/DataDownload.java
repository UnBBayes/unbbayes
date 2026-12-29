package unbbayes.web.auth;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import unbbayes.web.access.NetworkMembers;
import unbbayes.web.access.ShareLinks;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;
import unbbayes.web.network.OpResult;
import unbbayes.web.network.Ownership;

/**
 * <i>Download my data</i> (#3825, docs/design/web-sign-in-ux.md §9): one ZIP with {@code data.json}, which holds what the
 * server keeps about the account, and each of its live networks as a {@code .net} file under {@code networks/}. A
 * {@code .net} file holds neither evidence nor where table numbers came from, so what the server keeps of both is in
 * {@code data.json}.
 *
 * <p>The download closes the networks it opened.
 *
 * <p>Secrets are never in it: no token or link secret, no hash and no session id. A network that can't be written is listed
 * with the reason and no file, so that one of them doesn't take the others' place in the download.
 */
@Component
@ConditionalOnSignIn
class DataDownload {

	private static final Logger LOG = LoggerFactory.getLogger(DataDownload.class);

	/** How long one network may take to be written. */
	private static final long SECONDS_PER_NETWORK = 30;

	/** A download opens every network of an account, so the server makes one at a time. */
	private final Semaphore running = new Semaphore(1);

	private final JdbcTemplate jdbc;
	private final UserStore users;
	private final ApiTokens tokens;
	private final NetworkService networks;
	private final ShareLinks links;
	private final NetworkMembers members;

	DataDownload(JdbcTemplate jdbc, UserStore users, ApiTokens tokens, NetworkService networks, ShareLinks links,
			NetworkMembers members) {
		this.jdbc = jdbc;
		this.users = users;
		this.tokens = tokens;
		this.networks = networks;
		this.links = links;
		this.members = members;
	}

	/** Takes the server's one place for a download; give it back with {@link #finished}. */
	boolean start() {
		return running.tryAcquire();
	}

	void finished() {
		running.release();
	}

	/**
	 * The ZIP of one account.
	 *
	 * @param user an account that exists and is not deleted
	 */
	byte[] zip(UUID user) {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
			JSONObject data = account(user);
			data.put("networks", owned(user, zip));
			data.put("deletedNetworks", deleted(user));
			data.put("sharedWithMe", joined(user));
			data.put("signedInSessions", sessions(user));
			data.put("yourEdits", edits(user));
			entry(zip, "data.json", data.toString(2).getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			throw new UncheckedIOException(e); // it is all in memory
		}
		return bytes.toByteArray();
	}

	private JSONObject account(UUID user) {
		JSONObject data = new JSONObject();
		jdbc.query("SELECT display_name, created_at, last_seen_at FROM users WHERE id = ?", rs -> {
			data.put("account", new JSONObject().put("id", user.toString()).put("displayName", rs.getString("display_name"))
					.put("created", text(rs.getTimestamp("created_at").toInstant()))
					.put("lastSeen", text(rs.getTimestamp("last_seen_at").toInstant())));
		}, user);
		JSONArray providers = new JSONArray();
		for (UserStore.Identity identity : users.identities(user)) {
			providers.put(new JSONObject().put("provider", identity.provider()).put("idAtProvider", identity.subject())
					.put("linked", text(identity.linkedAt())));
		}
		data.put("signInMethods", providers);
		JSONArray made = new JSONArray();
		for (ApiTokens.Token token : tokens.list(user)) {
			made.put(new JSONObject().put("name", token.name()).put("scopes", new JSONArray(token.scopes()))
					.put("created", text(token.createdAt())).put("lastUsed", text(token.lastUsedAt()))
					.put("expires", text(token.expiresAt())));
		}
		data.put("apiTokens", made);
		return data;
	}

	/** When each of the account's sign-ins that still count was made and last used; never its id. */
	private JSONArray sessions(UUID user) {
		JSONArray list = new JSONArray();
		jdbc.query("SELECT creation_time, last_access_time, expiry_time FROM spring_session WHERE principal_name = ?"
				+ " AND expiry_time > ? ORDER BY creation_time", rs -> {
					list.put(new JSONObject().put("signedIn", text(Instant.ofEpochMilli(rs.getLong("creation_time"))))
							.put("lastUsed", text(Instant.ofEpochMilli(rs.getLong("last_access_time"))))
							.put("expires", text(Instant.ofEpochMilli(rs.getLong("expiry_time")))));
				}, user.toString(), System.currentTimeMillis());
		return list;
	}

	/**
	 * The account's own edits, network by network, also in networks that are somebody else's. What others did there is their
	 * data: the file does not say who else edits, or how much.
	 */
	private JSONArray edits(UUID user) {
		JSONArray list = new JSONArray();
		Map<String, JSONArray> byNetwork = new HashMap<>();
		jdbc.query("SELECT network_id, action, args, created_at FROM op WHERE author = ? ORDER BY network_id, version", rs -> {
			String network = rs.getString("network_id");
			JSONArray edits = byNetwork.computeIfAbsent(network, id -> {
				JSONArray made = new JSONArray();
				list.put(new JSONObject().put("networkId", id).put("edits", made));
				return made;
			});
			String args = rs.getString("args");
			edits.put(new JSONObject().put("time", text(rs.getTimestamp("created_at").toInstant()))
					.put("action", rs.getString("action")).putOpt("args", args == null ? null : new JSONTokener(args).nextValue()));
		}, Ownership.authorOf(user));
		return list;
	}

	private JSONArray owned(UUID user, ZipOutputStream zip) throws IOException {
		JSONArray list = new JSONArray();
		Set<String> names = new HashSet<>();
		for (NetworkService.Listed network : networks.listOwned(user, Integer.MAX_VALUE)) {
			JSONObject item = new JSONObject().put("id", network.id()).put("name", network.name())
					.put("created", text(network.created())).put("lastChange", text(network.lastChange()));
			JSONArray shared = new JSONArray();
			for (ShareLinks.Link link : links.list(network.id())) {
				shared.put(new JSONObject().put("role", link.role().name().toLowerCase(java.util.Locale.ROOT))
						.put("created", text(link.createdAt())).put("expires", text(link.expiresAt())));
			}
			item.put("shareLinks", shared);
			JSONArray people = new JSONArray();
			for (NetworkMembers.Member member : members.list(network.id())) {
				people.put(new JSONObject().put("name", member.displayName()).put("providers", new JSONArray(member.providers()))
						.put("role", member.role().name().toLowerCase(java.util.Locale.ROOT))
						.put("joined", text(member.addedAt())));
			}
			item.put("people", people);
			// a network that was closed before is closed again, whatever happens in between
			boolean wasOpen = networks.isOpen(network.id());
			try {
				file(network.id(), item, names, zip);
				kept(network.id(), item);
			} finally {
				if (!wasOpen) {
					networks.close(network.id());
				}
			}
			list.put(item);
		}
		return list;
	}

	/** Writes the network's file and names it in {@code item}, or says there why it has none. */
	private void file(String id, JSONObject item, Set<String> names, ZipOutputStream zip) throws IOException {
		try {
			OpResult result = networks.exportNetwork(id, "net").get(SECONDS_PER_NETWORK, TimeUnit.SECONDS);
			if (result.status() != OpResult.Status.ACCEPTED) {
				item.put("problem", result.code() == null ? "busy" : result.code());
				return;
			}
			JSONObject exported = result.result().getJSONObject("data");
			String file = exported.getString("fileName");
			String stem = file.substring(0, file.length() - ".net".length());
			// names that differ only by case are one file on some computers
			for (int n = 2; !names.add(file.toLowerCase(java.util.Locale.ROOT)); n++) {
				file = stem + "-" + n + ".net";
			}
			entry(zip, "networks/" + file, Base64.getDecoder().decode(exported.getString("content")));
			item.put("file", "networks/" + file);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("interrupted", e);
		} catch (ExecutionException | TimeoutException | RuntimeException e) {
			LOG.warn("A network could not be written for its owner's download", e);
			item.put("problem", "failed");
		}
	}

	/** Lists what the server keeps of the network and its file does not hold: the evidence and where table numbers came from. */
	private void kept(String id, JSONObject item) {
		try {
			JSONObject described = read(id, "describe_network", new JSONObject());
			JSONObject found = described.optJSONObject("evidence");
			if (found != null && !found.isEmpty()) {
				item.put("evidence", found);
			}
			// tables nobody has filled in look like any other in the file
			JSONArray defaults = described.optJSONArray("defaultTables");
			if (defaults != null && !defaults.isEmpty()) {
				item.put("defaultTables", defaults);
			}
			JSONObject sources = new JSONObject();
			JSONArray nodes = described.getJSONArray("nodes");
			for (int i = 0; i < nodes.length(); i++) {
				JSONObject node = nodes.getJSONObject(i);
				if (node.has("provenance")) {
					sources.put(node.getString("name"), source(id, node.getString("name")));
				}
			}
			if (!sources.isEmpty()) {
				item.put("tableSources", sources);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("interrupted", e);
		} catch (ExecutionException | TimeoutException | RuntimeException e) {
			LOG.warn("What a network keeps beside its file could not be read for its owner's download", e);
			item.put("keptProblem", "failed");
		}
	}

	/** The source of a node's table and of the rows that have their own, with the parents' states each row is for. */
	private JSONObject source(String id, String node) throws InterruptedException, ExecutionException, TimeoutException {
		JSONObject table = read(id, "get_cpt", new JSONObject().put("node", node));
		JSONObject source = new JSONObject().put("table", table.opt("provenance"));
		JSONArray rows = new JSONArray();
		JSONArray all = table.getJSONArray("rows");
		for (int r = 0; r < all.length(); r++) {
			JSONObject row = all.getJSONObject(r);
			if (row.has("provenance")) {
				rows.put(new JSONObject().put("given", row.get("given")).put("source", row.get("provenance")));
			}
		}
		if (!rows.isEmpty()) {
			source.put("rows", rows);
		}
		return source;
	}

	/** The data of an action that only reads, which fails with a {@code RuntimeException} if the network refuses it. */
	private JSONObject read(String id, String action, JSONObject args)
			throws InterruptedException, ExecutionException, TimeoutException {
		OpResult result = networks.submit(id, new Op("anonymous", null, 0, action, args)).get(SECONDS_PER_NETWORK,
				TimeUnit.SECONDS);
		if (result.status() != OpResult.Status.ACCEPTED) {
			throw new IllegalStateException(action + " answered " + result.status() + " " + result.code());
		}
		return result.result().getJSONObject("data");
	}

	private JSONArray deleted(UUID user) {
		JSONArray list = new JSONArray();
		for (NetworkService.Listed network : networks.listDeleted(Ownership.ofUser(user), Integer.MAX_VALUE)) {
			list.put(new JSONObject().put("id", network.id()).put("name", network.name())
					.put("deleted", text(network.deletedAt())).put("restorableUntil", text(network.restorableUntil())));
		}
		return list;
	}

	/** The networks of others that the account joined: what its list shows of them, not their files. */
	private JSONArray joined(UUID user) {
		Map<String, String> roles = new HashMap<>();
		Map<String, Instant> since = new HashMap<>();
		jdbc.query("SELECT network_id, role, added_at FROM network_members WHERE user_id = ?", rs -> {
			roles.put(rs.getString("network_id"), rs.getString("role"));
			since.put(rs.getString("network_id"), rs.getTimestamp("added_at").toInstant());
		}, user);
		JSONArray list = new JSONArray();
		for (NetworkService.Listed network : networks.listJoined(user, Integer.MAX_VALUE)) {
			list.put(new JSONObject().put("id", network.id()).put("name", network.name()).put("role", roles.get(network.id())).put("joined", text(since.get(network.id()))));
		}
		return list;
	}

	private static String text(Instant time) {
		return time == null ? null : time.toString(); // org.json leaves a null value out
	}

	private static void entry(ZipOutputStream zip, String name, byte[] content) throws IOException {
		zip.putNextEntry(new ZipEntry(name));
		zip.write(content);
		zip.closeEntry();
	}
}
