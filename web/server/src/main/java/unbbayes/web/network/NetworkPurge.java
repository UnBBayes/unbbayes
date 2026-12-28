package unbbayes.web.network;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import unbbayes.web.HourlyCleanUp;

/** Removes for good the networks that were deleted longer ago than they can be restored (#1283), once an hour. */
@Component
@Order(HourlyCleanUp.NETWORKS)
class NetworkPurge implements HourlyCleanUp.Task {

	private final NetworkService networks;

	NetworkPurge(NetworkService networks) {
		this.networks = networks;
	}

	@Override
	public void cleanUp() {
		networks.purgeExpired();
	}
}
