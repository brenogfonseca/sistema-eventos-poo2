package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValueObjectsTest {
    @Test
    void normalizaEComparaEmailsSemDiferenciarMaiusculas() {
        Email primeiro = new Email("  Pessoa@Exemplo.com ");
        Email segundo = new Email("pessoa@exemplo.com");

        assertEquals("pessoa@exemplo.com", primeiro.valor());
        assertEquals(primeiro, segundo);
        assertEquals(primeiro.hashCode(), segundo.hashCode());
        assertThrows(RegraNegocioException.class, () -> new Email("email-invalido"));
    }

    @Test
    void validaCpfMasMantemRepresentacaoPublicaMascarada() {
        Cpf cpf = new Cpf("529.982.247-25");

        assertEquals("52998224725", cpf.digitos());
        assertEquals("***.***.***-25", cpf.mascarado());
        assertNull(Cpf.opcional(" "));
        assertThrows(RegraNegocioException.class, () -> new Cpf("111.111.111-11"));
        assertThrows(RegraNegocioException.class, () -> new Cpf("123"));
    }

    @Test
    void converteEFormataCargaHorariaEmMinutos() {
        CargaHoraria carga = CargaHoraria.deHoras(2.5);

        assertEquals(150, carga.minutos());
        assertEquals("2 h 30 min", carga.formatar());
        assertEquals("45 min", CargaHoraria.deMinutos(45).formatar());
        assertEquals(CargaHoraria.deMinutos(180), carga.somar(CargaHoraria.deMinutos(30)));
        assertThrows(RegraNegocioException.class, () -> CargaHoraria.deHoras(-1));
    }

    @Test
    void geraCodigosDeVerificacaoNoFormatoPublicado() {
        CodigoVerificacao codigo = CodigoVerificacao.gerar();

        assertTrue(codigo.valor().matches("UEG-[A-HJ-NP-Z2-9]{4}(-[A-HJ-NP-Z2-9]{4}){2}"));
        assertEquals(codigo, new CodigoVerificacao(codigo.valor().toLowerCase()));
        assertNotEquals(codigo, CodigoVerificacao.gerar());
        assertThrows(RegraNegocioException.class, () -> new CodigoVerificacao("UEG-123"));
    }
}
