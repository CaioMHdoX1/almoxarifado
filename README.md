# Almoxaf

Sistema de controle de equipamentos e usuários de um almoxarifado de TI. Administradores cadastram pessoas e equipamentos, registram quem está com o quê, consultam itens por nome, código ou QR code e acompanham relatórios quinzenais de movimentação.

Os "usuários" cadastrados no sistema são as pessoas que recebem equipamentos e não fazem login. Só os administradores acessam o painel.

## Stack

- Frontend: React 19, Vite, Base UI e TanStack Query
- Backend: Java 21, Jakarta EE (Servlets), Maven, empacotado como WAR e executado no Tomcat
- Banco: PostgreSQL (com pgAdmin para administração)
- Infraestrutura: Docker Compose, Nginx servindo o frontend, Caddy com Let's Encrypt em produção

## Estrutura do repositório

```
almoxaf-project/
├── client/            # frontend
├── api/               # backend
├── db/init/           # scripts SQL, executados na primeira subida do container
├── .github/workflows/ # CI
└── docker-compose.yml
```

A navegação do frontend é feita por estado interno, sem TanStack Router. O motivo está em `ARCHITECTURE.md`.

## Como rodar

Precisa de Docker e Docker Compose.

```bash
cp .env.example .env
docker compose up -d --build
```

Serviços disponíveis:

- Frontend: http://localhost:3000
- API: http://localhost:8080
- PostgreSQL: localhost:5432 (credenciais no `.env`)
- pgAdmin: http://localhost:5050 (`admin@almoxaf.local` / `admin`)

O administrador criado pelo seed é `admin.master`, senha `123456`. Troque essa senha antes de publicar em produção (veja `DEPLOY.md`).

Para conferir se a API subiu:

```bash
curl http://localhost:8080/api/health
# {"data":{"status":"ok","database":"up"}}
```

### Resetar o banco

Os scripts de `db/init/` só rodam quando o volume do Postgres é criado. Se o schema mudar, ou se você quiser voltar ao estado inicial, recrie o volume:

```bash
docker compose down -v
docker compose up -d --build
```

Quem já tinha rodado uma versão anterior precisa fazer isso, porque o schema mudou: administradores agora ficam separados dos usuários, equipamentos ganharam novos campos e existe uma tabela de relatórios.

## Desenvolvimento

Para trabalhar no frontend com hot-reload, suba só o banco e a API pelo Docker e rode o client localmente:

```bash
cp .env.example .env
docker compose up -d --build db api

cd client
cp .env.example .env
npm install
npm run dev
```

O frontend fica em http://localhost:5173. Depois de entrar com `admin.master`, outros administradores podem ser cadastrados pelo menu "Administradores". O login de cada um é gerado a partir do nome completo, no formato `nome.sobrenome`.

Para subir apenas o banco e o pgAdmin:

```bash
docker compose up -d db pgadmin
```

### Teste de concorrência da entrega

`AlocacaoConcorrenciaIT` dispara entregas simultâneas do mesmo item contra um Postgres de verdade e confere que só uma passa; as demais recebem "já está com". O Surefire não seleciona classes `*IT` por padrão, então o `mvn test` comum nunca o executa; ele só roda quando pedido com `-Dtest=AlocacaoConcorrenciaIT` e com `ALMOXAF_IT_DB=true` (e `DB_URL`, `DB_USER` e `DB_PASSWORD` definidos). Por segurança, o nome do banco em `DB_URL` precisa terminar em `_it` ou `_test`; caso contrário o teste é pulado. Use um banco descartável, nunca o de desenvolvimento ou o de produção. A partir da raiz do projeto:

```bash
export DB_PASSWORD=<SENHA_DO_BANCO_DESCARTAVEL>
docker run -d --name almoxaf-it-db -p 55432:5432 \
  -e POSTGRES_USER=almoxaf_it -e POSTGRES_PASSWORD="$DB_PASSWORD" -e POSTGRES_DB=almoxaf_it \
  -v "$PWD/db/init/001_schema.sql:/docker-entrypoint-initdb.d/001_schema.sql:ro" \
  postgres:15

export ALMOXAF_IT_DB=true DB_URL=jdbc:postgresql://localhost:55432/almoxaf_it DB_USER=almoxaf_it
cd api && mvn -Dtest=AlocacaoConcorrenciaIT test

docker rm -f almoxaf-it-db
```

Nota: o teste foi executado contra PostgreSQL 15 real (20 execuções, 0 falhas) em 2026-12-03.

## API

As respostas seguem o formato `{ "data": ... }` em caso de sucesso e `{ "error": ... }` em caso de erro. Com exceção de `/api/health` e `/api/auth/login`, todas as rotas exigem sessão e respondem 401 sem ela.

Os exemplos usam um arquivo `cookies.txt` para guardar o cookie de sessão.

### Autenticação

```bash
# login: retorna o usuário e grava o cookie
curl -i -c cookies.txt -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"usuario":"admin.master","senha":"123456"}'

# quem está logado
curl -b cookies.txt http://localhost:8080/api/auth/me

# logout
curl -i -b cookies.txt -X POST http://localhost:8080/api/auth/logout
```

### Usuários

```bash
# prévia do identificador gerado a partir do nome
curl -b cookies.txt "http://localhost:8080/api/usuarios/identificador?nome=Ana%20Costa"

# criar (identificador repetido retorna 409 com "sugestao" no erro)
curl -i -b cookies.txt -X POST http://localhost:8080/api/usuarios \
  -H "Content-Type: application/json" \
  -d '{"nome":"Pedro Alves","identificador":"pedro.alves","projeto":"Projeto Orion"}'

# buscar por nome, já com os equipamentos alocados
curl -b cookies.txt "http://localhost:8080/api/usuarios?nome=Ana"
```

### Equipamentos

```bash
# criar
curl -i -b cookies.txt -X POST http://localhost:8080/api/equipamentos \
  -H "Content-Type: application/json" \
  -d '{"nome":"Monitor LG 27\" IPS","codigo":"PAT-00900","marca":"LG"}'

# buscar por nome (total, disponíveis, alocados e a lista)
curl -b cookies.txt "http://localhost:8080/api/equipamentos?nome=Monitor"

# listar todos
curl -b cookies.txt http://localhost:8080/api/equipamentos

# buscar por código exato (a leitura de QR code usa esta rota)
curl -b cookies.txt http://localhost:8080/api/equipamentos/codigo/PAT-00900

# editar (troque {id})
curl -i -b cookies.txt -X PUT http://localhost:8080/api/equipamentos/{id} \
  -H "Content-Type: application/json" \
  -d '{"nome":"Monitor LG 27\" IPS","codigo":"PAT-00900","marca":"LG (revisado)"}'

# remover (equipamento alocado retorna 422)
curl -i -b cookies.txt -X DELETE http://localhost:8080/api/equipamentos/{id}
```

### Entrega e devolução

Só itens individuais de equipamento podem ser entregues. Itens do tipo Almoxarifado (controlados por quantidade) são recusados com 422. O administrador responsável e as datas vêm do servidor (sessão e relógio do banco); o que for enviado no corpo sobre isso é ignorado.

```bash
# entregar um item a uma pessoa (troque {id} pelo id da pessoa; responde 201)
curl -i -b cookies.txt -X POST http://localhost:8080/api/alocacoes \
  -H "Content-Type: application/json" \
  -d '{"codigo":"PAT-00900","usuarioId":{id}}'

# devolver o item (responde 200)
curl -i -b cookies.txt -X POST http://localhost:8080/api/alocacoes/devolucao \
  -H "Content-Type: application/json" \
  -d '{"codigo":"PAT-00900"}'
```

A resposta traz `{ "data": { ... } }` com o nome do item, o código, o nome da pessoa e o identificador (`primeiro.ultimo`). Erros:

- 401: sem sessão.
- 400: corpo que não é um JSON objeto válido, `codigo` ausente ou em branco, ou `usuarioId` ausente ou que não seja um inteiro positivo (na devolução só o `codigo` é exigido).
- 404: equipamento ou pessoa não encontrados.
- 422: item já alocado (a mensagem diz "já está com" e o nome de quem está com ele), devolução de item que não está alocado, ou item de almoxarifado.

Na interface, a tela Entregas, no menu lateral, faz as duas operações. Cada entrega e devolução fica na auditoria (tipos `ENTREGA` e `DEVOLUCAO`) e aparece no relatório quinzenal.

#### Script de verificação

`scripts/verificar-entrega-devolucao.sh` percorre as rotas com `curl`: 401 sem login, cada caso de 400, a entrega e a devolução felizes e a segunda entrega do mesmo item (422). Imprime PASSOU ou FALHOU por caso e sai com código diferente de zero se algum falhar. As credenciais vêm só do ambiente:

```bash
export ALMOXAF_EMAIL=<LOGIN_ADMIN> ALMOXAF_SENHA=<SENHA_ADMIN>
export ALMOXAF_CODIGO_ITEM=<CODIGO_ITEM_DISPONIVEL> ALMOXAF_USUARIO_ID=<ID_DA_PESSOA>
# opcional: API_URL (padrão http://localhost:8080)
bash scripts/verificar-entrega-devolucao.sh
```

O script grava dados (uma entrega e uma devolução, com a auditoria correspondente). Use só com um banco local descartável, nunca em produção. `ALMOXAF_EMAIL` é o login do administrador (o campo `usuario` do `POST /api/auth/login`).

> Estado da validação: o script passou `bash -n` e foi executado em 2026-12-03 contra a API real (Tomcat) e um PostgreSQL 15 descartável com o seed: 19 casos, todos passaram.

### Relatórios

```bash
# gerar agora (por padrão, os últimos 15 dias)
curl -i -b cookies.txt -X POST http://localhost:8080/api/relatorios/gerar

# listar os já gerados
curl -b cookies.txt http://localhost:8080/api/relatorios

# detalhe de um relatório (troque {id})
curl -b cookies.txt http://localhost:8080/api/relatorios/{id}
```

Na interface, os relatórios ficam em Relatórios quinzenais, no menu lateral. A tela lista os relatórios gerados, tem o botão "Gerar agora" e, ao abrir um deles, mostra entregas, devoluções e quem estava com cada item no período.

## Equipamentos e QR code

Cada equipamento tem nome, código (patrimônio), marca, descrição e tipo. O tipo pode ser Equipamento ou Almoxarifado: itens de almoxarifado são controlados por quantidade e não são alocados a uma pessoa.

Ao cadastrar um equipamento, a tela mostra um QR code com o código do item (por exemplo `PAT-00812`). Dá para imprimir e colar no equipamento físico. Para ler, vá em Equipamentos, Ler QR code, e aponte a câmera. O sistema busca o item e mostra nome, marca, status e com quem ele está.

### A câmera exige HTTPS

O navegador só libera a câmera (`getUserMedia`) em HTTPS ou em `http://localhost`. Na prática:

- No computador, em `http://localhost:5173`, funciona.
- Em produção, funciona, inclusive no celular, porque o Caddy já cuida do HTTPS (veja `DEPLOY.md`).
- No celular, acessando o IP da rede local por HTTP (`http://192.168.0.42:5173`, por exemplo), não funciona.

Se precisar testar a câmera no celular antes do deploy, há duas saídas. A primeira é gerar um certificado local (com o [mkcert](https://github.com/FiloSottile/mkcert), por exemplo) e configurar o Vite para servir em HTTPS. A segunda é abrir um túnel temporário com `ngrok http 5173`; nesse caso a API (`VITE_API_URL`) também precisa estar em HTTPS, senão o navegador bloqueia as chamadas por conteúdo misto.

A leitura usa a Barcode Detection API do navegador. Chrome, Edge e Safari recentes suportam; o Firefox pode não suportar sem configuração extra. Se a câmera abrir e nada for reconhecido, tente o Chrome no Android ou o Safari no iPhone.

## Uso pelo celular

O frontend é responsivo. Em telas pequenas o menu lateral vira uma gaveta (ícone ☰ no canto superior esquerdo) e as tabelas longas ganham rolagem horizontal. Há também modo noturno, pelo botão no rodapé do menu.

Para ver o layout móvel no computador, ative o modo de dispositivo do DevTools (`Ctrl+Shift+M`). Nenhuma configuração é necessária.

Para testar em um celular de verdade, na mesma rede Wi-Fi do computador:

1. Descubra o IP local do computador: `ipconfig` no Windows (campo "Endereço IPv4") ou `ifconfig`/`ip addr` no Mac e Linux. Vamos supor `192.168.0.42`.
2. Inclua esse IP no `CLIENT_ORIGIN` da API, no `docker-compose.yml` ou no `.env`, já que por padrão só `localhost` é liberado:
   ```
   CLIENT_ORIGIN: http://localhost:5173,http://localhost:3000,http://192.168.0.42:5173
   ```
3. Em `client/.env`, aponte a API para o mesmo IP. Usar `localhost` não funciona, porque no celular ele não é o seu computador:
   ```
   VITE_API_URL=http://192.168.0.42:8080
   ```
4. Reinicie depois de qualquer mudança nessas variáveis:
   ```bash
   docker compose up -d --build api
   npm run dev
   ```
5. No celular, abra `http://192.168.0.42:5173`. O Vite já escuta em todas as interfaces (`host: true` no `vite.config.ts`).

Isso só funciona dentro da mesma rede. Com dados móveis só seria possível com uma VPN até o computador.

## Modelo de dados

- `administradores`: contas com acesso ao sistema.
- `usuarios`: nome, identificador (único, no formato `primeiro.ultimo`, ex.: `ana.costa`) e projeto.
- `equipamentos`: nome, código (único), marca, categoria (texto livre), descrição e tipo.
- `alocacoes`: histórico de quem está ou esteve com cada equipamento. `data_fim IS NULL` indica uma alocação ativa, e um índice único no banco impede que um equipamento tenha duas alocações ativas.
- `relatorios`: relatórios quinzenais gerados.
- `vw_equipamentos_status`: view que cruza equipamento, usuário atual e status (`disponivel` ou `alocado`). Alimenta as buscas por nome de usuário e por nome de equipamento.

## Segurança

Defesas implementadas no backend:

| Ameaça | Defesa |
|---|---|
| Força bruta no login | `RateLimiter`: 10 tentativas a cada 5 minutos por IP (`AuthServlet`) |
| CSRF | CORS com allowlist de origem, `CsrfOriginCheckFilter` (valida `Origin`/`Referer` em POST, PUT e DELETE) e cookie `SameSite=Strict` (`context.xml`), três camadas independentes |
| Fixação de sessão | A sessão existente é invalidada e recriada a cada login bem-sucedido |
| XSS refletido e clickjacking | `SecurityHeadersFilter` (`X-Content-Type-Options`, `X-Frame-Options`, `CSP`) |
| Vazamento do cookie de sessão | `HttpOnly` sempre ativo; `Secure` documentado no `web.xml` para uso com HTTPS |
| SQL injection | Todas as queries usam `PreparedStatement` com parâmetros |
| Enumeração de usuários | Mensagem genérica no login ("usuário ou senha inválidos") |
| Payload gigante | `RequestSizeLimitFilter` rejeita corpos acima de 1 MB antes de processar |
| Senha fraca | `PasswordPolicy`, aplicada no cadastro de administradores (`POST /api/administradores`) |
| Vazamento de erros internos | `ApiExceptionHandler` nunca devolve a exceção ao cliente, só registra no log do servidor |

### Checklist de produção

- [x] HTTPS com Caddy e Let's Encrypt automático (`DEPLOY.md`)
- [x] Cookie de sessão com `Secure` (`SECURE_COOKIES=true`, aplicado automaticamente pelo `docker-compose.prod.yml`)
- [x] Senha do administrador trocada antes de ir ao ar (`scripts/gerar-hash-senha.js`, ver `DEPLOY.md`)
- [x] Banco, API e frontend sem porta exposta à internet; só o Caddy é público
- [ ] Usuário de banco com permissões mínimas para a API. Hoje ela usa o `almoxaf`, que tem acesso total ao schema; em produção, restringir a `SELECT`, `INSERT`, `UPDATE` e `DELETE` nas tabelas necessárias, sem `DROP` ou `ALTER`
- [ ] `RateLimiter` compartilhado (Redis, por exemplo), caso a API passe a rodar em várias instâncias atrás de um load balancer
- [ ] Verificação periódica de CVEs nas dependências (`mvn dependency-check` ou similar): driver do Postgres, Jackson e HikariCP
- [ ] Backup automático do banco (passo 9 do `DEPLOY.md`)

## CI

O workflow `.github/workflows/ci.yml` roda a cada push ou pull request na branch `main`:

- client: `biome check`, `npm test` (Vitest) e `npm run build`
- api: `mvn test` e `mvn package` (gera o `.war`)

## Deploy

O passo a passo completo, do servidor zerado até o sistema no ar, está em [`DEPLOY.md`](./DEPLOY.md).

## Andamento do projeto

- [x] Etapa 0: esqueleto do monorepo
- [x] Etapa 1: banco de dados (schema e seed)
- [x] Etapa 2: base do backend
- [x] Etapa 3: autenticação por sessão
- [x] Etapa 4: backend, módulo Usuários
- [x] Etapa 5: backend, módulo Equipamentos
- [x] Etapa 6: base do frontend
- [x] Etapa 7: frontend, telas de Usuários
- [x] Etapa 8: frontend, telas de Equipamentos
- [x] Etapa 9: frontend, login com sessão real, guarda de rota e logout
- [x] Etapa 10: integração final (Docker Compose com os quatro serviços) e CI/CD

Ainda não existe roteamento por URL. A navegação usa estado interno (ver `ARCHITECTURE.md`).

### Migração de bancos de dev existentes (documento antigo para identificador)

Bancos criados antes da troca do documento antigo pelo identificador precisam rodar `MigracaoIdentificadores` uma vez. Ela gera o identificador `primeiro.ultimo` de cada usuário; se houver conflitos ou nomes sem sobrenome, lista tudo, faz rollback e aborta. Identificadores com mais de 100 caracteres também abortam a migração. Só quando tudo é resolvido, e na mesma transação, o histórico de auditoria é higienizado (a chave `cpf` é removida de `acoes_auditoria.dados_anteriores` e `dados_novos`, que são JSONB) e a coluna do documento antigo é removida. Se a migração abortar, o processo encerra com código de saída 1.

**Atenção: a migração é destrutiva (apaga o documento antigo). Faça backup/cópia do banco antes e teste primeiro em uma cópia.**

Execute a partir da raiz do repositório (`cd api` entra na pasta do módulo). Defina as variáveis de conexão (as mesmas da API; nunca grave a senha real em arquivos versionados):

- `DB_URL` (ex.: `jdbc:postgresql://<HOST>:5432/<BANCO>`)
- `DB_USER`
- `DB_PASSWORD` (use `<SENHA>`; obtenha do cofre de senhas)

Git Bash / Linux:

```bash
export DB_URL="jdbc:postgresql://<HOST>:5432/<BANCO>" DB_USER="<USUARIO>" DB_PASSWORD="<SENHA>"
cd api
mvn -q compile dependency:build-classpath -Dmdep.outputFile=cp.txt
java -cp "target/classes:$(cat cp.txt)" com.almoxaf.api.migration.MigracaoIdentificadores
rm cp.txt
```

Windows PowerShell:

```powershell
$env:DB_URL = "jdbc:postgresql://<HOST>:5432/<BANCO>"; $env:DB_USER = "<USUARIO>"; $env:DB_PASSWORD = "<SENHA>"
cd api
mvn -q compile dependency:build-classpath "-Dmdep.outputFile=cp.txt"
java -cp ("target/classes;" + (Get-Content cp.txt -Raw).Trim()) com.almoxaf.api.migration.MigracaoIdentificadores
Remove-Item cp.txt
```

Para conferir que o histórico ficou limpo: `SELECT count(*) FROM acoes_auditoria WHERE dados_anteriores ? 'cpf' OR dados_novos ? 'cpf';` deve retornar 0.

O arquivo `api/cp.txt` é temporário (já ignorado pelo Git) e deve ser apagado ao final. A migração é idempotente: se a coluna antiga não existe, ela apenas informa e encerra.
