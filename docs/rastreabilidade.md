# Matriz de rastreabilidade — Especificação v1.1

Esta matriz usa os identificadores da Especificação de Requisitos revisada, incluindo RF-36 como extensão opcional. O texto da Seção 11.3 é um modelo de tabela, então o mapeamento abaixo foi preenchido a partir das descrições das seções 4 a 8 do PDF.

## Como ler o status

- **Implementado no código**: há um caminho identificável na API, domínio, persistência ou interface. Isso não equivale a comprovação ponta a ponta nesta revisão.
- **Parcial**: parte do fluxo existe, mas ainda falta um critério, paridade de interface, proteção ou teste descrito na matriz.
- **Pendente**: não há implementação suficiente identificada.
- **Desejável / Opcional**: classificação do próprio requisito no PDF; não faz parte do núcleo obrigatório.

A última execução completa confirmada, em 08/12/2026, `mvn -o -Dmaven.repo.local=target/codex-maven-repository test`, terminou com código 0: **107 testes em 28 suítes**, sem falhas, erros ou testes ignorados. A compilação do perfil Desktop (`mvn -Pdesktop -q test-compile`) também havia terminado com código 0 antes das mudanças mais recentes. A suíte inclui testes de serviços para inscrição no evento e seleção de atividades, conflitos/capacidade, QR de evento e atividade, presença manual, certificado, avaliação e relatórios, além de assinaturas HMAC; os relatórios têm casos de volume em memória. Depois da execução, as verificações de capacidade foram corrigidas e três casos de regressão foram adicionados; ainda não foram executados porque Maven não está disponível no terminal desta sessão. Os resultados anteriores não comprovam fluxos completos em navegador/celular, migrações e seeds em PostgreSQL vazio, concorrência real nem latências em banco; esses cenários seguem pendentes.

## Requisitos funcionais

| Requisito | ROO relacionado | Responsabilidade / implementação | Teste ou demonstração | Status |
|---|---|---|---|---|
| RF-01 — Cadastro com nome, e-mail e senha | ROO-01, 02, 07, 11 | `CadastrarUsuarioService`, `Usuario`, `UsuarioController`, `cadastro.php` | Criar conta pela Web e repetir e-mail/CPF | Implementado no código; cobertura automatizada existente passou, demonstração HTTP/DB pendente |
| RF-02 — Autenticação e autorização por perfil | ROO-04, 07, 08, 09, 11 | `AuthController`, `BearerAuthenticationFilter`, `EventoAuthorization`, `Pbkdf2PasswordEncryptor` | Login e tentativa de rota protegida com perfil sem permissão | Implementado no código; falta consolidar demonstração de todos os perfis |
| RF-03 — Consultar e atualizar dados do participante | ROO-01, 02, 03, 07 | `AlterarDadosUsuarioService`, `UsuarioController`, `frontend/perfil.php`, aba de perfil no JavaFX | Atualizar nome/e-mail/CPF e consultar novamente; alterar senha | Parcial; validar CPF e paridade da atualização nas duas interfaces |
| RF-04 — Criar, editar, consultar e encerrar eventos | ROO-01, 02, 07, 09 | `Evento`, serviços de evento, `EventoController`, PostgreSQL | Criar, publicar, encerrar e consultar evento em Web e Desktop | Implementado no código; integração não reexecutada |
| RF-05 — Cadastrar atividades de diferentes tipos | ROO-01, 02, 04 | `Atividade`, `CadastrarAtividadeService`, `AtividadeController`, formulários de atividade | Criar atividades de tipos distintos e tipo personalizado | Parcial; revisar uniformidade do campo tipo na Web e Desktop |
| RF-06 — Organizar por trilha, categoria ou espaço | ROO-01, 04, 07, 09 | `Trilha`, `Local`, categorias, consulta/agrupamento de programação | Filtrar e agrupar atividades por trilha, categoria e local | Implementado no código; teste combinado pendente |
| RF-07 — Detectar conflito de local e horário | ROO-02, 04, 07 | `Periodo`, `ConsultarConflitosLocalAtividadeService`, formulários | Criar duas atividades sobrepostas no mesmo local; conferir alerta não bloqueante | Implementado no código; demonstração pendente nesta revisão |
| RF-08 — Vincular pessoas e papéis às atividades | ROO-01, 04, 07, 09 | `PessoaProgramacao`, `VincularPessoaProgramacaoService`, `PessoaProgramacaoController` | Vincular, editar e remover vínculo; consultar programação | Implementado no código (`POST`, `PUT` e `DELETE /atividades/{id}/pessoas`); demonstração manual pendente |
| RF-09 — Consultar programação com filtros combináveis | ROO-04, 07, 09 | `ConsultarProgramacaoService`, `AtividadeController`, `programacao.php`, filtros Desktop | Combinar pelo menos três filtros e comparar os resultados | Implementado no código; consulta geral sem carga de demonstração pendente |
| RF-10 — Publicar página Web de eventos | ROO-09 | `frontend/eventos.php`, `layout.php`, API de eventos | Abrir a página sem login e visualizar eventos publicados | Implementado no código; execução não repetida nesta revisão |
| RF-11 — Exibir programação e pessoas em destaque | ROO-01, 04, 09 | `atividades.php`, `programacao.php`, pessoas vinculadas e fallback de foto | Consultar atividade com pessoa com e sem foto nas interfaces Web e Desktop | Implementado no código; verificação visual nas duas interfaces pendente |
| RF-12 — Cadastrar e inscrever pelo site | ROO-04, 07, 09 | `InscreverNoEventoService`, `InscricaoEventoController`, `eventos.php` | Cadastro e inscrição até confirmação; conferir persistência | Implementado no código; caminho ponta a ponta não repetido |
| RF-13 — Configurar inscrição por evento e atividade | ROO-01, 02, 04, 07 | `ModoInscricaoEvento`, `Evento`, `Atividade`, configuração Web/Desktop | Testes de serviço cobrem os dois modos e inscrição acima da capacidade com limite desligado | Parcial; os novos testes de capacidade aguardam execução e faltam cenários PostgreSQL |
| RF-14 — Controlar vagas | ROO-02, 04, 07 | capacidade de atividade/evento, seleção de inscrição e transação PostgreSQL | Testes unitários cobrem limite de inscrições; disputar a última vaga em PostgreSQL permanece pendente | Implementado no código; teste concorrente pendente |
| RF-15 — Cancelar dentro do prazo e liberar vaga | ROO-02, 04, 07 | `CancelarInscricaoEventoService`, seleção e persistência | Cancelar antes/depois do prazo e verificar saldo | Implementado no código; falta teste automatizado de limites |
| RF-16 — Selecionar atividades de interesse | ROO-01, 02, 04, 07 | `SelecionarAtividadesService`, páginas de atividades e programação Desktop | Salvar seleção e conferir agenda | Implementado no código; fluxo integrado não reexecutado |
| RF-17 — Agenda cronológica com data, hora e local | ROO-01, 04, 09 | consultas de inscrições, `minhas_inscricoes.php`, Desktop | Comparar agenda com atividades escolhidas e ordenação | Implementado no código; validar com eventos simultâneos |
| RF-18 — Tratar conflito de horário na seleção | ROO-02, 04, 05, 07 | `Periodo`, `SelecionarAtividadesService`, avisos da interface | Selecionar atividades que se sobrepõem e confirmar mensagem | Parcial; API impede a seleção, mas confirmar pré-aviso em ambas as interfaces |
| RF-19 — Configurar política de frequência | ROO-01, 02, 05, 07 | `TipoFrequenciaEnum`, `PoliticaFrequencia` e estratégias | Testes de domínio e serviços cobrem check-in único, entrada/saída e manual | Implementado no código e coberto por testes; política integrada com PostgreSQL ainda pendente |
| RF-20 — Gerar QR associado à frequência | ROO-05, 07, 09 | `GerarQrAtividadeService`, QR da atividade e QR da inscrição | Testes dos serviços de emissão verificam validade, escopo e expiração | Implementado no código e coberto em serviço; leitura ponta a ponta pendente |
| RF-21 — Proteger conteúdo do QR | ROO-02, 07, 08 | signatários HMAC, tokens temporários e bearer | `HmacCheckinQrTokenSignerTest`: token válido, adulterado, expirado e segredo insuficiente | Parcial; assinatura e validação de escopo têm testes unitários, mas leitura/autorização ponta a ponta ainda pendentes |
| RF-22 — Registrar frequência por QR | ROO-02, 05, 07, 09 | `RegistrarCheckinQrService`, `RegistrarCheckinQrAtividadeService` | Testes de registro cobrem regra, expiração, duplicidade, inscrição e escopo | Implementado no código e coberto em serviço; integração HTTP/celular pendente |
| RF-23 — Lançar/corrigir frequência manualmente | ROO-02, 04, 07 | `RegistrarPresencaManualService`, `FrequenciaController`, autorização | Testes do serviço verificam correção/auditoria e restrição por papel | Implementado no código e coberto em serviço; demonstração HTTP pendente |
| RF-24 — Criar questionários configuráveis | ROO-01, 02, 04, 07 | `Questionario`, `CriarQuestionarioService`, `QuestionarioController` | Criar/publicar questionário por atividade | Implementado no código; paridade de gestão nas interfaces é parcial |
| RF-25 — Suportar texto, escolha e escala | ROO-01, 02, 05, 07 | `Questao`, validação por tipo e persistência PostgreSQL | Testes de domínio e serviços de resposta; validar os três formatos | Implementado no código e coberto em unidade; persistência PostgreSQL pendente |
| RF-26 — Exigir inscrição e presença para avaliar | ROO-02, 04, 07, 11 | `CriarRespostaService`, política de frequência e autorização | `CriarRespostaServiceTest` cobre bloqueio e elegibilidade | Implementado no código e coberto em serviço; demonstração do motivo nas telas pendente |
| RF-27 — Evitar duplicidade, permitir edição conforme regra | ROO-02, 04, 07 | restrição única, `AtualizarRespostaService`, `permiteEdicao` | Testes de criação/atualização exercitam política de edição e duplicidade | Implementado no código e coberto em serviço; confirmar integração visual |
| RF-28 — Consolidar resultados preservando anonimato | ROO-04, 05, 07, 09 | `ConsultarResultadosQuestionarioService`, `ExportarResultadosQuestionarioService` | Testes de exportação cobrem consolidação e anonimato; JavaFX/Web mostram resultados | Implementado no código e coberto em serviço; demonstração das telas pendente |
| RF-29 — Relatório de inscritos por evento/atividade | ROO-04, 07, 09 | `ExportarRelatorioService`, `RelatorioController`, consultas JSON/CSV | Conferir totais e detalhe por atividade em tela e CSV | Implementado no código; evidência ponta a ponta pendente |
| RF-30 — Relatório de frequência e participação | ROO-04, 05, 07, 09 | `ExportarRelatorioService`, `RelatorioController`, política de frequência e exportação | Testes do serviço cobrem presença, origem, autoria e formatação por fuso | Implementado no código e coberto em serviço; comparação com registros reais do PostgreSQL pendente |
| RF-31 — Exportar relatório portátil | ROO-07, 09 | exportação CSV de relatórios e avaliações | Abrir CSV exportado fora do sistema | Implementado no código; verificar todos os CSVs contra formula injection |
| RF-32 — Configurar elegibilidade do certificado | ROO-01, 02, 05, 07 | `CriterioCertificado`, `CalcularFrequenciaCertificadoService`, formulário de evento | Testes de elegibilidade cobrem percentual, horas e regras de frequência | Implementado no código e coberto em serviço; validação integrada de simultaneidade pendente |
| RF-33 — Gerar certificado PDF verificável | ROO-01, 04, 07, 09 | emissão, `CodigoVerificacao`, PDF e `/certificados/verificar/{codigo}` | Emitir, baixar e validar código público | Implementado no código; persistência histórica deve ser confirmada em teste |
| RF-34 — Enviar certificado por e-mail e registrar resultado | ROO-07, 09 | `EmailSenderPort`, adaptador de e-mail e endpoints | Testar SMTP configurado e falha sem impedir download | Parcial; confirmar configuração real de SMTP/outbox e teste de falha |
| RF-35 — Certificado/declaração para palestrante | ROO-01, 04, 07 | `EmitirCertificadoProgramacaoService`, PDF e controller | Emitir para pessoa vinculada e conferir papel/carga horária | Desejável; código presente, validação e e-mail pendentes |
| RF-36 — Espaço de interação social | — | Não identificado no escopo implementado | Não aplicável ao núcleo | Opcional / plus; não implementado |

## Regras de negócio

| Requisito | ROO relacionado | Responsabilidade / implementação | Teste ou demonstração | Status |
|---|---|---|---|---|
| RN-01 — E-mail identifica conta única | ROO-02, 03 | `Email`, restrições únicas e `CadastrarUsuarioService`; `PostgresUsuarioRepository` converte SQLState `23505` em conflito de negócio | Repetir e-mail/CPF e verificar resposta HTTP 409 | Implementado no código; cenário concorrente no PostgreSQL ainda precisa de demonstração |
| RN-02 — Foto de pessoa opcional | ROO-02, 09 | `PessoaProgramacao` e renderização com fallback | Vincular pessoa sem foto | Implementado no código |
| RN-03 — Atividades simultâneas, trilhas, tipos e locais | ROO-01, 04, 07 | `Evento`, `Atividade`, `Periodo`, categoria, trilha, local | Criar atividades paralelas em locais diferentes | Implementado no código |
| RN-04 — Estado controla visibilidade/inscrição | ROO-02, 04, 07 | `StatusEvento`, serviços e filtros de autorização | Acessar rascunho, publicado, encerrado e cancelado como perfis distintos | Parcial; revisar inscritos consultando eventos cancelados |
| RN-05 — Inscrição configurável por evento/atividade | ROO-01, 04, 05 | `ModoInscricaoEvento`, capacidade de evento/atividade | Testes de inscrição e seleção cobrem `APENAS_EVENTO`, `ESCOLHA_ATIVIDADES` e limite desligado | Parcial; os casos novos ainda não foram executados e faltam combinações no PostgreSQL |
| RN-06 — Respeitar capacidade quando ativada | ROO-02, 04, 07 | capacidade/vagas e gravação atômica | Teste de serviço verifica bloqueio no limite; falta concorrência PostgreSQL | Implementado no código; teste concorrente pendente |
| RN-07 — Política uniforme de conflito | ROO-02, 04, 07 | `Periodo.conflitaCom`, seleção e conflito de local | Mesmo período com e sem conflito de local/atividade | Implementado no código; documentar escolha alerta/bloqueio por fluxo |
| RN-08 — Agenda deriva de escolhas ativas | ROO-01, 02, 04 | `ListarAtividadesEscolhidasService` e agenda | Cancelar escolha e confirmar remoção da agenda | Implementado no código |
| RN-09 — Política de presença por atividade | ROO-01, 02, 05 | `PoliticaFrequencia` e estratégias concretas | Testes polimórficos por estratégia | Implementado no código; cobertura ainda curta |
| RN-10 — QR sem senha/dado sensível | ROO-02, 07, 08 | token HMAC com escopo e expiração | Testes dos signatários QR e bearer rejeitam adulteração; QR também verifica expiração | Parcial; falta revisar/demonstrar o conteúdo decodificado e o fluxo completo no cliente móvel |
| RN-11 — Frequência guarda instante, origem e responsável manual | ROO-02, 07 | entidade `Frequencia`, migração timezone e PostgreSQL | Criar presença QR/manual e inspecionar registro | Implementado no código |
| RN-12 — Correção manual rastreável | ROO-02, 04, 07 | origem, responsável e histórico de `Frequencia` | Corrigir presença e consultar histórico | Parcial; página de auditoria e teste de histórico a validar |
| RN-13 — Só inscrito e presente avalia | ROO-02, 04, 07 | `CriarRespostaService` | Tentativa válida e inelegível | Implementado no código |
| RN-14 — Uma resposta, salvo edição permitida | ROO-02, 04, 07 | índice único, `permiteEdicao`, `AtualizarRespostaService` | Repetir com permissão ligada/desligada | Parcial; imutabilidade das questões com respostas deve ser confirmada |
| RN-15 — Informar anonimato/identificação | ROO-02, 09 | metadados do questionário e aviso na Web/Desktop | Conferir aviso antes de enviar e resultado exportado | Parcial; verificar paridade das interfaces |
| RN-16 — Regras não alteram histórico consolidado | ROO-02, 04, 07 | histórico de certificados e validações de alteração | Emitir certificado, alterar política e conferir bloqueio | Parcial; cenários de imutabilidade ainda sem testes abrangentes |
| RN-17 — Só administrador/organizador autorizado altera evento | ROO-02, 07, 11 | `EventoAuthorization`, filtro Bearer e serviços | Usuário comum/colaborador tenta operações administrativas | Implementado no código; matriz de autorização pendente |
| RN-18 — API, Web e Desktop compartilham banco | ROO-07, 09 | API REST + PostgreSQL, `ApiClient`, `api_service.php` | Criar pela Web e consultar Desktop, e vice-versa | Implementado no código; demonstração integrada pendente |
| RN-19 — Datas/horas respeitam fuso do evento | ROO-02, 04, 07 | `ZoneId`, `Instant`, migração V11 e consultas | Marcar presença em fuso diferente e comparar exibição | Parcial; teste automatizado de mudança de fuso pendente |
| RN-20 — Identificador não explicitado separadamente na extração do PDF | — | O texto extraído associa a regra de fuso à linha RN-19; o roteiro desta equipe também cita RN-20 para fuso | Conferir visualmente a numeração da tabela no PDF antes da entrega | Em aberto: alinhar identificador com a versão oficial usada pela equipe |

## Requisitos não funcionais

| Requisito | ROO relacionado | Responsabilidade / implementação | Teste ou demonstração | Status |
|---|---|---|---|---|
| RNF-01 — Arquitetura em camadas/hexagonal | ROO-04, 07, 08, 09 | `domain`, `application`, `infrastructure`, `desktop`, PHP cliente | Inspecionar dependências e composição em `Main` | Implementado no código; controllers REST chamam ports/services, demonstração integrada pendente |
| RNF-02 — Integração pelo mesmo API/banco | ROO-07, 09 | PHP e JavaFX consomem API; PostgreSQL compartilhado | Gravar por um cliente e consultar no outro | Implementado no código; demonstração pendente nesta revisão |
| RNF-03 — Java obrigatório no núcleo POO | ROO-01 a 12 | núcleo Java e cliente JavaFX | Inspecionar fontes e compilar perfil Desktop | Implementado no código; `mvn -Pdesktop -q test-compile` passou |
| RNF-04 — Banco relacional, esquema e dados reproduzíveis | ROO-07, 09, 12 | migrações PostgreSQL V1–V14, `demo_seed.sql` e `tools/carregar_dados_demo.ps1` | Banco vazio, aplicar todas as migrações e popular dados mínimos | Parcial; arquivos e instruções existem, execução em banco vazio ainda não foi demonstrada |
| RNF-05 — Senhas com hash apropriado | ROO-02, 08 | `Pbkdf2PasswordEncryptor` | Verificar que hash difere da senha e autenticação funciona | Implementado no código; teste de migração antiga já existente |
| RNF-06 — Autorização aplicada no servidor | ROO-02, 07, 11 | filtro Bearer, autorização por evento/atividade e serviços | Chamar endpoint diretamente sem permissão | Implementado no código; revisar todos os endpoints após compile |
| RNF-07 — Validar entradas sem corromper dados | ROO-02, 11 | objetos de domínio, exceções e mapeador HTTP | Enviar valores inválidos e conferir status/mensagem/rollback | Parcial; tratamento global adicionado, validação de todos handlers pendente |
| RNF-08 — Privacidade e política de respostas | ROO-02, 09 | CPF mascarado, QR assinado e anonimato em resultados | Conferir respostas de API e CSV para dados indevidos | Parcial; revisão completa de exposição ainda pendente |
| RNF-09 — Usabilidade e feedback nos fluxos essenciais | ROO-09 | páginas PHP e telas JavaFX | Concluir cadastro, inscrição, check-in, avaliação e certificado | Parcial; aceitação visual/fluxos não repetida nesta rodada |
| RNF-10 — Desempenho com 500 participantes e 100 atividades | ROO-04, 07, 09 | `performance_seed.sql`, `tools/carregar_dados_demo.ps1 -Modo performance`, consultas em lote e casos unitários de volume | Testar agregação em memória com volume e, no PostgreSQL, medir consultas e registrar latências | Parcial; seed e testes de volume em memória existem; carga e medição no PostgreSQL ainda faltam |
| RNF-11 — Confiabilidade e prevenção de duplicidade | ROO-02, 07 | índices únicos, transações e validações de frequência | Repetir requisições e disputar vagas/marcações | Parcial; testes de concorrência pendentes |
| RNF-12 — Testes centrais independentes da interface | ROO-12 | testes de domínio, serviços de aplicação, signatários HMAC e adaptadores em `src/test/java` | `mvn test` e `mvn -Pdesktop -q test-compile` | Parcial; última execução: 107 testes em 28 suítes passaram; três regressões de capacidade foram adicionadas depois e aguardam execução, além dos testes de autorização HTTP, concorrência e integração PostgreSQL |
| RNF-13 — Manutenibilidade e responsabilidades delimitadas | ROO-04, 07, 08, 09 | ports, serviços, VOs, adaptadores PostgreSQL e consultas em lote | Rever dependências e duplicações | Parcial; a arquitetura está presente, mas ainda cabe ampliar testes de contratos e revisar todos os fluxos de erro |
| RNF-14 — Observabilidade sem exposição de segredos | ROO-08, 11 | `ApiExceptionHandler`, SLF4J em falhas inesperadas | Provocar erro e consultar log/resposta HTTP | Parcial; vários handlers ainda usam captura própria sem log |
| RNF-15 — Portabilidade e instruções em outro computador | ROO-09, 12 | README, Docker Compose, `.env.example` e scripts de seed | Seguir README em máquina limpa, incluindo dados demo e carga de desempenho | Parcial; instruções existem, mas ainda não foram validadas em máquina limpa |

## Cenários ponta a ponta (CA)

| Requisito | ROO relacionado | Responsabilidade / implementação | Teste ou demonstração | Status |
|---|---|---|---|---|
| CA-01 — Publicação | ROO-01, 02, 07, 09 | evento, atividades e pessoas pela API; visualização no site | Criar/publicar no Desktop e abrir a página pública | Código presente; demonstração cruzada pendente nesta rodada |
| CA-02 — Inscrição | ROO-02, 04, 07, 09 | cadastro, inscrição no evento e confirmação | Inscrever participante pelo site e consultar no Desktop | Código presente; demonstração cruzada pendente nesta rodada |
| CA-03 — Agenda | ROO-01, 02, 04, 09 | seleção, conflito e agenda cronológica | Selecionar atividades válidas e tentar conflito | Parcial; UI e backend precisam de evidência integrada |
| CA-04 — Frequência QR | ROO-02, 05, 07, 09 | QR temporário da atividade, token assinado, autenticação bearer e política de frequência | Participante autenticado lê QR válido, expirado e duplicado pelo site móvel | Parcial; fluxo ponta a ponta com câmera/celular e API local precisa de demonstração |
| CA-05 — Frequência manual | ROO-02, 04, 07 | organizador registra/corrige, colaborador tem escopo restrito | Conferir autoria e tentar correção como colaborador | Código presente; histórico/auditoria precisa ser demonstrado |
| CA-06 — Avaliação | ROO-02, 05, 07, 09 | elegibilidade, questionário, respostas e anonimato | Participante presente responde; inelegível recebe bloqueio | Código presente; teste integrado pendente nesta revisão |
| CA-07 — Relatório | ROO-04, 07, 09 | consultas JSON e CSV de inscrições/frequências | Conferir relatório em tela e comparar com banco | Parcial; carga de dados e comparação independente pendentes |
| CA-08 — Certificado (desejável) | ROO-01, 04, 07, 09 | elegibilidade, motivo, PDF, verificação e e-mail | Baixar elegível e conferir justificativa do inelegível | Parcial; critérios de borda e envio de e-mail precisam de demonstração |

## Rastreabilidade direta dos requisitos de POO

| Requisito | Classes principais | Teste/demonstração | Status |
|---|---|---|---|
| ROO-01 — Modelo de domínio | `Evento`, `Atividade`, `InscricaoEvento`, `Frequencia`, `Questao`, `Questionario` | `EventoTest`, cenários de domínio | Parcial; revisar anemias restantes |
| ROO-02 — Encapsulamento | métodos de transição em `Evento`, `Atividade`, `Usuario`, `Questionario` e políticas | testes de invariantes de domínio | Parcial; ainda há mutações de estado que requerem revisão |
| ROO-03 — Objetos de valor | `Email`, `Cpf`, `CargaHoraria`, `CodigoVerificacao`, `Periodo` | `ValueObjectsTest`, `PeriodoTest` | Implementado no código; testes cobertos por `mvn -q test`, sem comprovar todos os casos da especificação |
| ROO-04 — Composição e colaboração | serviços dependem de ports; `PoliticaFrequencia` e critérios são compostos | rever `Main`, serviços e adaptadores | Implementado no código; há teste de aplicação do cálculo do certificado, mas outros fluxos ainda precisam de cobertura |
| ROO-05 — Polimorfismo | `PoliticaFrequencia`, `PoliticaTipoQuestao`, critérios de certificado | `PoliticaFrequenciaTest` e `QuestaoEPoliticaRespostaTest` | Implementado no código; ampliar cenários de cada formato e regra de borda |
| ROO-06 — Herança justificada | composição predomina; exceções e políticas especializam tipos base/interfaces | revisão de modelo e justificativa em D-07 | Implementado: composição modela vínculos e papéis; herança fica em exceções e implementações polimórficas |
| ROO-07 — Interfaces | ports `application/port/in` e `application/port/out`; fakes em `src/test` | substituir adaptadores por fakes nos testes | Implementado no código; os testes e compilação Desktop passaram |
| ROO-08 — SOLID | dependência invertida em services e ports; políticas intercambiáveis | comparar as refatorações documentadas em D-08 | Implementado em parte substancial do núcleo; revisão de todos os endpoints e erros permanece necessária |
| ROO-09 — Arquitetura hexagonal | `domain`, `application`, adaptadores REST, JDBC, PDF/e-mail, Web e Desktop | inspecionar imports de domínio e fluxo dos clientes pela API | Implementado no código; Web e Desktop usam API compartilhada, com demonstração integrada pendente |
| ROO-10 — Padrões de projeto | Strategy, Specification, Factory, Value Object e Ports & Adapters; usos descritos em D-06/D-07 | apontar implementações e testes correspondentes | Implementado no código; cobertura dos testes de cada estratégia é parcial |
| ROO-11 — Exceções de domínio | `AcessoNegadoException`, `ConflitoNegocioException`, `RecursoNaoEncontradoException`, `ApiExceptionHandler`; serviços distinguem ausência, conflito, validação e autorização | conferir respostas HTTP 400/403/404/409 | Implementado no código; falta automatizar os testes HTTP e revisar os mapeamentos locais de cada controller |
| ROO-12 — Testes e refatoração | testes de domínio, serviços, signatários/adaptadores em `src/test`; comparações Antes/Depois em D-08 | `mvn test` e `mvn -Pdesktop -q test-compile` | Parcial; a última execução confirmou 107 testes em 28 suítes e a compilação Desktop, antes da correção de capacidade e dos três casos adicionais; integração PostgreSQL, autorização HTTP, concorrência e demonstrações CA-01..CA-08 também faltam |

## Pendências de aceite

1. Executar as migrações e `demo_seed.sql` em um PostgreSQL vazio; verificar as contas e cenários CA-01 a CA-08.
2. Executar `performance_seed.sql` (500 participantes/100 atividades), medir consultas e registrar latências para RNF-10.
3. Ampliar a suíte com testes de autorização HTTP, concorrência no banco e integração PostgreSQL; os principais fluxos de aplicação têm testes unitários, mas não substituem esses cenários integrados.
4. Demonstrar no ambiente real a paridade entre Web e Desktop, o fluxo de check-in por celular, os relatórios, a auditoria de frequência, avaliações e certificados.
5. Rever respostas HTTP/logs em todos os handlers; `ApiExceptionHandler` centraliza falhas não capturadas, mas há controllers que ainda fazem mapeamento local.
6. Conferir no PDF a numeração da regra de fuso (RN-19/RN-20); a extração textual disponível nesta revisão associa a frase de fuso ao RN-19, enquanto o roteiro da equipe cita RN-20.
7. A última execução de `mvn -o -Dmaven.repo.local=target/codex-maven-repository test` passou com 107 testes em 28 suítes, sem falhas, erros ou testes ignorados. Depois dela foram acrescentados três casos de regressão, que aguardam reexecução; o terminal atual não reconhece `mvn`. A compilação Desktop também havia passado antes das alterações. `mvn clean test` não foi executado porque a API pode estar usando os artefatos em `target`; a limpeza só deve ocorrer em janela segura.
