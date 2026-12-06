package unbbayes.gui.medg.ssid.resources;

import java.util.ListResourceBundle;

/**
 * Portuguese texts of the SSID generator's options (issue #688); the keys are in {@link SSIDResources}.
 */
public class SSIDResources_pt extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{ SSIDResources.TITLE, "SSID" },
			{ SSIDResources.CONNECT_DECISIONS, "Ligar automaticamente as instâncias de nós de decisão" },
			{ SSIDResources.ONLY_SAME_RESIDENT,
					"Ligar só os nós de decisão gerados a partir do mesmo nó residente de decisão." },
		};
	}
}
