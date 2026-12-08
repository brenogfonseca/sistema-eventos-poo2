package br.ueg.eventos.domain.model;

public enum TipoFrequenciaEnum {
    CHECKIN,
    ENTRADA_SAIDA,
    MANUAL;

    /** Resolve o comportamento polimórfico de presença para esta configuração. */
    public br.ueg.eventos.domain.model.politica.PoliticaFrequencia politica() {
        return br.ueg.eventos.domain.model.politica.PoliticaFrequenciaFactory.para(this);
    }
}
