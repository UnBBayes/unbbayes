# Hospedar a versão web: Google Cloud Run e Neon

A versão web roda como um contêiner no **Google Cloud Run**, com as redes num banco PostgreSQL
gratuito do **Neon**. Com pouco tráfego não custa nada. Ainda não há login: leia antes os
[limites de segurança](../developer/web-limits.md). Nada neste repositório guarda senha; a senha do
banco fica no Google Secret Manager.

O guia completo, com os comandos, está em inglês em [Hosting the web version](../developer/web-hosting.md).
Em resumo:

1. Crie um projeto no Neon (região próxima à do Cloud Run) e anote host, banco, usuário e senha.
   A URL JDBC é `jdbc:postgresql://HOST/BANCO?sslmode=require`.
2. Crie um projeto no Google Cloud, vincule o faturamento e crie um **alerta de orçamento de US$ 1**.
3. Ative Cloud Run, Artifact Registry, Secret Manager e Cloud Build e crie o repositório `unbbayes`.
4. Guarde a senha do banco no Secret Manager (`unbbayes-db-password`), digitando-a no terminal.
5. Só se publicam **versões**: faça checkout da tag `web-v…` de uma versão já publicada no GitHub
   (o script se recusa a rodar em qualquer outro commit e não tem como forçar) em um **checkout limpo** (sem arquivos modificados nem novos: o Cloud Build envia a árvore de trabalho), instale o `gh` e entre
   com `gh auth login`. Na raiz do repositório, rode `deploy/cloudrun/deploy.sh` com `PROJECT`, `DATABASE_URL` e
   `DATABASE_USER`. Depois confira com `SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh URL`.

Configuração: lista de redes só com a galeria (`UNBBAYES_WEB_LIST_NETWORKS=gallery`, desde a Web 1.0.0-rc2: veja o [aviso de segurança](seguranca-lista-redes-web.md)), exclusão de redes desligada (`UNBBAYES_WEB_ALLOW_DELETE=false`, pois não há login), no máximo 1 instância, mínimo 0 (escala a zero), tempo limite de 3600 s para os
WebSockets, 1 GiB de memória. O plano gratuito do Neon tem 0,5 GB: reduza
`UNBBAYES_WEB_LIMITS_STORAGE_BYTES` para cerca de 400000000.
