# Identificador `primeiro.ultimo` no lugar do CPF — design

## Intenção
Cadastro de usuário comum passa a gerar um identificador `primeiro.ultimo`, igual ao usado em outro sistema da organização. O CPF é removido por completo (LGPD): tela, API, relatórios, planilhas e banco.

## Objetivos
- Formulário: nome completo, identificador (campo editável, pré-preenchido), projeto. Sem CPF.
- Identificador único, no mesmo padrão do outro sistema.
- Se já existir, o sistema sugere trocar o último nome pelo penúltimo.
- Nenhum CPF sobra no banco, nos DTOs, nos relatórios nem nas planilhas exportadas.

## Não objetivos
- Não mexe em login de administradores.
- Não sincroniza com o outro sistema; só segue o mesmo padrão.

## Antiobjetivo
Esconder o CPF só na interface, mantendo o dado no banco ou em relatórios.

## Regras do identificador (confirmadas)
- Minúsculas, sem acento nem cedilha: "Ana Beatriz Côsta" -> `ana.costa`.
- Partículas (da, de, do, das, dos, e) não contam como sobrenome: "Maria da Silva" -> `maria.silva`.
- Sufixos (júnior, filho, neto, sobrinho) NÃO são ignorados: contam como último nome. "Francisco Felipe Fernando Filho" -> `francisco.filho`.
- Sugestão em conflito: troca o último pelo penúltimo sobrenome válido ("João de Souza Lima" -> `joao.souza`; "Francisco Felipe Fernando Filho" -> `francisco.fernando`). Se o penúltimo também existir, ou o nome só tiver duas palavras, o sistema avisa e o admin edita o campo à mão.

## Abordagens consideradas
1. **Servidor decide tudo (escolhida).** Endpoint recebe o nome e devolve identificador, disponibilidade e sugestão. Uma só cópia da regra; banco garante unicidade.
2. Regra duplicada no frontend e no servidor: prévia instantânea, mas risco de divergência.
3. Só o frontend gera: servidor confiaria no que chega.

## Design
- **Banco:** `usuarios` ganha `identificador VARCHAR NOT NULL UNIQUE` com CHECK de formato (`^[a-z]+(\.[a-z]+)+$` ou similar); coluna `cpf` e suas constraints são removidas. Ajustar `001_schema.sql`, `002_seed.sql` (que hoje localiza usuários por CPF) e incluir script de migração para bancos de desenvolvimento existentes: gera o identificador a partir do nome, aborta listando conflitos, só então apaga o CPF.
- **Movimentação/relatórios:** onde hoje aparece CPF (`Movimentacao`, `MovimentacaoDTO`, `RelatorioService`, exportação de planilha, busca de usuários), passa a mostrar o identificador. Tabelas de histórico também não podem guardar CPF.
- **API:** novo endpoint de pré-visualização (`GET` com o nome) e `POST` de criação recebendo `identificador`. O servidor revalida formato e unicidade e, em conflito, responde com erro que carrega a sugestão (usar o `RegistroDuplicadoException` existente). Violação do UNIQUE em corrida vira o mesmo erro.
- **Frontend (`UsuarioForm`, schema zod, tipos):** remove CPF; ao sair do campo nome, chama a prévia e preenche o identificador; em conflito mostra a sugestão com botão para aceitar; permite edição manual.
- **Testes:** atualizar `UsuarioServiceTest` e `utils.test.ts`; novos testes da regra (acentos, partículas, sufixo como último nome, nomes de duas palavras, conflito, penúltimo também ocupado).

## Fica para quem constrói
Nome exato do endpoint, regex final do CHECK, lista completa de partículas (sufixos não precisam de lista), mensagens de erro, e a limpeza de referências a CPF em `ARCHITECTURE.md` e `README.md`.
