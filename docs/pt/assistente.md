# O Assistente UnBBayes

!!! warning "Prévia"
    O assistente é novo e ainda não está numa versão lançada (issues #488 e #489). Ele precisa de
    um modelo de linguagem, no seu computador ou num serviço na nuvem, e pode errar. O UnBBayes
    calcula as probabilidades com os números das tabelas da rede. Numa tabela que o assistente
    preenche, eles são estimativas dele. Se o assistente citar um número que nenhuma ferramenta do
    UnBBayes produziu, o painel marca o número em vermelho.

O assistente é um ajudante prático ao lado do editor, que trabalha na sua janela. Ele monta
ou corrige a sua rede, preenche tabelas e mostra como as evidências mudam as probabilidades,
um passo de cada vez, explicando cada passo. Peça "Se o raio X for anormal, qual a chance de
câncer de pulmão? Me mostre." e ele marca a evidência na sua janela, propaga e explica o que
mudou. Perguntas gerais ficam para o seu chat de costume; este é para fazer o trabalho no
UnBBayes.

- **Os números vêm do UnBBayes.** Para responder, ele faz consultas, lê tabelas e calcula
  d-separação e utilidades esperadas, e mostra o que executou.
- **Ele mostra, não só conta.** Para mostrar o efeito de uma evidência, ele compila a rede,
  marca a evidência na sua janela e propaga. Um cartão azul diz o que ele marcou, e **Limpar**
  no cartão volta às probabilidades a priori.
- **As mudanças acontecem na sua rede, e um clique desfaz.** Quando você pede uma mudança, o
  assistente faz na hora. Um cartão na conversa diz o que mudou ("Nó Fever adicionado",
  "Ligação B → Fever criada") e os nós alterados ficam selecionados no grafo. **Desfazer** no
  cartão volta atrás; **Editar > Desfazer** faz o mesmo. Um cartão que removeu algo fica
  vermelho. Os cartões de uma conversa anterior, por exemplo antes de você trocar de rede ou mudar a
  configuração, não têm mais **Desfazer** nem **Limpar**, e dizem isso. Na janela daquela rede,
  **Editar > Desfazer** desfaz a última mudança dela, e **Reiniciar as crenças** limpa as evidências.
- **Prefere aprovar antes?** Marque **Perguntar antes de mudar a minha rede** em
  **Configurar**: as mudanças só acontecem quando você clica em **Aplicar**.
- **Lento com um modelo local?** Em **Configurar**, escolha **Desligado (mais rápido)** em
  **Raciocínio do modelo**. Modelos que raciocinam antes de responder, como o qwen3 no Ollama,
  respondem bem mais rápido (qwen3:8b: cerca de 1 s em vez de 14 s por resposta), mas erram mais
  as perguntas difíceis, como d-separação. **Padrão do modelo** deixa a escolha com o modelo. Nem
  todo serviço aceita todos os níveis.
- **Ele cita a documentação** deste site.

Por enquanto, o assistente aparece nas versões de desenvolvimento e nas versões alfa e beta (como a
4.46.66-alpha1): as versões finais e as candidatas ainda não o mostram. Para testá-lo numa delas,
inicie o UnBBayes com `-Dunbbayes.assistant=true`.

Para abrir, clique no botão de brilho ao lado da Ajuda na barra de ferramentas, ou use
**Ajuda > Assistente UnBBayes...**. Ele abre como um painel à direita da
janela principal. **Soltar**, no topo do painel, leva o assistente para uma janela própria, e
**Fixar** o traz de volta.

Uma conversa nova oferece três perguntas sugeridas, como botões acima da caixa de mensagem, por
exemplo **Mostre como as evidências mudam as probabilidades nesta rede.** Clique numa para
enviá-la, ou chegue nela com **Tab** e envie com **Espaço**. Leitores de tela como o VoiceOver as
leem como botões. Elas somem quando você envia uma mensagem, e **Nova conversa** as traz de volta.

Se nenhuma rede estiver aberta, o assistente começa uma nova. Peça, por exemplo: "Monte uma rede
sobre por que a grama está molhada: chuva ou irrigador." Ele cria os nós e as setas, preenche cada
tabela com estimativas próprias e mostra o resultado na janela, compilado, com as barras. Depois diz
o que fez, em geral com uma lista **O que preenchi**, com cada tabela em palavras; uma linha
**Experimente** com algo para clicar; e uma pergunta, se você quer mudar algum número, acrescentar
um nó ou passar pelas tabelas passo a passo. As estimativas ficam marcadas como do assistente (fonte
*llm*); mude qualquer uma no editor de tabelas ou pedindo a ele.

**Olhe cada tabela antes de usar a rede.** Os números são sempre estimativas do próprio assistente,
mesmo quando ele não avisa. Leia-os na rede, não na resposta. Um modelo pode preencher números que
não fazem sentido, e a rede compila mesmo assim. Clique em **Retornar ao modo de edição** e depois
no nó. Na rede da grama molhada, a chance de a grama estar molhada com chuva e irrigador tem de ser
pelo menos tão alta quanto com só um dos dois. Se não for, digite você mesmo os
números certos na tabela. Quando você pede para mudar uma linha, o assistente às vezes muda outras
tabelas também.

Um modelo pequeno às vezes para antes de preencher todas as tabelas. O assistente então o manda
terminar, até cinco vezes, e ele mesmo organiza e compila a rede se só faltar isso. Se mesmo assim a
rede não ficar pronta, a resposta termina com os nós que ainda precisam de tabela: peça por eles ou
preencha você. Isso vale quando você deixa os números com ele. Se o pedido falar de números ou
tabelas, por exemplo "eu dou os números" ou "não invente nenhum", ou pedir para aprender, as perguntas
dele chegam a você.

Para aprender a montar, diga isso: "Crie uma rede média e me ensine a montá-la, passo a passo", ou
marque **Passo a passo** abaixo da caixa de mensagem. Aí ele monta a rede em passos: os nós, as setas
e as tabelas, e explica antes de cada passo por que e como fazer à mão. Cada passo tem seu cartão
com **Desfazer**. Os números das tabelas são decisão sua: ele pergunta sobre uma tabela por vez, com
a sugestão dele, e só os escreve depois que você concorda.

No seu próprio modelo, o assistente não inventa números: ele pergunta. Peça "Me ajude a preencher a
tabela de WetGrass" e ele faz uma pergunta simples por vez, como "Em 100 dias de chuva, em quantos a
grama fica molhada?", e escreve cada resposta na tabela antes de passar à linha seguinte. Para um nó
com três ou mais pais, ele oferece um atalho: **noisy-OR** (um número por causa, "em 100 casos só com
esta causa, em quantos o efeito aparece?", mais um para nenhuma delas, o *vazamento*), ou **uma linha
usual mais as exceções**. Os números da tabela são sempre os seus. Para efeitos com mais de dois
estados, use o [plug-in Noisy-MAX](tabela-noisy-max.md).

![O assistente fixado à direita, depois de montar a rede do gramado molhado](../assets/user-guide/assistant-docked-pt-light.png)

O texto do assistente aparece enquanto ele escreve, em cinza até a resposta ficar completa;
então o painel confere os números e mostra a resposta inteira.

**Passo a passo**, embaixo da caixa de mensagem, faz o assistente pausar depois de cada mudança
e de cada resultado que ele mostra na sua janela. Olhe a janela, leia a explicação e clique em
**Próximo** para continuar, ou digite uma pergunta. O UnBBayes lembra a sua escolha; de início,
fica desligado.

![O assistente acrescentou o nó Fever e pausou; o botão Próximo espera](../assets/user-guide/assistant-step-by-step-pt-light.png)

Enquanto o assistente trabalha, o botão de enviar vira **Parar** (um quadrado). Ele para depois
do passo em andamento: as mudanças feitas até ali ficam, cada uma com seu **Desfazer**, e o
painel avisa que parou.

Peça "Verifique a minha rede e corrija." O assistente faz uma verificação que não muda nada e
lista o que achou: tabelas de nós com pais que ninguém preencheu ou iguais em todas as linhas,
linhas que não somam 1, estados sem nome de verdade (como "Estado 0"), nós sem ligações, tabelas
grandes demais para preencher à mão, e se a rede compila. Ele explica cada problema em palavras
simples e corrige um de cada vez na sua janela, cada correção com seu cartão **Desfazer**.
Quando a correção precisa de números, como uma tabela que ninguém preencheu, ele pergunta a você.

Na primeira vez, escolha o serviço:

- o **Ollama** neste computador, gratuito, e a rede não sai do computador (para instalar o
  modelo padrão: `ollama pull qwen3.5:9b`, uns 7 GB para baixar). A tabela abaixo mostra quanta memória cada
  modelo ocupa. Com o endereço de outro computador, a rede e as perguntas vão para lá;
- o **Google Gemini**, com a sua própria chave, do nível gratuito ou paga; no Espaço Econômico Europeu, na Suíça e no
  Reino Unido, uma chave paga;
- outro serviço, com uma chave paga.

O Ollama também pode usar um modelo em outro computador ou um dos modelos dele na nuvem. Nesse caso, a sua rede e as
suas perguntas vão para lá, e a tela de configuração diz para onde.

O UnBBayes seleciona o Ollama quando ele está rodando com um modelo. Ele nunca escolhe o llama3.2, que é pequeno
demais para montar redes. Sem um modelo, nenhum serviço vem selecionado: o UnBBayes
nunca escolhe por você um serviço na nuvem.

O assistente pede ao Ollama um contexto de 32.768 tokens, a quantidade de texto que o modelo consegue ler de uma vez,
então não há nada a configurar. Se você configurou um maior no Ollama, ele mantém o seu. Ainda podem aparecer duas mensagens:

- **O Ollama leu só parte do pedido.** A conversa passou do tamanho do contexto, ou a sua versão do Ollama é antiga
  demais para receber esse pedido. Nas configurações do Ollama, ponha o tamanho que a mensagem indica, ou comece uma
  nova conversa.
- **O modelo é grande demais para este computador.** Ele não coube na memória, ou ficou lento demais por isso. Feche outros programas ou escolha um modelo menor.

**Quanta memória um modelo ocupa.** Depois de uma pergunta, no nosso Mac de teste, que tem 128 GB:

| Modelo no Ollama | Memória |
|---|---|
| nemotron-3.5-lightning:30b | 20 GB |
| qwen3.5:9b | 8 GB |
| gpt-oss:20b | 13 GB |
| gemma4:12b | 9 GB |
| qwen3:8b | 9 GB |

Enquanto carrega e lê a primeira pergunta, o nemotron-3.5-lightning:30b chegou a ocupar 39 GB por um momento.

Uma conversa longa ocupa mais. Com o qwen3.5:9b, foram até 16 GB nos primeiros 30 pedidos, e até 18 GB quando a conversa
encheu o contexto, depois de 44. Uma conversa nova começa pequena de novo. Não testamos nenhum desses modelos num
computador com menos memória. Se o seu tem 16 GB, clique em **Nova conversa** para cada rede nova, e escolha um modelo
menor se o computador ficar lento.

Quando uma conversa termina, ou quando você fecha o UnBBayes, ele pede ao Ollama que descarregue o modelo, o que libera
essa memória. A conversa seguinte então começa cerca de 6 segundos mais tarde, nesse Mac. O UnBBayes só descarrega um modelo que ele
mesmo carregou, neste computador, e não mexe nele se perceber que outro programa também o usou. Qualquer outro modelo fica até o Ollama
descarregá-lo, por padrão depois de cinco minutos sem uso.

A chave fica só no seu computador, em `~/.unbbayes/assistant.properties`. A página
[Usar um modelo hospedado](assistente-modelo-hospedado.md) mostra como obter uma chave do Gemini, o que é enviado e os
limites. No nível gratuito, o Google pode usar o que você envia, e as respostas, para melhorar os
produtos dele, e pessoas podem ler esse conteúdo; então não o use com uma rede que tenha dados confidenciais.

![Conversa com o assistente](../assets/user-guide/assistant-chat-pt-light.png)

*Captura com respostas de modelo roteirizadas. Os números vêm de consultas reais do UnBBayes.*

## Aprenda com uma lição

**Lições**, no alto do painel, lista lições curtas feitas a partir dos tutoriais: **Sua
primeira rede**, **Monte você mesmo**, **Tabelas grandes com noisy-OR** e **Conheça o
assistente**. Clique numa para começar. A lição abre a rede de que precisa (uma cópia de um
exemplo, ou uma rede nova) e mostra o primeiro passo. A cópia ainda não tem arquivo: **Arquivo >
Salvar** pergunta onde guardá-la. A barra da lição, acima da caixa de mensagem, mostra onde você está:

- **Verificar** olha a sua rede e a janela. Se o passo estiver feito, aparece o próximo; se não,
  diz o que falta, por exemplo "A rede ainda não foi compilada." Passos que só pedem para olhar
  têm **Próximo**.
- **Dica** dá uma ajuda para o passo.
- **Encerrar** termina a lição. A rede e a conversa ficam.

Pergunte o que quiser no caminho: o assistente sabe em que passo você está, explica por que ele
importa e dá uma dica antes de fazer por você. Quem decide se o passo foi feito é o
**Verificar**, em código, então a lição funciona igual com qualquer modelo, ou sem nenhum.

![Uma lição: o passo 2 pede para compilar; Verificar diz que a rede ainda não foi compilada, e
a dica vem em seguida](../assets/user-guide/assistant-lesson-pt-light.png)

## Pergunte por quê

Depois de o assistente mostrar evidências na sua janela, pergunte por quê, por exemplo: "Por que
a chance de câncer de pulmão subiu tanto?" Ele pede ao UnBBayes o efeito de cada achado: a
probabilidade com todas as evidências, sem aquele achado, e a diferença. Então diz qual achado
mais mudou o resultado e o caminho por onde ele age, como X <- E <- L (o raio X anormal indica
"tuberculose ou câncer" e, por meio disso, câncer). Os nós desse caminho ficam selecionados na
janela, e suas evidências continuam como estavam.

![O assistente explica que o raio X foi o achado que mais mudou o câncer de pulmão, pelo caminho X <- E <- L](../assets/user-guide/assistant-explain-light.png)

## Salvar e compartilhar uma conversa

Quando uma resposta dá errado, ou quando você quer que a equipe veja como foi uma conversa,
salve-a: clique no ícone de salvar no alto do painel, ou clique com o botão direito na conversa e
escolha **Salvar conversa...**.

![A janela Salvar conversa: o que ela salva, uma caixa para cada parte opcional, a pasta, e Salvar e Cancelar](../assets/user-guide/assistant-save-dialog-pt-light.png)

Ela grava dois arquivos lado a lado, com a data e a hora no nome:

- um arquivo **Markdown** (`.md`) para ler: cada mensagem, cada resposta e cada ferramenta que o
  assistente usou, com os argumentos e o resultado ou o erro;
- um arquivo **JSON** (`.json`) com o mesmo e os horários, para ferramentas.

Os dois dizem também qual modelo e qual serviço responderam, as configurações que mudam o
comportamento do assistente (perguntar antes de mudar, passo a passo, raciocínio) e a versão do
UnBBayes. Antes de salvar, escolha o que mais entra:

- **A rede antes e depois**, como texto nos arquivos e como dois arquivos `.net` que abrem no
  UnBBayes. Marcada de início.
- **As páginas de ajuda que cada resposta usou.** Marcada de início.
- **As instruções do assistente para o modelo.** Desmarcada de início: são longas e iguais para
  todos.

Salvar fica desligado enquanto uma resposta está sendo escrita: espere ela terminar, ou clique
em Parar.

Os arquivos vão para `~/.unbbayes/conversations`, a menos que você escolha outra pasta. Depois de
salvar, o assistente diz quantos arquivos gravou e onde.

![A mensagem Conversa salva: quantos arquivos, a pasta, e Abrir pasta, Relatar à equipe e Fechar](../assets/user-guide/assistant-saved-pt-light.png)

**Abrir pasta** mostra os arquivos. **Relatar à equipe...** também abre a pasta, e depois uma nova
*issue* no GitHub, no navegador, com o modelo e os nomes dos arquivos já preenchidos. Escreva o
que aconteceu e arraste os arquivos da pasta para a *issue*. O nome da pasta começa com um ponto,
então o Finder e a janela de escolher arquivos do navegador a escondem: abri-la é o jeito fácil de
chegar aos arquivos. Se ela não puder ser aberta, o assistente mostra o caminho completo, com um
botão **Copiar caminho**.

**Privacidade.** Nada é enviado sozinho: salvar é sempre escolha sua, e compartilhar também. A sua
chave de API, qualquer chave ou *token* no seu ambiente e o caminho da sua pasta pessoal (escrito
como `~`) nunca vão para os arquivos. Eles podem conter a sua rede e as suas perguntas; leia-os
antes de compartilhar.

## Limites conhecidos

- Se você pedir uma rede nova com outra aberta ("abra uma rede nova", "vamos começar de novo com
  outra rede"), o assistente abre uma rede vazia em outra janela e monta nela; a rede que estava
  aberta fica como estava, com o seu histórico de desfazer. A versão 4.46.66-alpha1 não fazia
  isso: podia editar a rede aberta. Na alpha 1, abra uma antes com **Arquivo > Novo... > BN**
  (*File > New... > BN*) (ou o link **Nova rede** do painel). Cada mudança pode ser desfeita no
  seu cartão ([#1274](https://github.com/UnBBayes/unbbayes/issues/1274)).

Para começar, veja o tutorial [Construir e aprender com o assistente](tutorial-assistente.md).
Mais detalhes na [página em inglês](../user-guide/assistant.md).
