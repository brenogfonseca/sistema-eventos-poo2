<?php
require_once __DIR__ . '/api_service.php';
iniciar_sessao();

$filtros = [
    'data' => trim($_GET['data'] ?? ''),
    'horaInicio' => trim($_GET['horaInicio'] ?? ''),
    'trilha' => trim($_GET['trilha'] ?? ''),
    'tipo' => trim($_GET['tipo'] ?? ''),
    'categoria' => trim($_GET['categoria'] ?? ''),
    'local' => trim($_GET['local'] ?? ''),
];
$query = http_build_query(array_filter($filtros, static fn($v) => $v !== ''));
$programacaoResp = chamar_api('GET', '/programacao' . ($query ? '?' . $query : ''), null,
    usuario_logado() ? headers_autenticados() : []);
$eventosResp = chamar_api('GET', '/eventos', null, usuario_logado() ? headers_autenticados() : []);
$eventosPorId = [];
if (!$eventosResp['erro']) foreach (($eventosResp['corpo'] ?? []) as $evento) {
    $eventosPorId[(int)($evento['id'] ?? 0)] = $evento;
}
$atividades = $programacaoResp['erro'] ? [] : ($programacaoResp['corpo'] ?? []);

ob_start(); ?>
<div class="secao-cabecalho">
    <div><h1 class="secao-titulo">Programação geral</h1><p class="secao-subtitulo">Atividades de eventos publicados ou encerrados. Combine filtros para localizar uma sessão.</p></div>
    <a href="eventos.php" class="btn btn-secundario">← Eventos</a>
</div>
<?php if ($programacaoResp['erro']): ?><div class="alerta alerta-erro"><?= htmlspecialchars($programacaoResp['msg_erro'] ?: 'Não foi possível carregar a programação.') ?></div><?php endif; ?>
<form method="GET" class="card mb-md">
    <div class="form-linha-3">
        <div class="form-grupo"><label for="data">Data</label><input type="date" id="data" name="data" value="<?= htmlspecialchars($filtros['data']) ?>"></div>
        <div class="form-grupo"><label for="horaInicio">Horário a partir de</label><input type="time" id="horaInicio" name="horaInicio" value="<?= htmlspecialchars($filtros['horaInicio']) ?>"></div>
        <div class="form-grupo"><label for="trilha">Trilha</label><input id="trilha" name="trilha" value="<?= htmlspecialchars($filtros['trilha']) ?>"></div>
        <div class="form-grupo"><label for="tipo">Tipo</label><input id="tipo" name="tipo" value="<?= htmlspecialchars($filtros['tipo']) ?>"></div>
        <div class="form-grupo"><label for="categoria">Categoria</label><input id="categoria" name="categoria" value="<?= htmlspecialchars($filtros['categoria']) ?>"></div>
        <div class="form-grupo"><label for="local">Local</label><input id="local" name="local" value="<?= htmlspecialchars($filtros['local']) ?>"></div>
    </div>
    <button type="submit" class="btn btn-primario">Aplicar filtros</button>
    <a href="programacao.php" class="btn btn-secundario">Limpar</a>
</form>
<section class="card">
    <?php if (!$atividades && !$programacaoResp['erro']): ?><p class="text-muted">Nenhuma atividade corresponde aos filtros.</p>
    <?php else: ?><div class="tabela-responsiva"><table class="tabela">
        <thead><tr><th>Evento</th><th>Atividade</th><th>Tipo / categoria</th><th>Trilha</th><th>Data e horário</th><th>Local</th><th>Vagas</th><th></th></tr></thead>
        <tbody><?php foreach ($atividades as $atividade): $eventoId=(int)($atividade['eventoId']??0); $evento=$eventosPorId[$eventoId]??[]; $local=is_array($atividade['local']??null)?($atividade['local']['nome']??''):($atividade['localNome']??''); $trilha=is_array($atividade['trilha']??null)?($atividade['trilha']['nome']??''):''; ?>
            <tr><td><?= htmlspecialchars($evento['titulo'] ?? "Evento #{$eventoId}") ?><br><small><?= htmlspecialchars($evento['status'] ?? '') ?> · <?= htmlspecialchars($evento['modalidade'] ?? '') ?></small></td>
                <td><strong><?= htmlspecialchars($atividade['nome'] ?? '') ?></strong><br><small><?= htmlspecialchars($atividade['descricao'] ?? '') ?></small></td>
                <td><?= htmlspecialchars($atividade['tipo'] ?? '—') ?> / <?= htmlspecialchars($atividade['categoria'] ?? '—') ?></td>
                <td><?= htmlspecialchars($trilha ?: '—') ?></td>
                <td><?= htmlspecialchars($atividade['data'] ?? '') ?> <?= htmlspecialchars($atividade['horaInicio'] ?? '') ?>–<?= htmlspecialchars($atividade['horaFim'] ?? '') ?></td>
                <td><?= htmlspecialchars($local ?: '—') ?></td>
                <td><?= !empty($atividade['controlaVagas']) ? (int)($atividade['vagas'] ?? 0) . ' restantes' : 'Ilimitadas' ?></td>
                <td><a class="btn btn-secundario" href="atividades.php?evento_id=<?= $eventoId ?>">Ver evento</a></td></tr>
        <?php endforeach; ?></tbody>
    </table></div><?php endif; ?>
</section>
<?php $conteudo=ob_get_clean(); $titulo='Programação geral'; $paginaAtiva='programacao'; include __DIR__.'/layout.php';
