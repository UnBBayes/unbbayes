# Pergunte mais à sua rede no navegador

[Sua primeira rede no navegador](tutorial-web.md) levou você da página inicial a uma rede sua. Este tutorial usa as
outras ferramentas do editor web nos exemplos Sprinkler e Chest clinic: desfazer e refazer, o tema escuro, a busca,
evidência suave, arquivos de evidências, cenários, análise e a avaliação de uma rede. Leva cerca de vinte minutos.
A segunda parte, [Monte, organize e compartilhe no navegador](tutorial-web-construir.md), cobre diagramas de
influência, pastas, arquivos e o resto.

*In English: [Ask more of your network in the browser](../tutorials/web-evidence.md).*

Abra <http://localhost:8080/> (ou <https://web.unbbayes.org>) e clique em **Sprinkler** em **Exemplos**. Os
números abaixo são os que o editor mostra para esse exemplo. Os nomes dos nós do exemplo ficam em inglês (Cloudy,
Sprinkler, Rain, Wet).

## 1. Desfazer, refazer e o tema escuro

1. Clique no arco de **Cloudy** para **Sprinkler** e pressione Delete. O arco some, e Wet cai de 64,7% para 59,9%,
   porque o Sprinkler deixa de depender das nuvens.
2. Clique em **Desfazer** na barra superior (⌘Z / Ctrl+Z). O arco volta, e Wet volta a 64,7%. **Refazer**
   (⇧⌘Z / Ctrl+Y) o tira de novo. Cada edição é um passo, então Desfazer também devolve uma tabela ou um nó apagado.
3. Clique na lua da barra superior para o tema escuro. O sol traz o tema claro de volta. Passe o mouse sobre qualquer
   botão, ou chegue a ele com Tab, para ver o que faz e seu atalho.

![O arco de Cloudy para Sprinkler apagado: Desfazer está disponível](../assets/tutorials/web-evidence-pt/1-arc-deleted.png)

![A rede no tema escuro](../assets/tutorials/web-evidence-pt/1-dark.png)

## 2. Buscar, e a lista de atalhos

1. Clique em **Buscar** (⌘K / Ctrl+K) e digite `Rain`. A busca lista o que você pode fazer com o nó: ir até ele, editar
   a tabela, dar evidência suave ou condicional, ver o impacto da evidência, testar o que é d-separado dele ou imprimir
   a tabela.
2. Pressione Esc e depois **?** para ver todos os atalhos de teclado.

![A busca, com Rain digitado](../assets/tutorials/web-evidence-pt/2-find.png)

![Os atalhos de teclado](../assets/tutorials/web-evidence-pt/2-shortcuts.png)

## 3. Evidência suave

Às vezes você não viu um estado, só viu algo que o torna mais provável. Isso é evidência suave.

1. No painel de evidências, à esquerda, clique no medidor ao lado de **Rain** (**Evidência suave em Rain…**).
2. Dê peso 3 a **Yes** e peso 1 a **No**. O peso diz quão provável é o que você viu se o nó estiver naquele estado, e só
   a razão importa.
3. Clique em **Aplicar**. Rain vai a 75,0% yes, e Wet a 78,2%. O cartão mostra *evidência suave*.

![O diálogo de evidência suave: pesos 3 e 1](../assets/tutorials/web-evidence-pt/3-soft.png)

![Rain a 75,0% depois da evidência suave](../assets/tutorials/web-evidence-pt/3-soft-applied.png)

O diálogo tem um segundo tipo, **Probabilidades-alvo (regra de Jeffrey)**: em vez de pesos, você dá a probabilidade
que cada estado deve ter no fim. Clique em **Limpar evidências**, abra o diálogo de novo e escolha-o para ver.

![O diálogo de evidência suave na regra de Jeffrey](../assets/tutorials/web-evidence-pt/3-jeffrey.png)

## 4. Verossimilhança condicional

Uma evidência pode depender de outro nó. Abra a busca, digite `Wet` e escolha **Verossimilhança condicional…**. Escolha
em **Dado** os nós dos quais a evidência depende (eles precisam estar num mesmo clique com Wet, como seus pais) e dê um
peso a cada estado de Wet em cada combinação dos estados desses nós. **Aplicar** envia.

![O diálogo de verossimilhança condicional para Wet](../assets/tutorials/web-evidence-pt/4-conditional.png)

## 5. Arquivos de evidências e cenários

1. Limpe as evidências e clique em **yes** em **Wet**. P(evidência) é 0,6471.
2. No painel de evidências, clique em **Salvar evidências**. Os achados vão para um arquivo que você pode **Carregar
   evidências…** depois, nesta ou noutra rede com os mesmos nós. Só estados observados cabem no arquivo; o editor diz o
   que ficou de fora.
3. A lista **Ordem** acima dos nós os ordena pela posição no grafo, em ordem alfabética, com evidências primeiro ou na ordem do arquivo.
4. Abra o painel de análise (**Mostrar o painel de análise** na barra de ferramentas) e a aba **Cenários**. Clique em
   **Carregar CSV…** e escolha um arquivo cujo cabeçalho nomeia os nós e cujas linhas dão um estado cada, por exemplo:

   ```text
   Rain,Sprinkler
   yes,no
   no,yes
   yes,yes
   ```

5. Marque os nós que quer ler (Cloudy e Wet) e clique em **Rodar cenários**. Cada linha roda sozinha, sem a evidência
   da rede: a linha 1 dá P(Cloudy = yes) = 87,8%. **Baixar resultados** salva a tabela como CSV.

![Uma execução de cenários: três linhas, dois nós](../assets/tutorials/web-evidence-pt/5-scenarios.png)

## 6. Análise: impacto, independência, verificação e árvore de junção

Com **Wet = yes** observado, abra as outras abas do painel de análise.

- **Impacto da evidência.** Escolha o alvo **Rain** e clique em **Explicar**. Rain foi de 50,0% a 70,8%, e a tabela mostra
  a parte de cada achado e o caminho que ele percorre: Wet ← Rain.
- **Independência.** Marque **Sprinkler em X**, **Rain em Y** e **Cloudy em Z** e clique em **Testar**: a resposta diz se
  X e Y são d-separados dado Z.
- **Verificar.** **Verificar a rede** procura tabelas deixadas no padrão, linhas que não somam 1, estados sem nome, nós
  isolados e mais, e diz se a rede compila. Não muda nada.
- **Árvore de junção.** **Compilar e mostrar** exibe os cliques e o log de compilação, como o desktop. Clique num clique
  para destacar os nós dele.

![Impacto da evidência em Rain](../assets/tutorials/web-evidence-pt/6-impact.png)

![d-separação: Sprinkler e Rain dado Cloudy](../assets/tutorials/web-evidence-pt/6-independence.png)

![A aba Verificar](../assets/tutorials/web-evidence-pt/6-check.png)

![A árvore de junção e seu log de compilação](../assets/tutorials/web-evidence-pt/6-tree.png)

## 7. Quão boa é a evidência? Avaliar a rede

Volte à página inicial e abra **Chest clinic (Asia)**. É a *Avaliar rede* do desktop: quão bem observar alguns nós
identificaria o estado verdadeiro de um alvo.

1. Abra o painel de análise (**Mostrar o painel de análise**) e a aba **Avaliação**.
2. Escolha o alvo **L** (câncer de pulmão). Marque **Evidência** em **X** e **S**, e escolha o método **Exato** (o outro
   método usa amostragem e mostra um erro padrão).
3. Clique em **Avaliar**. A probabilidade de classificação correta (PCC) é 78,2%. A matriz de confusão mostra para o que a
   evidência aponta em cada estado verdadeiro, e a tabela ordena os nós de evidência pela *melhoria marginal*, os pontos de
   PCC perdidos se você tirar o nó: X vale 26,3 pontos e S, 5,8.
4. Um **Custo** por nó e uma **Condição** que fixa o estado de um nó são opcionais; a seção
   [Análise](editor-web.md#mais-ferramentas-para-evidências-e-nós) do guia os descreve.

![A avaliação de L a partir de X e S: PCC 78,2%](../assets/tutorials/web-evidence-pt/7-evaluation.png)

## O que vem depois

- [Monte, organize e compartilhe no navegador](tutorial-web-construir.md): diagramas de influência, pastas, cores,
  nós de explicação, copiar e colar, formatos de arquivo, imprimir, uma rede grande e o uso de um servidor por um
  assistente de IA.
- O [guia do usuário](editor-web.md) descreve cada parte do editor.
