<?php
require_once __DIR__ . '/api_service.php';
exigir_login();
iniciar_sessao();

$id = id_usuario_logado();
$mensagem = $_SESSION['perfil_feedback'] ?? null;
unset($_SESSION['perfil_feedback']);

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $acao = $_POST['acao'] ?? '';
    if ($acao === 'dados') {
        $dados = [
            'novoNome' => trim($_POST['nome'] ?? ''),
            'novoEmail' => trim($_POST['email'] ?? ''),
        ];
        $cpf = trim($_POST['cpf'] ?? '');
        if ($cpf !== '') $dados['novoCpf'] = $cpf;
        $resultado = chamar_api('PUT', "/usuarios/{$id}/dados", $dados, headers_autenticados());
        $_SESSION['perfil_feedback'] = $resultado['erro']
            ? ['ok' => false, 'texto' => $resultado['msg_erro'] ?: 'Não foi possível atualizar o perfil.']
            : ['ok' => true, 'texto' => 'Dados do perfil atualizados.'];
    } elseif ($acao === 'senha') {
        $resultado = chamar_api('PATCH', "/usuarios/{$id}/senha", [
            'novaSenha' => $_POST['nova_senha'] ?? '',
        ], headers_autenticados());
        $_SESSION['perfil_feedback'] = $resultado['erro']
            ? ['ok' => false, 'texto' => $resultado['msg_erro'] ?: 'Não foi possível alterar a senha.']
            : ['ok' => true, 'texto' => 'Senha alterada.'];
    }
    header('Location: perfil.php');
    exit;
}

$resposta = chamar_api('GET', "/usuarios/{$id}", null, headers_autenticados());
$usuario = $resposta['erro'] ? null : ($resposta['corpo'] ?? null);
ob_start();
?>
<div class="secao-cabecalho">
    <div><h1 class="secao-titulo">Meu perfil</h1><p class="secao-subtitulo">Atualize seus dados de acesso e identificação.</p></div>
</div>
<?php if ($mensagem): ?><div class="alerta <?= $mensagem['ok'] ? 'alerta-sucesso' : 'alerta-erro' ?>"><?= htmlspecialchars($mensagem['texto']) ?></div><?php endif; ?>
<?php if (!$usuario): ?>
    <div class="alerta alerta-erro"><?= htmlspecialchars($resposta['msg_erro'] ?? 'Não foi possível carregar seu perfil.') ?></div>
<?php else: ?>
    <section class="card mb-md">
        <h2>Dados pessoais</h2>
        <form method="POST">
            <input type="hidden" name="acao" value="dados">
            <div class="form-grupo"><label for="nome">Nome</label><input id="nome" name="nome" maxlength="160" required value="<?= htmlspecialchars($usuario['nome'] ?? '') ?>"></div>
            <div class="form-grupo"><label for="email">E-mail</label><input id="email" name="email" type="email" maxlength="254" required value="<?= htmlspecialchars($usuario['email'] ?? '') ?>"></div>
            <div class="form-grupo"><label for="cpf">CPF</label><input id="cpf" name="cpf" inputmode="numeric" maxlength="14" placeholder="<?= htmlspecialchars($usuario['cpfMascarado'] ?? 'Opcional') ?>"><small class="text-muted">Deixe em branco para manter o CPF atual. O site não exibe o número completo.</small></div>
            <button class="btn btn-primario" type="submit">Salvar dados</button>
        </form>
    </section>
    <section class="card">
        <h2>Alterar senha</h2>
        <form method="POST">
            <input type="hidden" name="acao" value="senha">
            <div class="form-grupo"><label for="nova_senha">Nova senha</label><input id="nova_senha" name="nova_senha" type="password" minlength="8" autocomplete="new-password" required></div>
            <button class="btn btn-secundario" type="submit">Alterar senha</button>
        </form>
    </section>
<?php endif; ?>
<?php
$conteudo = ob_get_clean();
$titulo = 'Meu perfil';
$paginaAtiva = 'perfil';
include __DIR__ . '/layout.php';
