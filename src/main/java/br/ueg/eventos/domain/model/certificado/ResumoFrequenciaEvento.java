package br.ueg.eventos.domain.model.certificado;

public record ResumoFrequenciaEvento(long minutosPresentes, long minutosTotais) {
    public ResumoFrequenciaEvento {
        if (minutosPresentes < 0 || minutosTotais < 0 || minutosPresentes > minutosTotais)
            throw new IllegalArgumentException("Resumo de frequência inválido.");
    }
    public double percentual() {
        return minutosTotais == 0 ? 0 : Math.round(minutosPresentes * 10000.0 / minutosTotais) / 100.0;
    }
}
