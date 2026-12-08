<?php
require_once __DIR__ . '/api_service.php';
exigir_login();

$resultadoEventos = chamar_api('GET', '/eventos', null, headers_autenticados());
$eventos = $resultadoEventos['erro'] ? [] : ($resultadoEventos['corpo'] ?? []);
$erro = $resultadoEventos['erro'] ? $resultadoEventos['msg_erro'] : '';
$relatorioTela = null;
$tipoTela = '';
$idEvento = filter_input(INPUT_GET, 'evento_id', FILTER_VALIDATE_INT) ?: 0;
$tipo = $_GET['tipo'] ?? '';

if ($idEvento > 0 && in_array($tipo, ['inscricoes', 'frequencias'], true)) {
    $endpoint = "/relatorios/eventos/{$idEvento}/{$tipo}.csv";
    $relatorio = chamar_api('GET', $endpoint, null, headers_autenticados());
    if (!$relatorio['erro'] && is_string($relatorio['corpo'])) {
        $nome = $tipo === 'inscricoes' ? 'inscricoes' : 'frequencias';
        header('Content-Type: text/csv; charset=utf-8');
        header("Content-Disposition: attachment; filename={$nome}-evento-{$idEvento}.csv");
        echo $relatorio['corpo'];
        exit;
    }
    $erro = $relatorio['msg_erro'] ?: 'Você não tem permissão para exportar esse relatório.';
}
if ($idEvento > 0 && in_array($tipo, ['inscricoes_tela', 'frequencias_tela'], true)) {
    $tipoTela = $tipo === 'inscricoes_tela' ? 'inscricoes' : 'frequencias';
    $relatorio = chamar_api('GET', "/relatorios/eventos/{$idEvento}/{$tipoTela}", null, headers_autenticados());
    if (!$relatorio['erro']) $relatorioTela = $relatorio['corpo'];
    else $erro = $relatorio['msg_erro'] ?: 'Não foi possível consultar o relatório.';
}

ob_start();
?>
<div class="secao-cabecalho">
    <div><h1 class="secao-titulo">Relatórios do evento</h1><p class="secao-subtitulo">Consulte os dados na tela ou exporte os registros em CSV.</p></div>
    <a class="btn btn-secundario" href="eventos.php">← Eventos</a>
</div>
<?php if ($erro): ?><div class="alerta alerta-erro"><?= htmlspecialchars($erro) ?></div><?php endif; ?>
<div class="card">
    <form method="GET" action="relatorios.php">
        <div class="form-grupo">
            <label for="evento_id">Evento</label>
            <select name="evento_id" id="evento_id" required>
                <option value="">Selecione um evento</option>
                <?php foreach ($eventos as $evento): ?>
                    <option value="<?= (int)($evento['id'] ?? 0) ?>" <?= (int)($evento['id'] ?? 0) === $idEvento ? 'selected' : '' ?>><?= htmlspecialchars($evento['titulo'] ?? 'Evento') ?></option>
                <?php endforeach; ?>
            </select>
        </div>
        <button class="btn btn-primario" type="submit" name="tipo" value="inscricoes">Baixar inscrições CSV</button>
        <button class="btn btn-secundario" type="submit" name="tipo" value="frequencias">Baixar frequência CSV</button>
        <button class="btn btn-secundario" type="submit" name="tipo" value="inscricoes_tela">Ver inscrições</button>
        <button class="btn btn-secundario" type="submit" name="tipo" value="frequencias_tela">Ver frequências</button>
    </form>
    <p class="text-muted mt-sm">Os arquivos contêm dados dos participantes e só podem ser baixados por administradores e organizadores do evento.</p>
</div>
<?php if ($relatorioTela && $tipoTela === 'inscricoes'): ?>
<section class="card mt-md"><h2><?= htmlspecialchars($relatorioTela['evento'] ?? 'Inscrições') ?></h2>
    <p><strong><?= (int)($relatorioTela['inscricoesAtivas'] ?? 0) ?></strong> inscrições ativas de <?= (int)($relatorioTela['totalInscricoes'] ?? 0) ?>.</p>
    <h3>Inscritos</h3><div class="tabela-responsiva"><table class="tabela"><thead><tr><th>Participante</th><th>E-mail</th><th>Status</th><th>Atividades escolhidas</th></tr></thead><tbody>
    <?php foreach (($relatorioTela['inscritos'] ?? []) as $linha): ?><tr><td><?= htmlspecialchars($linha['participante'] ?? '') ?></td><td><?= htmlspecialchars($linha['email'] ?? '') ?></td><td><?= htmlspecialchars($linha['situacao'] ?? '') ?></td><td><?= htmlspecialchars(implode(', ', $linha['atividades'] ?? [])) ?></td></tr><?php endforeach; ?>
    </tbody></table></div>
    <h3 class="mt-md">Totais por atividade</h3><div class="tabela-responsiva"><table class="tabela"><thead><tr><th>Atividade</th><th>Total</th><th>Ativos</th></tr></thead><tbody>
    <?php foreach (($relatorioTela['atividades'] ?? []) as $linha): ?><tr><td><?= htmlspecialchars($linha['atividade'] ?? '') ?></td><td><?= (int)($linha['totalInscritos'] ?? 0) ?></td><td><?= (int)($linha['inscritosAtivos'] ?? 0) ?></td></tr><?php endforeach; ?>
    </tbody></table></div>
</section>
<?php elseif ($relatorioTela && $tipoTela === 'frequencias'): ?>
<section class="card mt-md"><h2><?= htmlspecialchars($relatorioTela['evento'] ?? 'Frequências') ?></h2><p><?= (int)($relatorioTela['totalRegistros'] ?? 0) ?> registro(s), horários exibidos no fuso configurado do evento.</p>
    <div class="tabela-responsiva"><table class="tabela"><thead><tr><th>Participante</th><th>Atividade</th><th>Data e hora</th><th>Origem</th><th>Responsável</th><th>Marca</th><th>Presença consolidada</th></tr></thead><tbody>
    <?php foreach (($relatorioTela['frequencias'] ?? []) as $linha): ?><tr><td><?= htmlspecialchars($linha['participante'] ?? '') ?><br><small><?= htmlspecialchars($linha['email'] ?? '') ?></small></td><td><?= htmlspecialchars($linha['atividade'] ?? '') ?></td><td><?= htmlspecialchars($linha['dataHora'] ?? '—') ?></td><td><?= htmlspecialchars($linha['origem'] ?? '') ?></td><td><?= htmlspecialchars($linha['responsavel'] ?? '') ?></td><td><?= htmlspecialchars($linha['situacao'] ?? '') ?></td><td><?= !empty($linha['presencaValidada']) ? 'Presente' : 'Não validada' ?></td></tr><?php endforeach; ?>
    </tbody></table></div>
</section>
<?php endif; ?>
<?php
$conteudo = ob_get_clean();
$titulo = 'Relatórios';
$paginaAtiva = 'relatorios';
include __DIR__ . '/layout.php';
