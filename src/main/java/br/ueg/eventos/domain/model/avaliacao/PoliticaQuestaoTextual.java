package br.ueg.eventos.domain.model.avaliacao;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Questao;
import br.ueg.eventos.domain.model.Resposta;
import br.ueg.eventos.domain.model.Usuario;

import java.util.List;
import java.util.Map;

public final class PoliticaQuestaoTextual implements PoliticaTipoQuestao {
    @Override public void validarConfiguracao(List<String> opcoes, Integer minimo, Integer maximo) {
        if ((opcoes != null && !opcoes.isEmpty()) || minimo != null || maximo != null)
            throw new RegraNegocioException("Questões textuais não aceitam opções ou faixa numérica.");
    }

    @Override public void validarResposta(String valor, Questao questao) {
        exigirValor(valor);
    }

    @Override public Resultado consolidar(List<Resposta> respostas, boolean anonimo,
                                           Map<Integer, Usuario> respondentes) {
        List<Comentario> comentarios = respostas.stream().map(resposta -> new Comentario(
                resposta.getValor(), autor(resposta, anonimo, respondentes))).toList();
        return new Resultado(respostas.size(), Map.of(), null, comentarios);
    }

    static void exigirValor(String valor) {
        if (valor == null || valor.isBlank()) throw new RegraNegocioException("A resposta não pode ficar vazia.");
    }
    static String autor(Resposta resposta, boolean anonimo, Map<Integer, Usuario> respondentes) {
        if (anonimo) return null;
        Usuario usuario = respondentes == null ? null : respondentes.get(resposta.getIdUsuario());
        return usuario == null ? "Participante " + resposta.getIdUsuario() : usuario.getNome();
    }
}
