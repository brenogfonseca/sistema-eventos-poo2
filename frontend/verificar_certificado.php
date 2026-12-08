<?php
require_once __DIR__ . '/api_service.php';
$codigo = strtoupper(trim($_GET['codigo'] ?? ''));
$resultado = null;
$erro = '';
if ($codigo !== '') {
    $resposta = chamar_api('GET', '/certificados/verificar/' . rawurlencode($codigo));
    if ($resposta['erro']) $erro = $resposta['msg_erro'] ?: 'Certificado não encontrado.';
    else $resultado = $resposta['corpo'] ?? null;
}
ob_start();
?>
<div class="secao-cabecalho"><div><h1 class="secao-titulo">Verificar certificado</h1><p class="secao-subtitulo">Informe o código impresso no certificado para consultar sua autenticidade.</p></div></div>
<section class="card">
    <form method="GET" class="form-linha">
        <div class="form-grupo"><label for="codigo">Código de verificação</label><input id="codigo" name="codigo" required maxlength="18" placeholder="UEG-XXXX-XXXX-XXXX" value="<?= htmlspecialchars($codigo) ?>"></div>
        <button class="btn btn-primario" type="submit">Verificar</button>
    </form>
    <?php if ($erro): ?><div class="alerta alerta-erro mt-md"><?= htmlspecialchars($erro) ?></div><?php endif; ?>
    <?php if ($resultado): ?>
        <div class="alerta alerta-sucesso mt-md"><strong>Certificado autêntico</strong></div>
        <dl class="detalhes-certificado">
            <dt>Titular</dt><dd><?= htmlspecialchars($resultado['titular'] ?? '') ?></dd>
            <dt>Evento</dt><dd><?= htmlspecialchars($resultado['evento'] ?? '') ?></dd>
            <dt>Tipo</dt><dd><?= htmlspecialchars($resultado['tipo'] ?? '') ?></dd>
            <dt>Carga horária</dt><dd><?= number_format(((int)($resultado['cargaHorariaMinutos'] ?? 0)) / 60, 2, ',', '.') ?> h</dd>
            <dt>Emitido em</dt><dd><?= htmlspecialchars($resultado['emitidoEm'] ?? '') ?></dd>
        </dl>
    <?php endif; ?>
</section>
<?php
$conteudo = ob_get_clean();
$titulo = 'Verificar certificado';
$paginaAtiva = 'verificar_certificado';
include __DIR__ . '/layout.php';
