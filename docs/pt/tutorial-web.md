# Sua primeira rede no navegador

O editor web é o editor de redes do UnBBayes no navegador, com os mesmos números do programa de
desktop. Este tutorial vai da página inicial a uma rede sua: você abre o exemplo da clínica de tórax e vê
as evidências mudarem as crenças, depois monta a rede do irrigador do zero, preenche as tabelas, dá um
nome a ela, exporta, exclui e restaura. Onde é possível entrar em uma conta, você ainda guarda a rede na sua
conta e a compartilha. Leva cerca de vinte minutos. O
[guia do usuário](editor-web.md) descreve cada parte do editor.

*In English: [Your first network in the browser](../tutorials/web.md).*

Antes de começar, rode o editor web no seu computador: descompacte o arquivo compose da versão e rode
`docker compose up`, ou rode `java -jar unbbayes-web-1.3.0.jar` com Java 21 (veja
[Iniciar](editor-web.md#iniciar)). Depois abra <http://localhost:8080/>.

**Ou experimente online** em <https://web.unbbayes.org>: nada para instalar. Olhe a ponta direita da barra superior:

- **Com o botão Entrar,** você trabalha como visitante até usá-lo. Só este navegador abre as redes que você cria, e
  elas ficam guardadas por 7 dias depois da última edição. O passo 11 mostra como manter uma de vez e compartilhá-la.
- **Sem ele,** qualquer pessoa com o link de uma rede pode abri-la e editá-la, então não coloque modelos privados.
  Excluir está desligado: pule o passo 10 e também o 11.

## 1. A página inicial

A página inicial tem **Nova rede**, **Abrir um arquivo…** (ou solte um arquivo na página), quatro
exemplos e as suas redes recentes (em um servidor público, só as que este navegador abriu). Onde é possível entrar em uma
conta, os exemplos ficam na aba **Galeria**, ao lado da aba com as suas redes. Abaixo da linha de conexão estão as versões do editor web e do
núcleo. Na cópia pública, uma nota abaixo delas diz o que aquele site conta e guarda, com um link, **O que ele conta e
guarda**, para a seção Privacidade do guia; um servidor que você mesmo roda não envia nada e não mostra essa nota.

![A página inicial: nova rede, abrir um arquivo, exemplos e as redes deste servidor](../assets/tutorials/web-pt/1-start.png)

Desde a 1.3.0, **Ver a galeria** está sempre nesta página, mesmo quando você tem redes suas, e **De uma URL…**,
abaixo dos cartões, abre um arquivo de qualquer endereço.

## 2. Abra a clínica de tórax

1. Clique em **Clínica de tórax (Asia)** em **Exemplos**. O editor abre uma cópia dela.
2. Cada nó é um cartão com seus estados e barras de crença. O painel de evidências à esquerda lista as
   mesmas crenças, nó a nó. Câncer de pulmão (L) começa em 5,5%.

![A clínica de tórax no editor, sem evidências](../assets/tutorials/web-pt/2-asia.png)

Abrir o mesmo exemplo de novo mais tarde, neste navegador, reabre esta cópia, enquanto você não a editar. A cópia é só sua: outros visitantes que abrem o mesmo exemplo recebem cópias próprias e nunca veem suas evidências nem suas edições.

## 3. Entre uma evidência e veja as crenças

1. No cartão de X (o raio X), clique em **yes**. Uma marca mostra que X está observado.
2. Todos os outros nós são atualizados: câncer de pulmão (L) sobe de 5,5% para 48,9%, e tuberculose
   (T) de 1,0% para 9,2%. A barra de status mostra a probabilidade da evidência, P(evidência) = 0,1103.
3. Clique em **yes** de novo para limpá-la, ou em **Limpar evidências** na barra superior para limpar
   todas. Alt-clique em um estado para descartá-lo.
4. Repare nas cores: desde a 1.3.0 todas as barras de crença têm uma só cor, o estado mais provável fica em
   azul, e o verde quer dizer apenas que você observou algo.

![X observado como yes: as crenças de todos os nós são atualizadas](../assets/tutorials/web-pt/3-evidence.png)

## 4. Comece uma rede sua

Agora monte a rede do irrigador: se a grama está molhada depende do irrigador e da chuva, e os dois
dependem de estar nublado.

1. Clique no logo do UnBBayes para voltar à página inicial e clique em **Nova rede**.
2. Clique na ferramenta de nó de chance (N), na barra à esquerda, e depois no canvas. Aparece um nó
   chamado Node1.
3. Clique no título do nó para abrir o inspetor à direita. Digite `Cloudy` em **Nome** e clique em
   **Salvar**. Os estados já são `yes` e `no`; para mudá-los, edite-os em **Estados** e clique em
   **Aplicar estados**.

![O primeiro nó, Cloudy, e o seu inspetor](../assets/tutorials/web-pt/4-first-node.png)

## 5. Acrescente os outros nós e os arcos

1. Acrescente mais três nós de chance do mesmo jeito: `Sprinkler`, `Rain` e `WetGrass`.
2. Para acrescentar um arco, arraste do ponto embaixo de um nó até o topo de outro. Acrescente
   Cloudy → Sprinkler, Cloudy → Rain, Sprinkler → WetGrass e Rain → WetGrass.
3. Clique em **Organizar automaticamente** (L) na barra. A rede fica organizada em camadas.

![Os quatro nós e os seus arcos, depois de organizar automaticamente](../assets/tutorials/web-pt/5-arcs.png)

## 6. Preencha as tabelas

Abra o inspetor de cada nó e preencha a sua **Tabela de probabilidades**: uma linha por estado, uma
coluna por combinação dos estados dos pais. Clique em **Aplicar tabela** em cada uma.

| Nó | Tabela |
|---|---|
| Cloudy | yes 0,5, no 0,5 (a tabela do nó novo já é essa) |
| Sprinkler | dado Cloudy = yes: 0,1, 0,9; dado Cloudy = no: 0,5, 0,5 |
| Rain | dado Cloudy = yes: 0,8, 0,2; dado Cloudy = no: 0,2, 0,8 |
| WetGrass | yes: 0,99, 0,9, 0,9, 0 e no: 0,01, 0,1, 0,1, 1, para Sprinkler e Rain = (yes, yes), (yes, no), (no, yes), (no, no) |

**Normalizar tabela** faz cada coluna somar 1, e **Uniforme** recomeça uma tabela.

![A tabela de WetGrass, preenchida](../assets/tutorials/web-pt/6-table.png)

## 7. Pergunte à rede

Clique em **yes** em WetGrass: a grama está molhada. O que explica melhor, o irrigador ou a chuva? Rain
sobe de 50% para 70,8% e Sprinkler de 30% para 43,0%, então a chuva é a causa mais provável.
P(evidência) = 0,6471 é a probabilidade de a grama estar molhada.

![WetGrass observado como yes](../assets/tutorials/web-pt/7-evidence.png)

## 8. Dê um nome à sua rede

A sua rede se chama Sem título. Clique no nome na barra superior (ou tecle F2), digite `Meu irrigador` e
tecle Enter. Esc cancela. Renomear é uma edição: **Desfazer** volta atrás.

![Renomeando a rede pelo título](../assets/tutorials/web-pt/8-rename.png)

## 9. Exporte

Clique em **Exportar** na barra superior. **Exportar .net** baixa a rede como um arquivo do Hugin, que o
programa de desktop abre. O menu também tem `.net.gz`, XMLBIF `.xml`, `.dne` do Netica, imagens da rede
(SVG e PNG) e **Imprimir rede…**.

![O menu Exportar](../assets/tutorials/web-pt/9-export.png)

## 10. Exclua e restaure

1. Clique no logo do UnBBayes para voltar à página inicial. A sua rede está na lista.
2. Clique em **Excluir** na linha dela e confirme. Só o navegador que criou uma rede pode excluí-la, e
   uma cópia de exemplo que ninguém editou não pode ser excluída.
3. A linha agora oferece **Restaurar**: uma rede excluída pode ser restaurada por alguns dias (7 por
   padrão). Clique, e a rede volta.

![Excluindo uma rede: a confirmação](../assets/tutorials/web-pt/10-delete.png)

![A linha da rede excluída oferece Restaurar](../assets/tutorials/web-pt/11-restore.png)

## 11. Entre na sua conta e compartilhe a rede

Este passo precisa de um servidor com contas: a barra superior tem o botão **Entrar**. Um servidor que você mesmo roda só o tem se
você [ligar o login](web-hosting.md#login-no-seu-próprio-servidor), então, nesse caso, pule este passo.

1. Na página inicial, uma linha no alto diz que você está usando o UnBBayes como visitante. Clique em **Entrar para mantê-las**.

    ![A página inicial de um visitante: a linha no alto e Meu irrigador na lista](../assets/tutorials/web-pt/12-guest.png#only-light)
    ![A página inicial de um visitante: a linha no alto e Meu irrigador na lista](../assets/tutorials/web-pt/12-guest-dark.png#only-dark)

2. Clique em **Continuar com Google** ou **Continuar com GitHub** e entre por lá. O UnBBayes guarda o seu nome e um identificador do
    Google ou do GitHub, sem o seu e-mail e sem nenhuma senha.

    ![A janela para entrar. Este servidor também oferece uma entrada própria, Example University](../assets/tutorials/web-pt/13-sign-in.png#only-light)
    ![A janela para entrar. Este servidor também oferece uma entrada própria, Example University](../assets/tutorials/web-pt/13-sign-in-dark.png#only-dark)

3. De volta ao UnBBayes, uma janela pergunta quais das redes que você criou aqui quer manter. Deixe **Meu irrigador** marcada. A sua cópia da
    clínica de tórax também está na lista: desmarque-a se não precisar dela. Depois clique no botão **Manter**.

    ![A janela que pergunta quais redes manter](../assets/tutorials/web-pt/14-keep.png#only-light)
    ![A janela que pergunta quais redes manter](../assets/tutorials/web-pt/14-keep-dark.png#only-dark)

4. Meu irrigador agora está em **Minhas redes**. Ela não expira mais e abre em qualquer navegador em que você entrar.

    ![Minhas redes, com Meu irrigador](../assets/tutorials/web-pt/15-my-networks.png#only-light)
    ![Minhas redes, com Meu irrigador](../assets/tutorials/web-pt/15-my-networks-dark.png#only-dark)

5. Clique em **Compartilhar** na linha dela. Deixe **Pode ver** como está, clique em **Novo link** e depois em **Copiar**. Copie agora: o
    link só aparece desta vez.

    ![A janela Compartilhar com um link novo](../assets/tutorials/web-pt/16-share.png#only-light)
    ![A janela Compartilhar com um link novo](../assets/tutorials/web-pt/16-share-dark.png#only-dark)

6. Mande o link para alguém, ou abra-o em uma janela anônima para ver o que a pessoa vê. A rede abre sem entrar em uma conta. Quem
    entra pode clicar em **Participar** para encontrá-la depois em **Compartilhadas comigo**. A linha ao lado do botão diz o que você vai ver dessa pessoa.

    ![O que Bruno vê: a rede de Ana e o botão Participar](../assets/tutorials/web-pt/17-join.png#only-light)
    ![O que Bruno vê: a rede de Ana e o botão Participar](../assets/tutorials/web-pt/17-join-dark.png#only-dark)

Desde a 1.3.0, **Link copiado** aparece dentro da própria janela **Compartilhar**, e nenhuma mensagem cobre uma janela
aberta. Com esse link, as pessoas veem a rede, mas não a mudam. Para testar evidências, elas abrem uma cópia própria. Se você mudar de
ideia, abra **Compartilhar** de novo e clique em **Revogar** ao lado do link. O resto está no guia:
[Visitantes e contas](editor-web.md#visitantes-e-contas).

**Era só um teste?** Clique no seu nome, no alto, e em **Conta e formas de entrar**. **Excluir conta…**, no fim da página, exclui a conta e todas
as suas redes (desde a 1.3.0, a página inicial confirma isso no alto até você fechar a mensagem), e isso [não pode ser desfeito](editor-web.md#exclua-a-sua-conta).

## E depois

- O [guia do usuário](editor-web.md) cobre o resto: evidência suave, o inspetor, diagramas de
  influência, a paleta de comandos (⌘K / Ctrl+K), a análise e as
  [limitações conhecidas](editor-web.md#limitações-conhecidas) do editor.
- O exemplo **Prospecção de petróleo** é um diagrama de influência, com nós de decisão e de utilidade.
- Achou um problema? [Abra uma issue](https://github.com/UnBBayes/unbbayes/issues) e inclua as versões
  mostradas na página inicial.
