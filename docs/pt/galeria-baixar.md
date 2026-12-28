# Baixar um modelo da galeria

Pegue uma rede bayesiana clássica da galeria e abra no seu UnBBayes. Cada download é um arquivo `.net` do UnBBayes. O cabeçalho dele dá o crédito aos autores do modelo e diz de onde vem o arquivo. **Fonte** abre a página onde o modelo foi publicado, com o arquivo da publicação original. Esse arquivo pode ser diferente da cópia do próprio UnBBayes, e a entrada avisa quando é.

Um modelo só tem botão de download quando podemos distribuir o arquivo dele: a cópia do próprio UnBBayes, ou uma cópia do bnlearn distribuída com a permissão do autor. A evidência de cada um está em [Modelos da galeria](galeria.md). Os outros modelos têm link para as suas fontes.

<!-- gallery:downloads -->

## Abrir um download

- **No navegador, sem instalar nada:** **Abrir no UnBBayes** abre o modelo no [editor web](editor-web.md#abrir-um-modelo-da-galeria-ou-um-arquivo-na-web), depois de mostrar a licença e o crédito.
- **Desktop:** escolha **File > Open** e selecione o arquivo `.net`. Na versão 4.50.0: **File > Open from Gallery...** também vai buscar um modelo na sua fonte ([Abrir um modelo da galeria](abrir-da-galeria.md)).
- **Baixar todos:** descompacte o arquivo na pasta de exemplos do UnBBayes. Cada modelo tem a sua própria pasta, com o arquivo `.net` e um `CREDITS.txt` com a citação, a fonte, a evidência da licença e a data da verificação.

Todos os arquivos desta página são gerados a partir do catálogo da galeria (`tools/gallery/catalogue.py`) quando o site é construído, e cada um é testado: abre no UnBBayes e dá as mesmas marginais que uma referência independente calculada com o pgmpy.

Em inglês: [Download a model from the gallery](../gallery/index.md).
