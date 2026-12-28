# chamada-backend

API do aplicativo de chamadas (registro de presença em sala). O professor abre uma
sessão de chamada e recebe um PIN de 4 dígitos; os alunos registram presença
informando o PIN. O app mobile fica no repositório
[`chamada-mobile`](https://github.com/hora-da-chamada/chamada-mobile).

**Stack:** Java 21, Spring Boot 4, Spring Security (JWT), Spring Data JPA, PostgreSQL (Supabase), Docker.

## Como rodar localmente

Pré-requisitos: JDK 21 e um projeto no Supabase. Use o **Session pooler** (porta 5432).
A porta 6543 (transaction pooler) causa o erro `prepared statement "S_1" already exists`.

Variáveis de ambiente:

| Variável | Obrigatória | Para quê |
|---|---|---|
| `DB_URL` | sim | URL JDBC do banco, por exemplo `jdbc:postgresql://HOST:5432/postgres` |
| `DB_USER` | sim | usuário do banco |
| `DB_PASSWORD` | sim | senha do banco |
| `JWT_SECRET` | sim | segredo de assinatura do token, mínimo 32 caracteres (`openssl rand -base64 48`) |
| `CORS_ORIGINS` | não | origens permitidas no navegador, separadas por vírgula, com curinga de porta (`http://localhost:*`). Vazia: aceita só `localhost` e `127.0.0.1`, em qualquer porta. O app Android não usa CORS |
| `PORT` | não | porta do servidor (padrão: `8080`). Serviços de hospedagem definem esta variável |
| `APP_SESSAO_DURACAO_MAXIMA_HORAS` | não | horas até uma chamada esquecida ser encerrada sozinha (padrão: `6`) |
| `APP_SEED_PROFESSORES_0_NOME`, `_EMAIL`, `_MATRICULA`, `_SENHA` | não | cria um professor na inicialização (`_1_`, `_2_`... para outros) |

```bash
export DB_URL='jdbc:postgresql://HOST:5432/postgres'
export DB_USER='...'
export DB_PASSWORD='...'
export JWT_SECRET=$(openssl rand -base64 48)
./mvnw spring-boot:run
```

Se o `JWT_SECRET` mudar entre execuções, os tokens já emitidos deixam de valer.
Nunca versione o `.env`, o `resultado.txt` nem qualquer arquivo com senhas ou tokens.

## Docker e hospedagem

O `Dockerfile` faz o build com Maven e roda com o JRE 21. Ele define `TZ=America/Manaus`
para que os horários das chamadas fiquem no fuso local.

```bash
docker build -t chamada-api .
docker run -p 8080:8080 --env-file .env chamada-api
```

Deploy atual: **Render** (serviço Docker). Configure as variáveis da tabela acima no painel do serviço.
Para o plano gratuito, que tem pouca memória, acrescente:

```
JAVA_TOOL_OPTIONS=-Xmx350m -XX:+UseSerialGC
```

O plano gratuito suspende o serviço por inatividade, e a primeira requisição depois disso pode
levar mais de 1 minuto. O app aguarda até 60 segundos antes de mostrar erro.

## Testes

- Unitários: `./mvnw test`. O teste `contextLoads` está desativado por precisar de banco.
- De ponta a ponta contra uma API em execução (local ou publicada), 41 casos:

```bash
BASE=https://SUA-API.onrender.com \
PROF_EMAIL='...' PROF_SENHA='...' \
./scripts/teste_api.sh > resultado.txt 2>&1
grep -E "^== |\[HTTP" resultado.txt
```

`BASE` é opcional (padrão: `http://localhost:8080`). Cada caso traz o código esperado no título.
O caso 4 exige este `INSERT` no banco:

```sql
INSERT INTO tb_usuario (id, nome, email, matricula, tipo)
VALUES (gen_random_uuid(), 'Sem Senha', 'semsenha@teste.com', 'S001', 'ALUNO');
```

O script cria alunos, professores (`prof2.<timestamp>@teste.com`) e sessões de teste a cada
execução. Não rode contra um banco com dados reais e remova os dados de teste depois
(e-mails `@teste.com`, preservando o professor do seed).
`PROF2_EMAIL` e `PROF2_SENHA` são opcionais: o outro professor dos casos de permissão
é criado pelo próprio script.

## Perfis e autenticação

- `POST /usuarios` cadastra um **aluno**. O campo `tipo`, se enviado, é ignorado.
- Professores são criados de duas formas: pelo **seed** (variáveis `APP_SEED_PROFESSORES_*`,
  que só cria quem ainda não existe e nunca altera usuários existentes) ou por
  **outro professor logado**, em `POST /usuarios/professores`.
- `POST /auth/login` devolve um token JWT (validade de 8 horas). Nas demais rotas,
  envie `Authorization: Bearer <token>`.

## Rotas

| Método e rota | Quem acessa | Descrição |
|---|---|---|
| `POST /usuarios` | público | cadastra aluno: `{nome, email, matricula, senha}` (senha de 8 a 72 caracteres) |
| `POST /usuarios/professores` | professor | cadastra professor, mesmo corpo de `POST /usuarios` |
| `POST /auth/login` | público | `{email, senha}` → `{token, usuario}` |
| `GET /auth/me` | autenticado | usuário dono do token |
| `POST /sessoes` | professor | abre sessão: `{nomeDisciplina}` → sessão com `codigoAcesso` (PIN) |
| `GET /sessoes/minhas` | professor | as próprias sessões **abertas**, com o PIN (paginado) |
| `GET /sessoes/historico` | professor | as próprias sessões **encerradas**, sem o PIN (paginado, mais recentes primeiro) |
| `GET /sessoes/ativas` | autenticado | todas as sessões abertas, **sem** o PIN (paginado) |
| `PUT /sessoes/{id}/encerrar` | professor dono | encerra a sessão |
| `GET /sessoes/{id}/presencas` | professor dono | alunos presentes (paginado, padrão de 50 por página, por horário de registro) |
| `POST /presencas` | aluno | registra presença: `{sessaoId, codigoAcesso}` |

As listas paginadas aceitam `?page=` e `?size=`.

## PIN de acesso

- Gerado pelo servidor (4 dígitos, `SecureRandom`) ao abrir a sessão.
- Aparece apenas para o professor dono (`POST /sessoes` e `GET /sessoes/minhas`). Os alunos
  nunca o recebem pela API, e o histórico também não o traz.
- Cada aluno tem **5 tentativas erradas por sessão**; depois recebe 429, mesmo com o PIN certo.
  O contador fica na memória do servidor (zera ao reiniciar e não vale entre instâncias).
- Sessões abertas antes do PIN existir não aceitam presença.

## Encerramento automático

Uma tarefa agendada roda a cada 10 minutos e encerra as sessões abertas há mais de
6 horas (`APP_SESSAO_DURACAO_MAXIMA_HORAS`). Isso evita chamadas esquecidas abertas para sempre.
Essas sessões passam a aparecer no histórico.

## Erros

Todos os erros vêm no formato `{"timestamp": "...", "erro": "mensagem", "status": 409}`.

| Status | Quando |
|---|---|
| 400 | corpo inválido ou campo faltando |
| 401 | sem token, token inválido/expirado ou credenciais incorretas |
| 403 | sem permissão para a ação ou PIN incorreto |
| 404 | sessão ou usuário não encontrado |
| 409 | e-mail, matrícula ou presença já cadastrados |
| 422 | regra de negócio violada (ex.: sessão já encerrada) |
| 429 | limite de tentativas de PIN excedido |
| 500 | erro inesperado |

## Limitações conhecidas (alpha)

- O contador de tentativas de PIN está em memória (ver acima).
- O PIN é fixo durante a sessão; um aluno pode repassá-lo a quem não está na sala.
- O cadastro de aluno é aberto e não há limite de requisições no login nem no cadastro.
- Não há recuperação nem troca de senha.
- Qualquer professor pode criar outros professores. Não há perfil de administrador
  nem rota para remover ou rebaixar contas.
- O histórico não tem filtro por data ou disciplina.
- Usuários criados antes do login existir (sem senha) não conseguem entrar.
- O perfil vai dentro do token: uma mudança de tipo só vale após o token expirar.
- O esquema do banco é gerado pelo Hibernate (`ddl-auto=update`), sem migrations.
- No plano gratuito da hospedagem, a primeira requisição após um período parado é lenta.