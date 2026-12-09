package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AtividadeTest {
    private Atividade atividade(long id, int capacidade, int vagas) {
        return new Atividade(id, "Oficina", 10L, null,
                LocalTime.of(9, 0), LocalTime.of(11, 0), LocalDate.of(2027, 5, 20),
                true, capacidade, vagas, "Oficina", TipoFrequenciaEnum.CHECKIN,
                null, MetodoIdentificacaoCheckinEnum.QR);
    }

    @Test
    void controlaVagasEImpedeLiberarAcimaDaCapacidade() {
        Atividade atividade = atividade(1, 2, 2);

        atividade.registrarInscricao();
        atividade.registrarInscricao();
        assertEquals(0, atividade.getVagas());
        assertThrows(RegraNegocioException.class, atividade::registrarInscricao);

        atividade.cancelarInscricao();
        atividade.cancelarInscricao();
        assertEquals(2, atividade.getVagas());
        assertThrows(RegraNegocioException.class, atividade::cancelarInscricao);
    }

    @Test
    void rejeitaVagasAcimaDaCapacidadeNoConstrutor() {
        assertThrows(RegraNegocioException.class, () -> new Atividade(
                "Oficina", 10L, null, LocalTime.of(9, 0), LocalTime.of(11, 0),
                LocalDate.of(2027, 5, 20), true, 4, 5, "Oficina",
                TipoFrequenciaEnum.CHECKIN, null, MetodoIdentificacaoCheckinEnum.QR));
    }

    @Test
    void alteraCapacidadeSemApagarInscricoesAtivas() {
        Atividade atual = atividade(1, 5, 2);
        Atividade alteracao = atividade(1, 8, 8);

        atual.atualizarDados(alteracao, 3);

        assertEquals(8, atual.getCapacidadeTotal());
        assertEquals(5, atual.getVagas());
    }

    @Test
    void naoPermiteReduzirCapacidadeAbaixoDasInscricoesAtivas() {
        Atividade atual = atividade(1, 5, 2);
        Atividade alteracao = atividade(1, 2, 2);

        assertThrows(RegraNegocioException.class, () -> atual.atualizarDados(alteracao, 3));
        assertEquals(5, atual.getCapacidadeTotal());
        assertEquals(2, atual.getVagas());
    }

    @Test
    void normalizaEspacosNasBordasDoNome() {
        Atividade atividade = new Atividade("  Oficina  ", 10L, null,
                LocalTime.of(9, 0), LocalTime.of(11, 0), LocalDate.of(2027, 5, 20),
                false, 0, 0, "Oficina", TipoFrequenciaEnum.CHECKIN,
                null, MetodoIdentificacaoCheckinEnum.QR);

        assertEquals("Oficina", atividade.getNome());
    }
}
