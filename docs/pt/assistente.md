# O Assistente UnBBayes

!!! warning "Prévia"
    O assistente é novo e ainda não está numa versão lançada (issues #488 e #489). Ele precisa
    de um modelo de linguagem, no seu computador ou num serviço na nuvem, e pode errar. Os
    números são todos calculados pelo UnBBayes. Se o assistente citar um número que nenhuma
    ferramenta do UnBBayes produziu, o painel marca o número em vermelho.

O assistente é um tutor ao lado do editor. Pergunte sobre a rede aberta ("Qual a chance de
câncer de pulmão se o raio X for anormal?") ou sobre o UnBBayes ("Como aprendo uma rede a
partir de dados?").

- **Os números vêm do UnBBayes.** Para responder, ele faz consultas, lê tabelas e calcula
  d-separação e utilidades esperadas, e mostra o que executou.
- **As mudanças acontecem na sua rede, e um clique desfaz.** Quando você pede uma mudança, o
  assistente faz na hora. Um cartão na conversa diz o que mudou ("Nó Fever adicionado",
  "Ligação B → Fever criada") e os nós alterados ficam selecionados no grafo. **Desfazer** no
  cartão volta atrás; **Editar > Desfazer** faz o mesmo. Um cartão que removeu algo fica
  vermelho.
- **Prefere aprovar antes?** Marque **Perguntar antes de mudar a minha rede** em
  **Configurar**: as mudanças só acontecem quando você clica em **Aplicar**.
- **Ele cita a documentação** deste site.

Para abrir, use **Ajuda > Assistente UnBBayes...**. Na primeira vez, escolha o serviço:

- o **Ollama** neste computador, gratuito, e a rede não sai do computador;
- o **Google Gemini**, com uma chave gratuita;
- o **GitHub Models**;
- uma chave paga.

A chave fica só no seu computador, em `~/.unbbayes/assistant.properties`.

![Conversa com o assistente](../assets/user-guide/assistant-chat-pt-light.png)

*Captura com respostas de modelo roteirizadas. Os números vêm de consultas reais do UnBBayes.*

Mais detalhes na [página em inglês](../user-guide/assistant.md).
