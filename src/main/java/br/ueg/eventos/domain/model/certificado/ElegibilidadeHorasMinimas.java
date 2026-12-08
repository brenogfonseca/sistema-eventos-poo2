package br.ueg.eventos.domain.model.certificado;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.CargaHoraria;

public final class ElegibilidadeHorasMinimas implements CriterioElegibilidadeCertificado {
    private final long minimoMinutos;
    public ElegibilidadeHorasMinimas(long minimoMinutos) {
        if (minimoMinutos <= 0) throw new RegraNegocioException("O mínimo de horas deve ser maior que zero.");
        this.minimoMinutos = minimoMinutos;
    }
    @Override public ResultadoElegibilidade avaliar(ResumoFrequenciaEvento resumo) {
        return resumo.minutosPresentes() >= minimoMinutos ? ResultadoElegibilidade.aprovado()
                : ResultadoElegibilidade.inelegivel("Você possui " + CargaHoraria.deMinutos(resumo.minutosPresentes()).formatar()
                    + " validados; o mínimo exigido é " + CargaHoraria.deMinutos(minimoMinutos).formatar() + ".");
    }
}
