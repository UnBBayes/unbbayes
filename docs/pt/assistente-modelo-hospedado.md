# Usar um modelo hospedado com o assistente

*In English: [Use a hosted model with the assistant](../user-guide/assistant-hosted.md).*

!!! warning "Prévia"
    Por enquanto, o [Assistente UnBBayes](assistente.md) aparece nas versões de desenvolvimento e nas versões alfa e
    beta.

O assistente precisa de um modelo de linguagem. Se este computador não consegue rodar um, um serviço hospedado
consegue: o Google Gemini, a OpenAI, a Anthropic ou outro compatível, cada um com a sua própria chave. Esta página mostra
como configurar o Gemini, o que sai do seu computador e quais limites você pode encontrar.

O UnBBayes nunca escolhe por você um serviço na nuvem. Se o Ollama não está rodando neste computador, nenhum serviço
vem selecionado até você escolher um.

!!! danger "Duas coisas que você precisa saber antes de usar o Gemini"
    **No Espaço Econômico Europeu, na Suíça ou no Reino Unido, você precisa de uma chave paga.** Os
    [termos do Google](https://aistudio.google.com/docs/terms) só permitem o serviço pago em aplicativos oferecidos a
    pessoas de lá.

    **No nível gratuito, não use uma rede com dados confidenciais.** O Google usa o que você envia, e as respostas, para melhorar os produtos dele, e
    revisores humanos podem ler esse conteúdo. Os termos do Google pedem para não enviar informações sensíveis,
    confidenciais ou pessoais. Com um modelo que o [Ollama](assistente.md) roda no seu próprio computador, a
    sua rede e as suas perguntas ficam nele.

    A tela de configuração mostra os dois avisos quando você escolhe o Gemini.

O que esta página diz sobre o Google vem das páginas do próprio Google, lidas em 23/12/2026. Os serviços mudam os
termos, os preços e os limites, então confira as páginas dos links.

## Antes de começar

Os [termos do Google](https://aistudio.google.com/docs/terms) para a API do Gemini, em resumo:

- Você precisa ter 18 anos ou mais.
- A API é para uso profissional ou comercial, não para uso como consumidor.
- Você não pode usá-la na prática clínica nem para dar orientação médica. O UnBBayes vem com redes de exemplo da área
  médica; elas são para aprender.
- Ela é só para quem está numa [região disponível](https://aistudio.google.com/docs/available-regions).
- No Espaço Econômico Europeu, na Suíça e no Reino Unido, você precisa de uma chave paga: a de um projeto do Google
  Cloud com faturamento ativo.

## Configure o Gemini

1. Na tela de configuração do assistente, escolha o **Google Gemini** como serviço. Se você já usa outro serviço,
   clique antes em **Configurar**. Leia os dois avisos que aparecem.
2. Clique em **Obter uma chave**. O Google AI Studio abre no navegador. Entre e aceite os termos; um usuário novo
   recebe um projeto e uma chave automaticamente. Se não for o seu caso, crie uma chave na página **API Keys**.
   Para o serviço pago, o projeto da chave precisa de [faturamento](https://aistudio.google.com/docs/billing).
3. Copie a chave para **Chave de API** e deixe o modelo como está: `gemini-3.5-flash-lite`.
4. Clique em **Salvar e começar**.

Se a primeira mensagem disser que a chave foi recusada, espere um minuto e envie de novo: o Google diz que uma chave
nova pode levar até um minuto para funcionar.

Para a **OpenAI** ou a **Anthropic**, os passos são os mesmos, com uma chave paga. Outro serviço compatível com a
OpenAI também pede o endereço.

## Proteja a sua chave

- O UnBBayes salva a chave só neste computador, em `~/.unbbayes/assistant.properties`, como texto simples. No macOS e
  no Linux, só a sua conta de usuário lê o arquivo. No Windows, ele fica na sua pasta de usuário.
- A chave só é enviada ao endereço do serviço que aparece na tela de configuração.
- Não compartilhe esse arquivo nem o coloque num repositório. As conversas que você salva não têm a chave.
- Se a chave vazar, crie outra, salve em **Configurar** e depois apague a antiga.

## O que é enviado

O UnBBayes não envia nada antes de você mandar uma mensagem. Depois, o serviço recebe um ou mais pedidos, cada um com:

| O quê | Quando |
|---|---|
| As suas mensagens nesta conversa e as respostas do assistente | em todo pedido |
| As instruções do assistente, o idioma da sua interface e a lista de ferramentas dele | em todo pedido |
| A lição e o passo em que você está | durante uma lição |
| O nome da rede, os nós, estados, arcos, descrições, posições, notas sobre a origem dos números e as evidências | quando o modelo lê a sua rede, o que acontece na maioria das perguntas sobre ela |
| Tabelas e probabilidades calculadas | quando o modelo pede |
| As mudanças que o assistente fez, e se você as desfez | depois de feitas |
| Trechos das páginas de ajuda deste site | quando combinam com a sua pergunta, ou quando o modelo pesquisa a ajuda |
| O nome do modelo e a sua escolha em **Raciocínio do modelo** | em todo pedido (o raciocínio, só se você escolheu um) |

- **Vai acumulando.** O que entra na conversa é enviado de novo em cada pedido seguinte. **Nova conversa** começa uma
  conversa vazia, e mandar uma mensagem na janela de outra rede também.
- **Não é enviado:** o nome e a pasta do arquivo da rede, outras redes abertas ou outros arquivos. O texto que você
  escreveu na rede, como uma descrição, faz parte dela e é enviado.
- **O seu endereço na internet:** como em qualquer site, o serviço vê o endereço de onde você se conecta.
- **A pesquisa na ajuda roda no seu computador.** O UnBBayes baixa o índice de pesquisa deste site, em `unbbayes.org`;
  a sua pergunta e a chave não vão para lá.

O teste `HostedProviderRequestTest` confere no código os pontos principais: nada sai antes da primeira mensagem, a
chave só vai para o serviço, a rede vai quando o modelo a lê, e caminhos de arquivos nunca vão.

## O que o Google faz com isso

| | Nível gratuito* | Pago (um projeto com faturamento) |
|---|---|---|
| Usado para melhorar os produtos do Google | sim | não |
| Revisores humanos podem ler | sim; antes, o Google separa o conteúdo da sua conta, chave e projeto | não para melhorar produtos |
| Guardado para detectar abusos | 55 dias | por tempo limitado |

\* No Espaço Econômico Europeu, na Suíça e no Reino Unido, os termos do Google aplicam as regras de dados do nível pago
também ao uso gratuito: veja [Antes de começar](#antes-de-começar).

Fontes: os [termos](https://aistudio.google.com/docs/terms), os
[preços](https://aistudio.google.com/docs/pricing#gemini-3.5-flash-lite) e as
[políticas de uso](https://aistudio.google.com/docs/usage-policies) do Google. As políticas de uso dão os 55 dias sem dizer se o
nível pago é diferente. Nos dois casos, funcionários autorizados do Google podem examinar um projeto sinalizado por abuso. Para outro serviço, leia os termos dele.

## Limites

O Google limita os pedidos por minuto, os tokens de entrada (pedaços de texto) por minuto e os pedidos por dia.

- **Os seus números estão no AI Studio.** A [página de limites](https://aistudio.google.com/docs/rate-limits) do Google
  não traz números do nível gratuito para o `gemini-3.5-flash-lite`; veja
  [os seus limites](https://aistudio.google.com/rate-limit).
- **Eles valem por projeto**, não por chave: uma segunda chave no mesmo projeto não aumenta nada.
- **A contagem diária recomeça à meia-noite no horário do Pacífico** (Califórnia).
- **Uma mensagem pode usar vários pedidos:** um a cada vez que o modelo usa as ferramentas, até cerca de 40. Montar
  uma rede usa mais do que uma pergunta simples.

Quando algo dá errado, o assistente diz que o modelo não conseguiu responder e dá o motivo, em inglês:

| A mensagem diz | O que fazer |
|---|---|
| "too many requests (a rate or free-tier limit)" | Pedidos demais. Espere um minuto e envie de novo. |
| "the daily request limit is used up" | O limite do dia acabou. Espere passar a meia-noite no horário do Pacífico, ou use o Ollama. |
| "the service is busy" | O Google está sobrecarregado. Tente de novo em um minuto. |
| "error 400 (Please pass a valid API key)" | A chave está errada, talvez copiada pela metade. Cole de novo em **Configurar**. |
| "the key was refused" | A chave foi recusada. Uma chave nova pode levar um minuto para funcionar. Se continuar, confira em **Configurar**. |
| "the model or address was not found" | Modelo ou endereço não encontrado. Confira o nome do modelo em **Configurar**. |

## Como ele se sai

Rodamos as nossas 98 tarefas cinco vezes com o `gemini-3.5-flash-lite` no nível gratuito, de 22 a 26 de dezembro de 2026.
Ele passou em 378 das 444 tarefas que puderam ser avaliadas (85%), em geral em cerca de 5 segundos. Outras 46 se perderam,
quase todas pelo limite diário.

- **Perguntas sobre uma rede:** acertou todas as 50 sobre probabilidades e 33 de 36 sobre quais nós influenciam quais.
- **Montar uma rede: peça a rede inteira de uma vez.** Assim ele passou em 8 de 10 vezes. Montando junto com você, passo a
  passo, passou em 0 de 42: o erro mais comum foi preencher as tabelas antes de perguntar os seus números.
- **Confira cada tabela que ele preenche, também quando os números são seus.** Em três das nossas tarefas, ele gravou os números
  trocados em 7 de 14 vezes, e mesmo assim a resposta os mostrava na ordem certa ([#4387](https://github.com/UnBBayes/unbbayes/issues/4387)).

As ferramentas fazem a diferença: em 22 perguntas avaliadas dos dois jeitos, ele acertou 21 com as ferramentas do UnBBayes e
14 sem elas. Ainda não medimos a versão mais nova do assistente com o Gemini.
Os detalhes estão em [Assistant evaluation](../developer/assistant-evaluation.md) (em inglês).
