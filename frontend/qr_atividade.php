<?php
require_once __DIR__ . '/api_service.php';
exigir_login();
$id = (int)($_GET['id'] ?? 0);
$base = trim($_POST['web_base'] ?? '');
$qr = null; $erro = '';
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    if ($id <= 0 || !filter_var($base, FILTER_VALIDATE_URL) || !in_array(parse_url($base, PHP_URL_SCHEME), ['http','https'], true)) {
        $erro = 'Informe uma URL válida que o celular consiga abrir (por exemplo, http://192.168.0.10:3000).';
    } else {
        $resp = chamar_api('GET', '/atividades/' . $id . '/checkin-qr?webBase=' . rawurlencode(rtrim($base, '/')), null, headers_autenticados());
        if ($resp['erro']) $erro = $resp['msg_erro'] ?: 'Não foi possível gerar o QR.';
        else $qr = $resp['corpo'];
    }
}
ob_start(); ?>
<section class="card" style="max-width:760px;margin:2rem auto;text-align:center">
 <h1>QR Code da atividade</h1>
 <p>O código vale por até cinco minutos. O participante lê com a câmera do celular, informa nome e e-mail cadastrados e confirma a presença.</p>
 <?php if ($erro): ?><div class="alerta alerta-erro"><?= htmlspecialchars($erro) ?></div><?php endif; ?>
 <form method="post" class="form-linha" style="text-align:left">
  <div class="form-grupo" style="flex:1"><label for="web_base">Endereço do site acessível no celular</label><input id="web_base" name="web_base" type="url" required placeholder="http://192.168.0.10:3000" value="<?= htmlspecialchars($base) ?>"><small>Não use localhost: no celular, localhost aponta para o próprio celular. O computador e o celular precisam estar na mesma rede Wi-Fi.</small></div>
  <button class="btn btn-primario" type="submit">Gerar / atualizar QR</button>
 </form>
 <?php if ($qr): ?><figure><img alt="QR Code temporário para check-in" style="width:min(80vw,360px)" src="data:image/png;base64,<?= htmlspecialchars($qr['imagemBase64']) ?>"><figcaption>Expira em <time id="expira" datetime="<?= htmlspecialchars($qr['expiraEm']) ?>"><?= htmlspecialchars($qr['expiraEm']) ?></time><div id="contagem" aria-live="polite"></div></figcaption></figure><form id="renovar" method="post"><input type="hidden" name="web_base" value="<?= htmlspecialchars($base) ?>"></form><script>const t=Date.parse(document.getElementById('expira').dateTime);function tick(){let s=Math.max(0,Math.floor((t-Date.now())/1000));document.getElementById('contagem').textContent=s?`Atualiza em ${Math.floor(s/60)}:${String(s%60).padStart(2,'0')}`:'Atualizando QR expirado…';if(!s)document.getElementById('renovar').requestSubmit()}tick();setInterval(tick,1000);</script><?php endif; ?>
</section>
<?php $conteudo=ob_get_clean(); $titulo='QR da atividade'; $paginaAtiva='atividades'; include __DIR__.'/layout.php';
