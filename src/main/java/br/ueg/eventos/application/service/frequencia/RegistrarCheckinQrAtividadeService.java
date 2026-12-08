package br.ueg.eventos.application.service.frequencia;

import br.ueg.eventos.application.port.in.frequencia.RegistrarCheckinQrAtividadePort;
import br.ueg.eventos.application.port.in.frequencia.RegistrarFrequenciaPort;
import br.ueg.eventos.application.port.out.*;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.*;

import java.time.Instant;

public final class RegistrarCheckinQrAtividadeService implements RegistrarCheckinQrAtividadePort {
    private final CheckinQrTokenSignerPort tokens;
    private final AtividadeRepositoryPort atividades;
    private final UsuarioRepositoryPort usuarios;
    private final InscricaoEventoRepositoryPort inscricoesEvento;
    private final InscricaoRepositoryPort inscricoes;
    private final FrequenciaRepositoryPort registros;
    private final RegistrarFrequenciaPort frequencias;

    public RegistrarCheckinQrAtividadeService(CheckinQrTokenSignerPort tokens,
            AtividadeRepositoryPort atividades, UsuarioRepositoryPort usuarios,
            InscricaoEventoRepositoryPort inscricoesEvento, InscricaoRepositoryPort inscricoes,
            FrequenciaRepositoryPort registros,
            RegistrarFrequenciaPort frequencias) {
        this.tokens = tokens; this.atividades = atividades; this.usuarios = usuarios;
        this.inscricoesEvento = inscricoesEvento; this.inscricoes = inscricoes;
        this.registros = registros; this.frequencias = frequencias;
    }

    @Override public Frequencia executar(String token, String nome, String email, String acao) {
        var dados = tokens.validar(token);
        if (!"ATIVIDADE".equals(dados.getEscopo())) throw new RegraNegocioException("Este QR não pertence a uma atividade.");
        Atividade atividade = atividades.buscarPorId(dados.getIdInscricaoEvento())
                .orElseThrow(() -> new RegraNegocioException("Atividade não encontrada."));
        Usuario usuario = usuarios.buscarPorEmail(email == null ? "" : email.trim())
                .orElseThrow(() -> new RegraNegocioException("Não encontramos uma conta com esse e-mail."));
        if (nome == null || !usuario.getNome().trim().equalsIgnoreCase(nome.trim()))
            throw new RegraNegocioException("O nome informado não corresponde ao e-mail cadastrado.");
        InscricaoEvento inscricaoEvento = inscricoesEvento.buscarPorEventoEUsuario(atividade.getEventoId(), usuario.getId().longValue())
                .filter(InscricaoEvento::estaAtiva)
                .orElseThrow(() -> new RegraNegocioException("É necessário estar inscrito no evento para validar presença."));
        Inscricao inscricao = inscricoes.buscarAtivaPorInscricaoEventoEAtividade(inscricaoEvento.getId(), atividade.getId())
                .orElseThrow(() -> new RegraNegocioException("Você não está inscrito nesta atividade."));
        TipoFrequenciaEnum politica = atividade.getTipoFrequencia();
        String tipo;
        String origem;
        if (politica == TipoFrequenciaEnum.ENTRADA_SAIDA) {
            if (!"ENTRADA".equalsIgnoreCase(acao) && !"SAIDA".equalsIgnoreCase(acao))
                throw new RegraNegocioException("Escolha entrada ou saída para registrar sua presença.");
            tipo = "ENTRADA".equalsIgnoreCase(acao) ? "ENTRADA" : "SAIDA";
            origem = "QR_" + tipo;
        } else if (politica == TipoFrequenciaEnum.MANUAL) {
            tipo = "MANUAL"; origem = "QR_ATIVIDADE";
        } else {
            tipo = "CHECKIN"; origem = "QR_ATIVIDADE";
        }
        if (registros.listarPorInscricao(Math.toIntExact(inscricao.getId())).stream()
                .anyMatch(f -> f.isPresente() && tipo.equalsIgnoreCase(f.getTipo()))) {
            throw new RegraNegocioException("Este registro de presença já foi realizado.");
        }
        return frequencias.executar(new RegistrarFrequenciaPort.ComandoRegistrarFrequencia(
                Instant.now(), origem, usuario.getId(), true, inscricao.getId(), tipo));
    }
}
