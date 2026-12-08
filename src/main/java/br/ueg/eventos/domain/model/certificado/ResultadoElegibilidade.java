package br.ueg.eventos.domain.model.certificado;

public record ResultadoElegibilidade(boolean elegivel, String motivo) {
    public static ResultadoElegibilidade aprovado() { return new ResultadoElegibilidade(true, null); }
    public static ResultadoElegibilidade inelegivel(String motivo) { return new ResultadoElegibilidade(false, motivo); }
}
