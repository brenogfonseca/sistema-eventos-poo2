package br.ueg.eventos.application.port.in.frequencia;

import java.time.Instant;

/** Emite o token e a URL de check-in rotativo de uma atividade. */
public interface GerarQrAtividadePort {
    Resultado executar(Long idAtividade, String webBase);

    record Resultado(Long idAtividade, String token, Instant expiraEm, String url) { }
}
