package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UsuarioTest {
    @Test
    void normalizaNomeEmailECpfAoCriarConta() {
        Usuario usuario = new Usuario("  Ana Silva  ", " ANA@EXEMPLO.COM ",
                "SenhaForte#123", "hash", Perfil.USUARIO, "529.982.247-25");

        assertEquals("Ana Silva", usuario.getNome());
        assertEquals("ana@exemplo.com", usuario.getEmail());
        assertEquals("52998224725", usuario.getCpf());
        assertEquals("***.***.***-25", usuario.getCpfMascarado());
    }

    @Test
    void rejeitaEmailCpfESenhaInvalidos() {
        assertThrows(RegraNegocioException.class, () -> new Usuario(
                "Ana", "email-invalido", "SenhaForte#123", "hash", Perfil.USUARIO));
        assertThrows(RegraNegocioException.class, () -> new Usuario(
                "Ana", "ana@exemplo.com", "senha", "hash", Perfil.USUARIO));
        assertThrows(RegraNegocioException.class, () -> new Usuario(
                "Ana", "ana@exemplo.com", "SenhaForte#123", "hash", Perfil.USUARIO, "123"));
    }

    @Test
    void somenteAdministradorAlteraPerfilENomeETrimado() {
        Usuario usuario = new Usuario(2, "Ana", "ana@exemplo.com", "hash", Perfil.USUARIO);
        Usuario administrador = new Usuario(1, "Admin", "admin@exemplo.com", "hash", Perfil.ADMINISTRADOR);
        Usuario participante = new Usuario(3, "Outro", "outro@exemplo.com", "hash", Perfil.USUARIO);

        assertThrows(AcessoNegadoException.class, () -> usuario.alterarPerfil(participante, Perfil.ADMINISTRADOR));
        usuario.alterarPerfil(administrador, Perfil.ADMINISTRADOR);
        usuario.alterarNome("  Ana Silva  ");

        assertEquals(Perfil.ADMINISTRADOR, usuario.getPerfil());
        assertEquals("Ana Silva", usuario.getNome());
    }
}
