#!/usr/bin/env bash
BASE=${BASE:-http://localhost:8080}
H='Content-Type: application/json'
TS=$(date +%s)
SENHA_ALUNO='senha12345'

req() {
  local desc=$1 method=$2 path=$3 token=$4 body=$5
  local args=(-s -w "\n[HTTP %{http_code}]" -X "$method" "$BASE$path")
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  [ -n "$body" ]  && args+=(-H "$H" -d "$body")
  echo; echo "== $desc"; curl "${args[@]}"; echo
}

login() {
  curl -s -X POST "$BASE/auth/login" -H "$H" \
    -d "{\"email\":\"$1\",\"senha\":\"$2\"}" \
    | sed -nE 's/.*"token":"([^"]+)".*/\1/p'
}
id_de() { sed -nE 's/.*"id":"([^"]+)".*/\1/p'; }
pin_de() { sed -nE 's/.*"codigoAcesso":"([0-9]{4})".*/\1/p'; }
sessao() { # sessao TOKEN NOME -> JSON da sessão aberta
  curl -s -X POST "$BASE/sessoes" -H "$H" -H "Authorization: Bearer $1" \
    -d "{\"nomeDisciplina\":\"$2\"}"
}

# ---------- preparação ----------
PROF=$(login "$PROF_EMAIL" "$PROF_SENHA")
[ -z "$PROF" ] && { echo "Login do professor falhou. Confira PROF_EMAIL/PROF_SENHA."; exit 1; }

for n in A B; do
  curl -s -X POST "$BASE/usuarios" -H "$H" \
    -d "{\"nome\":\"Aluno $n\",\"email\":\"aluno$n.$TS@teste.com\",\"matricula\":\"M$n$TS\",\"senha\":\"$SENHA_ALUNO\"}" >/dev/null
done
ALUNO_A=$(login "alunoA.$TS@teste.com" "$SENHA_ALUNO")
ALUNO_B=$(login "alunoB.$TS@teste.com" "$SENHA_ALUNO")

# ---------- LOGIN E CADASTRO ----------
req "1  login correto (200)" POST /auth/login "" "{\"email\":\"$PROF_EMAIL\",\"senha\":\"$PROF_SENHA\"}"
req "2  senha errada (401)" POST /auth/login "" "{\"email\":\"$PROF_EMAIL\",\"senha\":\"errada12345\"}"
req "3  e-mail inexistente (401)" POST /auth/login "" '{"email":"naoexiste@teste.com","senha":"qualquer123"}'
req "4  usuário sem senha (401) [precisa do INSERT SQL abaixo]" POST /auth/login "" '{"email":"semsenha@teste.com","senha":"qualquer123"}'
req "5  e-mail com maiúsculas e espaços (200)" POST /auth/login "" "{\"email\":\"  ${PROF_EMAIL^^}  \",\"senha\":\"$PROF_SENHA\"}"
req "6  sem o campo senha (400)" POST /auth/login "" "{\"email\":\"$PROF_EMAIL\"}"
req "7  cadastro novo (200, tipo ALUNO)" POST /usuarios "" "{\"nome\":\"Novo\",\"email\":\"novo.$TS@teste.com\",\"matricula\":\"N$TS\",\"senha\":\"$SENHA_ALUNO\"}"
req "8a matrícula repetida (409)" POST /usuarios "" "{\"nome\":\"Dup\",\"email\":\"outro.$TS@teste.com\",\"matricula\":\"N$TS\",\"senha\":\"$SENHA_ALUNO\"}"
req "8b e-mail repetido (409)" POST /usuarios "" "{\"nome\":\"Dup\",\"email\":\"novo.$TS@teste.com\",\"matricula\":\"X$TS\",\"senha\":\"$SENHA_ALUNO\"}"
req "9a senha curta (400)" POST /usuarios "" '{"nome":"X","email":"x@teste.com","matricula":"X1","senha":"123"}'
req "9b e-mail inválido (400)" POST /usuarios "" '{"nome":"X","email":"nao-e-email","matricula":"X2","senha":"senha12345"}'
req "10 cadastro tentando virar PROFESSOR (200, mas tipo ALUNO)" POST /usuarios "" "{\"nome\":\"Hacker\",\"email\":\"hack.$TS@teste.com\",\"matricula\":\"H$TS\",\"senha\":\"$SENHA_ALUNO\",\"tipo\":\"PROFESSOR\"}"

# ---------- SESSÕES ----------
req "11 abrir sessão sem token (401)" POST /sessoes "" '{"nomeDisciplina":"Calculo"}'
req "12 abrir sessão como aluno (403)" POST /sessoes "$ALUNO_A" '{"nomeDisciplina":"Calculo"}'
SESS_JSON=$(sessao "$PROF" "Calculo I"); echo; echo "== 13 abrir sessão como professor (200, com PIN)"; echo "$SESS_JSON"
SESS=$(echo "$SESS_JSON" | id_de); PIN=$(echo "$SESS_JSON" | pin_de)
req "14 nomeDisciplina vazio (400)" POST /sessoes "$PROF" '{"nomeDisciplina":""}'
req "15 listar ativas (200, sem PIN)" GET /sessoes/ativas "$ALUNO_A"

# ---------- PRESENÇA ----------
ERRADO=$([ "$PIN" = "0000" ] && echo 1111 || echo 0000)
req "18 PIN errado (403)" POST /presencas "$ALUNO_A" "{\"sessaoId\":\"$SESS\",\"codigoAcesso\":\"$ERRADO\"}"
req "20 PIN com formato inválido (400)" POST /presencas "$ALUNO_A" "{\"sessaoId\":\"$SESS\",\"codigoAcesso\":\"12\"}"
req "16 PIN correto (200)" POST /presencas "$ALUNO_A" "{\"sessaoId\":\"$SESS\",\"codigoAcesso\":\"$PIN\"}"
req "17 registrar de novo (409)" POST /presencas "$ALUNO_A" "{\"sessaoId\":\"$SESS\",\"codigoAcesso\":\"$PIN\"}"
req "21 professor registrando presença (403)" POST /presencas "$PROF" "{\"sessaoId\":\"$SESS\",\"codigoAcesso\":\"$PIN\"}"
req "23a sessão inexistente (404)" POST /presencas "$ALUNO_B" '{"sessaoId":"00000000-0000-0000-0000-000000000000","codigoAcesso":"1234"}'
req "23b id que não é UUID (400)" POST /presencas "$ALUNO_B" '{"sessaoId":"abc","codigoAcesso":"1234"}'

# 19: bloqueio após 5 erros, em outra sessão e com o aluno B
S2_JSON=$(sessao "$PROF" "Fisica"); S2=$(echo "$S2_JSON" | id_de); PIN2=$(echo "$S2_JSON" | pin_de)
ERRADO2=$([ "$PIN2" = "0000" ] && echo 1111 || echo 0000)
echo; echo "== 19 cinco PINs errados (403 x5), depois o certo (429)"
for i in 1 2 3 4 5; do
  curl -s -o /dev/null -w "tentativa $i: HTTP %{http_code}\n" -X POST "$BASE/presencas" \
    -H "$H" -H "Authorization: Bearer $ALUNO_B" -d "{\"sessaoId\":\"$S2\",\"codigoAcesso\":\"$ERRADO2\"}"
done
req "19 PIN certo após o limite (429)" POST /presencas "$ALUNO_B" "{\"sessaoId\":\"$S2\",\"codigoAcesso\":\"$PIN2\"}"

# ---------- ENCERRAR E LISTAR ----------
req "27 dono lista presentes (200)" GET "/sessoes/$SESS/presencas" "$PROF"
req "28 aluno lista presentes (403)" GET "/sessoes/$SESS/presencas" "$ALUNO_A"
req "26a aluno tenta encerrar (403)" PUT "/sessoes/$SESS/encerrar" "$ALUNO_A"
if [ -n "$PROF2_EMAIL" ]; then
  PROF2=$(login "$PROF2_EMAIL" "$PROF2_SENHA")
  req "26b outro professor tenta encerrar (403)" PUT "/sessoes/$SESS/encerrar" "$PROF2"
fi
req "24 dono encerra (200)" PUT "/sessoes/$SESS/encerrar" "$PROF"
req "25 encerrar de novo (422)" PUT "/sessoes/$SESS/encerrar" "$PROF"
req "22 presença em sessão encerrada (422)" POST /presencas "$ALUNO_B" "{\"sessaoId\":\"$SESS\",\"codigoAcesso\":\"$PIN\"}"

# ---------- TOKEN ----------
req "29 /auth/me com token válido (200)" GET /auth/me "$PROF"
req "30 token adulterado (401)" GET /auth/me "${PROF:0:-3}abc"

# ---------- /minhas, HISTÓRICO E PROFESSORES ----------
req "15b professor lista as próprias ativas, com PIN (200)" GET /sessoes/minhas "$PROF"
req "15c aluno em /sessoes/minhas (403)" GET /sessoes/minhas "$ALUNO_A"
req "31 histórico do professor (200, tem 'Calculo I', sem codigoAcesso)" GET /sessoes/historico "$PROF"
req "32 aluno no histórico (403)" GET /sessoes/historico "$ALUNO_A"
req "33 histórico sem token (401)" GET /sessoes/historico ""
req "34 aluno cria professor (403)" POST /usuarios/professores "$ALUNO_A" "{\"nome\":\"X\",\"email\":\"x.$TS@teste.com\",\"matricula\":\"XP$TS\",\"senha\":\"$SENHA_ALUNO\"}"
req "35 criar professor sem token (401)" POST /usuarios/professores "" "{\"nome\":\"X\",\"email\":\"x.$TS@teste.com\",\"matricula\":\"XP$TS\",\"senha\":\"$SENHA_ALUNO\"}"
req "36 professor cria professor (200, tipo PROFESSOR)" POST /usuarios/professores "$PROF" "{\"nome\":\"Prof Dois\",\"email\":\"prof2.$TS@teste.com\",\"matricula\":\"P2$TS\",\"senha\":\"$SENHA_ALUNO\"}"
req "37 e-mail repetido (409)" POST /usuarios/professores "$PROF" "{\"nome\":\"Prof Dois\",\"email\":\"prof2.$TS@teste.com\",\"matricula\":\"P3$TS\",\"senha\":\"$SENHA_ALUNO\"}"
PROF2B=$(login "prof2.$TS@teste.com" "$SENHA_ALUNO")
req "38 novo professor entra e é PROFESSOR (200)" GET /auth/me "$PROF2B"
req "39 novo professor encerra sessão alheia (403)" PUT "/sessoes/$S2/encerrar" "$PROF2B"
req "40 novo professor lê presentes de sessão alheia (403)" GET "/sessoes/$SESS/presencas" "$PROF2B"
req "41 histórico do novo professor vem vazio (200)" GET /sessoes/historico "$PROF2B"