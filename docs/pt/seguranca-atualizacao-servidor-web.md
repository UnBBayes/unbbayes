# Aviso de segurança do servidor web 1.2.2: atualize o seu servidor

*In English: [Security note: update the web server to 1.2.2](../project/security-web-server-update.md).*

**Resumo.** A Web 1.2.2 atualiza a biblioteca org.json, o que corrige uma falha no servidor. Se você mantém o seu
próprio servidor do UnBBayes Web, atualize para a 1.2.2. O web.unbbayes.org já usa a 1.2.2; quem o usa não precisa
fazer nada.

| | |
|---|---|
| Afetado | Um servidor do UnBBayes Web anterior à **1.2.2**, ou um compilado a partir da tag `web-v1.3.0` ou da `main` de antes de 31 de dezembro de 2026. |
| Corrigido na | **Web 1.2.2**. |

## O que fazer

Atualize para a Web 1.2.2 ou posterior, pela [página de versões](https://github.com/UnBBayes/unbbayes/releases). Se
você mesmo o compila, compile de novo a partir da tag `web-v1.2.2` ou da `main` atual. A partir da 1.2.1 não há
migração de banco de dados.
