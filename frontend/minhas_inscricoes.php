<?php
require_once __DIR__ . '/api_service.php';
exigir_login();

$idUsuario = id_usuario_logado();
iniciar_sessao();
if ($_SERVER['REQUEST_METHOD'] === 'POST' && ($_POST['acao'] ?? '') === 'cancelar_evento') {
    $idInscricaoEvento = (int)($_POST['id_inscricao_evento'] ?? 0);
    $cancelamento = chamar_api('DELETE', "/inscricoes/evento/{$idInscricaoEvento}", null, headers_autenticados());
    $_SESSION['inscricoes_feedback'] = $cancelamento['erro']
        ? ['sucesso' => false, 'mensagem' => $cancelamento['msg_erro']]
        : ['sucesso' => true, 'mensagem' => 'Inscrição no evento cancelada. As vagas das atividades foram liberadas.'];
    header('Location: minhas_inscricoes.php');
    exit;
}
if ($_SERVER['REQUEST_METHOD'] === 'POST' && ($_POST['acao'] ?? '') === 'enviar_certificado_email') {
    $idInscricaoEvento = (int)($_POST['id_inscricao_evento'] ?? 0);
    $envio = chamar_api('POST', "/inscricoes/evento/{$idInscricaoEvento}/certificado/enviar-email", [], headers_autenticados());
    $corpo = $envio['corpo'] ?? [];
    $_SESSION['inscricoes_feedback'] = [
        'sucesso' => !$envio['erro'] && (!empty($corpo['enviado']) || !empty($corpo['simulado'])),
        'mensagem' => $envio['erro']
            ? ($envio['msg_erro'] ?: 'Não foi possível enviar o certificado.')
            : ($corpo['mensagem'] ?? 'Solicitação de envio processada.')
    ];
    header('Location: minhas_inscricoes.php');
    exit;
}
$feedback = $_SESSION['inscricoes_feedback'] ?? null;
unset($_SESSION['inscricoes_feedback']);
$resultado = chamar_api('GET', "/inscricoes/eventos/usuario/{$idUsuario}", null, headers_autenticados());
$inscricoes = $resultado['erro'] ? [] : ($resultado['corpo'] ?? []);
$erro = $resultado['erro'] ? ($resultado['msg_erro'] ?? '') : '';

if (isset($_GET['certificado'])) {
    $idCertificado = filter_input(INPUT_GET, 'certificado', FILTER_VALIDATE_INT) ?: 0;
    if ($idCertificado > 0) {
        $pdf = chamar_api('GET', "/inscricoes/evento/{$idCertificado}/certificado.pdf", null, headers_autenticados());
        if (!$pdf['erro'] && is_string($pdf['corpo'])) {
            header('Content-Type: application/pdf');
            header('Content-Disposition: attachment; filename=certificado-evento-' . $idCertificado . '.pdf');
            header('X-Content-Type-Options: nosniff');
            echo $pdf['corpo'];
            exit;
        }
        $_SESSION['inscricoes_feedback'] = ['sucesso' => false, 'mensagem' => $pdf['msg_erro'] ?: 'Não foi possível emitir o certificado.'];
        header('Location: minhas_inscricoes.php');
        exit;
    }
}

ob_start();
?>
<div class="secao-cabecalho">
    <div><h1 class="secao-titulo">Minhas inscrições</h1><p class="secao-subtitulo">Acompanhe seus eventos e atividades escolhidas. O QR de presença é exibido pelo organizador em cada atividade.</p></div>
    <a href="eventos.php" class="btn btn-secundario">← Ver eventos</a>
</div>

<?php if ($erro): ?><div class="alerta alerta-erro">⚠️ <?= htmlspecialchars($erro) ?></div><?php endif; ?>
<?php if ($feedback): ?><div class="alerta <?= $feedback['sucesso'] ? 'alerta-sucesso' : 'alerta-erro' ?>"><?= htmlspecialchars($feedback['mensagem']) ?></div><?php endif; ?>
<?php if (!$erro && !$inscricoes): ?>
    <div class="card text-center" style="padding:3rem"><p>Você ainda não está inscrito em eventos.</p><a href="eventos.php" class="btn btn-primario">Explorar eventos</a></div>
<?php endif; ?>

<?php foreach ($inscricoes as $inscricao):
    $idInscricaoEvento = (int)($inscricao['id'] ?? 0);
    $idEvento = (int)($inscricao['idEvento'] ?? 0);
    $ativo = empty($inscricao['cancelada']);
    $eventoResp = chamar_api('GET', "/eventos/{$idEvento}", null, headers_autenticados());
    $evento = $eventoResp['erro'] ? [] : ($eventoResp['corpo'] ?? []);
    $atividadesResp = $ativo ? chamar_api('GET', "/inscricoes/evento/{$idInscricaoEvento}/atividades", null, headers_autenticados()) : ['erro' => false, 'corpo' => []];
    $frequenciaResp = $ativo ? chamar_api('GET', "/inscricoes/evento/{$idInscricaoEvento}/frequencia-certificado", null, headers_autenticados()) : ['erro' => true];
    $frequencia = $frequenciaResp['erro'] ? null : ($frequenciaResp['corpo'] ?? null);
    $qrResp = $ativo ? chamar_api('GET', "/inscricoes/evento/{$idInscricaoEvento}/checkin-qr", null, headers_autenticados()) : ['erro' => true];
    $qrParticipante = !$qrResp['erro'] ? ($qrResp['corpo'] ?? null) : null;
    $eventoEncerrado = false;
    try {
        $fusoEvento = new DateTimeZone($evento['fusoHorario'] ?? 'America/Sao_Paulo');
        $eventoEncerrado = new DateTimeImmutable($evento['fim'] ?? 'now', $fusoEvento) <= new DateTimeImmutable('now', $fusoEvento);
    } catch (Throwable $ignorado) { }
    $escolhidas = $atividadesResp['erro'] ? [] : ($atividadesResp['corpo'] ?? []);
    $agenda = [];
    foreach ($escolhidas as $escolhida) {
        if (!empty($escolhida['cancelada'])) continue;
        $idAtividadeAgenda = (int)($escolhida['idAtividade'] ?? 0);
        if ($idAtividadeAgenda <= 0) continue;
        $atividadeRespAgenda = chamar_api('GET', "/atividades/{$idAtividadeAgenda}", null, headers_autenticados());
        $atividadeAgenda = $atividadeRespAgenda['erro'] ? [] : ($atividadeRespAgenda['corpo'] ?? []);
        $localAgenda = is_array($atividadeAgenda['local'] ?? null) ? ($atividadeAgenda['local']['nome'] ?? '') : '';
        $agenda[] = ['atividade' => $atividadeAgenda, 'id' => $idAtividadeAgenda, 'local' => $localAgenda];
    }
    usort($agenda, static function ($a, $b) {
        $dataHoraA = ($a['atividade']['data'] ?? '') . ' ' . ($a['atividade']['horaInicio'] ?? '');
        $dataHoraB = ($b['atividade']['data'] ?? '') . ' ' . ($b['atividade']['horaInicio'] ?? '');
        return strcmp($dataHoraA, $dataHoraB);
    });
    $somenteEvento = ($evento['modoInscricao'] ?? '') === 'APENAS_EVENTO';
?>
<section class="card mb-md">
    <div class="secao-cabecalho">
        <div>
            <h2><?= htmlspecialchars($evento['titulo'] ?? "Evento #{$idEvento}") ?></h2>
            <span class="badge <?= $ativo ? 'badge-ativo' : 'badge-cancelado' ?>"><?= $ativo ? 'Inscrição ativa' : 'Cancelada' ?></span>
        </div>
        <?php if ($ativo): ?><a class="btn btn-secundario" href="atividades.php?evento_id=<?= $idEvento ?>"><?= $somenteEvento ? 'Ver programação' : 'Editar agenda' ?></a><?php endif; ?>
    </div>

    <?php if ($ativo): ?>
        <form method="POST" onsubmit="return confirm('Cancelar a inscrição no evento e todas as atividades escolhidas?');">
            <input type="hidden" name="acao" value="cancelar_evento">
            <input type="hidden" name="id_inscricao_evento" value="<?= $idInscricaoEvento ?>">
            <button type="submit" class="btn btn-perigo">Cancelar inscrição no evento</button>
        </form>
    <?php endif; ?>

    <h3>Atividades escolhidas</h3>
    <?php if (!$ativo): ?>
        <p class="text-muted">A inscrição foi cancelada.</p>
    <?php elseif (!$escolhidas): ?>
        <p class="text-muted">Você ainda não escolheu atividades. <a href="atividades.php?evento_id=<?= $idEvento ?>">Monte sua agenda</a>.</p>
    <?php else: ?>
        <ul>
        <?php foreach ($agenda as $itemAgenda): $atividade=$itemAgenda['atividade']; $idAtividade=$itemAgenda['id']; $local=$itemAgenda['local']; ?>
            <li><?= htmlspecialchars($atividade['nome'] ?? "Atividade #{$idAtividade}") ?> — <?= htmlspecialchars($atividade['data'] ?? '') ?> <?= htmlspecialchars($atividade['horaInicio'] ?? '') ?>–<?= htmlspecialchars($atividade['horaFim'] ?? '') ?><?= $local !== '' ? ' · ' . htmlspecialchars($local) : '' ?></li>
        <?php endforeach; ?>
        </ul>
    <?php endif; ?>

    <?php if ($ativo && $frequencia && !empty($frequencia['certificadoHabilitado'])): ?>
        <?php
            $criterioPorPercentual = ($frequencia['criterioFrequencia'] ?? 'PERCENTUAL') === 'PERCENTUAL';
            $horasPresentes = (int)($frequencia['minutosPresentes'] ?? 0) / 60;
            $horasTotais = (int)($frequencia['minutosTotais'] ?? 0) / 60;
            $horasMinimas = (int)($frequencia['frequenciaMinimaMinutos'] ?? 0) / 60;
            $cargaCertificadoHoras = (int)($frequencia['cargaHorariaCertificadoMinutos'] ?? 0) / 60;
        ?>
        <p><strong>Presença computada:</strong>
            <?= number_format($horasPresentes, 2, ',', '.') ?> h de
            <?= number_format($horasTotais, 2, ',', '.') ?> h possíveis
            (<?= number_format((float)$frequencia['percentualFrequencia'], 2, ',', '.') ?>%).
            <?php if ($criterioPorPercentual): ?>
                Critério mínimo: <?= (int)$frequencia['frequenciaMinima'] ?>%.
            <?php else: ?>
                Critério mínimo: <?= number_format($horasMinimas, 2, ',', '.') ?> h.
            <?php endif; ?>
            Certificado configurado para <?= number_format($cargaCertificadoHoras, 2, ',', '.') ?> h
            (<?= ($frequencia['modoCargaHoraria'] ?? 'DINAMICA') === 'FIXA' ? 'carga fixa' : 'carga dinâmica' ?>) —
            <?= !empty($frequencia['elegivel']) ? 'elegível ao certificado' : 'ainda não elegível' ?>
        </p>
        <?php if (empty($frequencia['elegivel']) && !empty($frequencia['motivoInelegibilidade'])): ?>
            <div class="alerta alerta-aviso" role="status"><?= htmlspecialchars($frequencia['motivoInelegibilidade']) ?></div>
        <?php endif; ?>
        <?php if (!empty($frequencia['elegivel']) && $eventoEncerrado): ?>
            <a class="btn btn-primario" href="minhas_inscricoes.php?certificado=<?= $idInscricaoEvento ?>">Baixar certificado PDF</a>
            <form method="POST" class="inline-form" style="margin-top:.75rem">
                <input type="hidden" name="acao" value="enviar_certificado_email">
                <input type="hidden" name="id_inscricao_evento" value="<?= $idInscricaoEvento ?>">
                <button class="btn btn-secundario" type="submit">Enviar certificado por e-mail</button>
            </form>
        <?php elseif (!empty($frequencia['elegivel'])): ?>
            <p class="text-muted">O certificado será liberado após o encerramento do evento.</p>
        <?php endif; ?>
    <?php endif; ?>

    <?php if ($ativo && $qrParticipante && !empty($qrParticipante['imagemBase64'])): ?>
        <details class="card mt-md">
            <summary><strong>Meu QR de inscrição</strong></summary>
            <p>Mostre este código ao colaborador responsável pelo check-in no evento.</p>
            <img class="qr-inscricao" src="data:image/png;base64,<?= htmlspecialchars($qrParticipante['imagemBase64']) ?>" alt="QR Code pessoal da inscrição">
            <p><small>Token temporário: <?= htmlspecialchars($qrParticipante['expiraEm'] ?? '') ?></small></p>
        </details>
    <?php endif; ?>

</section>
<?php endforeach; ?>

<?php
$conteudo = ob_get_clean();
$titulo = 'Minhas Inscrições';
$paginaAtiva = 'inscricoes';
include __DIR__ . '/layout.php';
