package br.ueg.eventos.application.port.in.questionario;

import br.ueg.eventos.domain.model.Resposta;
import br.ueg.eventos.domain.model.avaliacao.PoliticaTipoQuestao;

import java.util.List;
import java.util.Optional;

public interface ConsultarResultadosQuestionarioPort {
    ResultadoQuestionario executar(Long idQuestionario);
    ResultadoQuestao executarPorQuestao(Long idQuestao);
    Optional<Resposta> minhaResposta(Long idQuestao, Integer idUsuario);

    record ResultadoQuestionario(Long id, String titulo, boolean anonimo, long totalRespondentes,
                                 List<ResultadoQuestao> questoes) { }
    record ResultadoQuestao(Long id, String enunciado, String tipo,
                            PoliticaTipoQuestao.Resultado resultado) { }
}
