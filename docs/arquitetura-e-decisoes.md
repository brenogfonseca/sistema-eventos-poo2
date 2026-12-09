# Arquitetura e decisões

## Diagrama arquitetural

```mermaid
flowchart LR
    PHP[Cliente Web PHP] -->|HTTP + Bearer| API[Controllers REST / Javalin]
    FX[Cliente Desktop JavaFX] -->|HTTP + Bearer| API
    API --> IN[Ports de entrada]
    IN --> APP[Services de aplicação]
    APP --> DOM[Domínio: entidades, value objects e políticas]
    APP --> OUT[Ports de saída]
    OUT --> JDBC[Adaptadores JDBC PostgreSQL]
    JDBC --> PG[(PostgreSQL)]
    APP --> MAIL[Adaptador de e-mail SMTP / outbox local]
    APP --> PDF[Gerador de certificados PDF]
```

PHP e JavaFX são clientes da mesma API. Eles não implementam regras de negócio nem acessam o PostgreSQL diretamente. A API valida a identidade bearer, chama os casos de uso e transforma erros em respostas HTTP.

## Modelo de domínio

```mermaid
classDiagram
    Evento "1" --> "0..*" Atividade
    Evento "1" --> "0..*" InscricaoEvento
    InscricaoEvento "1" --> "0..*" Inscricao
    Inscricao "1" --> "0..*" Frequencia
    Atividade "1" --> "0..*" Inscricao
    Atividade "1" --> "0..1" Local
    Atividade "0..*" --> "0..1" Trilha
    Evento "1" --> "0..*" VinculoOrganizador
    Atividade "1" --> "0..*" VinculoColaborador
    Atividade "1" --> "0..*" VinculoPessoa
    Evento "1" --> "0..1" Questionario
    Questionario "1" --> "1..*" Questao
    Questao "1" --> "0..*" Resposta
    Usuario "1" --> "0..*" InscricaoEvento
    Usuario "1" --> "0..*" Frequencia : responsável

    class Periodo
    class Email
    class Cpf
    class CargaHoraria
    class CodigoVerificacao
    class PoliticaFrequencia
    class PoliticaCheckinUnico
    class PoliticaEntradaSaida
    class PoliticaValidacaoManual
    class PoliticaTipoQuestao
    class PoliticaQuestaoTextual
    class PoliticaQuestaoEscolhaUnica
    class PoliticaQuestaoEscalaNumerica
    class CriterioElegibilidade
    class ModoCargaHoraria

    Atividade --> Periodo
    Usuario --> Email
    Usuario --> Cpf
    Evento --> CriterioElegibilidade
    Evento --> ModoCargaHoraria
    Atividade --> PoliticaFrequencia
    Questao --> PoliticaTipoQuestao
    PoliticaFrequencia <|.. PoliticaCheckinUnico
    PoliticaFrequencia <|.. PoliticaEntradaSaida
    PoliticaFrequencia <|.. PoliticaValidacaoManual
    PoliticaTipoQuestao <|.. PoliticaQuestaoTextual
    PoliticaTipoQuestao <|.. PoliticaQuestaoEscolhaUnica
    PoliticaTipoQuestao <|.. PoliticaQuestaoEscalaNumerica
```

## Mapa de responsabilidades

| Classe ou módulo | Responsabilidade e invariantes principais |
|---|---|
| `Evento` | Ciclo de vida, período, inscrição, fuso horário e configuração de certificado. |
| `Atividade` | Período, tipo/categoria, capacidade e política de identificação/presença. |
| `Periodo` | Valida e compara intervalos, calcula duração e reconhece virada de meia-noite. |
| `Usuario`, `Email`, `Cpf` | Identidade, normalização de dados e proteção da representação do CPF. |
| `InscricaoEvento`, `Inscricao` | Matrícula no evento e escolha/cancelamento de atividades. |
| `Frequencia` e `PoliticaFrequencia` | Histórico auditável e validação segundo check-in único, entrada/saída ou manual. |
| `Questionario`, `Questao`, `Resposta` | Publicação, elegibilidade, edição, validação e consolidação de avaliações. |
| `CriterioElegibilidade`, `ModoCargaHoraria` | Avaliação de percentual/horas mínimas e carga fixa/dinâmica do certificado. |
| `*Service` | Orquestra regras e portas sem depender de HTTP ou SQL. |
| `*Controller` | Converte requisições REST em casos de uso e traduz respostas/exceções. |
| `Postgres*Repository` | Leitura e escrita JDBC, consultas em lote e transações de persistência. |
| `DesktopApplication` e `frontend/*.php` | Interfaces que consomem a API; não substituem validações do servidor. |

## Decisões arquiteturais (D-01 a D-08)

### D-01 — Arquitetura hexagonal

**Decisão:** separar domínio, services, ports de entrada/saída e adaptadores REST/JDBC.

**Alternativas consideradas:** concentrar regras nos controllers ou adotar acesso direto ao banco nas telas. Foram descartadas porque acoplam regras à interface e dificultam testes sem servidor/banco.

**Impacto:** o núcleo não depende de Javalin, PHP, JavaFX ou JDBC; services podem receber fakes por construtor. O custo é manter interfaces e composição manual em `Main.java`.

### D-02 — PostgreSQL como banco de execução

**Decisão:** persistir no PostgreSQL por JDBC e evoluir o esquema com migrações incrementais `V1+`.

**Alternativas consideradas:** SQLite local (simples para instalação individual) e armazenamento em memória. Foram descartados para execução compartilhada e concorrência de inscrições/vagas.

**Impacto:** chaves estrangeiras, transações e bloqueios no banco protegem operações concorrentes. A execução requer PostgreSQL configurado; dados antigos de SQLite não são copiados automaticamente.

### D-03 — Web e desktop usam a mesma API

**Decisão:** PHP e JavaFX chamam endpoints REST e recebem as mesmas regras de autorização e negócio.

**Alternativas consideradas:** duas aplicações com persistência própria ou JavaFX conectado diretamente por JDBC. Foram descartadas para evitar duplicação de regras e divergência de dados.

**Impacto:** correções de regra valem para ambos os clientes; a interface depende da disponibilidade e compatibilidade da API.

### D-04 — Autenticação e tratamento de credenciais

**Decisão:** usar sessões bearer assinadas, senha com PBKDF2 e segredos fora do Git. Tokens QR são assinados e limitados por validade.

**Alternativas consideradas:** senha em texto puro, hash rápido sem salt e identidade indicada somente por header. Foram descartadas por exposição e falsificação de identidade.

**Impacto:** controllers obtêm o usuário do contexto autenticado. Nunca registrar senha, token bearer ou conteúdo secreto do QR em logs; erros inesperados são registrados no servidor e respondidos sem stack trace/SQL.

### D-05 — Check-in por QR e busca configurável

**Decisão:** cada atividade escolhe `QR` ou busca por nome/CPF. O QR temporário da atividade é assinado, contém a referência da atividade e expira na janela de cinco minutos; o participante entra na conta, informa nome e e-mail cadastrados e confirma a própria presença na página web, que compara os dados à sessão antes de chamar a API. O leitor desktop também pode decodificar QR de imagem.

**Alternativas consideradas:** CPF completo no QR ou token sem expiração. Foram descartadas para não expor dados pessoais e limitar reutilização de captura antiga. O QR pessoal da inscrição do evento permanece disponível para o leitor legado.

**Impacto:** as regras de presença permanecem no servidor. O celular precisa alcançar a URL do site e a API; QR temporário não concede ao participante permissão para alterar presença de terceiros.

### D-06 — Políticas de presença e avaliação por Strategy

**Decisão:** `PoliticaFrequencia` implementa check-in único, entrada/saída e validação manual; `PoliticaTipoQuestao` implementa validação e consolidação por formato. Factories escolhem a estratégia a partir do tipo configurado. `Periodo`, `Email`, `Cpf`, `CargaHoraria` e `CodigoVerificacao` encapsulam valores validados.

**Alternativas consideradas:** grandes cadeias de `if/else` em controller/service e valores crus validados em cada camada. Foram descartadas porque repetiam regras e permitiam estados inconsistentes.

**Impacto:** cada política é testável isoladamente e novas variantes podem ser incluídas com baixo acoplamento. É necessário manter as implementações e migrações alinhadas com os enums persistidos.

### D-07 — Certificação, especificações e padrões de projeto

**Decisão:** o certificado é por evento. `CriterioElegibilidadeCertificado` usa Strategy/Specification (`ElegibilidadePercentual` ou `ElegibilidadeHorasMinimas`) para decidir a emissão e devolver o motivo quando a pessoa não alcança o critério. `PoliticaCargaHoraria` escolhe entre carga dinâmica e fixa. Trechos simultâneos contam uma vez na carga máxima; períodos distintos se somam; a carga individual só inclui períodos de atividades com presença validada.

**Padrões aplicados:** Strategy substitui ramificações por regras intercambiáveis em frequência, tipo de questão, elegibilidade e carga horária. Factories (`PoliticaFrequenciaFactory`, `PoliticaTipoQuestaoFactory` e `PoliticasCertificado`) selecionam a implementação pelo valor persistido. Value Objects (`Periodo`, `Email`, `Cpf`, `CargaHoraria` e `CodigoVerificacao`) concentram validação e representação. Ports & Adapters mantém os casos de uso independentes de HTTP, JDBC, PHP e JavaFX.

**Alternativas consideradas:** contar cada atividade simultânea em duplicidade, dar presença em atividade não validada, ou implementar elegibilidade e carga por `if/else` espalhados nos serviços. Foram descartadas para respeitar o teto real do evento e manter cada política testável de forma isolada.

**Herança (ROO-06):** o modelo de negócio usa composição para papéis e políticas porque participante, organizador e colaborador são permissões/vínculos de uma mesma conta, não subtipos com estado próprio. A herança fica restrita às exceções (`AcessoNegadoException`, `ConflitoNegocioException` e `RecursoNaoEncontradoException` especializam a hierarquia de exceções de domínio/Java) e às implementações de interfaces polimórficas; não foi criada uma hierarquia de entidades apenas para reaproveitar campos.

**Impacto:** políticas e especificações podem ser testadas/trocadas sem alterar os clientes. A emissão é registrada como histórico imutável; atualizações posteriores das regras não devem reescrever o certificado já emitido.

### D-08 — Testes, demonstração e refatoração

**Estratégia de testes:** testes unitários de domínio, serviços de aplicação, adaptadores em memória e infraestrutura (senha, PDF e assinatura HMAC), sem depender da interface. A última execução completa confirmada, em 08/12/2026, `mvn -o -Dmaven.repo.local=target/codex-maven-repository test`, terminou com código 0: **107 testes em 28 suítes**, sem falhas, erros ou testes ignorados. Depois dessa execução foram corrigidas duas verificações de capacidade de evento e adicionados três casos de regressão; eles ainda aguardam reexecução, pois Maven não está disponível no terminal desta sessão. A compilação do perfil Desktop (`mvn -Pdesktop test-compile`) havia terminado com código 0 antes dessas alterações. A execução usou uma cópia local do cache Maven e não limpou `target`, para preservar os artefatos usados pela API aberta. Não houve demonstração ponta a ponta nem carga PostgreSQL nesta validação.

**Dados de demonstração:** `src/main/resources/db/seed/demo_seed.sql` cria contas e cenários CA-01 a CA-08; `performance_seed.sql` prepara 500 participantes e 100 atividades. `tools/carregar_dados_demo.ps1` e o README documentam as cargas. A execução das cargas e a medição de latência ainda precisam ser realizadas em PostgreSQL local.

**Refatoração 1 — presença:** antes, validação de check-in e correções era repetida em adaptadores; depois, `PoliticaFrequencia` concentra cada regra e mantém a auditoria separada do controller.

**Refatoração 2 — períodos e dados pessoais:** antes, horários, CPF e e-mail eram strings/validações locais; depois, `Periodo`, `Cpf` e `Email` normalizam e validam os valores no domínio, enquanto controllers apenas traduzem transporte.

**Impacto:** regras puras não exigem Javalin nem PostgreSQL. Os testes atuais cobrem serviços de inscrição, agenda, presença, certificados, avaliação e relatórios com repositórios em memória; também há casos de volume em memória para relatórios. Isso não comprova transações concorrentes reais, integração das migrações/seeds com PostgreSQL, fluxos completos de navegador/celular nem latências de consulta em banco. Esses resultados ainda precisam ser anexados após execução no ambiente local.
