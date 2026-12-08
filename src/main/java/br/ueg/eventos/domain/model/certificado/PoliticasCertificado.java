package br.ueg.eventos.domain.model.certificado;

import br.ueg.eventos.domain.exception.RegraNegocioException;

public final class PoliticasCertificado {
    private PoliticasCertificado() { }
    public static CriterioElegibilidadeCertificado criterio(String tipo, int percentual, long minimoMinutos) {
        return switch (tipo == null ? "" : tipo.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "PERCENTUAL" -> new ElegibilidadePercentual(percentual);
            case "HORAS" -> new ElegibilidadeHorasMinimas(minimoMinutos);
            default -> throw new RegraNegocioException("Critério de certificado desconhecido.");
        };
    }
    public static PoliticaCargaHoraria cargaHoraria(String tipo, long fixaMinutos) {
        return switch (tipo == null ? "" : tipo.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "DINAMICA" -> new CargaHorariaDinamica();
            case "FIXA" -> new CargaHorariaFixa(fixaMinutos);
            default -> throw new RegraNegocioException("Modo de carga horária desconhecido.");
        };
    }
}
