package unbbayes.assistant;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The models that UnBBayes made Ollama load, to unload them when nobody needs them any more (issue
 * #3203). Ollama keeps the state of every conversation in memory until it unloads the model: with
 * qwen3.5:9b, ten built networks took it from 8 to 28 GB, and unloading freed all of it.
 * <p>
 * Every {@link ChatClient} says when its conversation starts, answers and ends. When the last
 * conversation with a model ends, or UnBBayes closes, the model is unloaded, on another thread, but
 * only if all of this holds:
 * <ul>
 * <li>Ollama runs on this computer;</li>
 * <li>the model wasn't loaded before UnBBayes asked for it;</li>
 * <li>the user hasn't set Ollama to keep its models loaded for good;</li>
 * <li>nobody else was seen to use it since: Ollama says until when it keeps a model, and each use moves
 * that time. We look before each of our requests and before unloading. If the time isn't where our own last
 * answer put it, or can't be read, the model stays. A use that ends while we wait for an answer isn't seen,
 * because our answer moves the time again.</li>
 * </ul>
 * An answer another program is waiting for is not cut: Ollama unloads after it. Nothing here is
 * ever said to the user, because Ollama frees the memory by itself after a few minutes.
 */
final class LoadedModels {

	/** The models of this UnBBayes. */
	static final LoadedModels SHARED = new LoadedModels();

	/** Time limit of each request to unload. */
	private static final int TIMEOUT_MS = 2000;
	/** How long closing UnBBayes may wait, for all models together. */
	static final long CLOSING_MS = 1500;
	/** How far Ollama's time may be from ours before it counts as somebody else's use. */
	private static final Duration TOLERANCE = Duration.ofSeconds(3);
	/** A user who has Ollama keep its models longer than this wants them kept (its setting is -1 for always). */
	private static final Duration FOR_GOOD = Duration.ofDays(1);

	/** A model in use, by its server and name. */
	private static final class Use {
		private final Transport transport;
		private final String root;
		private final String model;
		private int conversations;
		/** Our requests that Ollama is answering now. */
		private int running;
		/** How long Ollama keeps the model after a use; null if it isn't ours or that isn't known. */
		private Duration kept;
		/** The end of our last request. */
		private Instant lastUse;

		Use(Transport transport, String root, String model) {
			this.transport = transport;
			this.root = root;
			this.model = model;
		}
	}

	private final Map<String, Use> uses = new HashMap<String, Use>();
	/** The unloading going on, or null: a new conversation waits for it, or it would find the old model. */
	private Thread unloading;
	private boolean hooked;

	private static String key(String root, String model) {
		return root + " " + model;
	}

	/**
	 * A conversation starts with a model.
	 *
	 * @param ps Ollama's {@code /api/ps} right after we made it load the model; null if it was loaded before
	 */
	synchronized void started(Transport transport, String root, String model, Transport.Response ps) {
		Use use = uses.computeIfAbsent(key(root, model), k -> new Use(transport, root, model));
		use.conversations++;
		if (ps != null && isThisComputer(root)) {
			use.lastUse = Instant.now(); // we just loaded it
			Instant until = until(ps, model);
			Duration kept = until == null ? null : Duration.between(use.lastUse, until);
			use.kept = kept == null || kept.compareTo(FOR_GOOD) > 0 ? null : kept;
			if (!hooked) {
				hooked = true;
				Runtime.getRuntime().addShutdownHook(new Thread(this::closing, "UnBBayes assistant unload"));
			}
		}
	}

	/**
	 * A request to the model is about to start: our answer will move the time that Ollama keeps the model until, so
	 * this is the last chance to see that somebody else used it since our last one. Then the model isn't ours any more.
	 */
	void using(String root, String model) {
		Use use;
		synchronized (this) {
			use = uses.get(key(root, model));
			if (use == null || use.running++ > 0 || use.kept == null) {
				return; // while another request of ours runs, the time says nothing
			}
		}
		boolean ours;
		try {
			Transport.Response ps = ps(use); // not while holding the lock: closing UnBBayes needs it
			// gone after a pause: our request loads it again
			ours = OllamaApi.loadedContext(ps, model) == 0 || isWhereWeLeftIt(use, ps);
		} catch (IOException | RuntimeException e) {
			ours = false;
		}
		if (!ours) {
			synchronized (this) {
				use.kept = null;
			}
		}
	}

	/** A request to the model ended. */
	synchronized void used(String root, String model) {
		Use use = uses.get(key(root, model));
		if (use != null) {
			use.running = Math.max(0, use.running - 1);
			use.lastUse = Instant.now();
		}
	}

	/** Whether Ollama keeps the model until the time that our own last use gave it. */
	private static boolean isWhereWeLeftIt(Use use, Transport.Response ps) {
		Instant until = until(ps, use.model);
		return until != null && Duration.between(use.lastUse.plus(use.kept), until).abs().compareTo(TOLERANCE) <= 0;
	}

	/** A conversation with the model ended; the last one unloads it, without waiting. */
	synchronized void ended(String root, String model) {
		Use use = uses.get(key(root, model));
		if (use == null || --use.conversations > 0) {
			return;
		}
		uses.remove(key(root, model));
		if (use.kept != null) {
			final Thread before = unloading;
			unloading = new Thread(() -> {
				join(before, 0);
				unload(use);
			}, "UnBBayes assistant unload");
			unloading.setDaemon(true);
			unloading.start();
		}
	}

	/** Waits until a model that is being unloaded is gone, for a few seconds at most. */
	void settle() {
		Thread going;
		synchronized (this) {
			going = unloading;
		}
		join(going, 3L * TIMEOUT_MS);
	}

	/** Unloads what is ours when UnBBayes closes, and waits {@value #CLOSING_MS} ms at most. */
	void closing() {
		Thread all = new Thread(() -> {
			Use[] left;
			synchronized (this) {
				left = uses.values().toArray(new Use[0]);
				uses.clear();
			}
			for (Use use : left) {
				if (use.kept != null) {
					unload(use);
				}
			}
		}, "UnBBayes assistant unload");
		all.setDaemon(true);
		all.start();
		join(all, CLOSING_MS);
	}

	private static void join(Thread thread, long ms) {
		if (thread != null) {
			try {
				thread.join(ms);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}

	/** Unloads the model if only we used it, and waits until Ollama no longer lists it. */
	private static void unload(Use use) {
		try {
			if (!isWhereWeLeftIt(use, ps(use))) {
				return; // gone already, or somebody else's use moved the time
			}
			use.transport.send("POST", use.root + "/api/generate", Collections.<String, String>emptyMap(),
					new JSONObject().put("model", use.model).put("keep_alive", 0).toString(), TIMEOUT_MS);
			for (int i = 0; i < 10 && until(ps(use), use.model) != null; i++) {
				TimeUnit.MILLISECONDS.sleep(200);
			}
		} catch (IOException | RuntimeException e) {
			// Ollama is gone or busy: it frees the memory by itself later
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private static Transport.Response ps(Use use) throws IOException {
		return use.transport.send("GET", use.root + "/api/ps", Collections.<String, String>emptyMap(), null, TIMEOUT_MS);
	}

	/** Until when Ollama keeps the model, or null if it isn't loaded or the answer doesn't say. */
	private static Instant until(Transport.Response ps, String model) {
		try {
			JSONArray models = ps.getStatus() != 200 ? null : new JSONObject(ps.getBody()).optJSONArray("models");
			for (int i = 0; models != null && i < models.length(); i++) {
				JSONObject loaded = models.getJSONObject(i);
				if (OllamaApi.isNamed(loaded, model)) {
					return OffsetDateTime.parse(loaded.optString("expires_at", "")).toInstant();
				}
			}
		} catch (JSONException | DateTimeParseException e) {
			// unclear: not ours to unload
		}
		return null;
	}

	/** True for an address of this computer. */
	static boolean isThisComputer(String root) {
		try {
			String host = new java.net.URL(root).getHost();
			return "localhost".equalsIgnoreCase(host) || host.startsWith("127.") || "[::1]".equals(host);
		} catch (java.net.MalformedURLException e) {
			return false;
		}
	}
}
