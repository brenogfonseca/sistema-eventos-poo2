package br.ueg.eventos.domain.model.politica;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.TipoFrequenciaEnum;

public final class PoliticaFrequenciaFactory {
    private PoliticaFrequenciaFactory() { }

    public static PoliticaFrequencia para(TipoFrequenciaEnum tipo) {
        if (tipo == null) throw new RegraNegocioException("A política de frequência da atividade não está configurada.");
        return switch (tipo) {
            case CHECKIN -> new PoliticaCheckinUnico();
            case ENTRADA_SAIDA -> new PoliticaEntradaSaida();
            case MANUAL -> new PoliticaValidacaoManual();
        };
    }
}
