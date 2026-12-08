package br.ueg.eventos.application.port.in.relatorio;

import java.util.List;

public interface ExportarRelatorioPort {
    String inscricoesCsv(Long idEvento, Integer idExecutor);
    String frequenciasCsv(Long idEvento, Integer idExecutor);
    RelatorioInscricoes consultarInscricoes(Long idEvento, Integer idExecutor);
    RelatorioFrequencias consultarFrequencias(Long idEvento, Integer idExecutor);

    record RelatorioInscricoes(Long idEvento, String evento, long totalInscricoes,
                               long inscricoesAtivas, List<ContagemAtividade> atividades,
                               List<LinhaInscricao> inscritos) { }
    record ContagemAtividade(Long idAtividade, String atividade, long totalInscritos, long inscritosAtivos) { }
    record LinhaInscricao(Long idInscricao, String participante, String email, String situacao,
                          List<String> atividades) { }
    record RelatorioFrequencias(Long idEvento, String evento, long totalRegistros,
                                List<LinhaFrequencia> frequencias) { }
    record LinhaFrequencia(Long idInscricaoEvento, Long idInscricaoAtividade, String participante,
                           String email, String atividade, String dataHora, String origem,
                           String responsavel, String tipo, boolean presenteNaMarcacao,
                           boolean presencaValidada, String situacao) { }
}
