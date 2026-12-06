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

Para abrir, use **Ajuda > Assistente UnBBayes...**. Ele abre como um painel à direita da
janela principal. **Soltar**, no topo do painel, leva o assistente para uma janela própria, e
**Fixar** o traz de volta.

Se nenhuma rede estiver aberta, o assistente começa uma nova. Peça, por exemplo: "Crie uma rede
média e me ensine a montá-la." Ele monta a rede em passos: os nós, as setas e as tabelas, e
explica antes de cada passo por que e como fazer à mão. Cada passo tem seu cartão com
**Desfazer**. Os números das tabelas são ilustrativos.

![O assistente fixado à direita, depois de montar a rede do gramado molhado](../assets/user-guide/assistant-docked-pt-light.png)

Na primeira vez, escolha o serviço:

- o **Ollama** neste computador, gratuito, e a rede não sai do computador;
- o **Google Gemini**, com uma chave gratuita;
- o **GitHub Models**;
- uma chave paga.

A chave fica só no seu computador, em `~/.unbbayes/assistant.properties`.

![Conversa com o assistente](../assets/user-guide/assistant-chat-pt-light.png)

*Captura com respostas de modelo roteirizadas. Os números vêm de consultas reais do UnBBayes.*

Mais detalhes na [página em inglês](../user-guide/assistant.md).
