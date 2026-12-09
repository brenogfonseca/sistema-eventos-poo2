package br.ueg.eventos.application.service.relatorio;

import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;

import br.ueg.eventos.application.port.in.relatorio.ExportarRelatorioPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.RelatorioRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.application.port.out.VinculoOrganizadorRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Perfil;
import br.ueg.eventos.domain.model.Frequencia;
import br.ueg.eventos.domain.model.TipoFrequenciaEnum;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public final class ExportarRelatorioService implements ExportarRelatorioPort {
    private final EventoRepositoryPort eventos;
    private final UsuarioRepositoryPort usuarios;
    private final VinculoOrganizadorRepositoryPort organizadores;
    private final RelatorioRepositoryPort relatorios;

    public ExportarRelatorioService(EventoRepositoryPort eventos,
                                    UsuarioRepositoryPort usuarios,
                                    VinculoOrganizadorRepositoryPort organizadores,
                                    RelatorioRepositoryPort relatorios) {
        this.eventos = eventos;
        this.usuarios = usuarios;
        this.organizadores = organizadores;
        this.relatorios = relatorios;
    }

    @Override
    public String inscricoesCsv(Long idEvento, Integer idExecutor) {
        RelatorioInscricoes r = consultarInscricoes(idEvento, idExecutor);
        StringBuilder csv = new StringBuilder("\uFEFFevento,inscricao_id,participante,email,situacao,atividades\r\n");
        for (LinhaInscricao linha : r.inscritos()) csv(csv, r.evento(), linha.idInscricao(), linha.participante(),
                linha.email(), linha.situacao(), String.join("; ", linha.atividades()));
        csv(csv, r.evento(), "TOTAL", "", "", r.inscricoesAtivas() + " ativas / " + r.totalInscricoes() + " no total", "");
        for (ContagemAtividade a : r.atividades()) csv(csv, r.evento(), a.idAtividade(), a.atividade(),
                "", a.inscritosAtivos() + " ativos / " + a.totalInscritos() + " no total", "");
        return csv.toString();
    }

    @Override
    public String frequenciasCsv(Long idEvento, Integer idExecutor) {
        RelatorioFrequencias r = consultarFrequencias(idEvento, idExecutor);
        StringBuilder csv = new StringBuilder("\uFEFFevento,inscricao_evento_id,inscricao_atividade_id,participante,email,atividade,data_hora_local,origem,responsavel,tipo,presente,frequencia_validada,situacao\r\n");
        for (LinhaFrequencia linha : r.frequencias()) csv(csv, r.evento(), linha.idInscricaoEvento(),
                linha.idInscricaoAtividade(), linha.participante(), linha.email(), linha.atividade(),
                linha.dataHora(), linha.origem(), linha.responsavel(), linha.tipo(),
                linha.presenteNaMarcacao() ? "SIM" : "NÃO", linha.presencaValidada() ? "SIM" : "NÃO", linha.situacao());
        return csv.toString();
    }

    @Override public RelatorioInscricoes consultarInscricoes(Long idEvento, Integer idExecutor) {
        autorizar(idEvento, idExecutor);
        List<RelatorioRepositoryPort.InscricaoLinha> fonte = relatorios.listarInscricoes(idEvento);
        Map<Long, GrupoInscricao> porInscricao = new LinkedHashMap<>();
        Map<Long, ContagemMutable> contagemAtividades = new LinkedHashMap<>();
        for (var linha : fonte) {
            GrupoInscricao grupo = porInscricao.computeIfAbsent(linha.idInscricaoEvento(),
                    id -> new GrupoInscricao(id, linha.nome(), linha.email(), linha.tituloEvento(), linha.canceladaEvento()));
            if (linha.idAtividade() != null && !linha.canceladaAtividade()) {
                grupo.atividades.add(linha.nomeAtividade());
                ContagemMutable contagem = contagemAtividades.computeIfAbsent(linha.idAtividade(),
                        id -> new ContagemMutable(id, linha.nomeAtividade()));
                contagem.inscritos.add(linha.idInscricaoEvento());
                if (!linha.canceladaEvento()) contagem.ativos.add(linha.idInscricaoEvento());
            }
        }
        String titulo = fonte.isEmpty() ? eventos.buscarPorId(idEvento).map(e -> e.getTitulo()).orElse("")
                : fonte.get(0).tituloEvento();
        List<LinhaInscricao> inscritos = porInscricao.values().stream()
                .map(g -> new LinhaInscricao(g.id, g.nome, g.email, g.cancelada ? "CANCELADA" : "ATIVA", List.copyOf(g.atividades)))
                .toList();
        long ativas = porInscricao.values().stream().filter(g -> !g.cancelada).count();
        List<ContagemAtividade> atividadesResumo = contagemAtividades.values().stream()
                .map(c -> new ContagemAtividade(c.id, c.nome, c.inscritos.size(), c.ativos.size())).toList();
        return new RelatorioInscricoes(idEvento, titulo, porInscricao.size(), ativas, atividadesResumo, inscritos);
    }

    @Override public RelatorioFrequencias consultarFrequencias(Long idEvento, Integer idExecutor) {
        autorizar(idEvento, idExecutor);
        List<RelatorioRepositoryPort.FrequenciaLinha> fonte = relatorios.listarFrequencias(idEvento);
        Map<Long, List<RelatorioRepositoryPort.FrequenciaLinha>> grupos = new LinkedHashMap<>();
        for (var linha : fonte) grupos.computeIfAbsent(linha.idInscricaoAtividade(), ignorado -> new ArrayList<>()).add(linha);
        List<LinhaFrequencia> registros = new ArrayList<>();
        DateTimeFormatter formato = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (List<RelatorioRepositoryPort.FrequenciaLinha> grupo : grupos.values()) {
            var primeira = grupo.get(0);
            List<Frequencia> historico = grupo.stream().filter(l -> l.idFrequencia() != null)
                    .map(l -> new Frequencia(Math.toIntExact(l.idFrequencia()), l.dataHora(), l.origem(),
                            l.idResponsavel() == null ? null : Math.toIntExact(l.idResponsavel()), l.presente(),
                            Math.toIntExact(l.idInscricaoAtividade()), l.tipo())).toList();
            boolean validada = false;
            try { validada = TipoFrequenciaEnum.valueOf(primeira.tipoFrequencia()).politica().estaValidada(historico); }
            catch (RuntimeException ignored) { }
            ZoneId zona = ZoneId.of(primeira.fusoHorario());
            if (historico.isEmpty()) {
                registros.add(new LinhaFrequencia(primeira.idInscricaoEvento(), primeira.idInscricaoAtividade(),
                        primeira.nome(), primeira.email(), primeira.nomeAtividade(), null, "SEM_REGISTRO", "—",
                        primeira.tipoFrequencia(), false, false, "Sem marcação de frequência"));
                continue;
            }
            for (var linha : grupo) {
                if (linha.idFrequencia() == null) continue;
                String local = linha.dataHora().atZone(zona).format(formato);
                registros.add(new LinhaFrequencia(linha.idInscricaoEvento(), linha.idInscricaoAtividade(),
                        linha.nome(), linha.email(), linha.nomeAtividade(), local, linha.origem(),
                        linha.nomeResponsavel() == null ? "Participante / QR" : linha.nomeResponsavel(),
                        linha.tipo(), linha.presente(), validada, validada ? "Presença validada" : "Presença não validada"));
            }
        }
        String titulo = fonte.isEmpty() ? eventos.buscarPorId(idEvento).map(e -> e.getTitulo()).orElse("")
                : fonte.get(0).tituloEvento();
        return new RelatorioFrequencias(idEvento, titulo, registros.size(), List.copyOf(registros));
    }

    private void csv(StringBuilder saida, Object... valores) {
        for (int i=0; i<valores.length; i++) {
            if (i>0) saida.append(',');
            String valor = valores[i] == null ? "" : String.valueOf(valores[i]);
            if (!valor.isEmpty() && "=+-@".indexOf(valor.charAt(0)) >= 0) valor = "'" + valor;
            saida.append('"').append(valor.replace("\"", "\"\"")).append('"');
        }
        saida.append("\r\n");
    }

    private static final class GrupoInscricao {
        final long id; final String nome; final String email; final String titulo; final boolean cancelada;
        final LinkedHashSet<String> atividades = new LinkedHashSet<>();
        GrupoInscricao(long id, String nome, String email, String titulo, boolean cancelada) {
            this.id=id; this.nome=nome; this.email=email; this.titulo=titulo; this.cancelada=cancelada;
        }
    }
    private static final class ContagemMutable {
        final long id; final String nome; final java.util.Set<Long> inscritos=new java.util.HashSet<>();
        final java.util.Set<Long> ativos=new java.util.HashSet<>();
        ContagemMutable(long id, String nome) { this.id=id; this.nome=nome; }
    }

    private void autorizar(Long idEvento, Integer idExecutor) {
        if (idEvento == null || idEvento <= 0 || idExecutor == null || idExecutor <= 0) {
            throw new RegraNegocioException("Evento e usuário autenticado devem ser válidos.");
        }
        eventos.buscarPorId(idEvento).orElseThrow(() -> new RecursoNaoEncontradoException("Evento não encontrado."));
        var usuario = usuarios.buscarPorId(idExecutor)
                .orElseThrow(() -> new AcessoNegadoException("Usuário autenticado não encontrado."));
        if (usuario.getPerfil() == Perfil.ADMINISTRADOR) return;
        try {
            if (organizadores.buscarPorUsuarioEEvento(idExecutor, Math.toIntExact(idEvento)).isPresent()) return;
        } catch (ArithmeticException ignored) {
            // IDs fora do limite do vínculo não autorizam o acesso.
        }
        throw new AcessoNegadoException("Somente organizadores do evento podem exportar estes dados.");
    }
}
