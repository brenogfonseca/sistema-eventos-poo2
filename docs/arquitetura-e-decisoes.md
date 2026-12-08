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

**Decisão:** cada atividade escolhe `QR` ou busca por nome/CPF. O QR temporário da atividade é assinado, contém a referência da atividade e expira na janela de cinco minutos; o participante confirma a presença na página web. O leitor desktop também pode decodificar QR de imagem.

**Alternativas consideradas:** CPF completo no QR ou token sem expiração. Foram descartadas para não expor dados pessoais e limitar reutilização de captura antiga. O QR pessoal da inscrição do evento permanece disponível para o leitor legado.

**Impacto:** as regras de presença permanecem no servidor. O celular precisa alcançar a URL do site e a API; QR temporário não concede ao participante permissão para alterar presença de terceiros.

### D-06 — Políticas de presença e avaliação por Strategy

**Decisão:** `PoliticaFrequencia` implementa check-in único, entrada/saída e validação manual; `PoliticaTipoQuestao` implementa validação e consolidação por formato. Factories escolhem a estratégia a partir do tipo configurado. `Periodo`, `Email`, `Cpf`, `CargaHoraria` e `CodigoVerificacao` encapsulam valores validados.

**Alternativas consideradas:** grandes cadeias de `if/else` em controller/service e valores crus validados em cada camada. Foram descartadas porque repetiam regras e permitiam estados inconsistentes.

**Impacto:** cada política é testável isoladamente e novas variantes podem ser incluídas com baixo acoplamento. É necessário manter as implementações e migrações alinhadas com os enums persistidos.

### D-07 — Certificação e cálculo de carga horária

**Decisão:** o certificado é por evento. A elegibilidade pode exigir percentual da carga horária máxima ou mínimo fixo de horas; a carga impressa pode ser fixa ou dinâmica. Trechos simultâneos contam uma vez na carga máxima, e horários diferentes são somados. O participante recebe crédito nos trechos cobertos por atividades escolhidas e validadas.

**Alternativas consideradas:** contar cada atividade simultânea em duplicidade ou tratar atividade não escolhida como presença. Foram descartadas para respeitar o teto real do evento e evitar crédito sem validação.

**Impacto:** separar Strategy para critério e carga horária mantém `Evento` e `CalcularFrequenciaCertificadoService` menores. A regra exige que alterações históricas de frequência tenham autoria e horário preservados.

### D-08 — Testes, demonstração e refatoração

**Estratégia de testes:** testes unitários de domínio e serviços sem interface; testes de infraestrutura para token, repositório e endpoints; verificação de escala de pelo menos 500 participantes e 100 atividades. O comando de aceitação é `mvn clean test`; o perfil desktop também precisa compilar. Os testes desta alteração ainda precisam ser executados em ambiente local.

**Dados de demonstração:** a execução local deve usar contas de demonstração e cenários reproduzíveis para eventos publicados/encerrados, vagas, métodos de presença e elegibilidade. Um seed reproduzível ainda deve ser incluído antes de declarar este item concluído.

**Refatoração 1 — presença:** antes, validação de check-in e correções era repetida em adaptadores; depois, `PoliticaFrequencia` concentra cada regra e mantém a auditoria separada do controller.

**Refatoração 2 — períodos e dados pessoais:** antes, horários, CPF e e-mail eram strings/validações locais; depois, `Periodo`, `Cpf` e `Email` normalizam e validam os valores no domínio, enquanto controllers apenas traduzem transporte.

**Impacto:** os testes não precisam subir Javalin nem conectar ao PostgreSQL para cobrir regras puras. O seed e a execução da suíte continuam necessários para comprovar os critérios de aceitação.
