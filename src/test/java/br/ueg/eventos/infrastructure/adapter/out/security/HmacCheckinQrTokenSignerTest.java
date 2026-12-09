package br.ueg.eventos.infrastructure.adapter.out.security;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.application.port.out.CheckinQrTokenSignerPort;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HmacCheckinQrTokenSignerTest {
    private static final String SEGREDO = "chave-de-teste-segura-com-mais-de-32-bytes";

    @Test
    void assinaEValidaTokenTemporarioDeAtividade() {
        HmacCheckinQrTokenSigner signer = new HmacCheckinQrTokenSigner(SEGREDO);
        Instant expiracao = Instant.now().plusSeconds(300);

        String token = signer.emitirAtividade(42L, expiracao);
        CheckinQrTokenSignerPort.DadosToken dados = signer.validar(token);

        assertEquals("v2", token.substring(0, 2));
        assertEquals(42L, dados.getIdInscricaoEvento());
        assertEquals("ATIVIDADE", dados.getEscopo());
        assertEquals(expiracao.getEpochSecond(), dados.getExpiraEm().getEpochSecond());
    }

    @Test
    void rejeitaTokenComAssinaturaAdulterada() {
        HmacCheckinQrTokenSigner signer = new HmacCheckinQrTokenSigner(SEGREDO);
        String token = signer.emitir(25L, Instant.now().plusSeconds(300));
        String[] partes = token.split("\\.", -1);
        partes[2] = trocarPrimeiroCaractere(partes[2]);

        assertThrows(RegraNegocioException.class, () -> signer.validar(String.join(".", partes)));
    }

    @Test
    void rejeitaTokenExpirado() {
        HmacCheckinQrTokenSigner signer = new HmacCheckinQrTokenSigner(SEGREDO);
        String token = signer.emitirAtividade(42L, Instant.now().minusSeconds(1));

        assertThrows(RegraNegocioException.class, () -> signer.validar(token));
    }

    @Test
    void exigeSegredoComTamanhoMinimo() {
        HmacCheckinQrTokenSigner signer = new HmacCheckinQrTokenSigner("curta");

        assertThrows(IllegalStateException.class,
                () -> signer.emitir(25L, Instant.now().plusSeconds(300)));
    }

    private static String trocarPrimeiroCaractere(String valor) {
        char primeiro = valor.charAt(0) == 'A' ? 'B' : 'A';
        return primeiro + valor.substring(1);
    }
}
