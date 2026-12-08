package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import java.util.Objects;

/** CPF validado. A representação textual padrão é mascarada para reduzir exposição acidental. */
public final class Cpf {
    private final String digitos;

    public Cpf(String valor) {
        String limpo = valor == null ? "" : valor.replaceAll("\\D", "");
        if (!valido(limpo)) throw new RegraNegocioException("Informe um CPF válido com 11 dígitos.");
        this.digitos = limpo;
    }

    public static Cpf opcional(String valor) {
        return valor == null || valor.isBlank() ? null : new Cpf(valor);
    }

    public String digitos() { return digitos; }
    public String mascarado() { return "***.***.***-" + digitos.substring(9); }

    private static boolean valido(String cpf) {
        if (cpf == null || !cpf.matches("[0-9]{11}") || cpf.chars().distinct().count() == 1) return false;
        int soma = 0;
        for (int i = 0; i < 9; i++) soma += (cpf.charAt(i) - '0') * (10 - i);
        int primeiro = (soma * 10) % 11;
        if (primeiro == 10) primeiro = 0;
        if (primeiro != cpf.charAt(9) - '0') return false;
        soma = 0;
        for (int i = 0; i < 10; i++) soma += (cpf.charAt(i) - '0') * (11 - i);
        int segundo = (soma * 10) % 11;
        if (segundo == 10) segundo = 0;
        return segundo == cpf.charAt(10) - '0';
    }

    @Override public boolean equals(Object outro) { return outro instanceof Cpf cpf && digitos.equals(cpf.digitos); }
    @Override public int hashCode() { return Objects.hash(digitos); }
    @Override public String toString() { return mascarado(); }
}
