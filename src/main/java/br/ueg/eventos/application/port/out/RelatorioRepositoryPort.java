package br.ueg.eventos.application.port.out;

import java.time.Instant;
import java.util.List;

public interface RelatorioRepositoryPort {
    List<InscricaoLinha> listarInscricoes(Long idEvento);
    List<FrequenciaLinha> listarFrequencias(Long idEvento);

    record InscricaoLinha(long idInscricaoEvento, boolean canceladaEvento, long idUsuario,
                          String nome, String email, String tituloEvento, Long idAtividade,
                          String nomeAtividade, boolean canceladaAtividade) { }
    record FrequenciaLinha(long idInscricaoEvento, long idInscricaoAtividade, long idUsuario,
                           String nome, String email, String tituloEvento, String fusoHorario,
                           long idAtividade, String nomeAtividade, String tipoFrequencia,
                           Long idFrequencia, Instant dataHora, String origem, Long idResponsavel,
                           String nomeResponsavel, boolean presente, String tipo) { }
}
