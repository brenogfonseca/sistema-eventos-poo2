<?php
require_once __DIR__ . '/api_service.php';
iniciar_sessao();

$idEvento = (int)($_GET['evento_id'] ?? 0);
if ($idEvento <= 0) { header('Location: eventos.php'); exit; }

$idUsuario = id_usuario_logado();
$feedbackAtividade = $_SESSION['atividade_feedback'] ?? null;
unset($_SESSION['atividade_feedback']);
$erro = '';
$sucesso = '';
$resEvento = chamar_api('GET', "/eventos/{$idEvento}", null, headers_autenticados());
$evento = $resEvento['erro'] ? null : ($resEvento['corpo'] ?? null);
if (!$evento) { $erro = $resEvento['msg_erro'] ?? 'Evento não encontrado.'; }
$organizadores = $evento['organizadoresIds'] ?? [];
$podeGerenciar = eh_administrador() || ($idUsuario !== null && in_array($idUsuario, $organizadores));
$eventoEncerrado = false;
try {
    $fusoEvento = new DateTimeZone($evento['fusoHorario'] ?? 'America/Sao_Paulo');
    $eventoEncerrado = new DateTimeImmutable($evento['fim'] ?? 'now', $fusoEvento)
        <= new DateTimeImmutable('now', $fusoEvento);
} catch (Throwable $ignorado) { }

if (isset($_GET['certificado_pessoa'])) {
    exigir_login();
    $idPessoaCertificado = filter_input(INPUT_GET, 'certificado_pessoa', FILTER_VALIDATE_INT) ?: 0;
    $papelCertificado = strtoupper(trim($_GET['papel'] ?? ''));
    if ($idPessoaCertificado > 0 && in_array($papelCertificado, ['PALESTRANTE', 'APRESENTADOR'], true)) {
        $pdf = chamar_api('GET', "/eventos/{$idEvento}/pessoas-programacao/{$idPessoaCertificado}/certificado.pdf?papel={$papelCertificado}",
            null, headers_autenticados());
        if (!$pdf['erro'] && is_string($pdf['corpo'])) {
            header('Content-Type: application/pdf');
            header('Content-Disposition: attachment; filename=certificado-evento-' . $idEvento . '-pessoa-' . $idPessoaCertificado . '.pdf');
            header('X-Content-Type-Options: nosniff');
            echo $pdf['corpo'];
            exit;
        }
        $erro = $pdf['msg_erro'] ?: 'Não foi possível emitir o certificado da programação.';
    }
}
$locais = [];
if ($podeGerenciar) {
    $locaisResp = chamar_api('GET', '/locais', null, headers_autenticados());
    if (!$locaisResp['erro']) $locais = $locaisResp['corpo'] ?? [];
}

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    exigir_login();
    $acao = $_POST['acao'] ?? '';
    if ($acao === 'inscrever_evento') {
        $resultado = chamar_api('POST', '/inscricoes/evento', ['idEvento' => $idEvento], headers_autenticados());
        if ($resultado['erro']) $erro = $resultado['msg_erro'] ?: 'Não foi possível realizar a inscrição no evento.';
        else $sucesso = 'Inscrição no evento realizada. Agora escolha as atividades que deseja acompanhar.';
    } elseif ($acao === 'salvar_atividades') {
        $idInscricaoEvento = (int)($_POST['id_inscricao_evento'] ?? 0);
        $idsAtividades = array_values(array_unique(array_map('intval', $_POST['ids_atividades'] ?? [])));
        $resultado = chamar_api('PUT', "/inscricoes/evento/{$idInscricaoEvento}/atividades",
            ['idsAtividades' => $idsAtividades], headers_autenticados());
        if ($resultado['erro']) $erro = $resultado['msg_erro'] ?: 'Não foi possível salvar sua agenda.';
        else $sucesso = 'Sua agenda de atividades foi atualizada.';
    } elseif ($acao === 'criar_atividade' && $podeGerenciar) {
        $vagas = max(0, (int)($_POST['vagas'] ?? 0));
        $idLocal = (int)($_POST['local_id'] ?? 0);
        $localSelecionado = null;
        foreach ($locais as $localDisponivel) {
            if ((int)($localDisponivel['id'] ?? 0) === $idLocal) { $localSelecionado = $localDisponivel; break; }
        }
        $nomeTrilha = trim($_POST['trilha_nome'] ?? '');
        $dados = [
            'nome' => trim($_POST['nome'] ?? ''),
            'descricao' => trim($_POST['descricao'] ?? ''),
            'eventoId' => $idEvento,
            'local' => $localSelecionado ? ['id' => $idLocal, 'nome' => $localSelecionado['nome']] : null,
            'horaInicio' => ($_POST['hora_inicio'] ?? '') . ':00',
            'horaFim' => ($_POST['hora_fim'] ?? '') . ':00',
            'data' => $_POST['data'] ?? '',
            'tipo' => trim($_POST['tipo'] ?? 'Palestra'),
            'categoria' => trim($_POST['categoria'] ?? ''),
            'vagas' => $vagas,
            'capacidadeTotal' => $vagas,
            'controlaVagas' => $vagas > 0,
            'tipoFrequencia' => $_POST['tipoFrequencia'] ?? 'CHECKIN',
            'metodoIdentificacaoCheckin' => $_POST['metodoIdentificacaoCheckin'] ?? 'QR',
            'trilha' => $nomeTrilha !== '' ? ['nome' => $nomeTrilha] : null,
        ];
        $resultado = chamar_api('POST', '/atividades', $dados, headers_autenticados());
        if ($resultado['erro']) $erro = $resultado['msg_erro'] ?: 'Erro ao criar atividade.';
        else {
            $_SESSION['atividade_feedback'] = [
                'sucesso' => 'Atividade criada com a política de frequência selecionada.',
                'avisos' => $resultado['corpo']['avisos'] ?? [],
            ];
            header('Location: atividades.php?evento_id=' . $idEvento);
            exit;
        }
    } elseif ($acao === 'vincular_pessoa' && $podeGerenciar) {
        $idAtividadePessoa = (int)($_POST['id_atividade'] ?? 0);
        $dadosPessoa = [
            'nome' => trim($_POST['pessoa_nome'] ?? ''),
            'organizacao' => trim($_POST['pessoa_organizacao'] ?? ''),
            'biografia' => trim($_POST['pessoa_biografia'] ?? ''),
            'fotoUrl' => trim($_POST['pessoa_foto'] ?? ''),
            'email' => trim($_POST['pessoa_email'] ?? ''),
            'papel' => $_POST['pessoa_papel'] ?? 'PALESTRANTE',
        ];
        $resultado = chamar_api('POST', "/atividades/{$idAtividadePessoa}/pessoas", $dadosPessoa, headers_autenticados());
        if ($resultado['erro']) $erro = $resultado['msg_erro'] ?: 'Não foi possível vincular a pessoa.';
        else $sucesso = 'Pessoa vinculada à programação.';
    } elseif ($acao === 'atualizar_pessoa' && $podeGerenciar) {
        $idAtividadePessoa = (int)($_POST['id_atividade'] ?? 0);
        $idPessoa = (int)($_POST['id_pessoa'] ?? 0);
        $dadosPessoa = [
            'nome' => trim($_POST['pessoa_nome'] ?? ''),
            'organizacao' => trim($_POST['pessoa_organizacao'] ?? ''),
            'biografia' => trim($_POST['pessoa_biografia'] ?? ''),
            'fotoUrl' => trim($_POST['pessoa_foto'] ?? ''),
            'email' => trim($_POST['pessoa_email'] ?? ''),
            'papel' => $_POST['pessoa_papel'] ?? '',
        ];
        $resultado = chamar_api('PUT', "/atividades/{$idAtividadePessoa}/pessoas/{$idPessoa}", $dadosPessoa, headers_autenticados());
        if ($resultado['erro']) $erro = $resultado['msg_erro'] ?: 'Não foi possível atualizar a pessoa.';
        else $sucesso = 'Dados da pessoa e papel na atividade atualizados.';
    } elseif ($acao === 'remover_pessoa' && $podeGerenciar) {
        $idAtividadePessoa = (int)($_POST['id_atividade'] ?? 0);
        $idPessoa = (int)($_POST['id_pessoa'] ?? 0);
        $resultado = chamar_api('DELETE', "/atividades/{$idAtividadePessoa}/pessoas/{$idPessoa}", null, headers_autenticados());
        if ($resultado['erro']) $erro = $resultado['msg_erro'] ?: 'Não foi possível remover o vínculo.';
        else $sucesso = 'Pessoa removida desta atividade.';
    } elseif ($acao === 'enviar_certificado_pessoa' && $podeGerenciar) {
        $idPessoaEnvio = (int)($_POST['id_pessoa'] ?? 0);
        $papelEnvio = strtoupper(trim($_POST['papel'] ?? ''));
        $resultado = chamar_api('POST', "/eventos/{$idEvento}/pessoas-programacao/{$idPessoaEnvio}/certificado/enviar-email?papel=" . rawurlencode($papelEnvio), [], headers_autenticados());
        if ($resultado['erro']) $erro = $resultado['msg_erro'] ?: 'Não foi possível enviar o certificado.';
        else $sucesso = $resultado['corpo']['mensagem'] ?? 'Solicitação de envio processada.';
    } elseif ($acao === 'excluir_atividade' && $podeGerenciar) {
        $idAtividadeExcluir = (int)($_POST['id_atividade'] ?? 0);
        $resultado = chamar_api('DELETE', "/atividades/{$idAtividadeExcluir}", null, headers_autenticados());
        if ($resultado['erro']) $erro = $resultado['msg_erro'] ?: 'Não foi possível excluir a atividade.';
        else $sucesso = 'Atividade excluída.';
    }
    if ($sucesso !== '') {
        $_SESSION['atividade_feedback'] = ['sucesso' => $sucesso, 'avisos' => []];
        header('Location: atividades.php?evento_id=' . $idEvento);
        exit;
    }
}

$filtrosAtividades = [];
foreach (['data', 'horaInicio', 'trilha', 'tipo', 'categoria', 'local'] as $nomeFiltro) {
    $valorFiltro = trim((string)($_GET[$nomeFiltro] ?? ''));
    if ($valorFiltro !== '') $filtrosAtividades[$nomeFiltro] = $valorFiltro;
}
$queryAtividades = http_build_query($filtrosAtividades);
$atividadesResp = chamar_api('GET', "/atividades/evento/{$idEvento}" . ($queryAtividades ? '?' . $queryAtividades : ''), null, headers_autenticados());
$atividades = $atividadesResp['erro'] ? [] : ($atividadesResp['corpo'] ?? []);
$formatarAtividade = static function ($valor, string $tipo = 'texto'): string {
    if (is_array($valor)) {
        if ($tipo === 'data') {
            $ano = $valor['year'] ?? $valor[0] ?? null;
            $mes = $valor['month'] ?? $valor[1] ?? null;
            $dia = $valor['day'] ?? $valor[2] ?? null;
            if (is_numeric($ano) && is_numeric($mes) && is_numeric($dia)) {
                return sprintf('%04d-%02d-%02d', (int) $ano, (int) $mes, (int) $dia);
            }
        }
        if ($tipo === 'hora') {
            $hora = $valor['hour'] ?? $valor[0] ?? null;
            $minuto = $valor['minute'] ?? $valor[1] ?? null;
            $segundo = $valor['second'] ?? $valor[2] ?? 0;
            if (is_numeric($hora) && is_numeric($minuto) && is_numeric($segundo)) {
                $texto = sprintf('%02d:%02d', (int) $hora, (int) $minuto);
                return (int) $segundo === 0 ? $texto : $texto . sprintf(':%02d', (int) $segundo);
            }
        }
        foreach (['nome', 'titulo', 'descricao', 'label', 'valor'] as $chave) {
            if (isset($valor[$chave]) && is_scalar($valor[$chave])) return (string) $valor[$chave];
        }
        return '';
    }
    return is_scalar($valor) ? (string) $valor : '';
};
$escaparAtividade = static fn($valor, string $tipo = 'texto'): string => htmlspecialchars(
    $formatarAtividade($valor, $tipo), ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8'
);
$pessoasResp = chamar_api('GET', "/eventos/{$idEvento}/pessoas-programacao", null, headers_autenticados());
$pessoasPorAtividade = [];
if (!$pessoasResp['erro']) {
    foreach (($pessoasResp['corpo'] ?? []) as $vinculo) {
        $pessoasPorAtividade[(int)($vinculo['idAtividade'] ?? 0)][] = $vinculo;
    }
}
$inscricaoEvento = null;
$selecionadas = [];
if ($idUsuario !== null) {
    $inscricoesResp = chamar_api('GET', "/inscricoes/eventos/usuario/{$idUsuario}", null, headers_autenticados());
    foreach (($inscricoesResp['corpo'] ?? []) as $item) {
        if ((int)($item['idEvento'] ?? 0) === $idEvento) { $inscricaoEvento = $item; break; }
    }
    if ($inscricaoEvento && empty($inscricaoEvento['cancelada'])) {
        $escolhidasResp = chamar_api('GET', "/inscricoes/evento/{$inscricaoEvento['id']}/atividades", null, headers_autenticados());
        foreach (($escolhidasResp['corpo'] ?? []) as $item) {
            if (empty($item['cancelada'])) $selecionadas[(int)$item['idAtividade']] = true;
        }
    }
}
$membroAtivo = $inscricaoEvento && empty($inscricaoEvento['cancelada']);
$inscricoesAbertas = !empty($evento['inscricoesAbertas']);
$somenteEvento = ($evento['modoInscricao'] ?? 'ESCOLHA_ATIVIDADES') === 'APENAS_EVENTO';

ob_start();
?>
<div class="secao-cabecalho">
    <div>
        <a href="eventos.php" class="text-muted">← Voltar aos Eventos</a>
        <h1 class="secao-titulo mt-sm">Atividades de <?= htmlspecialchars($evento['titulo'] ?? "Evento #{$idEvento}") ?></h1>
        <p class="secao-subtitulo">Inscreva-se no evento e escolha as atividades da sua agenda.</p>
    </div>
    <?php if ($podeGerenciar): ?>
        <button type="button" onclick="document.getElementById('form-nova-atividade').classList.toggle('d-none')" class="btn btn-primario">+ Nova Atividade</button>
    <?php endif; ?>
</div>

<?php if ($sucesso): ?><div class="alerta alerta-sucesso">✅ <?= htmlspecialchars($sucesso) ?></div><?php endif; ?>
<?php if ($erro): ?><div class="alerta alerta-erro">⚠️ <?= htmlspecialchars($erro) ?></div><?php endif; ?>
<?php if ($feedbackAtividade): ?>
    <?php if (!empty($feedbackAtividade['sucesso'])): ?><div class="alerta alerta-sucesso"><?= htmlspecialchars($feedbackAtividade['sucesso']) ?></div><?php endif; ?>
    <?php foreach (($feedbackAtividade['avisos'] ?? []) as $aviso): ?><div class="alerta alerta-aviso" role="status"><?= htmlspecialchars($aviso) ?></div><?php endforeach; ?>
<?php endif; ?>

<?php if (!$idUsuario): ?>
    <div class="card"><p>Entre na sua conta para se inscrever e montar sua agenda.</p><a class="btn btn-primario" href="login.php">Entrar</a></div>
<?php elseif (!$membroAtivo): ?>
    <div class="card mb-md">
        <p>Primeiro, faça sua inscrição no evento. Depois, as atividades disponíveis aparecerão para você escolher.</p>
        <?php if ($inscricoesAbertas): ?>
            <form method="POST"><input type="hidden" name="acao" value="inscrever_evento"><button class="btn btn-sucesso" type="submit">Inscrever-se no evento</button></form>
        <?php else: ?><p class="text-muted">As inscrições para este evento estão fechadas.</p><?php endif; ?>
    </div>
<?php else: ?>
    <div class="card mb-md">
        <div class="alerta alerta-sucesso">Você está inscrito no evento. Marque as atividades que deseja incluir na sua agenda.</div>
        <?php if ($somenteEvento): ?>
            <p class="text-muted">Este evento não exige a escolha prévia de atividades. No local, faça o check-in de cada atividade conforme a regra definida pelo organizador.</p>
        <?php else: ?>
            <p class="text-muted">No dia da atividade, leia com a câmera do celular o QR temporário exibido pelo organizador e confirme sua presença no formulário.</p>
        <?php endif; ?>
    </div>
<?php endif; ?>

<?php if ($podeGerenciar && $atividades): ?>
<details class="card mb-md">
    <summary><strong>Adicionar pessoa à programação</strong></summary>
    <form method="POST" class="mt-md">
        <input type="hidden" name="acao" value="vincular_pessoa">
        <div class="form-linha">
            <div class="form-grupo"><label>Atividade</label><select name="id_atividade" required><?php foreach ($atividades as $atividade): ?><option value="<?= (int)$atividade['id'] ?>"><?= htmlspecialchars($atividade['nome'] ?? 'Atividade') ?></option><?php endforeach; ?></select></div>
            <div class="form-grupo"><label>Nome</label><input name="pessoa_nome" required maxlength="160"></div>
            <div class="form-grupo"><label>Papel</label><select name="pessoa_papel"><option value="PALESTRANTE">Palestrante</option><option value="APRESENTADOR">Apresentador</option><option value="RESPONSAVEL">Responsável</option></select></div>
        </div>
        <div class="form-linha">
            <div class="form-grupo"><label>Organização</label><input name="pessoa_organizacao" maxlength="160"></div>
            <div class="form-grupo"><label>E-mail para certificados</label><input type="email" name="pessoa_email" maxlength="254"></div>
            <div class="form-grupo"><label>Foto (URL)</label><input type="url" name="pessoa_foto" maxlength="500"></div>
        </div>
        <div class="form-grupo"><label>Biografia</label><textarea name="pessoa_biografia" rows="3" maxlength="2000"></textarea></div>
        <button class="btn btn-secundario" type="submit">Adicionar à programação</button>
    </form>
</details>
<?php endif; ?>

<?php if ($podeGerenciar): ?>
<div id="form-nova-atividade" class="card mb-md d-none">
    <h2 class="card-titulo">Criar atividade</h2>
    <form method="POST" action="atividades.php?evento_id=<?= $idEvento ?>">
        <input type="hidden" name="acao" value="criar_atividade">
        <div class="form-linha">
            <div class="form-grupo"><label>Nome *</label><input name="nome" required></div>
        </div>
        <div class="form-grupo"><label>Descrição</label><textarea name="descricao" rows="3" maxlength="4000"></textarea></div>
        <div class="form-linha-3">
            <div class="form-grupo"><label>Data *</label><input type="date" name="data" required></div>
            <div class="form-grupo"><label>Início *</label><input type="time" name="hora_inicio" required></div>
            <div class="form-grupo"><label>Fim *</label><input type="time" name="hora_fim" required></div>
        </div>
        <div class="form-linha">
            <div class="form-grupo"><label>Trilha</label><input name="trilha_nome" placeholder="Ex.: Desenvolvimento Web"></div>
            <div class="form-grupo"><label>Local cadastrado</label><select name="local_id"><option value="0">A definir</option><?php foreach ($locais as $local): ?><option value="<?= (int)$local['id'] ?>"><?= htmlspecialchars($local['nome'] ?? '') ?></option><?php endforeach; ?></select><?php if (!$locais): ?><small class="text-muted">Um administrador precisa cadastrar locais antes de associá-los.</small><?php endif; ?></div>
        </div>
        <div class="form-linha">
            <div class="form-grupo"><label>Tipo de atividade</label><input name="tipo" list="tipos-atividade" value="Palestra" required><datalist id="tipos-atividade"><?php foreach (['Palestra', 'Minicurso', 'Oficina', 'Mesa-redonda', 'Apresentação oral', 'Pôster', 'Produto'] as $tipo): ?><option value="<?= htmlspecialchars($tipo) ?>"><?php endforeach; ?></datalist></div>
            <div class="form-grupo"><label>Categoria</label><input name="categoria" placeholder="Ex.: Tecnologia, Saúde, Cultura"></div>
            <div class="form-grupo"><label>Capacidade da atividade (0 = ilimitada)</label><input type="number" name="vagas" min="0" value="0"></div>
            <div class="form-grupo"><label>Critério de presença *</label>
                <select name="tipoFrequencia" required>
                    <option value="CHECKIN">Check-in único por QR</option>
                    <option value="ENTRADA_SAIDA">Entrada e saída por QR</option>
                    <option value="MANUAL">Validação manual pelo organizador</option>
                </select>
            </div>
            <div class="form-grupo"><label>Identificação no check-in *</label>
                <select name="metodoIdentificacaoCheckin" required>
                    <option value="QR">QR Code</option>
                    <option value="NOME_CPF">Busca por nome ou CPF</option>
                </select>
            </div>
        </div>
        <button type="submit" class="btn btn-sucesso">Salvar atividade</button>
    </form>
</div>
<?php endif; ?>

<?php if ($atividadesResp['erro']): ?>
    <div class="alerta alerta-erro"><?= htmlspecialchars($atividadesResp['msg_erro']) ?></div>
<?php elseif (empty($atividades)): ?>
    <div class="card"><p class="text-muted">Ainda não há atividades cadastradas para este evento.</p></div>
<?php else: ?>
    <form method="GET" action="atividades.php" class="card mb-md">
        <h2>Filtrar programação</h2>
        <input type="hidden" name="evento_id" value="<?= $idEvento ?>">
        <div class="form-linha-3">
            <div class="form-grupo"><label for="filtro-data">Data</label><input type="date" id="filtro-data" name="data" value="<?= htmlspecialchars($filtrosAtividades['data'] ?? '') ?>"></div>
            <div class="form-grupo"><label for="filtro-tipo">Tipo</label><input type="search" id="filtro-tipo" name="tipo" value="<?= htmlspecialchars($filtrosAtividades['tipo'] ?? '') ?>" placeholder="Palestra, oficina..."></div>
            <div class="form-grupo"><label for="filtro-categoria">Categoria</label><input type="search" id="filtro-categoria" name="categoria" value="<?= htmlspecialchars($filtrosAtividades['categoria'] ?? '') ?>" placeholder="Tecnologia, cultura..."></div>
            <div class="form-grupo"><label for="filtro-trilha">Trilha</label><input type="search" id="filtro-trilha" name="trilha" value="<?= htmlspecialchars($filtrosAtividades['trilha'] ?? '') ?>" placeholder="Nome da trilha"></div>
        </div>
        <div class="form-linha">
            <div class="form-grupo"><label for="filtro-local">Local</label><input type="search" id="filtro-local" name="local" value="<?= htmlspecialchars($filtrosAtividades['local'] ?? '') ?>" placeholder="Sala ou endereço"></div>
            <div class="form-grupo"><label for="filtro-horario">Horário a partir de</label><input type="time" id="filtro-horario" name="horaInicio" value="<?= htmlspecialchars($filtrosAtividades['horaInicio'] ?? '') ?>"></div>
        </div>
        <button class="btn btn-primario" type="submit">Aplicar filtros</button>
        <a class="btn btn-secundario" href="atividades.php?evento_id=<?= $idEvento ?>">Limpar</a>
        <p id="resultado-filtros" class="text-muted" aria-live="polite"></p>
    </form>
    <?php if ($membroAtivo): ?>
    <form method="POST" action="atividades.php?evento_id=<?= $idEvento ?>" class="card agenda-form">
        <input type="hidden" name="acao" value="salvar_atividades">
        <input type="hidden" name="id_inscricao_evento" value="<?= (int)$inscricaoEvento['id'] ?>">
        <div id="aviso-conflito-agenda" class="alerta alerta-aviso d-none" role="status"></div>
        <div class="tabela-responsiva"><table class="tabela">
        <thead><tr><?php if (!$somenteEvento): ?><th>Escolher</th><?php endif; ?><th>Atividade</th><th>Tipo</th><th>Categoria</th><th>Trilha</th><th>Local</th><th>Data</th><th>Horário</th><th>Presença</th><th>Programação</th><th>Avaliação</th><th>Vagas restantes</th><?php if ($podeGerenciar): ?><th>Ações</th><?php endif; ?></tr></thead>
            <tbody><?php foreach ($atividades as $atividade):
                $idAtividade = (int)($atividade['id'] ?? 0);
                $limite = !empty($atividade['controlaVagas']) && (int)($atividade['vagas'] ?? 0) <= 0;
                $tipoPresenca = $atividade['tipoFrequencia'] ?? 'CHECKIN';
                $nomeLocalLinha = $atividade['local']['nome'] ?? $atividade['localNome'] ?? '';
                $nomeTrilhaLinha = $atividade['trilha']['nome'] ?? '';
            ?>
                <tr class="linha-programacao" data-data="<?= $escaparAtividade($atividade['data'] ?? '', 'data') ?>" data-tipo="<?= $escaparAtividade(strtolower($atividade['tipo'] ?? '')) ?>" data-categoria="<?= $escaparAtividade(strtolower($atividade['categoria'] ?? '')) ?>" data-trilha="<?= $escaparAtividade(strtolower($nomeTrilhaLinha)) ?>" data-local="<?= $escaparAtividade(strtolower($nomeLocalLinha)) ?>" data-hora="<?= $escaparAtividade($atividade['horaInicio'] ?? '', 'hora') ?>" data-hora-fim="<?= $escaparAtividade($atividade['horaFim'] ?? '', 'hora') ?>">
                    <?php if (!$somenteEvento): ?><td><input type="checkbox" name="ids_atividades[]" value="<?= $idAtividade ?>" <?= isset($selecionadas[$idAtividade]) ? 'checked' : '' ?> <?= $limite && !isset($selecionadas[$idAtividade]) ? 'disabled' : '' ?> aria-label="Selecionar atividade"></td><?php endif; ?>
                    <td><strong><?= $escaparAtividade($atividade['nome'] ?? 'Atividade') ?></strong><?php if (!empty($atividade['descricao'])): ?><br><small><?= nl2br($escaparAtividade($atividade['descricao'])) ?></small><?php endif; ?></td>
                    <td><?= $escaparAtividade($atividade['tipo'] ?? '—') ?></td>
                    <td><?= $escaparAtividade($atividade['categoria'] ?? '—') ?></td>
                    <td><?= $escaparAtividade($nomeTrilhaLinha ?: '—') ?></td>
                    <td><?= $escaparAtividade($nomeLocalLinha ?: '—') ?></td>
                    <td><?= $escaparAtividade($atividade['data'] ?? '—', 'data') ?></td>
                    <td><?= $escaparAtividade($atividade['horaInicio'] ?? '—', 'hora') ?>–<?= $escaparAtividade($atividade['horaFim'] ?? '—', 'hora') ?></td>
                    <td><?= htmlspecialchars(($atividade['metodoIdentificacaoCheckin'] ?? 'QR') === 'QR' ? $tipoPresenca . ' · QR' : 'Busca por nome/CPF') ?></td>
            <td><?php foreach (($pessoasPorAtividade[$idAtividade] ?? []) as $vinculo): $pessoa = $vinculo['pessoa'] ?? []; $papelVinculo = $vinculo['papel'] ?? ''; ?><div class="speaker-card"><?php if (!empty($pessoa['fotoUrl']) && preg_match('/^https?:\/\//i', $pessoa['fotoUrl'])): ?><img class="speaker-avatar" src="<?= htmlspecialchars($pessoa['fotoUrl']) ?>" alt=""><?php else: ?><span class="speaker-avatar" aria-hidden="true">👤</span><?php endif; ?><div><strong><?= htmlspecialchars($pessoa['nome'] ?? '') ?></strong> <small>(<?= htmlspecialchars($papelVinculo) ?>)</small><?php if (!empty($pessoa['organizacao'])): ?><br><small><?= htmlspecialchars($pessoa['organizacao']) ?></small><?php endif; ?><?php if (!empty($pessoa['biografia'])): ?><p><?= nl2br(htmlspecialchars($pessoa['biografia'])) ?></p><?php endif; ?><?php if ($podeGerenciar && !empty($pessoa['id'])): ?><a href="editar_pessoa.php?evento_id=<?= $idEvento ?>&atividade_id=<?= $idAtividade ?>&pessoa_id=<?= (int)$pessoa['id'] ?>">Editar vínculo</a><?php endif; ?><?php if ($podeGerenciar && $eventoEncerrado && !empty($evento['certificado']) && in_array($papelVinculo, ['PALESTRANTE', 'APRESENTADOR'], true) && !empty($pessoa['id'])): ?><a href="atividades.php?evento_id=<?= $idEvento ?>&certificado_pessoa=<?= (int)$pessoa['id'] ?>&papel=<?= rawurlencode($papelVinculo) ?>">Baixar certificado</a><?php if (!empty($pessoa['email'])): ?> · <form method="POST" class="inline-form"><input type="hidden" name="acao" value="enviar_certificado_pessoa"><input type="hidden" name="id_pessoa" value="<?= (int)$pessoa['id'] ?>"><input type="hidden" name="papel" value="<?= htmlspecialchars($papelVinculo) ?>"><button type="submit" class="link-button">Enviar por e-mail</button></form><?php endif; ?><?php endif; ?></div></div><?php endforeach; ?></td>
                    <td><a href="avaliacoes.php?atividade_id=<?= $idAtividade ?>">Abrir</a></td>
                    <td><?= !empty($atividade['controlaVagas']) ? (int)($atividade['vagas'] ?? 0) : 'Ilimitadas' ?></td>
                    <?php if ($podeGerenciar): ?><td><a href="editar_atividade.php?id=<?= $idAtividade ?>">Editar</a> · <a href="qr_atividade.php?id=<?= $idAtividade ?>">Exibir QR</a> · <a href="colaboradores.php?atividade_id=<?= $idAtividade ?>">Colaboradores</a> · <a href="presencas.php?atividade_id=<?= $idAtividade ?>">Presenças</a><form method="POST" class="inline-form" onsubmit="return confirm('Excluir esta atividade? Só será possível se ainda não houver inscrições.');"><input type="hidden" name="acao" value="excluir_atividade"><input type="hidden" name="id_atividade" value="<?= $idAtividade ?>"><button class="btn btn-perigo" type="submit">Excluir</button></form></td><?php endif; ?>
                </tr>
            <?php endforeach; ?></tbody>
        </table></div>
        <p class="text-muted mt-sm">Participantes não podem escolher atividades com horários sobrepostos. O sistema avisa sobre colisões de sala, mas permite salvar para o organizador avaliar.</p>
        <?php if (!$somenteEvento): ?><button class="btn btn-primario mt-sm" type="submit">Salvar minha agenda</button><?php else: ?><p class="text-muted mt-sm">A inscrição é somente no evento; a presença será associada à atividade no primeiro check-in autorizado.</p><?php endif; ?>
    </form>
    <?php else: ?>
    <div class="card"><div class="tabela-responsiva"><table class="tabela">
        <thead><tr><th>Atividade</th><th>Tipo</th><th>Categoria</th><th>Trilha</th><th>Local</th><th>Data</th><th>Horário</th><th>Presença</th><th>Programação</th><th>Avaliação</th><th>Vagas</th><?php if ($podeGerenciar): ?><th>Ações</th><?php endif; ?></tr></thead>
        <tbody><?php foreach ($atividades as $atividade): $nomeLocalLinha = $atividade['local']['nome'] ?? $atividade['localNome'] ?? ''; $nomeTrilhaLinha = $atividade['trilha']['nome'] ?? ''; ?><tr class="linha-programacao" data-data="<?= $escaparAtividade($atividade['data'] ?? '', 'data') ?>" data-tipo="<?= $escaparAtividade(strtolower($atividade['tipo'] ?? '')) ?>" data-categoria="<?= $escaparAtividade(strtolower($atividade['categoria'] ?? '')) ?>" data-trilha="<?= $escaparAtividade(strtolower($nomeTrilhaLinha)) ?>" data-local="<?= $escaparAtividade(strtolower($nomeLocalLinha)) ?>" data-hora="<?= $escaparAtividade($atividade['horaInicio'] ?? '', 'hora') ?>">
            <td><?= $escaparAtividade($atividade['nome'] ?? '—') ?><?php if (!empty($atividade['descricao'])): ?><br><small><?= nl2br($escaparAtividade($atividade['descricao'])) ?></small><?php endif; ?></td><td><?= $escaparAtividade($atividade['tipo'] ?? '—') ?></td><td><?= $escaparAtividade($atividade['categoria'] ?? '—') ?></td><td><?= $escaparAtividade($nomeTrilhaLinha ?: '—') ?></td><td><?= $escaparAtividade($nomeLocalLinha ?: '—') ?></td><td><?= $escaparAtividade($atividade['data'] ?? '—', 'data') ?></td>
            <td><?= $escaparAtividade($atividade['horaInicio'] ?? '—', 'hora') ?>–<?= $escaparAtividade($atividade['horaFim'] ?? '—', 'hora') ?></td>
            <td><?= htmlspecialchars(($atividade['metodoIdentificacaoCheckin'] ?? 'QR') === 'QR' ? ($atividade['tipoFrequencia'] ?? 'CHECKIN') . ' · QR' : 'Busca por nome/CPF') ?></td>
            <td><?php foreach (($pessoasPorAtividade[(int)($atividade['id'] ?? 0)] ?? []) as $vinculo): $pessoa = $vinculo['pessoa'] ?? []; $papelVinculo = $vinculo['papel'] ?? ''; ?><div><?= htmlspecialchars($pessoa['nome'] ?? '') ?> <small>(<?= htmlspecialchars($papelVinculo) ?>)</small><?php if ($podeGerenciar && !empty($pessoa['id'])): ?> · <a href="editar_pessoa.php?evento_id=<?= $idEvento ?>&atividade_id=<?= (int)($atividade['id'] ?? 0) ?>&pessoa_id=<?= (int)$pessoa['id'] ?>">Editar vínculo</a><?php endif; ?><?php if ($podeGerenciar && $eventoEncerrado && !empty($evento['certificado']) && in_array($papelVinculo, ['PALESTRANTE', 'APRESENTADOR'], true) && !empty($pessoa['id'])): ?> — <a href="atividades.php?evento_id=<?= $idEvento ?>&certificado_pessoa=<?= (int)$pessoa['id'] ?>&papel=<?= rawurlencode($papelVinculo) ?>">Baixar certificado</a><?php endif; ?></div><?php endforeach; ?></td>
            <td><a href="avaliacoes.php?atividade_id=<?= (int)($atividade['id'] ?? 0) ?>">Abrir</a></td>
            <td><?= !empty($atividade['controlaVagas']) ? (int)($atividade['vagas'] ?? 0) : 'Ilimitadas' ?></td>
            <?php if ($podeGerenciar): ?><td><a href="editar_atividade.php?id=<?= (int)($atividade['id'] ?? 0) ?>">Editar</a> · <a href="qr_atividade.php?id=<?= (int)($atividade['id'] ?? 0) ?>">Exibir QR</a> · <a href="colaboradores.php?atividade_id=<?= (int)($atividade['id'] ?? 0) ?>">Colaboradores</a> · <a href="presencas.php?atividade_id=<?= (int)($atividade['id'] ?? 0) ?>">Presenças</a><form method="POST" class="inline-form" onsubmit="return confirm('Excluir esta atividade? Só será possível se ainda não houver inscrições.');"><input type="hidden" name="acao" value="excluir_atividade"><input type="hidden" name="id_atividade" value="<?= (int)($atividade['id'] ?? 0) ?>"><button class="btn btn-perigo" type="submit">Excluir</button></form></td><?php endif; ?>
        </tr><?php endforeach; ?></tbody>
    </table></div></div>
    <?php endif; ?>
<?php endif; ?>

<script>
(() => {
    const filtros = {
        data: document.getElementById('filtro-data'),
        tipo: document.getElementById('filtro-tipo'),
        categoria: document.getElementById('filtro-categoria'),
        trilha: document.getElementById('filtro-trilha'),
        local: document.getElementById('filtro-local'),
        horario: document.getElementById('filtro-horario')
    };
    const linhas = [...document.querySelectorAll('.linha-programacao')];
    const resultado = document.getElementById('resultado-filtros');
    function aplicar() {
        let visiveis = 0;
        for (const linha of linhas) {
            const corresponde = (!filtros.data?.value || linha.dataset.data === filtros.data.value)
                && (!filtros.tipo?.value || linha.dataset.tipo.includes(filtros.tipo.value.toLocaleLowerCase()))
                && (!filtros.categoria?.value || linha.dataset.categoria.includes(filtros.categoria.value.toLocaleLowerCase()))
                && (!filtros.trilha?.value || linha.dataset.trilha.includes(filtros.trilha.value.toLocaleLowerCase()))
                && (!filtros.local?.value || linha.dataset.local.includes(filtros.local.value.toLocaleLowerCase()))
                && (!filtros.horario?.value || linha.dataset.hora >= filtros.horario.value);
            linha.hidden = !corresponde;
            if (corresponde) visiveis++;
        }
        if (resultado) resultado.textContent = `${visiveis} atividade(s) na programação filtrada.`;
    }
    Object.values(filtros).forEach(campo => campo?.addEventListener('input', aplicar));
    const agenda = document.querySelector('.agenda-form');
    const avisoConflito = document.getElementById('aviso-conflito-agenda');
    if (agenda && avisoConflito) {
        const minutos = valor => {
            const [h, m] = (valor || '00:00').split(':').map(Number);
            return h * 60 + m;
        };
        const checarConflitos = () => {
            const selecionadas = [...agenda.querySelectorAll('input[name="ids_atividades[]"]:checked')]
                .map(campo => campo.closest('tr'));
            const conflitantes = new Set();
            for (let i = 0; i < selecionadas.length; i++) {
                for (let j = i + 1; j < selecionadas.length; j++) {
                    const a = selecionadas[i], b = selecionadas[j];
                    if (a.dataset.data !== b.dataset.data) continue;
                    let aFim = minutos(a.dataset.horaFim), bFim = minutos(b.dataset.horaFim);
                    const aInicio = minutos(a.dataset.hora), bInicio = minutos(b.dataset.hora);
                    if (aFim < aInicio) aFim += 1440;
                    if (bFim < bInicio) bFim += 1440;
                    if (aInicio < bFim && bInicio < aFim) { conflitantes.add(a); conflitantes.add(b); }
                }
            }
            document.querySelectorAll('.linha-programacao').forEach(linha => linha.classList.toggle('conflito-horario', conflitantes.has(linha)));
            avisoConflito.classList.toggle('d-none', conflitantes.size === 0);
            avisoConflito.textContent = conflitantes.size
                ? 'Há atividades selecionadas em horários sobrepostos. Desmarque uma delas para salvar sua agenda.' : '';
        };
        agenda.querySelectorAll('input[name="ids_atividades[]"]').forEach(campo => campo.addEventListener('change', checarConflitos));
        agenda.addEventListener('submit', evento => {
            if (agenda.querySelectorAll('input[name="ids_atividades[]"]:checked').length === 0 && !<?= $somenteEvento ? 'true' : 'false' ?>) {
                evento.preventDefault();
                avisoConflito.classList.remove('d-none');
                avisoConflito.textContent = 'Selecione ao menos uma atividade para salvar sua agenda.';
            }
        });
        checarConflitos();
    }
})();
</script>

<?php
$conteudo = ob_get_clean();
$titulo = 'Atividades do Evento';
$paginaAtiva = 'eventos';
include __DIR__ . '/layout.php';
