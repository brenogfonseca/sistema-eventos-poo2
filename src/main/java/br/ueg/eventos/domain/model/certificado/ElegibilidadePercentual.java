package br.ueg.eventos.domain.model.certificado;

import br.ueg.eventos.domain.exception.RegraNegocioException;

public final class ElegibilidadePercentual implements CriterioElegibilidadeCertificado {
    private final int minimo;
    public ElegibilidadePercentual(int minimo) {
        if (minimo != 50 && minimo != 75 && minimo != 100)
            throw new RegraNegocioException("A porcentagem mínima deve ser 50%, 75% ou 100%.");
        this.minimo = minimo;
    }
    @Override public ResultadoElegibilidade avaliar(ResumoFrequenciaEvento resumo) {
        if (resumo.minutosTotais() == 0)
            return ResultadoElegibilidade.inelegivel("O evento ainda não possui carga horária válida.");
        boolean atende = java.math.BigDecimal.valueOf(resumo.minutosPresentes()).multiply(java.math.BigDecimal.valueOf(100))
                .compareTo(java.math.BigDecimal.valueOf(resumo.minutosTotais()).multiply(java.math.BigDecimal.valueOf(minimo))) >= 0;
        return atende ? ResultadoElegibilidade.aprovado()
                : ResultadoElegibilidade.inelegivel("Sua frequência validada é de " + resumo.percentual()
                    + "%; o mínimo exigido é " + minimo + "%." );
    }
}
