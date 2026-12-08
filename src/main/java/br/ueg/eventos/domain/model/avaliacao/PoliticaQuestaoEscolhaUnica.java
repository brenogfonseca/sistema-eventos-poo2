package br.ueg.eventos.domain.model.avaliacao;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Questao;
import br.ueg.eventos.domain.model.Resposta;
import br.ueg.eventos.domain.model.Usuario;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class PoliticaQuestaoEscolhaUnica implements PoliticaTipoQuestao {
    @Override public void validarConfiguracao(List<String> opcoes, Integer minimo, Integer maximo) {
        List<String> limpas = opcoes == null ? List.of() : opcoes.stream()
                .filter(opcao -> opcao != null && !opcao.isBlank()).map(String::trim).distinct().toList();
        if (limpas.size() < 2 || limpas.stream().anyMatch(opcao -> opcao.contains("\n") || opcao.contains("\r")))
            throw new RegraNegocioException("Questões de escolha única precisam de pelo menos duas opções distintas, uma por linha.");
        if (minimo != null || maximo != null)
            throw new RegraNegocioException("Questões de escolha única não aceitam faixa numérica.");
    }

    @Override public void validarResposta(String valor, Questao questao) {
        PoliticaQuestaoTextual.exigirValor(valor);
        if (!questao.getOpcoes().contains(valor.trim()))
            throw new RegraNegocioException("Selecione uma das opções cadastradas para esta questão.");
    }

    @Override public Resultado consolidar(List<Resposta> respostas, boolean anonimo,
                                           Map<Integer, Usuario> respondentes) {
        Map<String, Long> distribuicao = new TreeMap<>();
        respostas.forEach(resposta -> distribuicao.merge(resposta.getValor(), 1L, Long::sum));
        return new Resultado(respostas.size(), Map.copyOf(distribuicao), null, List.of());
    }
}
