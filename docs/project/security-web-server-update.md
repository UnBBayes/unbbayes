# Security note: update the web server to 1.2.2

*Em português: [Aviso de segurança do servidor web 1.2.2: atualize o seu servidor](../pt/seguranca-atualizacao-servidor-web.md).*

**Summary.** Web 1.2.2 updates the org.json library, which repairs a fault in the server. If you run your own UnBBayes
Web server, please update to 1.2.2. web.unbbayes.org already runs 1.2.2; its users need to do nothing.

| | |
|---|---|
| Affected | A UnBBayes Web server older than **1.2.2**, or one built from the tag `web-v1.3.0` or from `main` before 31 December 2026. |
| Fixed in | **Web 1.2.2**. |

## What to do

Update to Web 1.2.2 or later, from the [releases page](https://github.com/UnBBayes/unbbayes/releases). If you build it
yourself, build it again from the tag `web-v1.2.2` or from the present `main`. From 1.2.1 there is no database
migration.
