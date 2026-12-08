package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Quantidade não negativa de minutos de participação ou certificação. */
public final class CargaHoraria {
    private final long minutos;

    private CargaHoraria(long minutos) {
        if (minutos < 0) throw new RegraNegocioException("A carga horária não pode ser negativa.");
        this.minutos = minutos;
    }

    public static CargaHoraria deMinutos(long minutos) { return new CargaHoraria(minutos); }
    public static CargaHoraria deHoras(double horas) {
        if (!Double.isFinite(horas) || horas < 0) throw new RegraNegocioException("Informe uma carga horária válida.");
        long minutos = BigDecimal.valueOf(horas).multiply(BigDecimal.valueOf(60))
                .setScale(0, RoundingMode.HALF_UP).longValueExact();
        return deMinutos(minutos);
    }
    public long minutos() { return minutos; }
    public CargaHoraria somar(CargaHoraria outra) {
        return deMinutos(Math.addExact(minutos, Objects.requireNonNull(outra).minutos));
    }
    public String formatar() {
        long horas = minutos / 60, resto = minutos % 60;
        if (horas == 0) return resto + " min";
        return resto == 0 ? horas + " h" : horas + " h " + resto + " min";
    }
    @Override public boolean equals(Object outro) { return outro instanceof CargaHoraria carga && minutos == carga.minutos; }
    @Override public int hashCode() { return Objects.hash(minutos); }
    @Override public String toString() { return formatar(); }
}
