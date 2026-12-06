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
- **Você aprova cada mudança.** As mudanças sugeridas só acontecem quando você clica em
  **Aplicar**. Elas formam um passo só, e **Editar > Desfazer** desfaz tudo.
- **Ele cita a documentação** deste site.

Por enquanto, o assistente só aparece nas versões de desenvolvimento: as versões lançadas ainda
não mostram esse item do menu. Para testá-lo numa versão lançada, inicie o UnBBayes com
`-Dunbbayes.assistant=true`.

Para abrir, use **Ajuda > Assistente UnBBayes...**. Na primeira vez, escolha o serviço:

- o **Ollama** neste computador, gratuito, e a rede não sai do computador;
- o **Google Gemini**, com uma chave gratuita;
- o **GitHub Models**;
- uma chave paga.

A chave fica só no seu computador, em `~/.unbbayes/assistant.properties`.

![Conversa com o assistente](../assets/user-guide/assistant-chat-pt-light.png)

*Captura com respostas de modelo roteirizadas. O número vem de uma consulta real do UnBBayes.*

Mais detalhes na [página em inglês](../user-guide/assistant.md).
