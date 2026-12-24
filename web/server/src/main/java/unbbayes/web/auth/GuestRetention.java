package unbbayes.web.auth;

import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.IntSupplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import unbbayes.web.network.NetworkService;

/**
 * Deletes guests' networks some days after their last edit, once an hour (login ADR docs/design/web-login.md §4, #1348),
 * and networks from before accounts as many days after their grace period, if nobody claimed them (§3, #1349).
 * Only with sign-in on: with it off no guest can reach their networks, so none is deleted for not being used.
 */
@Component
@ConditionalOnSignIn
class GuestRetention {

	private static final Logger LOG = LoggerFactory.getLogger(GuestRetention.class);

	private final NetworkService networks;
	/** When networks from before accounts stop opening by their link; null while no date is set. */
	private final Instant graceEnd;
	private final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor(
			Thread.ofPlatform().daemon().name("guest-retention").factory());

	GuestRetention(NetworkService networks, AuthProperties auth) {
		this.networks = networks;
		this.graceEnd = auth.legacyGraceEnd().orElse(null);
	}

	@PostConstruct
	void start() {
		if (graceEnd == null) {
			LOG.warn("Networks from before accounts open by their link with no end: set unbbayes.web.auth.legacy-grace-end");
		} else if (Instant.now().isBefore(graceEnd)) {
			LOG.info("Networks from before accounts open by their link until {}", graceEnd);
		} else {
			// a wrong year looks just like this, and it is the one setting that can delete people's networks
			LOG.warn("Networks from before accounts no longer open by their link: unbbayes.web.auth.legacy-grace-end, {}, has "
					+ "passed. Those that nobody claims are deleted from {} on. If the date is wrong, correct it and restart",
					graceEnd, networks.legacyNetworksDeletedFrom(graceEnd));
		}
		clock.scheduleWithFixedDelay(this::run, 1, 60, TimeUnit.MINUTES);
	}

	/** Both clean-ups, now. */
	void run() {
		run("guests' networks that were not edited for as long as they are kept", networks::expireGuestNetworks);
		if (graceEnd != null) {
			run("networks from before accounts that nobody claimed", () -> networks.expireLegacyNetworks(graceEnd));
		}
	}

	/** One clean-up; if it fails, the other still runs. */
	private static void run(String what, IntSupplier cleanUp) {
		try {
			int deleted = cleanUp.getAsInt();
			if (deleted > 0) {
				LOG.info("Deleted {} {}", deleted, what);
			}
		} catch (RuntimeException e) {
			LOG.warn("Deleting {} failed; it is tried again in an hour", what, e);
		}
	}

	@PreDestroy
	void stop() {
		clock.shutdownNow();
	}
}
