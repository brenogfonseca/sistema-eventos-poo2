package br.ueg.eventos.application.service.frequencia;

import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;

import br.ueg.eventos.application.port.in.frequencia.GerarQrAtividadePort;
import br.ueg.eventos.application.port.out.AtividadeRepositoryPort;
import br.ueg.eventos.application.port.out.CheckinQrTokenSignerPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.MetodoIdentificacaoCheckinEnum;
import br.ueg.eventos.domain.model.TipoFrequenciaEnum;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

/** Regras de emissão do QR temporário, independente da API e do gerador da imagem. */
public final class GerarQrAtividadeService implements GerarQrAtividadePort {
    private static final long JANELA_SEGUNDOS = 5 * 60;
    private final AtividadeRepositoryPort atividades;
    private final EventoRepositoryPort eventos;
    private final CheckinQrTokenSignerPort tokens;
    private final Clock clock;

    public GerarQrAtividadeService(AtividadeRepositoryPort atividades,
                                   EventoRepositoryPort eventos,
                                   CheckinQrTokenSignerPort tokens) {
        this(atividades, eventos, tokens, Clock.systemUTC());
    }

    GerarQrAtividadeService(AtividadeRepositoryPort atividades,
                            EventoRepositoryPort eventos,
                            CheckinQrTokenSignerPort tokens,
                            Clock clock) {
        this.atividades = atividades;
        this.eventos = eventos;
        this.tokens = tokens;
        this.clock = clock;
    }

    @Override
    public Resultado executar(Long idAtividade, String webBase) {
        if (idAtividade == null || idAtividade <= 0) {
            throw new RegraNegocioException("Informe uma atividade válida.");
        }
        var atividade = atividades.buscarPorId(idAtividade)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atividade não encontrada."));
        if (atividade.getTipoFrequencia() == null
                || atividade.getTipoFrequencia() == TipoFrequenciaEnum.MANUAL) {
            throw new RegraNegocioException(
                    "Esta atividade usa validação manual. Registre a presença pela tela de presenças.");
        }
        if (atividade.getMetodoIdentificacaoCheckin() != MetodoIdentificacaoCheckinEnum.QR) {
            throw new RegraNegocioException("Esta atividade está configurada para validação por nome ou CPF.");
        }
        var evento = eventos.buscarPorId(atividade.getEventoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Evento não encontrado."));
        if (!evento.isPublicado() || evento.isDeletado()) {
            throw new RegraNegocioException("O QR só pode ser gerado para um evento publicado e ativo.");
        }

        Instant agora = clock.instant();
        Instant fimEvento = evento.getPeriodo().getFim()
                .atZone(ZoneId.of(evento.getFusoHorario())).toInstant();
        if (!fimEvento.isAfter(agora)) {
            throw new RegraNegocioException("O evento já terminou.");
        }
        long proximaJanela = ((agora.getEpochSecond() / JANELA_SEGUNDOS) + 1) * JANELA_SEGUNDOS;
        Instant expira = Instant.ofEpochSecond(Math.min(proximaJanela, fimEvento.getEpochSecond()));
        String token = tokens.emitirAtividade(idAtividade, expira);
        String url = criarUrl(webBase, token);
        return new Resultado(idAtividade, token, expira, url);
    }

    private String criarUrl(String webBase, String token) {
        try {
            URI uri = URI.create(webBase == null ? "" : webBase.trim());
            if (!"http".equalsIgnoreCase(uri.getScheme())
                    && !"https".equalsIgnoreCase(uri.getScheme())) {
                throw new IllegalArgumentException("Esquema não suportado.");
            }
            if (uri.getHost() == null
                    || uri.getRawPath() != null && !uri.getRawPath().isEmpty()
                    || uri.getRawQuery() != null || uri.getRawFragment() != null) {
                throw new IllegalArgumentException("Base web inválida.");
            }
            return uri.toASCIIString() + "/checkin_participante.php?token="
                    + URLEncoder.encode(token, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new RegraNegocioException("URL pública do site inválida.");
        }
    }
}
