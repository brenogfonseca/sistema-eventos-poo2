package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** Identificador público aleatório para conferência de autenticidade de certificado. */
public final class CodigoVerificacao {
    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Pattern FORMATO = Pattern.compile("UEG-[A-HJ-NP-Z2-9]{4}(-[A-HJ-NP-Z2-9]{4}){2}");
    private static final SecureRandom RANDOM = new SecureRandom();
    private final String valor;

    public CodigoVerificacao(String valor) {
        String normalizado = valor == null ? "" : valor.trim().toUpperCase(Locale.ROOT);
        if (!FORMATO.matcher(normalizado).matches()) throw new RegraNegocioException("Código de verificação inválido.");
        this.valor = normalizado;
    }
    public static CodigoVerificacao gerar() {
        StringBuilder b = new StringBuilder("UEG-");
        for (int grupo = 0; grupo < 3; grupo++) {
            if (grupo > 0) b.append('-');
            for (int i = 0; i < 4; i++) b.append(ALFABETO.charAt(RANDOM.nextInt(ALFABETO.length())));
        }
        return new CodigoVerificacao(b.toString());
    }
    public String valor() { return valor; }
    @Override public boolean equals(Object outro) { return outro instanceof CodigoVerificacao codigo && valor.equals(codigo.valor); }
    @Override public int hashCode() { return Objects.hash(valor); }
    @Override public String toString() { return valor; }
}
