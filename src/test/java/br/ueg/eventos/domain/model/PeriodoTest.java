package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PeriodoTest {
    @Test
    void identificaSobreposicaoEPermiteAtividadesAdjacentes() {
        Periodo primeiro = new Periodo(LocalDateTime.parse("2027-04-10T09:00:00"),
                LocalDateTime.parse("2027-04-10T10:00:00"));
        Periodo sobreposto = new Periodo(LocalDateTime.parse("2027-04-10T09:30:00"),
                LocalDateTime.parse("2027-04-10T10:30:00"));
        Periodo seguinte = new Periodo(LocalDateTime.parse("2027-04-10T10:00:00"),
                LocalDateTime.parse("2027-04-10T11:00:00"));

        assertTrue(primeiro.conflitaCom(sobreposto));
        assertFalse(primeiro.conflitaCom(seguinte));
    }

    @Test
    void rejeitaPeriodoInvertido() {
        assertThrows(RegraNegocioException.class, () -> new Periodo(
                LocalDateTime.parse("2027-04-10T10:00:00"),
                LocalDateTime.parse("2027-04-10T09:00:00")));
    }

    @Test
    void calculaDuracaoContencaoEIgualdadePorValor() {
        Periodo periodo = new Periodo(LocalDateTime.parse("2027-04-10T09:00:00"),
                LocalDateTime.parse("2027-04-10T11:30:00"));
        Periodo igual = new Periodo(LocalDateTime.parse("2027-04-10T09:00:00"),
                LocalDateTime.parse("2027-04-10T11:30:00"));

        assertEquals(150, periodo.duracaoEmMinutos());
        assertEquals(periodo, igual);
        assertEquals(periodo.hashCode(), igual.hashCode());
        assertTrue(periodo.contem(new Periodo(LocalDateTime.parse("2027-04-10T10:00:00"),
                LocalDateTime.parse("2027-04-10T11:00:00"))));
        assertTrue(periodo.contem(LocalDateTime.parse("2027-04-10T09:00:00")));
        assertFalse(periodo.contem(LocalDateTime.parse("2027-04-10T11:30:00")));
    }

    @Test
    void fabricaPeriodoAtravessandoMeiaNoite() {
        Periodo periodo = Periodo.deDataEHorarios(LocalDate.parse("2027-04-10"),
                LocalTime.parse("23:00"), LocalTime.parse("01:00"));

        assertEquals(LocalDateTime.parse("2027-04-11T01:00:00"), periodo.getFim());
        assertEquals(120, periodo.duracaoEmMinutos());
    }
}
