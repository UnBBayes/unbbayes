package unbbayes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

/** The visit counter is off unless a deployment sets its address (#1398). */
class InfoAnalyticsTest {

	private static InfoController controller(String analytics) {
		DefaultListableBeanFactory none = new DefaultListableBeanFactory();
		ObjectProvider<org.springframework.boot.info.BuildProperties> build = none.getBeanProvider(
				org.springframework.boot.info.BuildProperties.class);
		ObjectProvider<unbbayes.web.network.NetworkService> networks = none.getBeanProvider(
				unbbayes.web.network.NetworkService.class);
		return new InfoController(build, none.getBeanProvider(unbbayes.web.auth.AuthProperties.class), networks, analytics, true);
	}

	@Test
	void isOffByDefaultAndWhenBlank() {
		assertFalse(controller("").info().containsKey("analytics"));
		assertFalse(controller("   ").info().containsKey("analytics"));
		assertFalse(controller(null).info().containsKey("analytics"));
	}

	@Test
	void reportsTheAddressOnlyWhenSet() {
		assertEquals("https://unbbayes-web.goatcounter.com/count",
				controller(" https://unbbayes-web.goatcounter.com/count ").info().get("analytics"));
		assertTrue(controller("https://x.example/count").info().containsKey("analytics"));
	}

	@Test
	void theShippedDefaultIsEmpty() throws Exception {
		java.util.Properties p = new java.util.Properties();
		try (java.io.InputStream in = getClass().getResourceAsStream("/application.properties")) {
			p.load(in);
		}
		assertEquals("", p.getProperty("unbbayes.web.analytics.goatcounter"));
	}
}
