# chamada-backend

API do aplicativo de chamadas (registro de presença em sala). O professor abre uma
sessão de chamada e recebe um PIN de 4 dígitos; os alunos registram presença
informando o PIN. O app mobile fica no repositório `chamada-mobile`.

**Stack:** Java 21, Spring Boot 4, Spring Security (JWT), Spring Data JPA, PostgreSQL (Supabase).

## Como rodar

Pré-requisitos: JDK 21 e um projeto no Supabase (use o **Session pooler**, porta 5432).

Variáveis de ambiente:

| Variável | Obrigatória | Para quê |
|---|---|---|
| `DB_PASSWORD` | sim | senha do banco |
| `JWT_SECRET` | sim | segredo de assinatura do token, mínimo 32 caracteres (`openssl rand -base64 48`) |
| `APP_SEED_PROFESSORES_0_NOME`, `_EMAIL`, `_MATRICULA`, `_SENHA` | não | cria um professor na inicialização (`_1_`, `_2_`... para outros) |

```bash
export DB_PASSWORD='...'
export JWT_SECRET=$(openssl rand -base64 48)
./mvnw spring-boot:run
```

O host e o usuário do banco estão em `src/main/resources/application.properties`.
Se o `JWT_SECRET` mudar entre execuções, os tokens já emitidos deixam de valer.

Testes: `./mvnw test`. O teste `contextLoads` está desativado por precisar de banco.

## Perfis e autenticação

- `POST /usuarios` cadastra um **aluno**. Não existe cadastro aberto de professor.
- Professores são criados pelo **seed** (variáveis `APP_SEED_PROFESSORES_*`).
  O seed só cria quem ainda não existe e nunca altera nem promove usuários existentes.
- `POST /auth/login` devolve um token JWT (validade de 8 horas). Nas demais rotas,
  envie `Authorization: Bearer <token>`.

## Rotas

| Método e rota | Quem acessa | Descrição |
|---|---|---|
| `POST /usuarios` | público | cadastra aluno: `{nome, email, matricula, senha}` (senha de 8 a 72 caracteres) |
| `POST /auth/login` | público | `{email, senha}` → `{token, usuario}` |
| `GET /auth/me` | autenticado | usuário dono do token |
| `POST /sessoes` | professor | abre sessão: `{nomeDisciplina}` → sessão com `codigoAcesso` (PIN) |
| `GET /sessoes/ativas` | autenticado | sessões abertas (paginado, **sem** o PIN) |
| `PUT /sessoes/{id}/encerrar` | professor dono | encerra a sessão |
| `GET /sessoes/{id}/presencas` | professor dono | alunos presentes (paginado) |
| `POST /presencas` | aluno | registra presença: `{sessaoId, codigoAcesso}` |

## PIN de acesso

- Gerado pelo servidor (4 dígitos, `SecureRandom`) ao abrir a sessão.
- Só aparece na resposta de `POST /sessoes`, para o professor. Os alunos nunca o recebem pela API.
- Cada aluno tem **5 tentativas erradas por sessão**; depois recebe 429, mesmo com o PIN certo.
  O contador fica na memória do servidor (zera ao reiniciar e não vale entre instâncias).
- Sessões abertas antes do PIN existir não aceitam presença.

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
- Usuários criados antes do login existir (sem senha) não conseguem entrar.
- O perfil vai dentro do token: uma mudança de tipo só vale após o token expirar.
- Sem limite de requisições no login e sem migrations de banco (`ddl-auto=update`).