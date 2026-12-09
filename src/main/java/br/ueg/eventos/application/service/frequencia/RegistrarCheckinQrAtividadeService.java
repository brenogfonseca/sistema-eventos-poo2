package br.ueg.eventos.application.service.frequencia;

import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;

import br.ueg.eventos.application.port.in.frequencia.RegistrarCheckinQrAtividadePort;
import br.ueg.eventos.application.port.in.frequencia.RegistrarFrequenciaPort;
import br.ueg.eventos.application.port.out.*;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.*;
import br.ueg.eventos.domain.model.politica.PoliticaFrequencia;

import java.time.Instant;

public final class RegistrarCheckinQrAtividadeService implements RegistrarCheckinQrAtividadePort {
    private final CheckinQrTokenSignerPort tokens;
    private final AtividadeRepositoryPort atividades;
    private final EventoRepositoryPort eventos;
    private final UsuarioRepositoryPort usuarios;
    private final InscricaoEventoRepositoryPort inscricoesEvento;
    private final InscricaoRepositoryPort inscricoes;
    private final FrequenciaRepositoryPort registros;
    private final RegistrarFrequenciaPort frequencias;
    private final GarantirInscricaoAtividadeParaPresenca garantirInscricao;

    public RegistrarCheckinQrAtividadeService(CheckinQrTokenSignerPort tokens,
            AtividadeRepositoryPort atividades, EventoRepositoryPort eventos, UsuarioRepositoryPort usuarios,
            InscricaoEventoRepositoryPort inscricoesEvento, InscricaoRepositoryPort inscricoes,
            FrequenciaRepositoryPort registros,
            RegistrarFrequenciaPort frequencias) {
        this.tokens = tokens; this.atividades = atividades; this.eventos = eventos; this.usuarios = usuarios;
        this.inscricoesEvento = inscricoesEvento; this.inscricoes = inscricoes;
        this.registros = registros; this.frequencias = frequencias;
        this.garantirInscricao = new GarantirInscricaoAtividadeParaPresenca(inscricoes, atividades);
    }

    @Override public Frequencia executar(String token, Integer idUsuarioAutenticado, String acao) {
        var dados = tokens.validar(token);
        if (!"ATIVIDADE".equals(dados.getEscopo())) throw new RegraNegocioException("Este QR não pertence a uma atividade.");
        Atividade atividade = atividades.buscarPorId(dados.getIdInscricaoEvento())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atividade não encontrada."));
        if (idUsuarioAutenticado == null || idUsuarioAutenticado <= 0)
            throw new RegraNegocioException("Entre na sua conta para confirmar a presença.");
        Usuario usuario = usuarios.buscarPorId(idUsuarioAutenticado)
                .orElseThrow(() -> new RegraNegocioException("A conta autenticada não foi encontrada."));
        Evento evento = eventos.buscarPorId(atividade.getEventoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Evento não encontrado."));
        if (!evento.isPublicado() || evento.isDeletado())
            throw new RegraNegocioException("O check-in está disponível somente para eventos publicados e ativos.");
        if (atividade.getMetodoIdentificacaoCheckin() != MetodoIdentificacaoCheckinEnum.QR)
            throw new RegraNegocioException("Esta atividade exige identificação por nome ou CPF.");
        if (atividade.getTipoFrequencia() == TipoFrequenciaEnum.MANUAL)
            throw new RegraNegocioException("Esta atividade exige validação pela equipe; o QR rotativo não está habilitado.");
        InscricaoEvento inscricaoEvento = inscricoesEvento.buscarPorEventoEUsuario(atividade.getEventoId(), usuario.getId().longValue())
                .filter(InscricaoEvento::estaAtiva)
                .orElseThrow(() -> new RegraNegocioException("É necessário estar inscrito no evento para validar presença."));
        Inscricao inscricao = garantirInscricao.obter(
                inscricaoEvento, evento, atividade, usuario.getId().longValue());
        TipoFrequenciaEnum politica = atividade.getTipoFrequencia();
        if (politica == null) throw new RegraNegocioException("Esta atividade não possui critério de presença configurado.");
        var marcacoes = registros.listarPorInscricao(Math.toIntExact(inscricao.getId()));
        PoliticaFrequencia.Marcacao marcacao = politica.politica().validarNovaMarcacao(
                marcacoes, acao, MetodoIdentificacaoCheckinEnum.QR, false);
        return frequencias.executar(new RegistrarFrequenciaPort.ComandoRegistrarFrequencia(
                Instant.now(), marcacao.origem(), usuario.getId(), marcacao.presente(), inscricao.getId(), marcacao.tipo()));
    }
}
