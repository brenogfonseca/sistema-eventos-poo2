package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** Endereço de e-mail normalizado usado como identidade de contato. */
public final class Email {
    private static final Pattern FORMATO = Pattern.compile("^[A-Za-z0-9+_.-]+@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})$");
    private final String valor;

    public Email(String valor) {
        String normalizado = valor == null ? "" : valor.trim().toLowerCase(Locale.ROOT);
        if (!FORMATO.matcher(normalizado).matches()) {
            throw new RegraNegocioException("O formato do e-mail é inválido.");
        }
        this.valor = normalizado;
    }

    public String valor() { return valor; }

    @Override public boolean equals(Object outro) {
        return outro instanceof Email email && valor.equals(email.valor);
    }
    @Override public int hashCode() { return Objects.hash(valor); }
    @Override public String toString() { return valor; }
}
