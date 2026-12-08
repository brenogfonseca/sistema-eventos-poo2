package br.ueg.eventos.domain.model.avaliacao;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Questao;
import br.ueg.eventos.domain.model.Resposta;
import br.ueg.eventos.domain.model.Usuario;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class PoliticaQuestaoEscalaNumerica implements PoliticaTipoQuestao {
    @Override public void validarConfiguracao(List<String> opcoes, Integer minimo, Integer maximo) {
        if ((opcoes != null && !opcoes.isEmpty()) || minimo == null || maximo == null || minimo >= maximo)
            throw new RegraNegocioException("Informe uma escala numérica válida com mínimo menor que máximo.");
    }

    @Override public void validarResposta(String valor, Questao questao) {
        PoliticaQuestaoTextual.exigirValor(valor);
        final int numero;
        try { numero = Integer.parseInt(valor.trim()); }
        catch (NumberFormatException e) { throw new RegraNegocioException("A resposta desta questão deve ser numérica."); }
        if (numero < questao.getEscalaMinima() || numero > questao.getEscalaMaxima())
            throw new RegraNegocioException("A resposta deve ficar entre " + questao.getEscalaMinima()
                    + " e " + questao.getEscalaMaxima() + ".");
    }

    @Override public Resultado consolidar(List<Resposta> respostas, boolean anonimo,
                                           Map<Integer, Usuario> respondentes) {
        Map<String, Long> distribuicao = new TreeMap<>();
        respostas.forEach(resposta -> distribuicao.merge(resposta.getValor(), 1L, Long::sum));
        double media = respostas.stream().mapToInt(resposta -> Integer.parseInt(resposta.getValor()))
                .average().orElse(0.0);
        return new Resultado(respostas.size(), Map.copyOf(distribuicao), media, List.of());
    }
}
