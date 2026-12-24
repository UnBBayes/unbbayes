package unbbayes.web.auth;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import unbbayes.web.network.NetworkService;

/**
 * Deletes guests' networks some days after their last edit, once an hour (login ADR docs/design/web-login.md §4, #1348).
 * Only with sign-in on: with it off no guest can reach their networks, so none is deleted for not being used.
 */
@Component
@ConditionalOnSignIn
class GuestRetention {

	private static final Logger LOG = LoggerFactory.getLogger(GuestRetention.class);

	private final NetworkService networks;
	private final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor(
			Thread.ofPlatform().daemon().name("guest-retention").factory());

	GuestRetention(NetworkService networks) {
		this.networks = networks;
	}

	@PostConstruct
	void start() {
		clock.scheduleWithFixedDelay(this::run, 1, 60, TimeUnit.MINUTES);
	}

	private void run() {
		try {
			int deleted = networks.expireGuestNetworks();
			if (deleted > 0) {
				LOG.info("Deleted {} guests' networks that were not edited for as long as they are kept", deleted);
			}
		} catch (RuntimeException e) {
			LOG.warn("Deleting guests' old networks failed; it is tried again in an hour", e);
		}
	}

	@PreDestroy
	void stop() {
		clock.shutdownNow();
	}
}
