package unbbayes.prs.mln.resources;

import java.util.ListResourceBundle;

/**
 * Texts of the MLN plug-in, in Portuguese. The keys are those of {@link Resources}.
 */
public class Resources_pt extends ListResourceBundle {

	/** @return the key and text pairs */
	@Override
	protected Object[][] getContents() {
		return CONTENTS;
	}

	/** The key and text pairs. */
	static final Object[][] CONTENTS = {
		{ "dbSettingsErrorTitle", "MLN: configurações do banco de dados" },
		{ "dbSettingsError", "Infer executa o Tuffy, que precisa de um servidor de banco de dados PostgreSQL, mas"
				+ " não foi possível ler as configurações dele:\n{0}\n\n"
				+ "Coloque o endereço do servidor (jdbc), o usuário e a senha em\n{1}" },
		{ "dbConnectionErrorTitle", "MLN: sem banco de dados" },
		{ "dbConnectionError", "Infer executa o Tuffy, que precisa de um servidor de banco de dados PostgreSQL.\n"
				+ "Não foi possível conectar a {0} como usuário {1}:\n{2}\n\n"
				+ "Inicie um servidor PostgreSQL ou altere as configurações em\n{3}" },
		{ "dbUserFileHint", "Dica: coloque suas configurações em {0}. Esse arquivo é lido primeiro e mantém sua"
				+ " senha fora da pasta do plug-in." },
		{ "dbScramHint", "O driver PostgreSQL do plug-in não aceita senhas scram-sha-256: dê a este usuário uma"
				+ " senha md5 ou use trust em localhost (veja o tutorial de MLN)." },
	};
}
