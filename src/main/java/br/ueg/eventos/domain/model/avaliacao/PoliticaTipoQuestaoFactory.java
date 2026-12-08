package br.ueg.eventos.domain.model.avaliacao;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Questao;

public final class PoliticaTipoQuestaoFactory {
    private PoliticaTipoQuestaoFactory() { }

    public static PoliticaTipoQuestao para(Questao.TipoQuestao tipo) {
        if (tipo == null) throw new RegraNegocioException("O tipo da questão é obrigatório.");
        return switch (tipo) {
            case TEXTUAL -> new PoliticaQuestaoTextual();
            case ESCOLHA_UNICA -> new PoliticaQuestaoEscolhaUnica();
            case ESCALA_NUMERICA -> new PoliticaQuestaoEscalaNumerica();
        };
    }
}
