# Arquitetura do Almoxaf

Este documento descreve a hierarquia de pastas definida para o projeto e o
papel de cada uma. Nenhuma lógica foi implementada ainda (isso acontece nas
próximas etapas) — este é o "esqueleto" que vai comportar tudo.

---

## `api/` — Backend (Java 21, Jakarta EE, sem framework, Maven)

Arquitetura em camadas clássica: **Controller → Service → Repository → Model**,
com DTO/Mapper para nunca expor entidades de banco diretamente na API.

```
api/
└── src/
    ├── main/
    │   ├── java/com/almoxaf/api/
    │   │   ├── config/        Configuração de infraestrutura: DataSource/pool
    │   │   │                  de conexão com o Postgres, leitura de variáveis
    │   │   │                  de ambiente, inicialização (ServletContextListener).
    │   │   │
    │   │   ├── controller/    Servlets Jakarta EE (@WebServlet). Cada rota REST
    │   │   │                  vira uma classe aqui (ex: UsuarioServlet,
    │   │   │                  EquipamentoServlet, AlocacaoServlet, AuthServlet). Responsáveis
    │   │   │                  só por: ler request, chamar o Service, escrever
    │   │   │                  a resposta { data: ... }. Sem regra de negócio.
    │   │   │
    │   │   ├── service/       Regras de negócio (ex: UsuarioService,
    │   │   │                  EquipamentoService, AlocacaoService, AuthService).
    │   │   │                  Ex.: "um equipamento não pode ter 2 alocações
    │   │   │                  ativas", "identificador deve ser único", "gerar contagem
    │   │   │                  disponível/alocado ao buscar por nome".
    │   │   │                  Detalhes do AlocacaoService na seção "Entrega
    │   │   │                  e devolução" abaixo.
    │   │   │
    │   │   ├── repository/    Acesso a dados via JDBC puro (DAO). Uma classe
    │   │   │                  por agregado (UsuarioRepository,
    │   │   │                  EquipamentoRepository, AlocacaoRepository).
    │   │   │                  Só SQL + mapeamento ResultSet → Model. Sem
    │   │   │                  regra de negócio.
    │   │   │
    │   │   ├── model/         Classes de domínio (POJOs) que espelham as
    │   │   │                  tabelas: Usuario, Equipamento, Alocacao.
    │   │   │                  Usadas internamente entre repository e service.
    │   │   │
    │   │   ├── dto/           Objetos de entrada/saída da API (o que trafega
    │   │   │                  em JSON): UsuarioRequestDTO, UsuarioResponseDTO,
    │   │   │                  EquipamentoResponseDTO,
    │   │   │                  EquipamentoBuscaResponseDTO (total/disponível/
    │   │   │                  alocado + lista), LoginRequestDTO, etc.
    │   │   │
    │   │   ├── mapper/        Conversão Model <-> DTO (ex: UsuarioMapper,
    │   │   │                  EquipamentoMapper). Mantém o Service limpo.
    │   │   │
    │   │   ├── filter/        Jakarta Filters, nesta ordem: RequestSizeLimitFilter
    │   │   │                  (rejeita corpo gigante) → SecurityHeadersFilter
    │   │   │                  (headers de segurança) → CorsFilter (libera o
    │   │   │                  client) → CsrfOriginCheckFilter (valida Origin/
    │   │   │                  Referer) → AuthFilter (exige sessão válida).
    │   │   │
    │   │   ├── exception/     Exceções customizadas (ex:
    │   │   │                  RecursoNaoEncontradoException,
    │   │   │                  RegraDeNegocioException,
    │   │   │                  RegistroDuplicadoException) + um handler central que
    │   │   │                  as traduz em respostas HTTP com status/JSON
    │   │   │                  padronizados.
    │   │   │
    │   │   └── util/          Utilidades transversais: JsonResponseWriter
    │   │                      (padroniza { data: ... } / { error: ... }),
    │   │                      PasswordHasher (hash de senha), validações
    │   │                      genéricas.
    │   │
    │   ├── resources/         application.properties / db.properties
    │   │                      (config de conexão, lidas via classpath).
    │   │
    │   └── webapp/
    │       └── WEB-INF/       web.xml (se necessário além de anotações) e
    │                          descritores do WAR.
    │
    └── test/
        └── java/com/almoxaf/api/
            ├── service/        Testes unitários de regra de negócio.
            └── repository/     Testes de integração de queries (contra um
                                 Postgres de teste/testcontainers).
```

**Fluxo de uma requisição**, ex. "buscar equipamento por nome":
`EquipamentoServlet` (controller) → `EquipamentoService` (aplica regra:
agrupar por nome, contar disponível/alocado) → `EquipamentoRepository`
(consulta `vw_equipamentos_status` no Postgres) → `EquipamentoMapper`
(monta `EquipamentoBuscaResponseDTO`) → `JsonResponseWriter` devolve
`{ data: { total, disponiveis, alocados, itens: [...] } }`.

### Entrega e devolução (`AlocacaoService`)

O `AlocacaoServlet` expõe `POST /api/alocacoes` (entrega) e
`POST /api/alocacoes/devolucao` (devolução). Ele só valida o corpo e
delega para o `AlocacaoService`; as regras são estas:

- **Uma transação por operação.** Cada `entregar`/`devolver` abre uma
  conexão, desliga o auto-commit, faz tudo (consulta da alocação ativa,
  `INSERT`/`UPDATE` em `alocacoes` e o registro de auditoria) e só então
  dá `commit`. Qualquer falha faz `rollback`, então nunca fica uma
  alocação sem o registro de auditoria correspondente, nem o contrário.
- **Datas do servidor.** `data_inicio` e `data_fim` são gravadas com
  `now()` do Postgres no próprio `INSERT`/`UPDATE`; o cliente não envia
  nem influencia data nenhuma.
- **Administrador vem da sessão.** O servlet lê o id da sessão
  (`SessionKeys.ADMINISTRADOR_ID`) e o passa ao serviço. Qualquer
  `administradorId` enviado no corpo é ignorado.
- **Concorrência.** O índice único parcial de `alocacoes`
  (`data_fim IS NULL`) garante, no banco, no máximo uma alocação ativa por
  equipamento. Se duas entregas do mesmo item correm juntas, a perdedora
  recebe `23505` (violação de unicidade); o serviço traduz isso em
  `RegraDeNegocioException` com a mensagem "já está com <pessoa>" (HTTP
  422), buscando o nome de quem ficou com o item. A checagem prévia da
  alocação ativa dá a mesma mensagem no caso sem corrida.
- **Auditoria.** Cada operação grava um movimento `ENTREGA` ou
  `DEVOLUCAO` em `AuditoriaService`, na mesma transação. Esses tipos não
  podem ser desfeitos pela tela de auditoria; a correção é uma nova
  operação (por exemplo, devolver o item).
- **Escopo.** Só itens individuais de equipamento. Itens do tipo
  `almoxarifado` (controlados por quantidade) são recusados com 422.
- **Resposta.** `AlocacaoResultadoDTO` com nome do item, código, nome da
  pessoa e CPF mascarado; a entrega responde 201 e a devolução 200.
  Sem sessão, as duas rotas respondem 401 (via `AuthFilter`).

**Fluxo de uma entrega**: tela Entregas (`AlocacoesPage`) → `useEntregar`
→ `AlocacaoServlet` → `AlocacaoService.entregar` → `AlocacaoRepository`
(`buscarAtivaPorEquipamento`, `criar`) + `AuditoriaService.registrarEntrega`
na mesma transação → `{ data: { ... } }`.

O teste `AlocacaoConcorrenciaIT` exercita a corrida contra um Postgres de
verdade e só roda com `ALMOXAF_IT_DB=true` (veja o README).

---

## `client/` — Frontend (React 19, Vite via `vp`, TanStack Router/Query)

Organização **híbrida**: `routes/` cuida só de roteamento (TanStack Router
file-based), e a lógica de cada domínio fica isolada em `features/`.

```
client/
├── public/                  Assets estáticos (favicon, imagens fixas).
│
└── src/
    ├── routes/               Definição de rotas (TanStack Router). Cada
    │   ├── __root.tsx         arquivo aqui vira uma URL. Componentes ficam
    │   ├── index.tsx          finos: só montam a página usando os
    │   ├── login.tsx          componentes de features/ e components/.
    │   ├── usuarios/
    │   │   ├── index.tsx      Rota "consultar usuário"
    │   │   └── novo.tsx       Rota "adicionar usuário"
    │   └── equipamentos/
    │       ├── index.tsx      Rota "consultar equipamento"
    │       ├── novo.tsx       Rota "adicionar equipamento"
    │       └── editar.$id.tsx Rota "editar equipamento" (parâmetro dinâmico)
    │   (routeTree.gen.ts é gerado automaticamente pelo TanStack Router,
    │    não é escrito manualmente — por isso está no .gitignore)
    │
    ├── features/             Um subpasta por domínio de negócio. Cada uma
    │   │                     concentra tudo que é específico daquele
    │   │                     domínio: chamadas de API, schemas de validação
    │   │                     e componentes que só fazem sentido ali.
    │   ├── usuarios/
    │   │   ├── api.ts         Hooks TanStack Query (useUsuarios,
    │   │   │                  useUsuarioPorNome, useCriarUsuario)
    │   │   ├── types.ts       Schemas Zod (validação) + tipos TS inferidos
    │   │   └── components/    UsuarioForm, UsuarioTabela,
    │   │                      EquipamentosDoUsuarioLista
    │   ├── equipamentos/
    │   │   ├── api.ts         useEquipamentos, useBuscaPorNome (retorna
    │   │   │                  total/disponível/alocado + lista),
    │   │   │                  useCriarEquipamento, useRemoverEquipamento
    │   │   ├── types.ts
    │   │   └── components/    EquipamentoForm, EquipamentoTabela,
    │   │                      ResumoDisponibilidade (cards com os totais)
    │   ├── alocacoes/
    │   │   ├── api.ts         useEntregar, useDevolver (invalidam as buscas
    │   │   │                  de equipamentos e usuários ao concluir)
    │   │   ├── types.ts       AlocacaoResultado (espelha AlocacaoResultadoDTO)
    │   │   └── components/    AlocacoesPage (item "Entregas" do menu),
    │   │                      EntregarItem, DevolverItem, SeletorItem,
    │   │                      SeletorPessoa
    │   └── auth/
    │       ├── api.ts         useLogin, useLogout, useSessaoAtual
    │       └── types.ts       + AuthContext/useAuth (guarda de rotas)
    │
    ├── components/            Componentes genéricos, reutilizáveis entre
    │   ├── ui/                 features (não sabem nada de "usuário" ou
    │   │                       "equipamento").
    │   │                       ui/: wrappers em cima do Base UI (Button,
    │   │                       Input, Dialog, Table, Select...) — troca do
    │   │                       shadcn/Radix do export original do Figma.
    │   ├── layout/             Header, Sidebar, PageShell (vindos do
    │   │                       App.tsx original, "promovidos" a componentes
    │   │                       reutilizáveis).
    │   ├── forms/              Campos de formulário genéricos (FieldWrapper,
    │   │                       FormError) usados pelos forms de cada feature.
    │   └── feedback/           Wrappers de Sonner (toasts de sucesso/erro),
    │                           Skeletons/Spinners de loading.
    │
    ├── lib/                   Infraestrutura transversal do client.
    │   ├── api-client.ts       fetch wrapper: base URL da API, credentials
    │   │                       "include" (cookie de sessão), parse de
    │   │                       { data: ... } / { error: ... }.
    │   ├── query-client.ts     Instância única do QueryClient (TanStack
    │   │                       Query) + configs default (retry, staleTime).
    │   └── utils.ts             Helpers genéricos (formatData...)
    │
    ├── styles/                 tailwind.css, theme.css (variáveis oklch),
    │                           fonts.css — já existentes do export do Figma.
    │
    ├── test/                   Testes com Vitest (unitários de componentes/
    │                           hooks). Specs também podem ficar colocados
    │                           junto do arquivo testado (*.test.tsx).
    │
    └── main.tsx                Bootstrap: cria o root React, injeta
                                 QueryClientProvider + RouterProvider.
```

**Fluxo de uma tela**, ex. "consultar equipamento por nome":
rota `equipamentos/index.tsx` → usa `features/equipamentos/components/EquipamentoTabela`
+ `ResumoDisponibilidade` → que consomem `useBuscaPorNome` (de
`features/equipamentos/api.ts`, TanStack Query) → que chama `lib/api-client.ts`
→ que bate no endpoint do `EquipamentoServlet` na API.

---

## Por que essa separação

- **`routes/` vs `features/`**: rotas ficam "burras" (só composição), então
  trocar de roteador ou reorganizar URLs no futuro não obriga a mexer na
  lógica de negócio do frontend.
- **Camadas do backend espelham o fluxo de uma request**: cada camada só
  conhece a camada imediatamente abaixo (`controller` não conhece `repository`
  diretamente, por exemplo), o que facilita testar `service/` isoladamente
  com mocks de `repository/`.
- **DTO separado de Model**: a API nunca vaza detalhes de schema do banco
  (nomes de coluna, ids internos que não deveriam ser expostos, etc.) para o
  cliente.

## Próximas etapas que preenchem essa estrutura

- Etapa 2 → arquivos de `api/config`, `api/util`, `pom.xml`
- Etapa 3 → `api/filter`, `AuthServlet`, `AuthService`
- Etapa 4 → classes de `usuarios` em cada camada
- Etapa 5 → classes de `equipamentos`/`alocacoes` em cada camada
- Etapa 6 → configuração base do `client` (vp, Tailwind, Base UI, Router, Query)
- Etapa 7/8/9 → conteúdo de `features/usuarios`, `features/equipamentos`, `features/auth`
