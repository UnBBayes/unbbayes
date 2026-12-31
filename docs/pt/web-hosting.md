# Hospedar a versão web: Google Cloud Run e Neon

A versão web roda como um contêiner no **Google Cloud Run**, com as redes num banco PostgreSQL
gratuito do **Neon**. Com pouco tráfego não custa nada. Enquanto não há login, qualquer pessoa pode usá-la: leia antes os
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
7. **Versões seguintes, primeiro sem tráfego** (#1874): `PROJECT=unbbayes PREVIEW=v120 LIVE_DATABASE=1 deploy/cloudrun/deploy.sh`
   cria uma revisão com **0% do tráfego** na tag `v120` do Cloud Run, com as configurações da revisão atual (banco
   incluído, sem digitar nada dele), e mostra a URL da tag. Ele também põe essa URL em
   `UNBBAYES_WEB_ALLOWED_ORIGINS`; sem isso, o WebSocket do editor recebe 403 na prévia. Rode nela o portão de
   lançamento da web; ela usa o banco de produção, então só fluxos que não criam redes. Pelo menos 60 minutos
   depois, com o "vai", `PROJECT=unbbayes PROMOTE=v120 deploy/cloudrun/deploy.sh` manda 100% do tráfego para a tag e
   mostra a linha para voltar à revisão anterior. **Depois da troca, tire as
   tags das revisões antigas** (deixe a da revisão que recebe o tráfego) e mantenha as revisões, pois voltar usa o nome da
   revisão: `gcloud run services update-traffic unbbayes-web --region us-east4 --project unbbayes --remove-tags v110,v120`. O build usa BuildKit (`DOCKER_BUILDKIT=1`), porque o
   `FROM --platform=$BUILDPLATFORM` do `web/Dockerfile` não funciona no builder clássico.
   **`LIVE_DATABASE=1` deixa a nova versão iniciar no banco de produção,** e as migrações dela o alteram na hora, antes de
   qualquer tráfego. Use só quando três coisas valem (#3303): a versão que está no ar foi testada no novo esquema, o Rommel criou
   um ponto de restauração, e o "vai" dele menciona a alteração do banco. Sem isso, o script diz qual banco usaria e para.
   O teste das duas versões no mesmo banco é `tools/web/migration_trial.py`. O ponto de restauração é um *snapshot* feito pelo Rommel no console do
   Neon, em **Backup & restore** com **Enhanced view** ligado, logo antes da prévia. Uma migração só acrescenta; remover ou renomear leva duas versões. Os passos, também para
   voltar atrás, estão em [Before a preview with new migrations](../developer/web-hosting.md#before-a-preview-with-new-migrations) (em inglês).
8. **Para ver antes os comandos,** acrescente `DRY_RUN=1`: o script mostra todos os comandos `gcloud`, sem executar nenhum e sem
   precisar de login. A saída não contém endereço do banco, senha nem segredo.
9. **Login** (#3557): o Rommel cria um aplicativo no Google e outro no GitHub e guarda quatro segredos no Secret Manager; o script
   só usa os nomes deles. `PREVIEW=signin` cria uma prévia para testar o login, que nunca recebe tráfego. No banco de produção, só
   depois que a Web 1.2.0 estiver no ar. `PREVIEW=v120 SIGN_IN=on GRACE_END=2027-04-01T12:00:00Z PRIVACY_NOTICE=/privacy ACCOUNT_PURGE=delete` prepara o login para todos, que
   começa com o `PROMOTE` e abre junto a API REST, `/api/v1`; `GRACE_END` é a data em que as redes de antes das contas deixam de abrir pelo link, 90 dias depois (use o meio-dia em UTC: com a meia-noite, o editor mostra o dia anterior a quem está no Brasil), e
   `PRIVACY_NOTICE=/privacy` é o aviso de privacidade do próprio programa (#3830), sem o qual não haveria barra de cookies: o script para se a página não abrir. Com ele vêm os termos de uso, em `/terms` (#3863), e sem eles não dá para ligar a entrada: `SIGN_IN=on` não aceita um aviso de outro endereço. `ACCOUNT_PURGE=delete` remove, depois de 7 dias, o que resta de uma conta excluída, como diz o aviso (#3824).
   Os segredos, os endereços de retorno e os comandos estão em [Sign-in](../developer/web-hosting.md#sign-in) (em inglês).

Configuração: lista de redes só com a galeria (`UNBBAYES_WEB_LIST_NETWORKS=gallery`, desde a Web 1.0.0-rc3: veja o [aviso de segurança](seguranca-lista-redes-web.md)), exclusão de redes desligada (`UNBBAYES_WEB_ALLOW_DELETE=with-sign-in`: ela só é ligada junto com o login; antes da Web 1.2.0, `false`), no máximo 1 instância, mínimo 0 (escala a zero), tempo limite de 3600 s para os
WebSockets, 1 GiB de memória. O plano gratuito do Neon tem 0,5 GB: reduza
`UNBBAYES_WEB_LIMITS_STORAGE_BYTES` para cerca de 400000000.

**O que mantém o banco acordado** (#3875): o Neon conta as horas em que o banco está acordado e o deixa dormir depois de 5 minutos sem consultas. A partir da Web 1.2.0,
um editor aberto que ninguém usa não o mantém mais acordado. O que o acorda: alguém usar o site; as limpezas, todas juntas, um minuto depois de o servidor iniciar e
então a cada hora; e um editor que se conecta de novo, porque o Cloud Run encerra cada conexão depois de 60 minutos. A primeira ação depois disso espera o
banco acordar e então funciona; nenhuma edição se perde. Não ligue o keep-alive nem um mínimo de conexões ociosas (`spring.datasource.hikari.*`), e não deixe um monitor
chamar `/actuator/health` a cada poucos minutos: isso consulta o banco. `/actuator/health/readiness` não consulta.

## Tarefas

As tarefas (*homework*) ficam desligadas até `UNBBAYES_WEB_HOMEWORK_ENABLED=true`, e precisam do login. Ainda não estão prontas
para serem ligadas. Depois que estiveram ligadas e os alunos têm cópias:

- **Com problema nas tarefas, desligue a chave; não volte a versão.** As cópias continuam abrindo e sendo guardadas com ela desligada.
- **Nunca volte a uma versão anterior às tarefas** enquanto houver cópias. Ela não as abre, e apaga a cópia de um visitante que
  ficou `guest.kept-for` (7 dias) sem edição, como qualquer rede de visitante.
- **Não encurte `unbbayes.web.auth.guest-cookie-lifetime`.** O cookie de visitante precisa durar mais que a cópia. O servidor só
  confere isso com as tarefas ligadas.

## Login no seu próprio servidor

Um servidor que você mesmo roda não tem login até você ligá-lo. Com ele, cada pessoa tem as próprias redes, visitantes têm limites menores, e as redes
são compartilhadas por links feitos para isso: [Visitantes e contas](editor-web.md#visitantes-e-contas) mostra o que as pessoas veem. Ele precisa do PostgreSQL, que o
`docker compose` inicia para você, e de pelo menos um lugar com que entrar.

1. **Escolha o endereço do servidor,** o que as pessoas digitam, sem caminho: `https://web.example.org`, ou `http://localhost:8080` para testar
   no seu computador. Qualquer outro endereço precisa ser `https`. Para testar em `localhost`, use o Chrome: o motor do Safari não guarda os
   cookies de login e de visitante sem `https`, então ninguém continua conectado e **Nova rede** volta à página inicial.
2. **Registre um aplicativo** no Google, no GitHub ou nos dois. É grátis, e cada um dá um client ID e um client secret. Informe este endereço de retorno:

    | | Onde | Endereço de retorno |
    |---|---|---|
    | GitHub | Settings, Developer settings, OAuth Apps | `<endereço do servidor>/auth/callback/github` |
    | Google | console do Google Cloud, cliente OAuth do tipo *aplicativo da Web* | `<endereço do servidor>/auth/callback/google` |

3. **Passe as configurações ao servidor.** Com o `docker compose`, crie um arquivo `compose.override.yaml` ao lado do `compose.yaml`. Este é para o GitHub:

    ```yaml
    services:
      server:
        environment:
          UNBBAYES_WEB_AUTH_MODE: "on"
          UNBBAYES_WEB_AUTH_BASE_URL: http://localhost:8080
          UNBBAYES_WEB_ALLOWED_ORIGINS: http://localhost:8080
          UNBBAYES_WEB_AUTH_GITHUB_CLIENT_ID: ${GITHUB_CLIENT_ID}
          UNBBAYES_WEB_AUTH_GITHUB_CLIENT_SECRET: ${GITHUB_CLIENT_SECRET}
    ```

    Para o Google, os nomes são `UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_ID` e `UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_SECRET`. As aspas em `"on"` são necessárias.
4. **Não deixe o segredo em arquivos que outras pessoas veem.** Defina `GITHUB_CLIENT_ID` e `GITHUB_CLIENT_SECRET` no ambiente do shell que inicia o servidor, ou em um
   arquivo `.env` na mesma pasta que só você possa ler. Nunca faça commit deles. Em um servidor hospedado, use o cofre de segredos dele.
5. **Inicie** com `docker compose up`. A barra superior agora tem **Entrar**. Se faltar uma configuração, o servidor não inicia,
   e as últimas linhas do log dizem qual é.

**Outro provedor,** como o da sua universidade, funciona se usar OpenID Connect. Defina `unbbayes.web.auth.oidc.uni.name`, `issuer-uri`, `client-id` e `client-secret`,
em que `uni` é um id que você escolhe. Como variáveis de ambiente: `UNBBAYES_WEB_AUTH_OIDC_UNI_NAME`, `..._ISSUERURI`, `..._CLIENTID` e
`..._CLIENTSECRET`, sem sublinhado dentro da última palavra. O endereço de retorno termina no id: `/auth/callback/uni`.

**Antes de ligá-lo para outras pessoas:**

- **As redes que já existem** não são de ninguém e continuam abrindo pelo link. Defina `UNBBAYES_WEB_AUTH_LEGACY_GRACE_END` com o momento em que isso acaba, data e
  hora, como `2030-01-31T12:00:00Z`, e avise que cada pessoa pode reivindicar as suas até lá. As que ninguém reivindicou são excluídas 7 dias depois dessa data. Por isso, confira o
  ano: com uma data há mais de 7 dias no passado, o servidor as exclui um minuto depois de iniciar, menos as editadas ou restauradas nos últimos 7 dias
  ([detalhes, em inglês](../developer/web-hosting.md#turning-sign-in-on-check-the-end-date)).
- **O seu aviso de privacidade.** Defina `UNBBAYES_WEB_AUTH_PRIVACY_NOTICE` com o endereço completo dele, e não com `/privacy`: essa página diz quem mantém o web.unbbayes.org. A janela para entrar e o menu da conta passam a
  apontar para ele, e o site ganha um rodapé e uma barra sobre cookies. Sem ele, o link abre a seção Privacidade do nosso guia, que é sobre a nossa cópia pública, não sobre a sua.
- **Os seus termos de uso,** se você tiver. Defina `UNBBAYES_WEB_AUTH_TERMS_OF_USE` com o endereço completo deles, e não com `/terms`, que é só para o web.unbbayes.org. A janela para entrar
  diz então que a pessoa aceita os termos, e o rodapé e o menu Ajuda têm o link. O rodapé precisa do aviso acima.
- **Atrás de um proxy** que termina o TLS, defina `UNBBAYES_WEB_TRUST_PROXY=true`.
- **Os limites** de visitantes e contas também são configurações: [Safety limits](../developer/web-limits.md#guests-and-accounts-with-sign-in-on) (em inglês).

Para desligar o login de novo, mude o modo para `off` e mantenha a mesma versão. As redes privadas então não abrem para ninguém até ele voltar.
