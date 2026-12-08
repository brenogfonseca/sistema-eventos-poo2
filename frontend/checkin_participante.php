<?php
require_once __DIR__ . '/api_service.php';
$token = trim($_GET['token'] ?? $_POST['token'] ?? '');
$expiraEpoch = 0;
$partesToken = explode('.', $token);
if (count($partesToken) === 3) {
    $payload = base64_decode(strtr($partesToken[1], '-_', '+/') . str_repeat('=', (4 - strlen($partesToken[1]) % 4) % 4), true);
    $campos = $payload === false ? [] : explode('|', $payload);
    if (count($campos) === 4 && ctype_digit($campos[2])) $expiraEpoch = (int)$campos[2];
}
$erro = ''; $sucesso = '';
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $resp = chamar_api('POST', '/frequencias/checkin-atividade', [
        'token' => $token, 'nome' => trim($_POST['nome'] ?? ''),
        'email' => trim($_POST['email'] ?? ''), 'acao' => $_POST['acao'] ?? 'CHECKIN'
    ]);
    if ($resp['erro']) $erro = $resp['msg_erro'] ?: 'Não foi possível confirmar a presença.';
    else $sucesso = 'Presença registrada. Você pode fechar esta página.';
}
ob_start(); ?>
<section class="card" style="max-width:560px;margin:2rem auto">
 <h1>Confirmar presença</h1><p>Confira seus dados. Eles precisam corresponder à conta e à inscrição nesta atividade.</p>
 <?php if ($expiraEpoch): ?><p class="alerta alerta-aviso">Este QR expira em <strong id="prazo-qr" data-expira="<?= $expiraEpoch ?>"></strong>.</p><?php endif; ?>
 <?php if ($erro): ?><div class="alerta alerta-erro"><?= htmlspecialchars($erro) ?></div><?php endif; ?>
 <?php if ($sucesso): ?><div class="alerta alerta-sucesso"><?= htmlspecialchars($sucesso) ?></div><?php else: ?>
 <?php if (!$token): ?><div class="alerta alerta-erro">QR ausente. Leia novamente o código exibido pelo organizador.</div><?php else: ?>
 <form method="post"><input type="hidden" name="token" value="<?= htmlspecialchars($token) ?>">
  <div class="form-grupo"><label for="nome">Nome cadastrado</label><input id="nome" name="nome" autocomplete="name" required></div>
  <div class="form-grupo"><label for="email">E-mail da conta</label><input id="email" name="email" type="email" autocomplete="email" required></div>
  <div class="form-grupo"><label for="acao">Registro</label><select id="acao" name="acao"><option value="CHECKIN">Check-in / presença</option><option value="ENTRADA">Entrada</option><option value="SAIDA">Saída</option></select></div>
  <button class="btn btn-primario btn-bloco" type="submit">Confirmar presença</button>
 </form><?php endif; ?><?php endif; ?>
<?php if ($expiraEpoch): ?><script>const prazo=document.getElementById('prazo-qr'),fim=Number(prazo.dataset.expira)*1000;function atualizarPrazo(){const s=Math.max(0,Math.floor((fim-Date.now())/1000));prazo.textContent=s?`${Math.floor(s/60)}m ${s%60}s`:'expirado; leia o QR atualizado'};atualizarPrazo();setInterval(atualizarPrazo,1000);</script><?php endif; ?>
</section>
<?php $conteudo=ob_get_clean(); $titulo='Confirmar presença'; $paginaAtiva=''; include __DIR__.'/layout.php';
