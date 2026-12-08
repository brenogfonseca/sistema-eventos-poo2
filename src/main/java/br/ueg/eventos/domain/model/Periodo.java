package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Duration;
import java.util.Objects;

/**
 * Value Object representando um período de tempo (data início e data fim).
 * Atende ao requisito ROO-03 (Objetos de Valor).
 */
public class Periodo {
    
    private final LocalDateTime inicio;
    private final LocalDateTime fim;

    public Periodo(LocalDateTime inicio, LocalDateTime fim) {
        if (inicio == null || fim == null) {
            throw new RegraNegocioException("As datas de início e fim não podem ser nulas.");
        }
        if (inicio.isAfter(fim)) {
            throw new RegraNegocioException("A data de início não pode ser posterior à data de término.");
        }
        
        this.inicio = inicio;
        this.fim = fim;
    }

    public LocalDateTime getInicio() {
        return inicio;
    }

    public LocalDateTime getFim() {
        return fim;
    }

    public static Periodo deDataEHorarios(LocalDate data, LocalTime horaInicio, LocalTime horaFim) {
        if (data == null || horaInicio == null || horaFim == null)
            throw new RegraNegocioException("Data e horários são obrigatórios.");
        LocalDateTime inicio = LocalDateTime.of(data, horaInicio);
        LocalDateTime fim = LocalDateTime.of(data, horaFim);
        if (horaFim.isBefore(horaInicio)) fim = fim.plusDays(1);
        return new Periodo(inicio, fim);
    }

    // Comportamento: verifica se este período conflita (sobrepõe) com outro
    public boolean conflitaCom(Periodo outro) {
        return this.inicio.isBefore(outro.fim) && outro.inicio.isBefore(this.fim);
    }

    public boolean contem(Periodo outro) {
        return outro != null && !inicio.isAfter(outro.inicio) && !fim.isBefore(outro.fim);
    }

    public boolean contem(LocalDateTime instante) {
        return instante != null && !instante.isBefore(inicio) && instante.isBefore(fim);
    }

    public long duracaoEmMinutos() { return Duration.between(inicio, fim).toMinutes(); }

    @Override public boolean equals(Object outro) {
        return outro instanceof Periodo periodo && inicio.equals(periodo.inicio) && fim.equals(periodo.fim);
    }
    @Override public int hashCode() { return Objects.hash(inicio, fim); }
    @Override public String toString() { return "Periodo[" + inicio + " - " + fim + "]"; }
}
