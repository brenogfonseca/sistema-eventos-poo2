<?php
require_once __DIR__ . '/api_service.php';
exigir_login();
$res=chamar_api('GET','/eventos',null,headers_autenticados());
$eventos=$res['erro']?[]:($res['corpo']??[]); $erro=$res['erro']?($res['msg_erro']??''):'';
ob_start(); ?>
<header class="secao-cabecalho"><div><h1 class="secao-titulo">Painel do sistema</h1><p class="secao-subtitulo">Acesse as telas de inscrição, programação, presença, avaliações e gestão.</p></div><a class="btn btn-primario" href="criar_evento.php">+ Criar evento</a></header>
<?php if($erro): ?><div class="alerta alerta-erro"><?=htmlspecialchars($erro)?></div><?php endif; ?>
<div class="grid-eventos">
<?php foreach($eventos as $evento): $id=(int)($evento['id']??0); $organiza=eh_administrador()||in_array(id_usuario_logado(),$evento['organizadoresIds']??[]); $acts=chamar_api('GET',"/atividades/evento/{$id}",null,headers_autenticados()); $atividades=$acts['erro']?[]:($acts['corpo']??[]); ?>
<section class="card"><h2><?=htmlspecialchars($evento['titulo']??"Evento #{$id}")?></h2><p><?=htmlspecialchars($evento['descricao']??'')?></p><p><?=htmlspecialchars($evento['inicio']??'')?> – <?=htmlspecialchars($evento['fim']??'')?></p>
<div class="acoes-painel"><a class="btn btn-secundario" href="atividades.php?evento_id=<?=$id?>">Programação e inscrição</a><?php if($organiza): ?><a class="btn btn-secundario" href="editar_evento.php?id=<?=$id?>">Editar evento</a><a class="btn btn-secundario" href="relatorios.php?evento_id=<?=$id?>">Relatórios</a><?php endif; ?></div>
<?php if($atividades): ?><h3>Atividades</h3><div class="tabela-responsiva"><table class="tabela"><thead><tr><th>Atividade</th><th>Horário</th><th>Telas</th></tr></thead><tbody><?php foreach($atividades as $a): $aid=(int)($a['id']??0); ?><tr><td><?=htmlspecialchars($a['nome']??'Atividade')?></td><td><?=htmlspecialchars(($a['data']??'').' '.($a['horaInicio']??'').'–'.($a['horaFim']??''))?></td><td><a href="avaliacoes.php?atividade_id=<?=$aid?>">Avaliação</a><?php if($organiza): ?> · <a href="qr_atividade.php?id=<?=$aid?>">QR de presença</a> · <a href="presencas.php?atividade_id=<?=$aid?>">Presenças</a> · <a href="colaboradores.php?atividade_id=<?=$aid?>">Colaboradores</a> · <a href="editar_atividade.php?id=<?=$aid?>">Editar</a><?php endif; ?></td></tr><?php endforeach; ?></tbody></table></div><?php else: ?><p class="text-muted">Nenhuma atividade cadastrada.</p><?php endif; ?>
</section><?php endforeach; ?>
</div>
<?php if(!$eventos && !$erro): ?><section class="card text-center"><h2>Comece pelo seu primeiro evento</h2><p>Depois você poderá cadastrar atividades, configurar vagas e frequência e disponibilizar as outras telas.</p><a href="criar_evento.php" class="btn btn-primario">Criar evento</a></section><?php endif; ?>
<?php $conteudo=ob_get_clean(); $titulo='Painel'; $paginaAtiva='painel'; include __DIR__.'/layout.php';
