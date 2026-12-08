package br.ueg.eventos.domain.model.certificado;

public interface CriterioElegibilidadeCertificado {
    ResultadoElegibilidade avaliar(ResumoFrequenciaEvento resumo);
}
