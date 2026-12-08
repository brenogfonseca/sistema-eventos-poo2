package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.politica.PoliticaCheckinUnico;
import br.ueg.eventos.domain.model.politica.PoliticaEntradaSaida;
import br.ueg.eventos.domain.model.politica.PoliticaFrequencia;
import br.ueg.eventos.domain.model.politica.PoliticaValidacaoManual;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PoliticaFrequenciaTest {
    @Test
    void checkinUnicoAceitaUmaPresencaERejeitaDuplicidade() {
        PoliticaFrequencia politica = new PoliticaCheckinUnico();
        PoliticaFrequencia.Marcacao marcacao = politica.validarNovaMarcacao(
                List.of(), "CHECKIN", MetodoIdentificacaoCheckinEnum.QR, false);
        Frequencia registro = frequencia("QR_CHECKIN", true, "CHECKIN", 1);

        assertTrue(marcacao.presente());
        assertTrue(politica.estaValidada(List.of(registro)));
        assertThrows(RegraNegocioException.class, () -> politica.validarNovaMarcacao(
                List.of(registro), "CHECKIN", MetodoIdentificacaoCheckinEnum.QR, false));
    }

    @Test
    void entradaESaidaExigeEntradaEDepoisAsDuasValidacoes() {
        PoliticaFrequencia politica = new PoliticaEntradaSaida();
        assertThrows(RegraNegocioException.class, () -> politica.validarNovaMarcacao(
                List.of(), "SAIDA", MetodoIdentificacaoCheckinEnum.NOME_CPF, false));

        Frequencia entrada = frequencia("BUSCA_ENTRADA", true, "ENTRADA", 1);
        assertFalse(politica.estaValidada(List.of(entrada)));
        PoliticaFrequencia.Marcacao saida = politica.validarNovaMarcacao(
                List.of(entrada), "SAIDA", MetodoIdentificacaoCheckinEnum.NOME_CPF, false);
        assertTrue(saida.presente());
        assertTrue(politica.estaValidada(List.of(entrada,
                frequencia("BUSCA_SAIDA", true, "SAIDA", 2))));
    }

    @Test
    void validacaoManualPermiteCorrigirPresencaSomenteAoOrganizador() {
        PoliticaFrequencia politica = new PoliticaValidacaoManual();
        assertThrows(RegraNegocioException.class, () -> politica.validarNovaMarcacao(
                List.of(), "AUSENTE", MetodoIdentificacaoCheckinEnum.QR, false));
        PoliticaFrequencia.Marcacao correcao = politica.validarNovaMarcacao(
                List.of(frequencia("QR_MANUAL", true, "MANUAL", 1)),
                "AUSENTE", MetodoIdentificacaoCheckinEnum.QR, true);
        assertFalse(correcao.presente());
        assertFalse(politica.estaValidada(List.of(frequencia("QR_MANUAL", true, "MANUAL", 1),
                frequencia("CORRECAO_ORGANIZADOR", false, "MANUAL", 2))));
    }

    private Frequencia frequencia(String origem, boolean presente, String tipo, int id) {
        return new Frequencia(id, Instant.parse("2026-10-01T10:00:00Z").plusSeconds(id), origem,
                7, presente, 1, tipo);
    }
}
