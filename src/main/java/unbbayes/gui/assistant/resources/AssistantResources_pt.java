package unbbayes.gui.assistant.resources;

import java.util.ListResourceBundle;

/** Textos em português do painel do Assistente UnBBayes (issue #489). */
public class AssistantResources_pt extends ListResourceBundle {

	public Object[][] getContents() {
		return CONTENTS;
	}

	static final Object[][] CONTENTS = {
			{ "menuItem", "Assistente UnBBayes..." },
			{ "title", "Assistente UnBBayes" },
			// configuração
			{ "setupTitle", "Configurar o assistente" },
			{ "setupIntro", "O assistente usa um modelo de linguagem para responder perguntas sobre a sua rede e sobre o UnBBayes. Escolha onde o modelo roda." },
			{ "provider", "Serviço do modelo" },
			{ "model", "Modelo" },
			{ "baseUrl", "Endereço" },
			{ "apiKey", "Chave de API" },
			{ "getKey", "Obter uma chave" },
			{ "installOllama", "Instalar o Ollama" },
			{ "save", "Salvar e começar" },
			{ "cancel", "Cancelar" },
			{ "keyNote", "Salva só neste computador, em {0}, e só você pode lê-la." },
			{ "localNote", "Roda neste computador: a sua rede e as suas perguntas ficam aqui." },
			{ "cloudNote", "Serviço na nuvem: as suas perguntas e os nomes e números da rede são enviados para {0}." },
			{ "ollamaRunning", "O Ollama está rodando com: {0}" },
			{ "ollamaNoModel", "O Ollama está rodando, mas ainda sem modelo. Num terminal: ollama pull llama3.2" },
			{ "ollamaMissing", "O Ollama não está rodando neste computador." },
			{ "incomplete", "Preencha o modelo e, para este serviço, a chave de API." },
			{ "saveFailed", "Não foi possível salvar a configuração: {0}" },
			{ "provider.OLLAMA", "Ollama (neste computador, gratuito)" },
			{ "provider.GEMINI", "Google Gemini (chave gratuita)" },
			{ "provider.GITHUB", "GitHub Models (gratuito, com limite de uso)" },
			{ "provider.OPENAI", "OpenAI (chave paga)" },
			{ "provider.ANTHROPIC", "Anthropic Claude (chave paga)" },
			{ "provider.CUSTOM", "Outro serviço compatível com OpenAI" },
			// conversa
			{ "local", "neste computador" },
			{ "cloud", "nuvem" },
			{ "settings", "Configurar" },
			{ "newChat", "Nova conversa" },
			{ "send", "Enviar" },
			{ "inputHint", "Pergunte sobre a sua rede ou sobre o UnBBayes. Enter envia; Shift+Enter muda de linha." },
			{ "thinking", "Pensando..." },
			{ "you", "Você" },
			{ "assistant", "Assistente" },
			{ "welcome", "Pergunte sobre a rede aberta no editor (\"Qual a chance de câncer de pulmão se o raio X for anormal?\", \"Por que estes nós são independentes?\") ou sobre o UnBBayes (\"Como aprendo uma rede a partir de dados?\"). Tiro todos os números do UnBBayes e só mudo a sua rede depois que você clicar em Aplicar." },
			{ "noNetwork", "Abra ou selecione antes uma rede bayesiana ou um diagrama de influência." },
			{ "switched", "Agora trabalhando em {0}." },
			{ "ran", "Executou {0}" },
			{ "failed", "{0} falhou" },
			{ "unsupportedNumbers", "Não vieram do UnBBayes: {0}. Confira com uma consulta antes de confiar neles." },
			{ "sources", "Fontes" },
			{ "proposalTitle", "Mudanças propostas (nada mudou ainda)" },
			{ "apply", "Aplicar" },
			{ "reject", "Rejeitar" },
			{ "applied", "Aplicado como um passo: Editar > Desfazer volta atrás." },
			{ "rejected", "Rejeitado; nada mudou." },
			{ "compiledMode", "Volte ao modo de edição para aplicar mudanças." },
			{ "error", "O modelo não conseguiu responder: {0}" },
	};
}
