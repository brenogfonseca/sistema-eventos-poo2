<?php
require_once __DIR__ . '/api_service.php';
exigir_login();

$idEvento = (int)($_GET['evento_id'] ?? $_POST['evento_id'] ?? 0);
$idAtividade = (int)($_GET['atividade_id'] ?? $_POST['atividade_id'] ?? 0);
$idPessoa = (int)($_GET['pessoa_id'] ?? $_POST['pessoa_id'] ?? 0);
$headers = headers_autenticados();
$erro = '';
$sucesso = '';

$atividadeResp = $idAtividade > 0 ? chamar_api('GET', "/atividades/{$idAtividade}", null, $headers) : ['erro' => true];
$atividade = $atividadeResp['erro'] ? null : ($atividadeResp['corpo'] ?? null);
$eventoResp = $idEvento > 0 ? chamar_api('GET', "/eventos/{$idEvento}", null, $headers) : ['erro' => true];
$evento = $eventoResp['erro'] ? null : ($eventoResp['corpo'] ?? null);
$podeGerenciar = $atividade && $evento && (int)($atividade['eventoId'] ?? 0) === $idEvento
    && (eh_administrador() || in_array(id_usuario_logado(), $evento['organizadoresIds'] ?? [], true));
$vinculo = null;
if ($podeGerenciar && $idPessoa > 0) {
    $vinculosResp = chamar_api('GET', "/atividades/{$idAtividade}/pessoas", null, $headers);
    if (!$vinculosResp['erro']) {
        foreach (($vinculosResp['corpo'] ?? []) as $item) {
            if ((int)($item['pessoa']['id'] ?? 0) === $idPessoa) { $vinculo = $item; break; }
        }
    }
}
if (!$podeGerenciar || !$vinculo) $erro = 'Pessoa ou vínculo não encontrado, ou você não pode gerenciar esta programação.';

if ($_SERVER['REQUEST_METHOD'] === 'POST' && $podeGerenciar && $vinculo) {
    $acao = $_POST['acao'] ?? '';
    if ($acao === 'remover') {
        $resultado = chamar_api('DELETE', "/atividades/{$idAtividade}/pessoas/{$idPessoa}", null, $headers);
        if ($resultado['erro']) $erro = $resultado['msg_erro'] ?: 'Não foi possível remover o vínculo.';
        else {
            $_SESSION['atividade_feedback'] = ['sucesso' => 'Pessoa removida desta atividade.', 'avisos' => []];
            header("Location: atividades.php?evento_id={$idEvento}");
            exit;
        }
    } elseif ($acao === 'atualizar') {
        $dados = [
            'nome' => trim($_POST['nome'] ?? ''),
            'organizacao' => trim($_POST['organizacao'] ?? ''),
            'biografia' => trim($_POST['biografia'] ?? ''),
            'fotoUrl' => trim($_POST['foto_url'] ?? ''),
            'email' => trim($_POST['email'] ?? ''),
            'papel' => $_POST['papel'] ?? '',
        ];
        $resultado = chamar_api('PUT', "/atividades/{$idAtividade}/pessoas/{$idPessoa}", $dados, $headers);
        if ($resultado['erro']) $erro = $resultado['msg_erro'] ?: 'Não foi possível atualizar a pessoa.';
        else {
            $_SESSION['atividade_feedback'] = ['sucesso' => 'Dados da pessoa e papel na atividade atualizados.', 'avisos' => []];
            header("Location: atividades.php?evento_id={$idEvento}");
            exit;
        }
    }
}

$pessoa = $vinculo['pessoa'] ?? [];
ob_start();
?>
<div class="secao-cabecalho"><div><h1 class="secao-titulo">Editar pessoa da programação</h1><p class="secao-subtitulo"><?= htmlspecialchars($atividade['nome'] ?? '') ?></p></div><a class="btn btn-secundario" href="atividades.php?evento_id=<?= $idEvento ?>">Voltar</a></div>
<?php if ($erro): ?><div class="alerta alerta-erro"><?= htmlspecialchars($erro) ?></div><?php endif; ?>
<?php if ($podeGerenciar && $vinculo): ?>
<div class="card">
    <form method="POST">
        <input type="hidden" name="evento_id" value="<?= $idEvento ?>"><input type="hidden" name="atividade_id" value="<?= $idAtividade ?>"><input type="hidden" name="pessoa_id" value="<?= $idPessoa ?>">
        <div class="form-linha"><div class="form-grupo"><label>Nome</label><input name="nome" required maxlength="160" value="<?= htmlspecialchars($_POST['nome'] ?? $pessoa['nome'] ?? '') ?>"></div>
            <div class="form-grupo"><label>Papel nesta atividade</label><select name="papel" required><?php foreach (['PALESTRANTE' => 'Palestrante', 'APRESENTADOR' => 'Apresentador', 'RESPONSAVEL' => 'Responsável'] as $valor => $rotulo): ?><option value="<?= $valor ?>" <?= ($_POST['papel'] ?? $vinculo['papel'] ?? '') === $valor ? 'selected' : '' ?>><?= $rotulo ?></option><?php endforeach; ?></select></div></div>
        <div class="form-linha"><div class="form-grupo"><label>Organização</label><input name="organizacao" maxlength="160" value="<?= htmlspecialchars($_POST['organizacao'] ?? $pessoa['organizacao'] ?? '') ?>"></div>
            <div class="form-grupo"><label>E-mail para certificado</label><input type="email" name="email" maxlength="254" value="<?= htmlspecialchars($_POST['email'] ?? $pessoa['email'] ?? '') ?>"></div>
            <div class="form-grupo"><label>Foto (URL http/https)</label><input type="url" name="foto_url" maxlength="500" value="<?= htmlspecialchars($_POST['foto_url'] ?? $pessoa['fotoUrl'] ?? '') ?>"></div></div>
        <div class="form-grupo"><label>Biografia</label><textarea name="biografia" rows="4" maxlength="2000"><?= htmlspecialchars($_POST['biografia'] ?? $pessoa['biografia'] ?? '') ?></textarea></div>
        <button class="btn btn-primario" type="submit" name="acao" value="atualizar">Salvar alterações</button>
        <button class="btn btn-perigo" type="submit" name="acao" value="remover" formnovalidate onclick="return confirm('Remover esta pessoa somente desta atividade?')">Remover da atividade</button>
    </form>
    <p class="text-muted mt-sm">Os dados de nome, organização, biografia, foto e e-mail são compartilhados quando a mesma pessoa está vinculada a outras atividades. O papel vale apenas para esta atividade.</p>
</div>
<?php endif; ?>
<?php
$conteudo = ob_get_clean();
$titulo = 'Editar pessoa da programação';
$paginaAtiva = 'eventos';
include __DIR__ . '/layout.php';
