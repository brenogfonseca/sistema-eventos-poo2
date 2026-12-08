<?php
/**
 * editar_evento.php — Módulo de Eventos: Formulário de edição/atualização
 * ─────────────────────────────────────────────────────────────────────────────
 * FLUXO DIDÁTICO E SEGURANÇA:
 *   1. Exige usuário autenticado (exigir_login()).
 *   2. Carrega os dados do evento da API: GET /eventos/{id}.
 *   3. Lógica de barreira visual / permissão:
 *      Apenas o Administrador ou o próprio Organizador/Criador do evento podem acessar.
 *   4. Ao submeter via POST, este PHP envia:
 *      PUT /eventos/{id} com headers_autenticados() e usuarioExecutorId.
 *   5. Se a API recusar (HTTP 403 / 400), a mensagem é exibida em alerta.
 *   6. Em caso de sucesso, redireciona para a listagem com mensagem de sucesso.
 * ─────────────────────────────────────────────────────────────────────────────
 */
require_once __DIR__ . '/api_service.php';
exigir_login();

$idEvento = (int)($_GET['id'] ?? $_POST['id_evento'] ?? 0);
if ($idEvento <= 0) {
    header('Location: eventos.php');
    exit;
}

$idUsuarioLogado = id_usuario_logado();
$ehAdmin = eh_administrador();

$erro    = '';
$sucesso = '';

// 1. Busca os dados atuais do evento na API Java
$respEvento = chamar_api('GET', "/eventos/{$idEvento}", null, headers_autenticados());
if ($respEvento['erro']) {
    $erro = 'Evento não encontrado: ' . $respEvento['msg_erro'];
    $eventoAtual = null;
} else {
    $eventoAtual = $respEvento['corpo'];
}

// 2. Validação de segurança no front-end: checa se é Admin ou se o ID logado está entre os organizadores
if ($eventoAtual) {
    $organizadores = $eventoAtual['organizadoresIds'] ?? [];
    $ehOrganizador = in_array($idUsuarioLogado, $organizadores);

    // Se não for admin e nem organizador do evento, bloqueia o acesso à tela de edição
    if (!$ehAdmin && !$ehOrganizador) {
        header('Location: eventos.php?negado=1');
        exit;
    }
}

$organizadoresEvento = [];
$souCriadorPrincipal = false;
if ($eventoAtual && ($ehAdmin || $ehOrganizador)) {
    $respEquipe = chamar_api('GET', "/eventos/{$idEvento}/organizadores", null, headers_autenticados());
    if (!$respEquipe['erro']) {
        $organizadoresEvento = $respEquipe['corpo'] ?? [];
        foreach ($organizadoresEvento as $membro) {
            if ((int)($membro['idUsuario'] ?? 0) === $idUsuarioLogado && !empty($membro['criadorPrincipal'])) {
                $souCriadorPrincipal = true;
            }
        }
    }
}
$podeGerenciarEquipe = $ehAdmin || $souCriadorPrincipal;
$sucessoEquipe = '';
if (isset($_GET['equipe'])) {
    $sucessoEquipe = $_GET['equipe'] === 'adicionada'
        ? 'Co-organizador adicionado.' : 'Co-organizador removido.';
}

if ($_SERVER['REQUEST_METHOD'] === 'POST' && $eventoAtual
    && in_array($_POST['acao'] ?? '', ['adicionar_coorganizador', 'remover_coorganizador'], true)) {
    if (!$podeGerenciarEquipe) {
        $erro = 'Somente o criador principal ou um administrador pode alterar a equipe.';
    } elseif (($_POST['acao'] ?? '') === 'adicionar_coorganizador') {
        $resultadoEquipe = chamar_api('POST', "/eventos/{$idEvento}/organizadores",
            ['email' => trim($_POST['email_coorganizador'] ?? '')], headers_autenticados());
        if ($resultadoEquipe['erro']) $erro = $resultadoEquipe['msg_erro'] ?: 'Não foi possível adicionar o co-organizador.';
        else { header('Location: editar_evento.php?id=' . $idEvento . '&equipe=adicionada'); exit; }
    } else {
        $idRemover = (int)($_POST['id_organizador'] ?? 0);
        $resultadoEquipe = chamar_api('DELETE', "/eventos/{$idEvento}/organizadores/{$idRemover}", null, headers_autenticados());
        if ($resultadoEquipe['erro']) $erro = $resultadoEquipe['msg_erro'] ?: 'Não foi possível remover o co-organizador.';
        else { header('Location: editar_evento.php?id=' . $idEvento . '&equipe=removida'); exit; }
    }
}

// 3. Processamento do formulário de atualização (PUT)
if ($_SERVER['REQUEST_METHOD'] === 'POST' && $eventoAtual
    && !in_array($_POST['acao'] ?? '', ['adicionar_coorganizador', 'remover_coorganizador'], true)) {
    $titulo     = trim($_POST['titulo']     ?? '');
    $descricao  = trim($_POST['descricao']  ?? '');
    $dataInicio = trim($_POST['dataInicio'] ?? '');
    $horaInicio = trim($_POST['horaInicio'] ?? '');
    $dataFim    = trim($_POST['dataFim']    ?? '');
    $horaFim    = trim($_POST['horaFim']    ?? '');
    $capacidade = (int)($_POST['capacidade'] ?? 0);
    $certificado = isset($_POST['certificado']);
    $frequenciaMinima = (int)($_POST['frequenciaMinima'] ?? $eventoAtual['frequenciaMinima'] ?? 75);
    $criterioFrequenciaCertificado = $_POST['criterioFrequenciaCertificado'] ?? ($eventoAtual['criterioFrequenciaCertificado'] ?? '');
    $frequenciaMinimaMinutos = $criterioFrequenciaCertificado === 'HORAS'
        ? (int)round((float)($_POST['frequenciaMinimaHoras'] ?? (($eventoAtual['frequenciaMinimaMinutos'] ?? 0) / 60)) * 60) : 0;
    $modoCargaHorariaCertificado = $_POST['modoCargaHorariaCertificado'] ?? ($eventoAtual['modoCargaHorariaCertificado'] ?? 'DINAMICA');
    $cargaHorariaFixaMinutos = (int)round((float)($_POST['cargaHorariaFixaHoras'] ?? (($eventoAtual['cargaHorariaFixaMinutos'] ?? 0) / 60)) * 60);
    $inscricoesAbertas = ($_POST['inscricoesAbertas'] ?? '0') === '1';
    $modalidade = $_POST['modalidade'] ?? ($eventoAtual['modalidade'] ?? 'PRESENCIAL');
    $status = $_POST['status'] ?? ($eventoAtual['status'] ?? 'PUBLICADO');
    $fusoHorario = trim($_POST['fusoHorario'] ?? ($eventoAtual['fusoHorario'] ?? 'America/Sao_Paulo'));
    $prazoCancelamento = trim($_POST['prazoCancelamento'] ?? '');
    $modoInscricao = $_POST['modoInscricao'] ?? ($eventoAtual['modoInscricao'] ?? 'ESCOLHA_ATIVIDADES');
    $controlaVagasEvento = ($_POST['controlaVagasEvento'] ?? (!empty($eventoAtual['controlaVagasEvento']) ? '1' : '0')) === '1';

    if (empty($titulo) || empty($dataInicio) || empty($dataFim)) {
        $erro = 'Título, data de início e data de fim são obrigatórios.';

    } elseif ($certificado && !in_array($criterioFrequenciaCertificado, ['PERCENTUAL', 'HORAS'], true)) {
        $erro = 'Selecione se a elegibilidade será por porcentagem ou por horas mínimas.';

    } elseif ($certificado && $criterioFrequenciaCertificado === 'HORAS' && $frequenciaMinimaMinutos <= 0) {
        $erro = 'Informe a quantidade mínima de horas presentes.';
    } elseif ($capacidade <= 0) {
        $erro = 'A capacidade deve ser um número maior que zero.';
    } else {
        // Converte para ISO 8601 (LocalDateTime)
        $inicioISO = $dataInicio . 'T' . ($horaInicio ?: '00:00') . ':00';
        $fimISO    = $dataFim    . 'T' . ($horaFim    ?: '23:59') . ':00';

        // Prepara os dados incluindo o usuarioExecutorId no corpo
        $dados = [
            'titulo'            => $titulo,
            'descricao'         => $descricao,
            'inicio'            => $inicioISO,
            'fim'               => $fimISO,
            'capacidade'        => $capacidade,
            'certificado'       => $certificado,
            'frequenciaMinima'  => $frequenciaMinima,
            'criterioFrequenciaCertificado' => $certificado && $criterioFrequenciaCertificado !== '' ? $criterioFrequenciaCertificado : 'PERCENTUAL',
            'frequenciaMinimaMinutos' => $frequenciaMinimaMinutos,
            'modoCargaHorariaCertificado' => $modoCargaHorariaCertificado,
            'cargaHorariaFixaMinutos' => $cargaHorariaFixaMinutos,
            'inscricoesAbertas' => $inscricoesAbertas,
            'modalidade'        => $modalidade,
            'status'            => $status,
            'fusoHorario'       => $fusoHorario,
            'prazoCancelamento' => $prazoCancelamento !== '' ? $prazoCancelamento : null,
            'modoInscricao'     => $modoInscricao,
            'controlaVagasEvento' => $controlaVagasEvento,
        ];

        // A identidade e a autorização vêm da sessão bearer validada pela API.
        $resultado = chamar_api('PUT', "/eventos/{$idEvento}", $dados, headers_autenticados());

        if ($resultado['erro']) {
            $erro = $resultado['msg_erro'] ?: 'Erro ao atualizar evento.';
        } else {
            header('Location: eventos.php?atualizado=1');
            exit;
        }
    }
}

// Prepara valores padrão para o formulário
$valTitulo = $_POST['titulo'] ?? $eventoAtual['titulo'] ?? '';
$valDescricao = $_POST['descricao'] ?? $eventoAtual['descricao'] ?? '';
$valCapacidade = $_POST['capacidade'] ?? $eventoAtual['capacidade'] ?? '';
$valModalidade = $_POST['modalidade'] ?? $eventoAtual['modalidade'] ?? 'PRESENCIAL';
$valStatus = $_POST['status'] ?? $eventoAtual['status'] ?? 'PUBLICADO';
$valFusoHorario = $_POST['fusoHorario'] ?? $eventoAtual['fusoHorario'] ?? 'America/Sao_Paulo';
$valPrazoCancelamento = $_POST['prazoCancelamento'] ?? (!empty($eventoAtual['prazoCancelamento']) ? date('Y-m-d\TH:i', strtotime($eventoAtual['prazoCancelamento'])) : '');
$valCertificado = $_SERVER['REQUEST_METHOD'] === 'POST'
    ? isset($_POST['certificado'])
    : !empty($eventoAtual['certificado']);
$valInscricoesAbertas = $_SERVER['REQUEST_METHOD'] === 'POST'
    ? (($_POST['inscricoesAbertas'] ?? '0') === '1')
    : !empty($eventoAtual['inscricoesAbertas']);
$valModoInscricao = $_POST['modoInscricao'] ?? ($eventoAtual['modoInscricao'] ?? 'ESCOLHA_ATIVIDADES');
$valControlaVagasEvento = $_SERVER['REQUEST_METHOD'] === 'POST'
    ? (($_POST['controlaVagasEvento'] ?? '0') === '1')
    : !empty($eventoAtual['controlaVagasEvento']);

$rawInicio = $eventoAtual['inicio'] ?? '';
$rawFim = $eventoAtual['fim'] ?? '';

$valDataInicio = $_POST['dataInicio'] ?? ($rawInicio ? date('Y-m-d', strtotime($rawInicio)) : '');
$valHoraInicio = $_POST['horaInicio'] ?? ($rawInicio ? date('H:i', strtotime($rawInicio)) : '08:00');
$valDataFim    = $_POST['dataFim']    ?? ($rawFim ? date('Y-m-d', strtotime($rawFim)) : '');
$valHoraFim    = $_POST['horaFim']    ?? ($rawFim ? date('H:i', strtotime($rawFim)) : '18:00');

ob_start();
?>

<div class="secao-cabecalho">
    <div>
        <h1 class="secao-titulo">✏️ Editar Evento</h1>
        <p class="secao-subtitulo">Atualize os dados do evento #<?= (int)$idEvento ?></p>
    </div>
    <a href="eventos.php" class="btn btn-secundario">← Voltar</a>
</div>

<div class="card" style="max-width: 680px;">

    <?php if ($erro): ?>
        <div class="alerta alerta-erro">⚠️ <?= htmlspecialchars($erro) ?></div>
    <?php endif; ?>

    <?php if ($eventoAtual): ?>
    <form method="POST" action="editar_evento.php?id=<?= (int)$idEvento ?>" id="form-editar-evento">
        <input type="hidden" name="id_evento" value="<?= (int)$idEvento ?>">

        <div class="form-grupo">
            <label for="titulo">Título do Evento *</label>
            <input
                type="text"
                id="titulo"
                name="titulo"
                value="<?= htmlspecialchars($valTitulo) ?>"
                required
            >
        </div>

        <div class="form-linha">
            <div class="form-grupo">
                <label for="modalidade">Modalidade</label>
                <select id="modalidade" name="modalidade">
                    <?php foreach (['PRESENCIAL', 'ONLINE', 'HIBRIDO'] as $opcao): ?>
                        <option value="<?= $opcao ?>" <?= $valModalidade === $opcao ? 'selected' : '' ?>><?= $opcao ?></option>
                    <?php endforeach; ?>
                </select>
            </div>
            <div class="form-grupo">
                <label for="status">Publicação</label>
                <select id="status" name="status">
                    <?php foreach (['PUBLICADO' => 'Publicado', 'RASCUNHO' => 'Rascunho', 'CANCELADO' => 'Cancelado', 'ENCERRADO' => 'Encerrado'] as $valor => $rotulo): ?>
                        <option value="<?= $valor ?>" <?= $valStatus === $valor ? 'selected' : '' ?>><?= $rotulo ?></option>
                    <?php endforeach; ?>
                </select>
            </div>
        </div>
        <div class="form-grupo">
            <label for="fusoHorario">Fuso horário</label>
            <input id="fusoHorario" name="fusoHorario" value="<?= htmlspecialchars($valFusoHorario) ?>" required>
        </div>
        <div class="form-grupo">
            <label for="prazoCancelamento">Prazo limite para cancelamento da inscrição</label>
            <input type="datetime-local" id="prazoCancelamento" name="prazoCancelamento" value="<?= htmlspecialchars($valPrazoCancelamento) ?>">
            <small class="text-muted">Se ficar vazio, o cancelamento é permitido até o início do evento.</small>
        </div>

        <div class="form-grupo">
            <label class="checkbox-linha"><input type="checkbox" name="certificado" value="1"
                <?= $valCertificado ? 'checked' : '' ?>> Emitir certificado para este evento</label>
            <div id="configuracaoCertificado" <?= $valCertificado ? '' : 'hidden' ?>>
            <label for="criterioFrequenciaCertificado">Critério de elegibilidade</label>
            <select id="criterioFrequenciaCertificado" name="criterioFrequenciaCertificado">
                <?php $criterioAtual = $_POST['criterioFrequenciaCertificado'] ?? ($eventoAtual['criterioFrequenciaCertificado'] ?? ''); ?>
                <option value="" disabled <?= $criterioAtual === '' ? 'selected' : '' ?>>Selecione o critério</option>
                <option value="PERCENTUAL" <?= $criterioAtual === 'PERCENTUAL' ? 'selected' : '' ?>>Percentual da carga horária máxima do evento</option>
                <option value="HORAS" <?= $criterioAtual === 'HORAS' ? 'selected' : '' ?>>Quantidade mínima de horas presentes</option>
            </select>
            <div class="form-grupo" id="campoPercentualElegibilidade" <?= $criterioAtual === 'PERCENTUAL' ? '' : 'hidden' ?>>
                <label for="frequenciaMinima">Porcentagem mínima de frequência</label>
                <select id="frequenciaMinima" name="frequenciaMinima">
                    <?php foreach ([50, 75, 100] as $percentual): ?>
                        <option value="<?= $percentual ?>" <?= (int)($_POST['frequenciaMinima'] ?? $eventoAtual['frequenciaMinima'] ?? 75) === $percentual ? 'selected' : '' ?>><?= $percentual ?>%</option>
                    <?php endforeach; ?>
                </select>
            </div>
            <div class="form-grupo" id="campoHorasElegibilidade" <?= $criterioAtual === 'HORAS' ? '' : 'hidden' ?>>
                <label for="frequenciaMinimaHoras">Horas mínimas presentes</label>
                <input type="number" id="frequenciaMinimaHoras" name="frequenciaMinimaHoras" min="0.25" step="0.25" value="<?= htmlspecialchars($_POST['frequenciaMinimaHoras'] ?? number_format(($eventoAtual['frequenciaMinimaMinutos'] ?? 0) / 60, 2, '.', '')) ?>">
            </div>
            <label for="modoCargaHorariaCertificado">Carga horária impressa no certificado</label>
            <select id="modoCargaHorariaCertificado" name="modoCargaHorariaCertificado">
                <?php $modoAtual = $_POST['modoCargaHorariaCertificado'] ?? ($eventoAtual['modoCargaHorariaCertificado'] ?? 'DINAMICA'); ?>
                <option value="DINAMICA" <?= $modoAtual === 'DINAMICA' ? 'selected' : '' ?>>Dinâmica: horas validadas do participante</option>
                <option value="FIXA" <?= $modoAtual === 'FIXA' ? 'selected' : '' ?>>Fixa: valor definido pelo organizador</option>
            </select>
            <div class="form-grupo" id="campoCargaFixa">
                <label for="cargaHorariaFixaHoras">Carga horária fixa (horas)</label>
                <input type="number" id="cargaHorariaFixaHoras" name="cargaHorariaFixaHoras" min="0.25" step="0.25" value="<?= htmlspecialchars($_POST['cargaHorariaFixaHoras'] ?? number_format(($eventoAtual['cargaHorariaFixaMinutos'] ?? 0) / 60, 2, '.', '')) ?>">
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
            <label class="checkbox-linha"><input type="checkbox" name="inscricoesAbertas" value="1" <?= $valInscricoesAbertas ? 'checked' : '' ?>> Abrir inscrições para participantes</label>
        </div>
        <div class="form-linha">
            <div class="form-grupo">
                <label for="modoInscricao">Como o participante se inscreve</label>
                <select id="modoInscricao" name="modoInscricao">
                    <option value="ESCOLHA_ATIVIDADES" <?= $valModoInscricao === 'ESCOLHA_ATIVIDADES' ? 'selected' : '' ?>>No evento e depois escolhe atividades</option>
                    <option value="APENAS_EVENTO" <?= $valModoInscricao === 'APENAS_EVENTO' ? 'selected' : '' ?>>Somente no evento; presença nas atividades é validada no local</option>
                </select>
            </div>
        </div>
        <div class="form-grupo">
            <input type="hidden" name="controlaVagasEvento" value="0">
            <label class="checkbox-linha"><input type="checkbox" name="controlaVagasEvento" value="1" <?= $valControlaVagasEvento ? 'checked' : '' ?>> Limitar inscrições pela capacidade do evento</label>
        </div>

        <div class="form-grupo">
            <label for="descricao">Descrição</label>
            <textarea
                id="descricao"
                name="descricao"
                rows="3"
            ><?= htmlspecialchars($valDescricao) ?></textarea>
        </div>

        <!-- Início -->
        <div class="form-linha">
            <div class="form-grupo">
                <label for="dataInicio">Data de Início *</label>
                <input
                    type="date"
                    id="dataInicio"
                    name="dataInicio"
                    value="<?= htmlspecialchars($valDataInicio) ?>"
                    required
                >
            </div>
            <div class="form-grupo">
                <label for="horaInicio">Hora de Início</label>
                <input
                    type="time"
                    id="horaInicio"
                    name="horaInicio"
                    value="<?= htmlspecialchars($valHoraInicio) ?>"
                >
            </div>
        </div>

        <!-- Fim -->
        <div class="form-linha">
            <div class="form-grupo">
                <label for="dataFim">Data de Fim *</label>
                <input
                    type="date"
                    id="dataFim"
                    name="dataFim"
                    value="<?= htmlspecialchars($valDataFim) ?>"
                    required
                >
            </div>
            <div class="form-grupo">
                <label for="horaFim">Hora de Fim</label>
                <input
                    type="time"
                    id="horaFim"
                    name="horaFim"
                    value="<?= htmlspecialchars($valHoraFim) ?>"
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
                value="<?= htmlspecialchars((string)$valCapacidade) ?>"
                required
            >
        </div>

        <div class="d-flex gap-sm">
            <button type="submit" class="btn btn-primario" id="btn-atualizar-evento">
                💾 Salvar Alterações
            </button>
            <a href="eventos.php" class="btn btn-secundario">Cancelar</a>
        </div>
    </form>
    <?php endif; ?>
</div>

<?php if ($eventoAtual && ($ehAdmin || $ehOrganizador)): ?>
<section class="card" style="max-width:680px;margin-top:1rem">
    <h2>Equipe organizadora</h2>
    <p class="text-muted">Co-organizadores podem gerenciar este evento. Apenas o criador principal ou um administrador pode alterar a equipe.</p>
    <?php if ($sucessoEquipe): ?><div class="alerta alerta-sucesso"><?= htmlspecialchars($sucessoEquipe) ?></div><?php endif; ?>
    <?php if ($organizadoresEvento): ?>
        <ul class="lista-equipe">
        <?php foreach ($organizadoresEvento as $membro): ?>
            <li class="d-flex justify-content-between align-items-center">
                <span><strong><?= htmlspecialchars($membro['nome'] ?? 'Organizador') ?></strong>
                    <small><?= htmlspecialchars($membro['email'] ?? '') ?></small>
                    <?php if (!empty($membro['criadorPrincipal'])): ?><span class="badge badge-ativo">Criador principal</span><?php endif; ?>
                </span>
                <?php if ($podeGerenciarEquipe && empty($membro['criadorPrincipal'])): ?>
                    <form method="POST" class="inline-form" onsubmit="return confirm('Remover este co-organizador?')">
                        <input type="hidden" name="acao" value="remover_coorganizador">
                        <input type="hidden" name="id_organizador" value="<?= (int)($membro['idUsuario'] ?? 0) ?>">
                        <button type="submit" class="btn btn-perigo">Remover</button>
                    </form>
                <?php endif; ?>
            </li>
        <?php endforeach; ?>
        </ul>
    <?php else: ?><p class="text-muted">Nenhum organizador foi retornado pela API.</p><?php endif; ?>
    <?php if ($podeGerenciarEquipe): ?>
        <form method="POST" class="form-linha" style="margin-top:1rem">
            <input type="hidden" name="acao" value="adicionar_coorganizador">
            <div class="form-grupo" style="flex:1"><label for="email_coorganizador">E-mail de uma conta cadastrada</label><input type="email" id="email_coorganizador" name="email_coorganizador" maxlength="254" required></div>
            <button type="submit" class="btn btn-primario">Adicionar co-organizador</button>
        </form>
    <?php endif; ?>
</section>
<?php endif; ?>

<?php
$conteudo    = ob_get_clean();
$titulo      = 'Editar Evento';
$paginaAtiva = 'eventos';
include __DIR__ . '/layout.php';
