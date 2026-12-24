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
   com `gh auth login`. O primeiro deploy (ou uma mudança em `service.yaml`): na raiz do repositório, rode
   `deploy/cloudrun/deploy.sh` com `PROJECT`, `DATABASE_URL` e `DATABASE_USER`; ele aplica `service.yaml` e move
   todo o tráfego de uma vez. Depois confira com `SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh URL`.
6. **Antes de cada versão, a cópia de teste** (#2247), com o "vai" do Rommel: `PROJECT=unbbayes GATE=1 deploy/cloudrun/deploy.sh` inicia um
   serviço à parte, `unbbayes-web-gate`, com um banco vazio que some junto com ele. Os testes que criam redes rodam nele, e não no banco
   dos visitantes. Depois, apague-o: `PROJECT=unbbayes GATE_DROP=1 deploy/cloudrun/deploy.sh`. A conta de serviço dele é criada uma
   vez e não recebe nenhum papel; veja os comandos em [The gate copy](../developer/web-hosting.md#the-gate-copy) (em inglês).
7. **Versões seguintes, primeiro sem tráfego** (#1874): `PROJECT=unbbayes PREVIEW=v110 deploy/cloudrun/deploy.sh`
   cria uma revisão com **0% do tráfego** na tag `v110` do Cloud Run, com as configurações da revisão atual (banco
   incluído, sem digitar nada dele), e mostra a URL da tag. Ele também põe essa URL em
   `UNBBAYES_WEB_ALLOWED_ORIGINS`; sem isso, o WebSocket do editor recebe 403 na prévia. Rode nela o portão de
   lançamento da web; ela usa o banco de produção, então só fluxos que não criam redes. Pelo menos 60 minutos
   depois, com o "vai", `PROJECT=unbbayes PROMOTE=v110 deploy/cloudrun/deploy.sh` manda 100% do tráfego para a tag e
   mostra a linha para voltar à revisão anterior. O build usa BuildKit (`DOCKER_BUILDKIT=1`), porque o
   `FROM --platform=$BUILDPLATFORM` do `web/Dockerfile` não funciona no builder clássico.

Configuração: lista de redes só com a galeria (`UNBBAYES_WEB_LIST_NETWORKS=gallery`, desde a Web 1.0.0-rc3: veja o [aviso de segurança](seguranca-lista-redes-web.md)), exclusão de redes desligada (`UNBBAYES_WEB_ALLOW_DELETE=with-sign-in`: ela só é ligada junto com o login; antes da Web 1.2.0, `false`), no máximo 1 instância, mínimo 0 (escala a zero), tempo limite de 3600 s para os
WebSockets, 1 GiB de memória. O plano gratuito do Neon tem 0,5 GB: reduza
`UNBBAYES_WEB_LIMITS_STORAGE_BYTES` para cerca de 400000000.
