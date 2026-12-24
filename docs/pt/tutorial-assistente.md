# Construir e aprender com o assistente

O Assistente UnBBayes é um ajudante ao lado do editor que trabalha na sua janela: mostra como as
evidências mudam as probabilidades, explica por quê, monta ou corrige uma rede com você, conduz
lições e salva a conversa. Este tutorial passa por cada uma dessas coisas na rede da clínica de tórax e numa rede
pequena sua. Leva uns vinte minutos. O [guia do assistente](assistente.md) descreve cada parte
do painel.

*In English: [Build and learn with the assistant](../tutorials/assistant.md).*

!!! warning "Prévia"
    O assistente é novo: está nas versões de desenvolvimento, alfa e beta. Ele precisa de um
    modelo de linguagem, e as palavras do modelo podem estar erradas. O UnBBayes calcula as
    probabilidades com os números das tabelas da rede. Numa tabela que o assistente preenche,
    eles são estimativas dele. O painel marca em vermelho qualquer número de uma resposta que
    nenhuma ferramenta do UnBBayes produziu. As capturas usam respostas de modelo roteirizadas;
    os números vêm de consultas reais do UnBBayes. As lições do passo 6 são conferidas por um
    teste, `LessonTest`, que refaz cada uma.

Antes de começar, [instale e execute o UnBBayes](instalar.md). Conhecer
[Sua primeira rede bayesiana](primeira-rede.md) ajuda, mas não é preciso: a lição 1 do passo 6 é
esse tutorial.

## 1. Escolha um modelo

1. Clique no botão de brilho ao lado da Ajuda, na barra (ou **Ajuda > Assistente UnBBayes...**).
   O painel abre à direita. As versões de desenvolvimento, alfa e beta sempre mostram o botão. Numa
   versão final, inicie o UnBBayes com `-Dunbbayes.assistant=true` para mostrá-lo.
2. Escolha o serviço. A opção gratuita e privada é o **Ollama** no seu computador: instale-o
   de [ollama.com](https://ollama.com) e rode, num terminal:

    ```bash
    ollama pull qwen3.5:9b
    ```

    São uns 7 GB para baixar, e ele ocupa cerca de 8 GB de memória depois de uma pergunta; o
    [guia do assistente](assistente.md) mostra os outros modelos. O UnBBayes escolhe o Ollama sozinho quando ele
    está rodando com um modelo. Sem ele, escolha um serviço hospedado e use a sua própria chave:
    [Usar um modelo hospedado](assistente-modelo-hospedado.md) mostra como, e o que é enviado. Com o **Google Gemini**,
    leia antes os dois avisos na tela.
3. Clique em **Salvar e começar**. A chave, se houver, fica em `~/.unbbayes/assistant.properties`.

## 2. Veja as evidências mudarem as probabilidades

1. Escolha **Arquivo > Abrir...** e abra `examples/bn/net/asia.net` (clínica de tórax).
2. Pergunte: *Se o raio X der anormal, qual a chance de câncer de pulmão? Mostre.*

O assistente compila a rede, marca **X = yes** na sua janela e propaga, e você vê as barras se
moverem. O cartão azul lista a evidência marcada; **Limpar** volta a rede ao que era. Embaixo da
resposta, ele lista o que executou.

## 3. Pergunte por quê

1. Pergunte: *Mostre um fumante com raio X anormal e falta de ar. Qual a chance de câncer de
   pulmão?*
2. Depois: *Por que subiu tanto?*

O assistente pede ao UnBBayes o efeito de cada achado: a probabilidade com todas as evidências,
sem aquele achado, e a diferença. Ele diz qual achado mais mudou o câncer de pulmão, o raio X, e
o caminho por onde age, X <- E <- L, que ele seleciona na sua janela.

![O assistente explica que o raio X foi o achado que mais mudou o câncer de pulmão, pelo caminho X <- E <- L](../assets/user-guide/assistant-explain-light.png)

## 4. Monte uma rede com ele

1. Comece uma rede vazia com o primeiro botão da barra, ou feche as outras: sem rede aberta, o
   assistente começa uma. Se já houver uma rede aberta e você pedir uma nova, o assistente a
   abre em outra janela e deixa a aberta como estava.
2. Para começar rápido, peça: *Monte uma rede para o porquê de a grama estar molhada:
   chuva ou o irrigador.*

    O assistente acrescenta os nós e as setas, põe as causas acima dos efeitos, preenche cada tabela
    com as próprias estimativas e compila, e você vê as barras. Os números são sempre estimativas do
    próprio assistente, não dados, mesmo quando ele não avisa. Leia-os na rede, não na resposta.
    Mude qualquer um na tabela dele, ou peça, por exemplo *Chuva está mais para 30%*, e olhe as tabelas
    de novo.

3. Olhe a tabela da grama molhada antes de usar a rede. Clique em **Retornar ao modo de edição** e depois no
   nó da grama molhada: a tabela dele fica acima da rede. Com chuva **e** irrigador, a chance de a grama
   estar molhada tem de ser pelo menos tão alta quanto com só um dos dois.

    Os modelos às vezes erram isso, principalmente os pequenos. Se o seu errou, digite você
    mesmo os números certos na tabela. Quando você pede para mudar uma linha, o assistente às vezes muda
    outras tabelas também.

Um modelo local pequeno às vezes para antes de terminar a rede. Se o seu parar, monte uma rede pequena à
mão com a lição **Monte você mesmo** (passo 6), ou tente um modelo maior.

![O assistente montou a rede da grama molhada, preencheu as suas estimativas e compilou](../assets/user-guide/assistant-build-pt-light.png)

Para aprender como se faz, comece outra rede vazia e peça: *Monte uma rede sobre chuva, irrigador e
grama molhada, e me ensine enquanto faz.*

Desta vez, o assistente acrescenta os nós e depois as setas, explicando cada passo e como você faria à mão.
Cada mudança tem seu cartão com **Desfazer**. Ele pergunta antes de preencher cada tabela: mostra
**números sugeridos, ainda não aplicados**, diz de onde vêm e pergunta. Responda *Pode usar
esses*, ou dê os seus, por exemplo *Chuva está mais para 30%*. Só então ele os escreve e mostra
o resultado na sua janela.

![O assistente sugeriu as tabelas, perguntou e as preencheu depois de "Pode usar esses."](../assets/user-guide/assistant-docked-pt-light.png)

Para um nó com três causas ou mais, ele oferece o **noisy-OR**: um número por causa, em vez de
uma linha por combinação.

## 5. Verifique, corrija e vá passo a passo

1. Peça: *Verifique a minha rede e corrija.* O assistente faz uma verificação que não muda nada,
   lista o que achou (tabelas nunca preenchidas, linhas que não somam 1, estados sem nome, nós
   sem setas), explica cada problema em palavras simples e corrige um de cada vez, perguntando
   os números que faltarem.
2. Marque **Passo a passo** embaixo da caixa de mensagem e peça uma mudança, por exemplo
   *Acrescente febre como sintoma da bronquite*. O assistente pausa depois de cada mudança: olhe
   e clique em **Próximo**, ou digite uma pergunta. Enquanto ele trabalha, o botão de enviar vira
   **Parar**.

![Passo a passo: o assistente acrescentou Fever e pausou; Próximo espera](../assets/user-guide/assistant-step-by-step-pt-light.png)

## 6. Faça uma lição

1. Clique em **Lições**, no alto do painel, e escolha uma:
    - **Sua primeira rede**: clínica de tórax, compilar, evidências, uma explicação que descarta
      outra.
    - **Monte você mesmo**: dois nós à mão, dos nós a uma pergunta.
    - **Tabelas grandes com noisy-OR**: uma tabela de 8 linhas a partir de quatro números.
    - **Conheça o assistente**: os passos 2, 3 e 5 deste tutorial, como lição.
2. Faça o passo mostrado e clique em **Verificar** na barra da lição. Se faltar algo, ela diz o
   quê, por exemplo *A rede ainda não foi compilada.* **Dica** dá uma ajuda; **Encerrar** termina
   a lição e mantém a sua rede.
3. Pergunte o que quiser ao assistente no caminho. Ele sabe em que passo você está e dá uma dica
   antes de fazer por você. Quem decide se o passo foi feito é o **Verificar**, em código, então
   a lição funciona igual com qualquer modelo.

![Uma lição: o passo 2 pede para compilar; Verificar diz que a rede ainda não foi compilada](../assets/user-guide/assistant-lesson-pt-light.png)

## 7. Salve e compartilhe uma conversa

1. Clique no ícone de salvar, no alto do painel.
2. Mantenha as caixas marcadas: a rede antes e depois, e as páginas de ajuda que cada resposta usou.
   Clique em **Salvar**.
3. Clique em **Abrir pasta**. A conversa está lá num arquivo Markdown, para ler, e num JSON, para
   ferramentas, com a rede antes e depois em dois arquivos `.net`.

![O diálogo Salvar conversa: o que ele salva, uma caixa para cada parte opcional, e a pasta](../assets/user-guide/assistant-save-dialog-pt-light.png)

Nada é enviado. Para contar um problema à equipe, clique em **Relatar à equipe...**: uma issue nova
do GitHub abre no navegador, e você mesmo anexa os arquivos. A sua chave de API e o caminho da sua
pasta pessoal não estão neles, mas a sua rede e as suas perguntas estão; leia-os antes.

## E depois

- O [guia do assistente](assistente.md) e a [página em inglês](../user-guide/assistant.md)
  explicam as configurações, como aprovar mudanças antes que aconteçam e o que fazer quando uma
  resposta sai errada.
