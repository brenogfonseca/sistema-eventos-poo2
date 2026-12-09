# API REST

Base local: `http://localhost:8080`. Os corpos e respostas usam JSON, salvo as rotas de CSV e PDF.

## Sessão

`POST /usuarios` aceita `{ "nome": "Ana Silva", "email": "ana@example.org", "senha": "SenhaForte@1" }`. O perfil recebido do cliente não concede privilégios: a API cria a conta como `USUARIO`.

`POST /auth/login` aceita `{ "email": "ana@example.org", "senha": "SenhaForte@1" }` e responde com `id`, `nome`, `email`, `perfil`, `token` e `expiraEm`.

Rotas privadas exigem o cabeçalho bearer abaixo. O servidor obtém a identidade da sessão assinada; um ID enviado pelo cliente não é aceito como prova de identidade.

```http
Authorization: Bearer <token>
```

## Eventos e atividades

| Método e rota | Uso |
|---|---|
| `GET /eventos` | Lista eventos publicados; organizadores autenticados também veem seus rascunhos. |
| `GET /eventos/{id}` | Consulta um evento. Rascunho é restrito aos responsáveis. |
| `POST /eventos` | Cria evento e associa a conta autenticada como organizadora principal. |
| `PUT /eventos/{id}` | Atualiza evento; apenas criador principal ou administrador. |
| `DELETE /eventos/{id}` | Exclusão lógica; apenas criador principal ou administrador. |
| `GET /eventos/{id}/organizadores` | Lista equipe; acesso à equipe do evento. |
| `POST /eventos/{id}/organizadores` | Adiciona co-organizador: `{ "email": "coorganizador@example.org" }`; criador principal ou administrador. |
| `DELETE /eventos/{id}/organizadores/{idUsuario}` | Remove co-organizador; o criador principal não pode ser removido. |
| `GET /atividades/evento/{idEvento}` | Consulta programação publicada ou, com sessão de organizador, programação em rascunho. |
| `GET /atividades/{id}` | Consulta uma atividade; a API só expõe atividades de eventos visíveis para a conta. |
| `GET /programacao?eventoId=1&data=2027-04-10&horaInicio=09:00&trilha=Dev&tipo=Oficina&categoria=Acadêmica&local=Lab` | Consulta pública da programação com filtros combináveis. |
| `POST /atividades` | Cria atividade. |
| `PUT /atividades/{id}` | Atualiza atividade. |
| `DELETE /atividades/{id}` | Exclui atividade quando as regras permitem. |
| `GET /locais` | Lista locais para contas autenticadas. Escrita é restrita ao administrador. |
| `GET /locais/{id}` | Consulta um local pelo identificador. |
| `POST /locais` | Cria local; exige administrador. Exemplo: `{ "nome": "Auditório 1" }`. |
| `PUT /locais/{id}` | Altera local; exige administrador. |
| `DELETE /locais/{id}` | Remove local conforme as referências existentes; exige administrador. |
| `POST /atividades/{id}/pessoas` | Vincula palestrante, apresentador ou responsável à atividade. |
| `PUT /atividades/{id}/pessoas/{idPessoa}` | Atualiza dados compartilhados da pessoa e seu papel nesta atividade; apenas administrador/organizador. |
| `DELETE /atividades/{id}/pessoas/{idPessoa}` | Remove a pessoa desta atividade, preservando vínculos dela com outras atividades. |

Exemplo de evento:

```json
{
  "titulo": "Jornada de Tecnologia",
  "descricao": "Programação do curso",
  "inicio": "2027-04-10T08:00:00",
  "fim": "2027-04-10T18:00:00",
  "capacidade": 200,
  "certificado": true,
  "frequenciaMinima": 75,
  "criterioFrequenciaCertificado": "PERCENTUAL",
  "frequenciaMinimaMinutos": 0,
  "modoCargaHorariaCertificado": "DINAMICA",
  "cargaHorariaFixaMinutos": 0,
  "inscricoesAbertas": true,
  "modalidade": "PRESENCIAL",
  "status": "PUBLICADO",
  "fusoHorario": "America/Sao_Paulo",
  "prazoCancelamento": "2027-04-09T23:59:00",
  "modoInscricao": "ESCOLHA_ATIVIDADES",
  "controlaVagasEvento": true
}
```

Exemplo de atividade:

```json
{
  "nome": "Introdução a APIs",
  "descricao": "Oficina prática",
  "eventoId": 1,
  "data": "2027-04-10",
  "horaInicio": "09:00:00",
  "horaFim": "10:30:00",
  "tipo": "Oficina",
  "categoria": "Acadêmica",
  "tipoFrequencia": "CHECKIN",
  "metodoIdentificacaoCheckin": "QR",
  "controlaVagas": true,
  "vagas": 30,
  "local": { "id": 1, "nome": "Laboratório 1" },
  "trilha": { "nome": "Desenvolvimento" }
}
```

`tipoFrequencia` aceita `CHECKIN`, `ENTRADA_SAIDA` ou `MANUAL`. A hora final pode ser no dia seguinte se a atividade atravessar a meia-noite; o período completo deve permanecer dentro do evento.
`metodoIdentificacaoCheckin` aceita `QR` ou `NOME_CPF`. A API não bloqueia atividades no mesmo local com horário sobreposto: responde com `avisos` no POST/PUT para que o organizador avalie o conflito. O campo `vagas` é o saldo de vagas ainda disponíveis; zero com `controlaVagas=true` significa lotação.
`modoInscricao` aceita `ESCOLHA_ATIVIDADES` ou `APENAS_EVENTO`. No primeiro caso, a pessoa escolhe as atividades depois de inscrever-se no evento; no segundo, a atividade da presença é associada durante o check-in. `controlaVagasEvento` ativa/desativa o limite global do evento; cada atividade pode ter seu próprio limite.

## Inscrição, frequência e certificado

| Método e rota | Uso |
|---|---|
| `GET /inscricoes/{id}` | Consulta uma inscrição; o participante consulta a própria, e a equipe autorizada pode consultar inscrições da atividade. |
| `GET /inscricoes/atividade/{idAtividade}` | Lista inscrições de uma atividade; acesso restrito à equipe organizadora daquela atividade. |
| `GET /inscricoes/usuario/{idUsuario}` | Lista inscrições do próprio usuário ou de qualquer usuário quando a sessão é de administrador. |
| `POST /inscricoes/evento` | Inscreve a conta autenticada: `{ "idEvento": 1 }`. |
| `GET /inscricoes/eventos/usuario/{idUsuario}` | Lista inscrições da própria conta. |
| `PUT /inscricoes/evento/{id}/atividades` | Substitui escolhas: `{ "idsAtividades": [1, 2] }`. A API valida inscrição ativa, horário, capacidade e evento. |
| `GET /inscricoes/evento/{id}/atividades` | Lista escolhas feitas. |
| `DELETE /inscricoes/evento/{id}` | Cancela a inscrição e libera vagas quando o prazo ainda permite. |
| `GET /inscricoes/evento/{id}/checkin-qr` | Emite QR assinado da inscrição, não dos dados pessoais. |
| `POST /frequencias/checkin-qr` | Exemplo: `{ "token": "...", "idAtividade": 1, "acao": "CHECKIN" }`. |
| `GET /atividades/{idAtividade}/checkin-qr?webBase=http%3A%2F%2F192.168.1.20%3A3000` | Organizador gera QR temporário da atividade para ser exibido no local; resposta inclui `imagemBase64` e `expiraEm`. A URL deve ser alcançável pelo celular participante. |
| `POST /frequencias/checkin-atividade` | Participante autenticado envia `{ "token": "...", "acao": "CHECKIN" }` pela tela aberta ao ler o QR temporário. |
| `GET /frequencias/atividades-validaveis` | Lista atividades do organizador/administrador e atividades explicitamente atribuídas ao colaborador autenticado. |
| `GET /atividades/{id}/participantes-checkin?q=...` | Busca inscritos ativos daquela atividade por nome ou CPF, conforme o método configurado; CPF é mascarado na resposta. |
| `POST /frequencias/checkin-participante` | Registra check-in por identificação nominal: `{ "idInscricaoEvento": 1, "idAtividade": 1, "acao": "CHECKIN" }`. |
| `POST /frequencias/manual` | Somente administrador/organizador pode corrigir presença ou falta; cada correção é registrada com origem `CORRECAO_ORGANIZADOR`, responsável e instante. |
| `GET /frequencias/{id}` | Consulta um registro de frequência conforme a autorização do evento. |
| `GET /inscricoes/{idInscricao}/frequencias` | Lista o histórico de marcações de uma inscrição, conforme autorização do evento. |
| `GET /frequencias/atividade/{id}/participantes` | Lista presença atual dos inscritos ativos para correção pelo organizador. |
| `POST /atividades/{id}/colaboradores` | Organizador vincula uma conta existente por e-mail para registrar presença nesta atividade. |
| `GET /atividades/{id}/colaboradores` | Lista colaboradores vinculados; acesso restrito a administrador/organizador. |
| `DELETE /atividades/{id}/colaboradores/{idUsuario}` | Remove o vínculo do colaborador com a atividade. |
| `GET /inscricoes/evento/{id}/frequencia-certificado` | Consulta presença acumulada, carga horária máxima do evento, critério de elegibilidade, carga horária do certificado e elegibilidade da própria conta. |
| `GET /inscricoes/evento/{id}/certificado.pdf` | Emite PDF pessoal após o fim do evento, se o mínimo foi atingido. |
| `GET /eventos/{idEvento}/pessoas-programacao/{idPessoa}/certificado.pdf?papel=PALESTRANTE` | Emite certificado de palestrante/apresentador após o evento; exige organizador autenticado. |
| `POST /inscricoes/evento/{id}/certificado/enviar-email` | Emite/envia certificado elegível para o e-mail da própria conta; resposta informa se foi enviado ou colocado na outbox local. |
| `POST /eventos/{idEvento}/pessoas-programacao/{idPessoa}/certificado/enviar-email?papel=PALESTRANTE` | Envia certificado da pessoa vinculada; exige organizador e e-mail cadastrado para a pessoa. |
| `GET /certificados/verificar/{codigo}` | Verificação pública; retorna titular, evento, tipo, carga horária e data de emissão ou `404`. |

A ação de registro depende da política: `CHECKIN`; `ENTRADA` e `SAIDA`; ou `PRESENTE`. Administradores e organizadores podem corrigir presença ou ausência; colaboradores vinculados podem somente registrar presença, sem alterar o status posteriormente. O método QR ou busca por nome/CPF é configurado por atividade. No QR temporário da atividade, o participante entra na conta e confirma o nome e o e-mail cadastrados; o site confere esses dados com a sessão autenticada, e a API valida o token assinado e registra somente para a atividade indicada.

O evento configura `criterioFrequenciaCertificado` como `PERCENTUAL` (com `frequenciaMinima` em 50, 75 ou 100) ou `HORAS` (com `frequenciaMinimaMinutos`). A carga impressa no certificado pode ser `DINAMICA` (minutos validados do participante) ou `FIXA` (valor de `cargaHorariaFixaMinutos`). O cálculo divide a programação pelos limites de início/fim: cada trecho simultâneo conta uma vez no total do evento, e trechos de horários diferentes se somam. A carga individual considera os trechos das atividades escolhidas em que a frequência foi validada.

## Avaliações e relatórios

Questionários usam `POST /questionarios`, `GET /questionarios/atividade/{idAtividade}`, `PUT /questionarios/{id}` e `DELETE /questionarios/{id}`. Questões usam `POST /questoes`, `PUT /questoes/{id}`, `DELETE /questoes/{id}` e `GET /questoes/questionario/{idQuestionario}`. Tipos: `TEXTUAL`, `ESCOLHA_UNICA` e `ESCALA_NUMERICA`.

Respostas usam `POST /respostas` com `{ "idQuestao": 1, "valor": "Resposta" }`. A conta é derivada do token, nunca de um ID enviado no corpo.

- `PUT /respostas/{id}` atualiza resposta somente quando o questionário permite edição.
- `DELETE /respostas/{id}` remove uma resposta conforme regras de propriedade/autorização.
- `GET /respostas/questao/{idQuestao}/minha` consulta a resposta da conta autenticada.
- `GET /questionarios/{id}/resultados` retorna consolidação por questão; autor de comentário só aparece em avaliação identificada.

- `GET /questionarios/{id}/resultados.csv`
- `GET /relatorios/eventos/{id}/inscricoes.csv`
- `GET /relatorios/eventos/{id}/frequencias.csv`
- `GET /relatorios/eventos/{id}/inscricoes` — JSON com totais e detalhe de inscrições por evento/atividade.
- `GET /relatorios/eventos/{id}/frequencias` — JSON com marcações e situação de presença calculada.

Relatórios de evento exigem administrador ou organizador vinculado. Os resultados de avaliação também são restritos ao organizador; questionários anônimos não exportam a identificação do participante.

## Usuários e perfil

| Método e rota | Uso |
|---|---|
| `GET /usuarios/{id}` | Própria conta ou administrador. |
| `PUT /usuarios/{id}/dados` | Altera nome/e-mail/CPF da própria conta ou de terceiro pelo administrador. Exemplo: `{ "novoNome": "Ana Silva", "novoEmail": "ana@example.org", "novoCpf": "52998224725" }`. |
| `PATCH /usuarios/{id}/senha` | Altera a própria senha ou ação administrativa conforme a regra do service. Exemplo: `{ "novaSenha": "NovaSenhaForte@1" }`. |
| `GET /usuarios` | Administrador; lista contas sem hash da senha. |
| `PATCH /usuarios/{id}/perfil` | Administrador. Exemplo: `{ "novoPerfil": "USUARIO" }`. |
| `DELETE /usuarios/{id}` | Administrador. |

## Respostas HTTP

- `200`: consulta ou alteração concluída.
- `201`: recurso ou inscrição criado.
- `204`: exclusão/cancelamento concluído sem corpo.
- `400`: JSON, parâmetro ou regra de entrada inválida.
- `403`: sessão válida sem autorização para o recurso.
- `404`: identificador inexistente ou recurso não visível.
- `409`: duplicidade/conflito de negócio quando o endpoint explicita esse status.
- `503`: serviço indisponível por configuração ou estado requerido ausente.
