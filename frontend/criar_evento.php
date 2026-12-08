<?php
/**
 * criar_evento.php — Módulo de Eventos: Formulário de criação
 * ─────────────────────────────────────────────────────────────────────────────
 * FLUXO DIDÁTICO:
 *   1. Apenas administradores podem acessar esta página (exigir_login() + check).
 *   2. O formulário coleta: título, descrição, data/hora início e fim, capacidade.
 *   3. Ao submeter via POST, este PHP:
 *      a. Captura os campos de $_POST.
 *      b. Formata as datas para o padrão ISO 8601 (ex: "2026-10-01T08:00:00"),
 *         que é o que LocalDateTime.parse() espera no Java.
 *      c. Monta o array $dados e chama chamar_api('POST', '/eventos', $dados).
 *      d. A função cURL serializa para JSON e envia ao Javalin.
 *   4. Em caso de sucesso (HTTP 201), redireciona para a lista de eventos.
 *
 * Endpoint utilizado:
 *   POST /eventos
 *   Corpo: { "titulo", "descricao", "inicio", "fim", "capacidade" }
 * ─────────────────────────────────────────────────────────────────────────────
 */
require_once __DIR__ . '/api_service.php';
exigir_login(); // Redireciona para login.php se não estiver logado

// REGRA DE NEGÓCIO: Qualquer usuário logado pode criar/organizar um evento.
// Ao ser criado, o usuário logado torna-se automaticamente o organizador criador.
$erro    = '';
$sucesso = '';


// ── Processa o formulário quando enviado via POST ─────────────────────────────
if ($_SERVER['REQUEST_METHOD'] === 'POST') {

    // 1. Captura os campos do formulário
    $titulo     = trim($_POST['titulo']     ?? '');
    $descricao  = trim($_POST['descricao']  ?? '');
    $dataInicio = trim($_POST['dataInicio'] ?? ''); // Ex: "2026-10-01"
    $horaInicio = trim($_POST['horaInicio'] ?? ''); // Ex: "08:00"
    $dataFim    = trim($_POST['dataFim']    ?? '');
    $horaFim    = trim($_POST['horaFim']    ?? '');
    $capacidade = (int)($_POST['capacidade'] ?? 0);
    $certificado = isset($_POST['certificado']);
    $frequenciaMinima = (int)($_POST['frequenciaMinima'] ?? 75);
    $criterioFrequenciaCertificado = $_POST['criterioFrequenciaCertificado'] ?? '';
    $frequenciaMinimaMinutos = $criterioFrequenciaCertificado === 'HORAS'
        ? (int)round((float)($_POST['frequenciaMinimaHoras'] ?? 0) * 60) : 0;
    $modoCargaHorariaCertificado = $_POST['modoCargaHorariaCertificado'] ?? 'DINAMICA';
    $cargaHorariaFixaMinutos = (int)round((float)($_POST['cargaHorariaFixaHoras'] ?? 0) * 60);
    $inscricoesAbertas = ($_POST['inscricoesAbertas'] ?? '0') === '1';
    $modalidade = $_POST['modalidade'] ?? 'PRESENCIAL';
    $status = $_POST['status'] ?? 'PUBLICADO';
    $fusoHorario = trim($_POST['fusoHorario'] ?? 'America/Sao_Paulo');
    $prazoCancelamento = trim($_POST['prazoCancelamento'] ?? '');
    $modoInscricao = $_POST['modoInscricao'] ?? 'ESCOLHA_ATIVIDADES';
    $controlaVagasEvento = ($_POST['controlaVagasEvento'] ?? '1') === '1';

    // 2. Validação básica antes de chamar a API
    if (empty($titulo) || empty($dataInicio) || empty($dataFim)) {
        $erro = 'Título, data de início e data de fim são obrigatórios.';

    } elseif ($certificado && !in_array($criterioFrequenciaCertificado, ['PERCENTUAL', 'HORAS'], true)) {
        $erro = 'Selecione se a elegibilidade será por porcentagem ou por horas mínimas.';

    } elseif ($certificado && $criterioFrequenciaCertificado === 'HORAS' && $frequenciaMinimaMinutos <= 0) {
        $erro = 'Informe a quantidade mínima de horas presentes.';

    } elseif ($capacidade <= 0) {
        $erro = 'A capacidade deve ser um número maior que zero.';

    } else {
        // 3. Formata as datas para ISO 8601 (LocalDateTime do Java)
        //    O Java espera: "2026-10-01T08:00:00"
        $inicioISO = $dataInicio . 'T' . ($horaInicio ?: '00:00') . ':00';
        $fimISO    = $dataFim    . 'T' . ($horaFim    ?: '23:59') . ':00';

        // 4. Monta o array de dados — inclui o usuário executor logado para registrar o vínculo de criador
        $dados = [
            'titulo'             => $titulo,
            'descricao'          => $descricao,
            'inicio'             => $inicioISO,   // "2026-10-01T08:00:00"
            'fim'                => $fimISO,      // "2026-10-03T18:00:00"
            'capacidade'         => $capacidade,
            'certificado'        => $certificado,
            'frequenciaMinima'   => $frequenciaMinima,
            'criterioFrequenciaCertificado' => $certificado && $criterioFrequenciaCertificado !== '' ? $criterioFrequenciaCertificado : 'PERCENTUAL',
            'frequenciaMinimaMinutos' => $frequenciaMinimaMinutos,
            'modoCargaHorariaCertificado' => $modoCargaHorariaCertificado,
            'cargaHorariaFixaMinutos' => $cargaHorariaFixaMinutos,
            'inscricoesAbertas'  => $inscricoesAbertas,
            'usuarioExecutorId'  => id_usuario_logado(), // ID do organizador/criador
            'modalidade'         => $modalidade,
            'status'             => $status,
            'fusoHorario'        => $fusoHorario,
            'prazoCancelamento'  => $prazoCancelamento !== '' ? $prazoCancelamento : null,
            'modoInscricao'      => $modoInscricao,
            'controlaVagasEvento' => $controlaVagasEvento,
        ];

        // 5. Dispara a requisição: POST /eventos passando headers autenticados
        $resultado = chamar_api('POST', '/eventos', $dados, headers_autenticados());

        if ($resultado['erro']) {
            $erro = $resultado['msg_erro'] ?: 'Erro ao criar evento. Verifique os dados.';
        } else {
            // Sucesso! Redireciona para a lista de eventos
            header('Location: eventos.php?criado=1');
            exit;
        }
    }
}

// ── Monta o HTML da página ────────────────────────────────────────────────────
ob_start();
?>

<div class="secao-cabecalho">
    <div>
        <h1 class="secao-titulo">➕ Criar Novo Evento</h1>
        <p class="secao-subtitulo">Preencha os dados do evento abaixo</p>
    </div>
    <a href="eventos.php" class="btn btn-secundario">← Voltar</a>
</div>

<div class="card" style="max-width: 680px;">

    <!-- Mensagem de erro -->
    <?php if ($erro): ?>
        <div class="alerta alerta-erro">⚠️ <?= htmlspecialchars($erro) ?></div>
    <?php endif; ?>

    <!-- ── FORMULÁRIO DE CRIAÇÃO DE EVENTO ───────────────────────────────── -->
    <!--
        Os campos abaixo correspondem ao que a API Java espera em
        EventoController.CriarEventoRequest:
        { titulo, descricao, inicio (ISO 8601), fim (ISO 8601), capacidade }
    -->
    <form method="POST" action="criar_evento.php" id="form-criar-evento">

        <div class="form-grupo">
            <label for="titulo">Título do Evento *</label>
            <input
                type="text"
                id="titulo"
                name="titulo"
                placeholder="Ex: Symposium de POO 2026"
                value="<?= htmlspecialchars($_POST['titulo'] ?? '') ?>"
                required
            >
        </div>

        <div class="form-linha">
            <div class="form-grupo">
                <label for="modalidade">Modalidade</label>
                <select id="modalidade" name="modalidade">
                    <?php foreach (['PRESENCIAL', 'ONLINE', 'HIBRIDO'] as $opcao): ?>
                        <option value="<?= $opcao ?>" <?= ($_POST['modalidade'] ?? 'PRESENCIAL') === $opcao ? 'selected' : '' ?>><?= $opcao ?></option>
                    <?php endforeach; ?>
                </select>
            </div>
            <div class="form-grupo">
                <label for="status">Publicação</label>
                <select id="status" name="status">
                    <?php foreach (['PUBLICADO' => 'Publicado', 'RASCUNHO' => 'Rascunho'] as $valor => $rotulo): ?>
                        <option value="<?= $valor ?>" <?= ($_POST['status'] ?? 'PUBLICADO') === $valor ? 'selected' : '' ?>><?= $rotulo ?></option>
                    <?php endforeach; ?>
                </select>
            </div>
        </div>
        <div class="form-grupo">
            <label for="fusoHorario">Fuso horário</label>
            <input id="fusoHorario" name="fusoHorario" value="<?= htmlspecialchars($_POST['fusoHorario'] ?? 'America/Sao_Paulo') ?>" required>
        </div>
        <div class="form-grupo">
            <label for="prazoCancelamento">Prazo limite para cancelamento da inscrição</label>
            <input type="datetime-local" id="prazoCancelamento" name="prazoCancelamento" value="<?= htmlspecialchars($_POST['prazoCancelamento'] ?? '') ?>">
            <small class="text-muted">Se ficar vazio, o cancelamento é permitido até o início do evento.</small>
        </div>

        <div class="form-grupo">
            <label class="checkbox-linha"><input type="checkbox" name="certificado" value="1" <?= isset($_POST['certificado']) ? 'checked' : '' ?>> Emitir certificado para este evento</label>
            <div id="configuracaoCertificado" <?= isset($_POST['certificado']) ? '' : 'hidden' ?>>
            <label for="criterioFrequenciaCertificado">Critério de elegibilidade</label>
            <select id="criterioFrequenciaCertificado" name="criterioFrequenciaCertificado">
                <option value="" disabled <?= ($_POST['criterioFrequenciaCertificado'] ?? '') === '' ? 'selected' : '' ?>>Selecione o critério</option>
                <option value="PERCENTUAL" <?= ($_POST['criterioFrequenciaCertificado'] ?? '') === 'PERCENTUAL' ? 'selected' : '' ?>>Percentual da carga horária máxima do evento</option>
                <option value="HORAS" <?= ($_POST['criterioFrequenciaCertificado'] ?? '') === 'HORAS' ? 'selected' : '' ?>>Quantidade mínima de horas presentes</option>
            </select>
            <div class="form-grupo" id="campoPercentualElegibilidade" <?= ($_POST['criterioFrequenciaCertificado'] ?? '') === 'PERCENTUAL' ? '' : 'hidden' ?>>
                <label for="frequenciaMinima">Porcentagem mínima de frequência</label>
                <select id="frequenciaMinima" name="frequenciaMinima">
                    <?php foreach ([50, 75, 100] as $percentual): ?>
                        <option value="<?= $percentual ?>" <?= (int)($_POST['frequenciaMinima'] ?? 75) === $percentual ? 'selected' : '' ?>><?= $percentual ?>%</option>
                    <?php endforeach; ?>
                </select>
            </div>
            <div class="form-grupo" id="campoHorasElegibilidade" <?= ($_POST['criterioFrequenciaCertificado'] ?? '') === 'HORAS' ? '' : 'hidden' ?>>
                <label for="frequenciaMinimaHoras">Horas mínimas presentes</label>
                <input type="number" id="frequenciaMinimaHoras" name="frequenciaMinimaHoras" min="0.25" step="0.25" value="<?= htmlspecialchars($_POST['frequenciaMinimaHoras'] ?? '') ?>">
            </div>
            <label for="modoCargaHorariaCertificado">Carga horária impressa no certificado</label>
            <select id="modoCargaHorariaCertificado" name="modoCargaHorariaCertificado">
                <option value="DINAMICA" <?= ($_POST['modoCargaHorariaCertificado'] ?? 'DINAMICA') === 'DINAMICA' ? 'selected' : '' ?>>Dinâmica: horas validadas do participante</option>
                <option value="FIXA" <?= ($_POST['modoCargaHorariaCertificado'] ?? '') === 'FIXA' ? 'selected' : '' ?>>Fixa: valor definido pelo organizador</option>
            </select>
            <div class="form-grupo" id="campoCargaFixa">
                <label for="cargaHorariaFixaHoras">Carga horária fixa (horas)</label>
                <input type="number" id="cargaHorariaFixaHoras" name="cargaHorariaFixaHoras" min="0.25" step="0.25" value="<?= htmlspecialchars($_POST['cargaHorariaFixaHoras'] ?? '') ?>">
            </div>
            </div>
        </div>

        <script>
        (() => {
            const criterio = document.getElementById('criterioFrequenciaCertificado');
            const percentual = document.getElementById('campoPercentualElegibilidade');
            const horas = document.getElementById('campoHorasElegibilidade');
            const modo = document.getElementById('modoCargaHorariaCertificado');
            const fixa = document.getElementById('campoCargaFixa');
            const configuracao = document.getElementById('configuracaoCertificado');
            const certificado = document.querySelector('input[name="certificado"]');
            function atualizar() {
                const usaPercentual = criterio.value === 'PERCENTUAL';
                const usaHoras = criterio.value === 'HORAS';
                configuracao.hidden = !certificado.checked;
                criterio.required = certificado.checked;
                percentual.hidden = !usaPercentual;
                horas.hidden = !usaHoras;
                horas.querySelector('input').required = usaHoras && certificado.checked;
                fixa.hidden = modo.value !== 'FIXA' || !certificado.checked;
            }
            criterio.addEventListener('change', atualizar);
            modo.addEventListener('change', atualizar);
            certificado.addEventListener('change', atualizar);
            atualizar();
        })();
        </script>

        <div class="form-grupo">
            <input type="hidden" name="inscricoesAbertas" value="0">
            <label class="checkbox-linha"><input type="checkbox" name="inscricoesAbertas" value="1" <?= array_key_exists('inscricoesAbertas', $_POST) ? (($_POST['inscricoesAbertas'] ?? '0') === '1' ? 'checked' : '') : 'checked' ?>> Abrir inscrições para participantes</label>
        </div>
        <div class="form-linha">
            <div class="form-grupo">
                <label for="modoInscricao">Como o participante se inscreve</label>
                <select id="modoInscricao" name="modoInscricao">
                    <option value="ESCOLHA_ATIVIDADES" <?= ($_POST['modoInscricao'] ?? 'ESCOLHA_ATIVIDADES') === 'ESCOLHA_ATIVIDADES' ? 'selected' : '' ?>>No evento e depois escolhe atividades</option>
                    <option value="APENAS_EVENTO" <?= ($_POST['modoInscricao'] ?? '') === 'APENAS_EVENTO' ? 'selected' : '' ?>>Somente no evento; presença nas atividades é validada no local</option>
                </select>
            </div>
        </div>
        <div class="form-grupo">
            <input type="hidden" name="controlaVagasEvento" value="0">
            <label class="checkbox-linha"><input type="checkbox" name="controlaVagasEvento" value="1" <?= array_key_exists('controlaVagasEvento', $_POST) ? (($_POST['controlaVagasEvento'] ?? '0') === '1' ? 'checked' : '') : 'checked' ?>> Limitar inscrições pela capacidade do evento</label>
        </div>

        <div class="form-grupo">
            <label for="descricao">Descrição</label>
            <textarea
                id="descricao"
                name="descricao"
                placeholder="Descreva o evento brevemente..."
            ><?= htmlspecialchars($_POST['descricao'] ?? '') ?></textarea>
        </div>

        <!-- Data e hora de início lado a lado -->
        <div class="form-linha">
            <div class="form-grupo">
                <label for="dataInicio">Data de Início *</label>
                <input
                    type="date"
                    id="dataInicio"
                    name="dataInicio"
                    value="<?= htmlspecialchars($_POST['dataInicio'] ?? '') ?>"
                    required
                >
            </div>
            <div class="form-grupo">
                <label for="horaInicio">Hora de Início</label>
                <input
                    type="time"
                    id="horaInicio"
                    name="horaInicio"
                    value="<?= htmlspecialchars($_POST['horaInicio'] ?? '08:00') ?>"
                >
            </div>
        </div>

        <!-- Data e hora de fim lado a lado -->
        <div class="form-linha">
            <div class="form-grupo">
                <label for="dataFim">Data de Fim *</label>
                <input
                    type="date"
                    id="dataFim"
                    name="dataFim"
                    value="<?= htmlspecialchars($_POST['dataFim'] ?? '') ?>"
                    required
                >
            </div>
            <div class="form-grupo">
                <label for="horaFim">Hora de Fim</label>
                <input
                    type="time"
                    id="horaFim"
                    name="horaFim"
                    value="<?= htmlspecialchars($_POST['horaFim'] ?? '18:00') ?>"
                >
            </div>
        </div>

        <div class="form-grupo">
            <label for="capacidade">Capacidade (nº de participantes) *</label>
            <input
                type="number"
                id="capacidade"
                name="capacidade"
                min="1"
                placeholder="Ex: 100"
                value="<?= htmlspecialchars($_POST['capacidade'] ?? '') ?>"
                required
            >
        </div>

        <div class="d-flex gap-sm">
            <button type="submit" class="btn btn-primario" id="btn-salvar-evento">
                ✅ Salvar Evento
            </button>
            <a href="eventos.php" class="btn btn-secundario">Cancelar</a>
        </div>

    </form>
</div>

<?php
$conteudo    = ob_get_clean();
$titulo      = 'Criar Evento';
$paginaAtiva = 'criar_evento';
include __DIR__ . '/layout.php';
