package br.ueg.eventos.domain.model.certificado;

public final class CargaHorariaDinamica implements PoliticaCargaHoraria {
    @Override public long calcularMinutos(long minutosValidados) { return Math.max(0, minutosValidados); }
}
