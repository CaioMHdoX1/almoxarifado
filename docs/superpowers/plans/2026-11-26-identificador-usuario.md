# Identificador `primeiro.ultimo` no lugar do CPF — Plano de implementação

> **Para agentes:** SUB-SKILL OBRIGATÓRIA: usar superpowers:subagent-driven-development (recomendado) ou superpowers:executing-plans para executar tarefa a tarefa. Os passos usam checkbox (`- [ ]`).

**Objetivo:** Substituir o CPF do usuário comum por um identificador `primeiro.ultimo` (gerado pelo servidor, editável, único), removendo o CPF de todo o sistema.

**Arquitetura:** O servidor é a única fonte da regra: `GeradorIdentificador` (puro) gera identificador e sugestão; um `GET` de prévia devolve identificador/disponibilidade/sugestão; o `POST` revalida e o `UNIQUE` do banco protege contra corrida (SQLState 23505 → `RegistroDuplicadoException` com sugestão). O frontend só exibe e edita.

**Stack:** Java 21 / Servlets / Tomcat / PostgreSQL / JUnit + Mockito (Maven, pasta `api`); React 19 / Vite / zod / react-hook-form / @tanstack/react-query / vitest (pasta `client`).

**Spec:** `docs/superpowers/specs/2026-11-26-identificador-usuario-design.md`

## Restrições globais

- Identificador: minúsculas, sem acento/cedilha; formato `^[a-z]+(\.[a-z]+)+$`.
- Partículas ignoradas: da, de, do, das, dos, e. Sufixos (júnior, filho, neto, sobrinho) **contam** como último nome.
- Sugestão em conflito: troca o último sobrenome pelo penúltimo válido; sem penúltimo (nome de duas palavras) ou penúltimo também ocupado → sem sugestão, admin edita à mão.
- Antiobjetivo: nenhum `cpf` pode sobrar em banco, DTOs, relatórios, planilhas, auditoria, docs. Verificação final: `grep -rli cpf` no repo só pode achar o script de migração.
- Não mexer no login de administradores. Sem segredos reais em código/seed (só dados fictícios).
- Mensagens de erro em português. Reaproveitar `RegistroDuplicadoException` (HTTP 409).

## Review Focus

1. Nome com espaços extras/múltiplos espaços e maiúsculas (`"  ana   BEATRIZ  costa "`) → `ana.costa`, sem erro. (Task 2)
2. Nome de uma palavra só, ou só partículas/dígitos/caracteres não latinos (`"Maria"`, `"da de"`, `"李 王"`) → erro claro "informe nome e sobrenome", nunca identificador vazio ou `maria.`. (Task 2, 3)
3. Corrida prévia × salvar: prévia diz "disponível", outro cadastro ocupa antes do POST → 409 com sugestão, não 500. (Task 3)
4. Migração com identificadores gerados duplicados (dois "João Silva") → aborta sem alterar nada e lista os conflitos. (Task 1)
5. Admin edita o identificador à mão para algo inválido (`Ana.Costa`, `ana`, `ana..costa`) → servidor rejeita no POST mesmo que o frontend deixe passar. (Task 3)

---

### Task 1: Banco, seed e migração

**Files:**
- Modify: `db/init/001_schema.sql` (linhas ~64 e ~69), `db/init/002_seed.sql` (linha ~20 e lookups das linhas ~66–90)
- Create: `api/src/main/java/com/almoxaf/api/migration/MigracaoIdentificadores.java` (depende da Task 2)
- Test: `api/src/test/java/com/almoxaf/api/migration/MigracaoIdentificadoresTest.java`

**Interfaces:**
- Consumes: `GeradorIdentificador.gerar(String)` (Task 2).
- Produces: coluna `usuarios.identificador VARCHAR(100) NOT NULL UNIQUE` com `CONSTRAINT chk_identificador_formato CHECK (identificador ~ '^[a-z]+(\.[a-z]+)+$')`; sem `cpf`. `MigracaoIdentificadores.planejar(List<UsuarioNome>) -> PlanoMigracao` (puro: mapa id→identificador e lista de conflitos) e `main(String[])` que aplica numa única transação.

- [ ] **Step 1: Teste falhando** — `MigracaoIdentificadoresTest`: `planejar` com `[(1,"João Silva"),(2,"Joao da Silva"),(3,"Ana Costa")]` retorna conflitos `{"joao.silva": [1,2]}` e nenhum mapeamento aplicável; com `[(1,"João Silva"),(3,"Ana Costa")]` retorna `{1:"joao.silva",3:"ana.costa"}` sem conflitos; nome sem sobrenome entra em lista de "inválidos".
- [ ] **Step 2: Rodar** `cd api && mvn -q test -Dtest=MigracaoIdentificadoresTest` → FALHA (classe inexistente).
- [ ] **Step 3: Implementar** `planejar` e `main`: `main` lê a conexão por `DataSourceProvider`, roda em transação: adiciona coluna nullable, preenche, **se houver conflito/inválido imprime a lista e faz rollback**, senão aplica `NOT NULL`, `UNIQUE`, CHECK e `DROP COLUMN cpf` (e `chk_cpf_formato`). Idempotente: se `cpf` já não existe, encerra com mensagem.
- [ ] **Step 4: Rodar** o teste → PASSA.
- [ ] **Step 5: Schema/seed** — em `001_schema.sql` trocar `cpf`/`chk_cpf_formato` por `identificador` + `chk_identificador_formato`; em `002_seed.sql` inserir usuários com identificadores fictícios (`ana.costa` etc.) e trocar `u.cpf = '...'` por `u.identificador = '...'`. Validar subindo o banco limpo: `docker compose down -v && docker compose up -d db` e conferir que o init termina sem erro.
- [ ] **Step 6: Commit** `feat(db): identificador substitui cpf em usuarios`

### Task 2: Gerador de identificador (regra pura)

**Files:**
- Create: `api/src/main/java/com/almoxaf/api/service/GeradorIdentificador.java`
- Test: `api/src/test/java/com/almoxaf/api/service/GeradorIdentificadorTest.java`

**Interfaces:**
- Produces:
  - `static Optional<String> gerar(String nome)` — vazio se não houver primeiro nome e ao menos um sobrenome válido.
  - `static Optional<String> sugerirAlternativa(String nome)` — primeiro + penúltimo sobrenome válido; vazio se não existir.
  - `static boolean formatoValido(String identificador)` — `^[a-z]+(\.[a-z]+)+$`.

- [ ] **Step 1: Testes falhando** (nome → esperado): `"Ana Beatriz Côsta"`→`ana.costa`; `"Maria da Silva"`→`maria.silva`; `"Francisco Felipe Fernando Filho"`→`francisco.filho`; `"  ana   BEATRIZ  costa "`→`ana.costa`; `"Maria"`, `"Maria da"`, `"123 456"`, `"李 王"`, `""`, `null` → vazio. `sugerirAlternativa`: `"João de Souza Lima"`→`joao.souza`; `"Francisco Felipe Fernando Filho"`→`francisco.fernando`; `"Ana Costa"`→vazio. `formatoValido`: `ana.costa` true; `Ana.Costa`, `ana`, `ana..costa`, `ana.costa.` false.
- [ ] **Step 2: Rodar** `mvn -q test -Dtest=GeradorIdentificadorTest` → FALHA.
- [ ] **Step 3: Implementar** com `java.text.Normalizer` (NFD, remover marcas combinantes), minúsculas, separar por espaços, remover de cada token tudo que não for `a-z`, descartar tokens vazios e partículas; primeiro token = primeiro nome; sobrenomes = demais.
- [ ] **Step 4: Rodar** → PASSA.
- [ ] **Step 5: Commit** `feat(api): gerador de identificador primeiro.ultimo`

### Task 3: Repositório, serviço, DTOs e exceção

**Files:**
- Modify: `UsuarioRepository.java`, `UsuarioService.java`, `UsuarioCreateRequestDTO.java`, `RegistroDuplicadoException.java` (Javadoc cita CPF), `ApiExceptionHandler.java`
- Create: `api/src/main/java/com/almoxaf/api/dto/IdentificadorPrevisaoDTO.java`
- Test: `api/src/test/java/com/almoxaf/api/service/UsuarioServiceTest.java` (reescrever os testes de CPF das linhas ~42–124)

**Interfaces:**
- Consumes: `GeradorIdentificador` (Task 2).
- Produces:
  - `UsuarioRepository.criar(String nome, String identificador, String projeto) -> Usuario`; `buscarPorIdentificador(String) -> Optional<Usuario>`; remover `buscarPorCpf`; SQLState 23505 → `RegistroDuplicadoException`.
  - `RegistroDuplicadoException(String mensagem, String sugestao)` + `getSugestao()` (nullable); construtor antigo mantido.
  - `ApiExceptionHandler` inclui `"sugestao"` no corpo do erro 409 quando houver.
  - `IdentificadorPrevisaoDTO(String identificador, boolean disponivel, String sugestao)`.
  - `UsuarioService.previsaoIdentificador(String nome) -> IdentificadorPrevisaoDTO` (nome inválido → `RegraDeNegocioException("Informe nome e sobrenome.")`).
  - `UsuarioCreateRequestDTO`: `cpf` sai, entra `identificador`.

- [ ] **Step 1: Testes falhando** em `UsuarioServiceTest` (repositórios mockados): `deveRejeitarIdentificadorInvalido` (`"Ana.Costa"`, `"ana"`, `"ana..costa"` → `RegraDeNegocioException`); `deveRejeitarIdentificadorJaCadastradoComSugestao` (nome "João de Souza Lima", `buscarPorIdentificador("joao.lima")` presente → `RegistroDuplicadoException` com `getSugestao()=="joao.souza"`); `deveConverterViolacaoUniqueEmSugestao` (`criar` do repo lança `RegistroDuplicadoException` sem sugestão → serviço relança com a sugestão se estiver livre); `previsaoDisponivel`, `previsaoOcupadaComSugestaoLivre`, `previsaoOcupadaESugestaoTambemOcupadaDevolveSemSugestao`; `previsaoNomeDeUmaPalavraRejeita`; `deveSalvarIdentificadorNormalizado`.
- [ ] **Step 2: Rodar** `mvn -q test -Dtest=UsuarioServiceTest` → FALHA.
- [ ] **Step 3: Implementar** as assinaturas acima. `criar` valida nome, projeto, `formatoValido`, checagem otimista via `buscarPorIdentificador`, e captura a exceção do repositório para anexar sugestão. Sugestão só é devolvida se `buscarPorIdentificador(sugestao)` estiver vazio. Remover `CPF_SOMENTE_DIGITOS`.
- [ ] **Step 4: Rodar** → PASSA.
- [ ] **Step 5: Commit** `feat(api): criar usuario por identificador com sugestao em conflito`

### Task 4: Endpoint de prévia

**Files:**
- Modify: `api/src/main/java/com/almoxaf/api/controller/UsuarioServlet.java` (doGet, Javadoc linha 32)

**Interfaces:**
- Consumes: `UsuarioService.previsaoIdentificador`.
- Produces: `GET /api/usuarios/identificador?nome=...` → `{ "data": { "identificador": string, "disponivel": boolean, "sugestao": string|null } }`; `POST /api/usuarios` aceita `{nome, identificador, projeto}`.

- [ ] **Step 1: Implementar** em `doGet`: se `req.getPathInfo()` for `/identificador`, responder a prévia; caso contrário, manter a busca por nome. Atualizar Javadoc (`nome, identificador, projeto`).
- [ ] **Step 2: Verificar** `mvn -q package -DskipTests` compila; subir a API e `curl "http://localhost:8080/api/usuarios/identificador?nome=Ana%20Costa"` (com sessão válida) devolve o JSON acima; um nome de uma palavra devolve 400.
- [ ] **Step 3: Commit** `feat(api): endpoint de previa do identificador`

### Task 5: Trocar CPF pelo identificador em modelo, histórico e relatórios

**Files:**
- Modify: `Usuario.java`, `UsuarioResponseDTO.java`, `UsuarioMapper.java`, `Movimentacao.java`, `MovimentacaoDTO.java` (`usuarioCpf` → `usuarioIdentificador`), `AlocacaoRepository.java` (linhas ~27, 41, 65: `u.identificador AS usuario_identificador`), `RelatorioService.java:110`, `AuditoriaService`/tabela de auditoria se guardarem CPF no snapshot da remoção, e `UsuarioRepository.buscarPorId/buscarPorNomeContendo/mapearLinha`
- Test: testes existentes de `RelatorioService`/mapper que referenciem CPF

**Interfaces:**
- Produces: `Usuario.getIdentificador()/setIdentificador(String)`; `UsuarioResponseDTO(Long id, String nome, String identificador, String projeto)`; `MovimentacaoDTO.usuarioIdentificador`. Task 6 consome esses nomes no JSON.

- [ ] **Step 1: Teste falhando** — ajustar os testes existentes para os novos nomes (`setIdentificador`, `usuarioIdentificador`); acrescentar teste do mapper: `Usuario` com identificador `ana.costa` → DTO com `identificador=="ana.costa"`.
- [ ] **Step 2: Rodar** `mvn -q test` → FALHA de compilação.
- [ ] **Step 3: Implementar** o renomear em todos os arquivos listados; `grep -rni cpf api/src` deve retornar vazio (incluindo auditoria).
- [ ] **Step 4: Rodar** `mvn -q test` → tudo PASSA.
- [ ] **Step 5: Commit** `refactor(api): identificador substitui cpf em modelos, historico e relatorios`

### Task 6: Frontend

**Files:**
- Modify: `client/src/features/usuarios/types.ts`, `api.ts`, `components/UsuarioForm.tsx`, `components/UsuarioBusca.tsx:62`, `client/src/lib/types.ts` (linhas ~27, ~65), `lib/utils.ts` (remover `formatCpf`, `somenteDigitos` se sem uso), `lib/utils.test.ts` (linhas 16–22), `exportarPlanilha.ts` (linhas 49, 60), `RelatorioDetalheView.tsx` (linhas 78, 104), `App.tsx`/`components/layout/Inicio.tsx` se citarem CPF
- Test: `client/src/features/usuarios/types.test.ts` (novo) e `lib/utils.test.ts`

**Interfaces:**
- Consumes: JSON das Tasks 4–5.
- Produces: `usuarioSchema` com `nome`, `identificador` (regex `^[a-z]+(\.[a-z]+)+$`, msg "Use o formato primeiro.ultimo"), `projeto`; `usePrevisaoIdentificador(nome: string)` → `useQuery` em `/api/usuarios/identificador`, habilitado com nome ≥ 3 caracteres e ≥ 2 palavras; tipo `PrevisaoIdentificador { identificador: string; disponivel: boolean; sugestao: string | null }`.

- [ ] **Step 1: Testes falhando** — `types.test.ts`: schema aceita `ana.costa`; rejeita `Ana.Costa`, `ana`, `ana..costa`, vazio; e não possui campo `cpf`. `utils.test.ts`: remover testes de `formatCpf`.
- [ ] **Step 2: Rodar** `cd client && npx vitest run` → FALHA.
- [ ] **Step 3: Implementar** schema/tipos/hook. Em `UsuarioForm`: remover campo CPF; no `onBlur` do nome chamar a prévia e preencher `identificador` (`setValue`); se `disponivel === false`, mostrar aviso com botão "Usar `<sugestao>`" (ou aviso para editar à mão quando `sugestao` for nulo); campo identificador editável; no submit, erro 409 exibe a sugestão devolvida no corpo. `UsuarioBusca`, relatórios e planilha passam a mostrar `identificador` (coluna `Identificador`); chaves React usam `usuarioIdentificador`.
- [ ] **Step 4: Rodar** `npx vitest run && npx tsc --noEmit && npm run lint` → PASSA. Conferir no navegador: digitar "João de Souza Lima", sair do campo, ver `joao.lima`; cadastrar duas vezes e ver a sugestão `joao.souza`.
- [ ] **Step 5: Commit** `feat(client): formulario de usuario com identificador e sugestao`

### Task 7: Documentação e verificação final

**Files:**
- Modify: `ARCHITECTURE.md` (linhas ~32, 63, 160), `README.md` (~112: curl com `"identificador":"ana.costa"`), Javadocs restantes

- [ ] **Step 1:** Atualizar os trechos acima (inclui rodar `MigracaoIdentificadores` para bancos de dev existentes e o endpoint de prévia).
- [ ] **Step 2: Verificar** `grep -rli cpf --exclude-dir=node_modules --exclude-dir=target --exclude-dir=.git .` lista apenas `MigracaoIdentificadores.java` e seu teste (e `docs/superpowers`); `mvn -q test` e `npx vitest run` passam.
- [ ] **Step 3: Commit** `docs: remover referencias a cpf`

---

## Auto-revisão

- **Cobertura da spec:** banco/seed/migração (T1), regras (T2), unicidade/sugestão/corrida (T3), API (T3–4), histórico/relatórios/planilha/auditoria (T5), frontend (T6), docs (T7), antiobjetivo (grep final T7). Sem lacunas.
- **Passos:** cada passo decide assinatura, valor ou comando; sem corpos de função transcritos.
- **Consistência de tipos:** `identificador`/`usuarioIdentificador`/`IdentificadorPrevisaoDTO(identificador, disponivel, sugestao)` iguais nas T3–T6; `RegistroDuplicadoException.getSugestao()` usada em T3 e lida pelo handler.
- **Review Focus:** 1–2 em T2, 3 e 5 em T3, 4 em T1.
- **Proporção:** plano compacto, ~1,5× a spec.
