package br.ueg.eventos.domain.model.certificado;

import br.ueg.eventos.domain.exception.RegraNegocioException;

public final class CargaHorariaFixa implements PoliticaCargaHoraria {
    private final long minutos;
    public CargaHorariaFixa(long minutos) {
        if (minutos <= 0) throw new RegraNegocioException("A carga horária fixa deve ser maior que zero.");
        this.minutos = minutos;
    }
    @Override public long calcularMinutos(long minutosValidados) { return minutos; }
}
