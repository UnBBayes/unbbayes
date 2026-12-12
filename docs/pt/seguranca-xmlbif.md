# Aviso de segurança: arquivos XMLBIF e entidades externas (#752)

*In English: [Security note: XMLBIF files and external entities](../project/security-xmlbif-xxe.md).*

**Resumo.** O UnBBayes 4.38.64 e todas as versões anteriores que leem arquivos XMLBIF (`.xml`) resolvem
*entidades externas de XML* (XXE) neles. Um arquivo XMLBIF preparado de propósito pode fazer o programa ler um
arquivo local ou uma URL e guardar o texto na rede, por exemplo no nome dela. A correção está no `main` desde
[#752](https://github.com/UnBBayes/unbbayes/issues/752) (pull request #753) e sai na **versão estável 4.48.85**.
**Atualize para ela e, até lá, só abra arquivos XMLBIF de origem em que você confia.**

## Quem é afetado

| | |
|---|---|
| Afetados | UnBBayes **4.38.64 e anteriores**: o aplicativo de desktop, o servidor MCP e a importação na web, porque todo caminho que abre um arquivo XMLBIF usa os mesmos leitores (`unbbayes.io.xmlbif.version4`, `version5` e `version6`). |
| Corrigido em | A **versão estável 4.48.85** (núcleo 4.48.85; o número é definido em [#1000](https://github.com/UnBBayes/unbbayes/issues/1000), e esta página é atualizada se ele mudar antes da publicação). Qualquer build do `main` depois do pull request #753 também tem a correção. |
| Não afetados | Arquivos de outros formatos (`.net`, `.dne`, `.uai` e assim por diante), e arquivos XMLBIF que você mesmo gravou ou recebeu de uma fonte em que confia. |

## O que pode acontecer

Um arquivo XMLBIF é XML. O XML permite que um arquivo declare uma *entidade* que aponta para outro arquivo ou
URL, e o leitor cola o conteúdo dele no documento. Os leitores de XMLBIF do UnBBayes não desligavam isso, então
um arquivo preparado podia:

- ler um arquivo do computador que o abre (por exemplo, um arquivo de texto que o usuário consegue ler) e pôr o
  conteúdo num texto que o leitor guarda, como o nome da rede, onde o usuário ou um arquivo exportado pode
  mostrá-lo;
- fazer o computador acessar uma URL escolhida pelo autor do arquivo.

O leitor não executa código, e o UnBBayes não grava DOCTYPE nos arquivos XMLBIF que salva, então os seus
próprios arquivos não são um risco. O risco é um arquivo feito por outra pessoa.

## O que fazer

1. **Atualize** para a versão estável 4.48.85, da
   [página de versões](https://github.com/UnBBayes/unbbayes/releases), e siga
   [Instalar e executar](instalar.md).
2. **Até atualizar**, não abra arquivos XMLBIF de pessoas ou sites em que você não confia, no aplicativo de
   desktop, no servidor MCP ou na importação na web. Abra a mesma rede em outro formato, se o autor puder
   enviar.
3. Se você mantém o servidor MCP ou um serviço web sobre o UnBBayes, **atualize-o primeiro**: ele aceita
   arquivos de outras pessoas.

## O que a correção mudou

Os leitores de XMLBIF agora recusam qualquer declaração `DOCTYPE` e têm entidades externas, DTDs externas e
XInclude desligados. Um arquivo que declara uma entidade externa é rejeitado com um erro, e o alvo nunca é lido.
Os arquivos gravados pelo UnBBayes não têm DOCTYPE, então continuam abrindo. Um arquivo XMLBIF antigo, gravado
por outra ferramenta, com DOCTYPE, deixa de abrir: tire a linha do DOCTYPE ou abra o arquivo na ferramenta que o
gravou e salve de novo.

O teste é `XMLBIFExternalEntityTest`, no núcleo: ele carrega arquivos das versões 0.4, 0.5 e 0.6 que declaram
uma entidade externa e verifica o erro e que o alvo nunca é lido.

## Limites conhecidos

- O módulo `unbbayes.io.xmlbif.version7` tem o mesmo padrão e **ainda não** foi corrigido: o módulo não compila
  hoje (uma dependência não está em nenhum repositório), então a correção não pode ser compilada nem testada.
  Não abra arquivos da versão 7 que não sejam de confiança.
- Os outros leitores de XML do núcleo foram verificados: o detector de versão já ignorava DTDs e entidades, e
  nenhum outro leitor é criado nas fontes do núcleo. Os leitores de `.ump` dos módulos do UMP-ST foram
  corrigidos antes ([#368](https://github.com/UnBBayes/unbbayes/issues/368)).

Para relatar um problema de segurança, abra um
[aviso de segurança](https://github.com/UnBBayes/unbbayes/security/advisories/new) privado no GitHub, em vez de
uma issue pública.
