<?php
require_once __DIR__ . '/api_service.php';

$token = trim((string) ($_GET['token'] ?? $_POST['token'] ?? ''));
$expiraEpoch = 0;
$idAtividade = 0;
$campos = [];
$partesToken = explode('.', $token);
if (count($partesToken) === 3) {
    $payload = base64_decode(strtr($partesToken[1], '-_', '+/') . str_repeat('=', (4 - strlen($partesToken[1]) % 4) % 4), true);
    $campos = $payload === false ? [] : explode('|', $payload);
    if (count($campos) === 4 && ($campos[3] ?? '') === 'ATIVIDADE') {
        if (ctype_digit($campos[1] ?? '')) $idAtividade = (int) $campos[1];
        if (ctype_digit($campos[2] ?? '')) $expiraEpoch = (int) $campos[2];
    }
}

$destino = 'checkin_participante.php?token=' . rawurlencode($token);
$usuario = usuario_logado();
if ($usuario === null) {
    header('Location: login.php?redirect=' . rawurlencode($destino));
    exit;
}

$normalizarNome = static function (string $nome): string {
    $nome = trim($nome);
    return function_exists('mb_strtolower')
        ? mb_strtolower($nome, 'UTF-8')
        : strtolower($nome);
};
$nomeInformado = trim((string) ($_POST['nome'] ?? $usuario['nome'] ?? ''));
$emailInformado = trim((string) ($_POST['email'] ?? $usuario['email'] ?? ''));

$atividade = null;
if ($idAtividade > 0) {
    $respostaAtividade = chamar_api('GET', '/atividades/' . $idAtividade);
    if (!$respostaAtividade['erro'] && is_array($respostaAtividade['corpo'])) {
        $atividade = $respostaAtividade['corpo'];
    }
}

$erro = '';
$sucesso = '';
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    if ($token === '' || $idAtividade <= 0) {
        $erro = 'QR inválido. Leia novamente o código exibido na atividade.';
    } elseif ($nomeInformado === '' || $emailInformado === '') {
        $erro = 'Informe o nome e o e-mail cadastrados na sua conta.';
    } elseif ($normalizarNome($nomeInformado) !== $normalizarNome((string) ($usuario['nome'] ?? ''))
            || strcasecmp($emailInformado, trim((string) ($usuario['email'] ?? ''))) !== 0) {
        $erro = 'O nome e o e-mail precisam corresponder à conta autenticada.';
    } else {
        $resposta = chamar_api('POST', '/frequencias/checkin-atividade', [
            'token' => $token,
            'acao' => $_POST['acao'] ?? 'CHECKIN'
        ], headers_autenticados());
        if ($resposta['erro']) {
            $erro = $resposta['msg_erro'] ?: 'Não foi possível confirmar a presença.';
            if ($resposta['status'] === 401) {
                header('Location: login.php?redirect=' . rawurlencode($destino));
                exit;
            }
        } else {
            $sucesso = 'Presença registrada na sua conta. Você pode fechar esta página.';
        }
    }
}

$politica = strtoupper((string) ($atividade['tipoFrequencia'] ?? ''));
ob_start(); ?>
<section class="card" style="max-width:560px;margin:2rem auto">
 <h1>Confirmar presença</h1>
 <?php if (!$atividade): ?>
  <div class="alerta alerta-erro">Não foi possível identificar a atividade deste QR. Leia novamente o código exibido na tela.</div>
 <?php else: ?>
  <p><strong><?= htmlspecialchars((string) ($atividade['nome'] ?? 'Atividade'), ENT_QUOTES, 'UTF-8') ?></strong></p>
  <p>Informe os dados cadastrados na sua conta. Eles serão conferidos com a sessão autenticada.</p>
 <?php endif; ?>
 <?php if ($expiraEpoch): ?><p class="alerta alerta-aviso">Este QR expira em <strong id="prazo-qr" data-expira="<?= $expiraEpoch ?>"></strong>.</p><?php endif; ?>
 <?php if ($erro): ?><div class="alerta alerta-erro"><?= htmlspecialchars($erro, ENT_QUOTES, 'UTF-8') ?></div><?php endif; ?>
 <?php if ($sucesso): ?><div class="alerta alerta-sucesso"><?= htmlspecialchars($sucesso, ENT_QUOTES, 'UTF-8') ?></div>
 <?php elseif ($atividade && $token !== ''): ?>
  <?php if ($politica === 'MANUAL'): ?>
   <div class="alerta alerta-aviso">Esta atividade usa validação manual. Solicite que a equipe registre sua presença.</div>
  <?php else: ?>
   <form method="post" action="checkin_participante.php">
    <input type="hidden" name="token" value="<?= htmlspecialchars($token, ENT_QUOTES, 'UTF-8') ?>">
    <div class="form-grupo"><label for="nome">Nome cadastrado</label><input id="nome" name="nome" type="text" autocomplete="name" required maxlength="160" value="<?= htmlspecialchars($nomeInformado, ENT_QUOTES, 'UTF-8') ?>"></div>
    <div class="form-grupo"><label for="email">E-mail cadastrado</label><input id="email" name="email" type="email" autocomplete="email" required maxlength="254" value="<?= htmlspecialchars($emailInformado, ENT_QUOTES, 'UTF-8') ?>"></div>
    <?php if ($politica === 'ENTRADA_SAIDA'): ?>
     <div class="form-grupo"><label for="acao">Registro</label><select id="acao" name="acao" required><option value="ENTRADA">Entrada</option><option value="SAIDA">Saída</option></select></div>
    <?php else: ?>
     <input type="hidden" name="acao" value="CHECKIN">
     <p>Ao continuar, será registrado um check-in único para esta atividade.</p>
    <?php endif; ?>
    <button class="btn btn-primario btn-bloco" type="submit">Confirmar presença</button>
   </form>
  <?php endif; ?>
 <?php endif; ?>
</section>
<?php if ($expiraEpoch): ?><script>
const prazo=document.getElementById('prazo-qr'),fim=Number(prazo.dataset.expira)*1000;
function atualizarPrazo(){const s=Math.max(0,Math.floor((fim-Date.now())/1000));prazo.textContent=s?`${Math.floor(s/60)}m ${s%60}s`:'expirado; leia o QR atualizado'};
atualizarPrazo();setInterval(atualizarPrazo,1000);
</script><?php endif; ?>
<?php $conteudo=ob_get_clean(); $titulo='Confirmar presença'; $paginaAtiva=''; include __DIR__.'/layout.php';
