package br.ueg.eventos.infrastructure.adapter.out.security;

import br.ueg.eventos.application.port.out.AuthenticationTokenPort;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HmacAuthenticationTokenSignerTest {
    private static final String SEGREDO = "chave-de-teste-segura-com-mais-de-32-bytes";

    @Test
    void emiteTokenAssinadoERecuperaPrincipal() {
        HmacAuthenticationTokenSigner signer = new HmacAuthenticationTokenSigner(SEGREDO);

        AuthenticationTokenPort.Token token = signer.emitir(17, "USUARIO");
        AuthenticationTokenPort.Principal principal = signer.validar(token.valor());

        assertEquals(17, principal.idUsuario());
        assertEquals("USUARIO", principal.perfil());
        assertEquals(token.expiraEm().getEpochSecond(), principal.expiraEm().getEpochSecond());
        assertTrue(token.expiraEm().isAfter(java.time.Instant.now()));
        assertTrue(!token.valor().contains(SEGREDO));
    }

    @Test
    void rejeitaTokenComAssinaturaAlterada() {
        HmacAuthenticationTokenSigner signer = new HmacAuthenticationTokenSigner(SEGREDO);
        String token = signer.emitir(17, "USUARIO").valor();
        String[] partes = token.split("\\.", -1);
        partes[2] = (partes[2].charAt(0) == 'A' ? 'B' : 'A') + partes[2].substring(1);

        assertThrows(IllegalArgumentException.class,
                () -> signer.validar(String.join(".", partes)));
    }

    @Test
    void recusaSegredoAusenteOuMenorQueOExigido() {
        HmacAuthenticationTokenSigner signer = new HmacAuthenticationTokenSigner("curta");

        assertThrows(IllegalStateException.class, () -> signer.emitir(17, "USUARIO"));
    }
}
