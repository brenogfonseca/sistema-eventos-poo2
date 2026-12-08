package br.ueg.eventos.domain.model.avaliacao;

import br.ueg.eventos.domain.model.Questao;
import br.ueg.eventos.domain.model.Resposta;
import br.ueg.eventos.domain.model.Usuario;

import java.util.List;
import java.util.Map;

/** Estratégia polimórfica para validar e resumir respostas de um formato de questão. */
public interface PoliticaTipoQuestao {
    void validarConfiguracao(List<String> opcoes, Integer minimo, Integer maximo);
    void validarResposta(String valor, Questao questao);
    Resultado consolidar(List<Resposta> respostas, boolean anonimo, Map<Integer, Usuario> respondentes);

    record Resultado(long totalRespostas, Map<String, Long> distribuicao, Double media,
                     List<Comentario> comentarios) { }
    record Comentario(String texto, String autor) { }
}
