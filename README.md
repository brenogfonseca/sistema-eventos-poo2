# Sistema de Gestão de Eventos — POO2

Aplicação de gestão de eventos com API REST Java/Javalin, interface web PHP e cliente desktop independente JavaFX. Os dois clientes usam a mesma API e o mesmo banco PostgreSQL.

## Arquitetura

```mermaid
flowchart LR
    WEB[Web PHP] --> API[API REST Java / Javalin]
    DESK[Desktop JavaFX] --> API
    API --> CORE[Domínio e casos de uso]
    CORE --> PORT[Portas de persistência]
    PORT --> PG[(PostgreSQL)]
```

O núcleo segue arquitetura hexagonal: controllers traduzem HTTP para portas de entrada, serviços aplicam regras de negócio e adaptadores PostgreSQL persistem os dados. A aplicação desktop é um cliente JavaFX independente que consome a mesma API; ela não abre uma conexão JDBC própria.

## Requisitos para executar

- JDK 17
- Maven 3.9 ou superior
- Docker Desktop com Docker Compose
- PHP 8 com extensões `curl` e `json` para a interface web

## Configuração local

1. Copie `.env.example` para `.env` na raiz do repositório.
2. Preencha `EVENTOS_AUTH_SECRET` e `EVENTOS_QR_SECRET` com valores aleatórios diferentes, cada um com pelo menos 32 bytes.
3. Preencha `EVENTOS_ADMIN_EMAIL` e `EVENTOS_ADMIN_PASSWORD`. A senha inicial precisa conter ao menos oito caracteres, maiúscula, minúscula, número e um dos símbolos `!@#&*`.
4. Ajuste `EVENTOS_DB_USER` e `EVENTOS_DB_PASSWORD` se desejar trocar as credenciais locais do PostgreSQL.

Exemplo para gerar dois segredos no PowerShell:

```powershell
$bytes = New-Object byte[] 48
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
[Convert]::ToBase64String($bytes)
$rng.Dispose()
```

Gere o valor duas vezes e coloque os resultados em `EVENTOS_AUTH_SECRET` e `EVENTOS_QR_SECRET`. O `.env` é ignorado pelo Git. Não envie senhas ou chaves para o repositório.

## PostgreSQL

Com o Docker Desktop aberto, execute na raiz do projeto:

```powershell
docker compose up -d --wait postgres
```

O banco começa vazio. Ao iniciar a API, as migrações versionadas em `src/main/resources/db/migration/postgresql` criam o esquema automaticamente. O volume `eventos_postgres_data` mantém os dados quando o container é parado ou recriado.

Para verificar o container:

```powershell
docker compose ps
docker compose logs postgres
```

## Executar a API

Na raiz do repositório:

```powershell
mvn clean compile
mvn exec:java
```

O perfil padrão compila e executa somente a API, sem resolver dependências JavaFX. Para compilar e executar o cliente desktop, use o perfil `desktop`:

```powershell
mvn -Pdesktop javafx:run
```

A API fica em `http://localhost:8080`. Se as variáveis do administrador inicial forem configuradas, ele é criado somente quando ainda não existe uma conta `ADMINISTRADOR`. Usuários novos são cadastrados como `USUARIO` e podem criar seus próprios eventos.

Para executar os testes unitários definidos em `src/test/java`:

```powershell
mvn test
```

## Dados de demonstração

Depois de iniciar a API pelo menos uma vez (para aplicar as migrações V1–V14), carregue os registros de demonstração em um banco local:

```powershell
./tools/carregar_dados_demo.ps1
```

O script não apaga tabelas. Ele cria ou atualiza apenas as contas e os registros com nomes próprios `DEMO ...`; por ser uma carga de desenvolvimento, ele redefine a senha de `admin@evento.local`. Para gerar a massa de desempenho de RNF-10 (500 participantes, 100 atividades e inscrições suficientes para exercitar a lista de check-in), use:

```powershell
./tools/carregar_dados_demo.ps1 -Modo performance
```

Os dois scripts exigem `.env`, Docker Compose e um PostgreSQL local iniciado. Eles recusam bancos cujo nome não contenha `eventos`. Não execute essas cargas em uma base de produção. O seed atualiza as contas de demonstração pelo e-mail e cria os registros que ainda não existem; ele não apaga nem substitui os eventos, atividades, inscrições ou frequências já existentes. A carga também redefine as senhas das contas demo para `EventoDemo#2026`:

| Nome | E-mail | Senha | Perfil/cenário |
| --- | --- | --- | --- |
| Administrador de Demonstração | `admin@evento.local` | `EventoDemo#2026` | Administrador |
| Organizador Um | `organizador1@evento.local` | `EventoDemo#2026` | Organizador principal dos eventos demo |
| Organizador Dois | `organizador2@evento.local` | `EventoDemo#2026` | Co-organizador |
| Colaborador Portaria | `colaborador@evento.local` | `EventoDemo#2026` | Colaborador de atividades atribuídas |
| Ana Participante Elegível | `ana@evento.local` | `EventoDemo#2026` | Participante elegível, com CPF |
| Bruno Participante Parcial | `bruno@evento.local` | `EventoDemo#2026` | Participante abaixo do critério, com correção de ausência |
| Caio Sem CPF | `caio@evento.local` | `EventoDemo#2026` | Participante sem CPF |
| Dora Não Inscrita | `dora@evento.local` | `EventoDemo#2026` | Conta sem inscrição nos cenários encerrados |
| Elias Participante | `elias@evento.local` | `EventoDemo#2026` | Participante da atividade esgotada |
| Fabiola Participante | `fabiola@evento.local` | `EventoDemo#2026` | Participante inscrita em atividades |

O cenário publicado contém atividades de check-in, entrada/saída e validação manual, QR e busca por nome/CPF, vagas limitadas, sessões simultâneas, palestrante, co-organizador e colaborador. O cenário encerrado contém frequências auditáveis, avaliações anônima e identificada e certificados de participante e palestrante.

## Executar a interface web

Em outro terminal:

```powershell
cd frontend
php -S 0.0.0.0:3000
```

No próprio computador, abra `http://127.0.0.1:3000`. Para testar com celular na mesma rede Wi-Fi, use no celular o IPv4 do computador, por exemplo `http://192.168.0.25:3000`, e permita o acesso do PHP na rede privada quando o Windows Firewall perguntar. O PHP conversa com a API pelo cURL. Por padrão a URL é `http://localhost:8080`; para alterá-la, defina `EVENTOS_API_URL` no ambiente do processo PHP.

## Executar o cliente desktop

Com a API e o PostgreSQL em execução, rode na raiz do projeto:

```powershell
mvn -Pdesktop javafx:run
```

O cliente JavaFX oferece login/cadastro, perfil, busca e filtros da programação, inscrição, seleção de atividades, exibição de QR, leitor por imagem ou busca de nome/CPF, registro e correção auditável de frequência, gestão de equipe do evento, colaboradores, avaliações, relatórios em tabela e CSV, certificados por e-mail, verificação pública de certificado e gestão de usuários para administradores. Organizadores podem gerar o QR temporário de atividade para apresentação no local. O endereço da API pode ser definido por `EVENTOS_API_URL` no ambiente ou no `.env`.

## Fluxos principais

1. O participante cria uma conta, abre um evento publicado e se inscreve no evento.
2. O organizador configura se a inscrição é somente para o evento ou se o participante escolhe atividades. No segundo modo, a API impede sobreposição de horário e controla as vagas simultaneamente no banco; no modo somente evento, a atividade é vinculada quando a presença é registrada.
3. Há um QR assinado associado à inscrição para o leitor compatível e um QR temporário por atividade, assinado e com validade limitada a uma janela de cinco minutos, que direciona o participante à confirmação no site. O organizador também configura QR ou busca por nome/CPF para identificar a presença na atividade.
4. O organizador seleciona a atividade no leitor e registra check-in único, entrada/saída ou validação manual, conforme a política definida para aquela atividade. Um colaborador vinculado à atividade também pode registrar presença, mas não pode marcar falta nem corrigir status. Cada registro inclui instante, origem e responsável.
5. O organizador escolhe se a elegibilidade exige 50%, 75%, 100% ou uma quantidade fixa de horas validadas. Cada trecho simultâneo conta uma vez na carga total do evento e os períodos diferentes se somam; para o participante só contam os trechos das atividades escolhidas e validadas. A carga impressa no certificado pode ser fixa ou dinâmica. Depois do evento, participantes elegíveis podem baixar o PDF; organizadores também podem emitir certificados de palestrante e apresentador.
6. Organizadores publicam avaliações textuais, de escolha única ou escala numérica. A API só aceita resposta de participante inscrito com frequência validada e protege respostas duplicadas.
7. Administradores e organizadores exportam relatórios CSV de inscrições e frequência. Resultados de avaliações também podem ser exportados; questionários anônimos não exibem identificação individual.

## API

- `POST /usuarios` e `POST /auth/login`: cadastro e sessão bearer.
- `/eventos`, `/eventos/{id}/organizadores`, `/atividades` e `/programacao`: eventos, equipe organizadora, programação, filtros, modalidades, modos de inscrição, critérios de frequência e vagas.
- `/inscricoes/evento`: inscrição no evento, escolha de atividades, cancelamento, QR e frequência para certificado.
- `/frequencias` e `/atividades/{id}/colaboradores`: leitor QR ou por nome/CPF, listagem de atividades autorizadas e equipe por atividade.
- `POST /frequencias/manual`: correção auditada de presença restrita ao organizador/administrador.
- `/questionarios`, `/questoes` e `/respostas`: configuração, respostas e resultados consolidados das avaliações.
- `/locais` e `/atividades/{id}/pessoas`: locais e pessoas vinculadas à programação; organizadores podem editar/remover o vínculo em `/atividades/{id}/pessoas/{idPessoa}`.
- `/relatorios/eventos/{id}/inscricoes.csv` e `/frequencias.csv`: exportações administrativas.
- `GET /inscricoes/evento/{id}/certificado.pdf`: certificado pessoal, após o encerramento e quando elegível.
- `GET /eventos/{idEvento}/pessoas-programacao/{idPessoa}/certificado.pdf?papel=PALESTRANTE`: certificado de palestrante ou apresentador após o encerramento, por um organizador do evento.
- `GET /certificados/verificar/{codigo}`: consulta pública da autenticidade do certificado.
- Rotas de envio por e-mail de certificados usam o endereço associado ao participante ou à pessoa da programação; SMTP precisa ser configurado para entrega externa.

As rotas privadas exigem `Authorization: Bearer <token>`. A API obtém a identidade do usuário da sessão assinada, sem aceitar um ID de usuário fornecido pelo cliente como prova de identidade. As autorizações de organizador são validadas na API; controles da tela não substituem as verificações do servidor.

## Banco e evolução

As migrações PostgreSQL V1–V14 são aplicadas em ordem e registradas em `schema_migrations`. Não edite migrações que já tenham sido executadas: crie uma nova versão. A camada de persistência de execução é PostgreSQL; os adaptadores e scripts antigos de SQLite foram removidos. O banco local inicia vazio e não importa automaticamente dados de arquivos SQLite antigos.

## Documentação do projeto

- [Arquitetura e decisões](docs/arquitetura-e-decisoes.md)
- [Esquema e migrações](docs/modelo-de-dados.md)
- [Rotas da API e exemplos](docs/api.md)
- [Rastreabilidade e validação dos requisitos](docs/rastreabilidade.md)
