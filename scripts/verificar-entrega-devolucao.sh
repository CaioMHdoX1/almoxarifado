#!/usr/bin/env bash
# Verifica ponta a ponta as rotas de entrega e devolução da API:
#   POST /api/alocacoes            (entrega)
#   POST /api/alocacoes/devolucao  (devolução)
#
# ATENÇÃO: o script GRAVA dados (uma entrega e uma devolução, com os registros
# de auditoria correspondentes). Rode apenas contra um banco local descartável,
# nunca contra produção.
#
# Variáveis de ambiente (nada de segredo fica no script):
#   ALMOXAF_EMAIL        login do administrador (campo "usuario" do login, ex.: nome.sobrenome)
#                        (alias aceito: ALMOXAF_USUARIO)
#   ALMOXAF_SENHA        senha desse administrador
#   ALMOXAF_CODIGO_ITEM  código de um equipamento individual DISPONÍVEL (ex.: PAT-00900)
#   ALMOXAF_USUARIO_ID   id numérico de uma pessoa (usuário) que receberá o item
#   API_URL              opcional, padrão http://localhost:8080
#
# Uso:
#   export ALMOXAF_EMAIL=<LOGIN_ADMIN> ALMOXAF_SENHA=<SENHA_ADMIN>
#   export ALMOXAF_CODIGO_ITEM=<CODIGO_ITEM> ALMOXAF_USUARIO_ID=<ID_PESSOA>
#   bash scripts/verificar-entrega-devolucao.sh
#
# Saída: PASSOU/FALHOU por caso; código de saída diferente de zero se algum falhar.

set -u

API_URL="${API_URL:-http://localhost:8080}"
LOGIN="${ALMOXAF_EMAIL:-${ALMOXAF_USUARIO:-}}"
SENHA="${ALMOXAF_SENHA:-}"
CODIGO="${ALMOXAF_CODIGO_ITEM:-}"
PESSOA_ID="${ALMOXAF_USUARIO_ID:-}"

faltando=()
[ -z "$LOGIN" ] && faltando+=("ALMOXAF_EMAIL")
[ -z "$SENHA" ] && faltando+=("ALMOXAF_SENHA")
[ -z "$CODIGO" ] && faltando+=("ALMOXAF_CODIGO_ITEM")
[ -z "$PESSOA_ID" ] && faltando+=("ALMOXAF_USUARIO_ID")
if [ "${#faltando[@]}" -gt 0 ]; then
  echo "Variáveis de ambiente obrigatórias ausentes: ${faltando[*]}" >&2
  echo "Veja o cabeçalho de $0 para o uso." >&2
  exit 2
fi
case "$PESSOA_ID" in
  '' | *[!0-9]*)
    echo "ALMOXAF_USUARIO_ID deve ser um número inteiro positivo." >&2
    exit 2
    ;;
esac

COOKIES="$(mktemp)"
CORPO_RESP="$(mktemp)"
ENTREGA_FEITA=0

# Se algo falhar depois da entrega, tenta devolver o item para não deixar sujeira.
limpar() {
  if [ "$ENTREGA_FEITA" -eq 1 ]; then
    curl -s -o /dev/null -b "$COOKIES" -X POST "$API_URL/api/alocacoes/devolucao" \
      -H "Content-Type: application/json" -d "{\"codigo\":\"$(json_escapar "$CODIGO")\"}" || true
  fi
  rm -f "$COOKIES" "$CORPO_RESP"
}

json_escapar() {
  printf '%s' "$1" | sed -e 's/\\/\\\\/g' -e 's/"/\\"/g'
}
trap limpar EXIT

FALHAS=0
TOTAL=0
STATUS=""

# requisicao <usa_cookie:0|1> <caminho> <corpo>  -> define STATUS e preenche CORPO_RESP
requisicao() {
  local usa_cookie="$1" caminho="$2" corpo="$3"
  local args=(-s -o "$CORPO_RESP" -w '%{http_code}' -X POST "$API_URL$caminho" -H "Content-Type: application/json")
  [ "$usa_cookie" = "1" ] && args+=(-b "$COOKIES")
  STATUS="$(printf '%s' "$corpo" | curl "${args[@]}" --data-binary @- 2>/dev/null)"
}

# verificar <descricao> <status_esperado> [texto_que_o_corpo_deve_conter]
verificar() {
  local descricao="$1" esperado="$2" texto="${3:-}"
  TOTAL=$((TOTAL + 1))
  if [ "$STATUS" != "$esperado" ]; then
    echo "FALHOU  $descricao (esperado HTTP $esperado, recebido ${STATUS:-sem resposta})"
    FALHAS=$((FALHAS + 1))
    return
  fi
  if [ -n "$texto" ] && ! grep -q -- "$texto" "$CORPO_RESP"; then
    echo "FALHOU  $descricao (HTTP $esperado, mas o corpo não contém \"$texto\")"
    FALHAS=$((FALHAS + 1))
    return
  fi
  echo "PASSOU  $descricao"
}

ITEM_JSON="\"codigo\":\"$(json_escapar "$CODIGO")\""

echo "API: $API_URL"

# 1. Sem login: 401 nas duas rotas
requisicao 0 /api/alocacoes "{$ITEM_JSON,\"usuarioId\":$PESSOA_ID}"
verificar "entrega sem login -> 401" 401
requisicao 0 /api/alocacoes/devolucao "{$ITEM_JSON}"
verificar "devolução sem login -> 401" 401

# 2. Login (cookie de sessão)
TOTAL=$((TOTAL + 1))
STATUS="$(printf '{"usuario":"%s","senha":"%s"}' "$(json_escapar "$LOGIN")" "$(json_escapar "$SENHA")" |
  curl -s -o "$CORPO_RESP" -w '%{http_code}' -c "$COOKIES" -X POST "$API_URL/api/auth/login" \
    -H "Content-Type: application/json" --data-binary @- 2>/dev/null)"
if [ "$STATUS" = "200" ]; then
  echo "PASSOU  login -> 200"
else
  echo "FALHOU  login (esperado HTTP 200, recebido ${STATUS:-sem resposta}); abortando"
  exit 1
fi

# 3. Casos 400 da entrega
requisicao 1 /api/alocacoes '{"codigo":'
verificar "entrega com JSON malformado -> 400" 400 "corpo da requisição inválido"
requisicao 1 /api/alocacoes ''
verificar "entrega com corpo vazio -> 400" 400 "corpo da requisição inválido"
requisicao 1 /api/alocacoes '[]'
verificar "entrega com corpo que não é objeto -> 400" 400 "corpo da requisição inválido"
requisicao 1 /api/alocacoes "{\"usuarioId\":$PESSOA_ID}"
verificar "entrega sem codigo -> 400" 400 "codigo é obrigatório"
requisicao 1 /api/alocacoes '{"codigo":"   ","usuarioId":1}'
verificar "entrega com codigo em branco -> 400" 400 "codigo é obrigatório"
requisicao 1 /api/alocacoes "{$ITEM_JSON}"
verificar "entrega sem usuarioId -> 400" 400 "usuarioId inválido"
requisicao 1 /api/alocacoes "{$ITEM_JSON,\"usuarioId\":\"$PESSOA_ID\"}"
verificar "entrega com usuarioId como texto -> 400" 400 "usuarioId inválido"
requisicao 1 /api/alocacoes "{$ITEM_JSON,\"usuarioId\":0}"
verificar "entrega com usuarioId zero -> 400" 400 "usuarioId inválido"
requisicao 1 /api/alocacoes "{$ITEM_JSON,\"usuarioId\":-3}"
verificar "entrega com usuarioId negativo -> 400" 400 "usuarioId inválido"
requisicao 1 /api/alocacoes "{$ITEM_JSON,\"usuarioId\":1.5}"
verificar "entrega com usuarioId decimal -> 400" 400 "usuarioId inválido"

# 4. Casos 400 da devolução
requisicao 1 /api/alocacoes/devolucao '{"codigo":'
verificar "devolução com JSON malformado -> 400" 400 "corpo da requisição inválido"
requisicao 1 /api/alocacoes/devolucao '{}'
verificar "devolução sem codigo -> 400" 400 "codigo é obrigatório"

# 5. Caminhos felizes e conflito
# A rota de entrega responde 201 Created; a de devolução responde 200.
requisicao 1 /api/alocacoes "{$ITEM_JSON,\"usuarioId\":$PESSOA_ID}"
verificar "entrega (caminho feliz) -> 201" 201 "\"data\""
[ "$STATUS" = "201" ] && ENTREGA_FEITA=1

requisicao 1 /api/alocacoes "{$ITEM_JSON,\"usuarioId\":$PESSOA_ID}"
verificar "segunda entrega do mesmo item -> 422 'já está com'" 422 "já está com"

requisicao 1 /api/alocacoes/devolucao "{$ITEM_JSON}"
verificar "devolução (caminho feliz) -> 200" 200 "\"data\""
[ "$STATUS" = "200" ] && ENTREGA_FEITA=0

requisicao 1 /api/alocacoes/devolucao "{$ITEM_JSON}"
verificar "devolução de item que não está alocado -> 422" 422 "item não está alocado"

echo
if [ "$FALHAS" -eq 0 ]; then
  echo "Resultado: $TOTAL casos, todos PASSARAM"
  exit 0
fi
echo "Resultado: $FALHAS de $TOTAL casos FALHARAM"
exit 1
