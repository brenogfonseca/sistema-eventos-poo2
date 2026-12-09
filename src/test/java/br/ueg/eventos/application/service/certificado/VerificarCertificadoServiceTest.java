package br.ueg.eventos.application.service.certificado;

import br.ueg.eventos.application.port.out.CertificadoRepositoryPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.PessoaProgramacaoRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VerificarCertificadoServiceTest {
    private static final Long EVENTO_ID = 21L;
    private static final Long USUARIO_ID = 31L;
    private static final String CODIGO = "UEG-ABCD-EFGH-JKLM";
    private static final Instant EMITIDO = Instant.parse("2027-05-20T10:15:00Z");

    @Test
    void codigoValidoRetornaDadosDoTitularEventoCargaEHorarioLocal() {
        Fixture fixture = new Fixture();

        var resultado = fixture.service.executar(CODIGO).orElseThrow();

        assertEquals("Participante", resultado.titular());
        assertEquals("Evento", resultado.evento());
        assertEquals("PARTICIPANTE", resultado.tipo());
        assertEquals(240, resultado.cargaHorariaMinutos());
        assertEquals(LocalDateTime.parse("2027-05-20T07:15:00"), resultado.emitidoEm());
        assertEquals(CODIGO, resultado.codigoVerificacao());
    }

    @Test
    void codigoNaoEncontradoRetornaVazioEFormatoInvalidoERejeitado() {
        Fixture fixture = new Fixture();

        assertTrue(fixture.service.executar("UEG-2222-3333-4444").isEmpty());
        assertThrows(RegraNegocioException.class, () -> fixture.service.executar("nao-e-um-codigo"));
    }

    private static final class Fixture {
        private final CertificadoRepositoryPort.RegistroCertificado registro =
                new CertificadoRepositoryPort.RegistroCertificado(EVENTO_ID, USUARIO_ID,
                        null, "PARTICIPANTE", 240, EMITIDO, CODIGO);
        private final VerificarCertificadoService service;

        private Fixture() {
            CertificadoRepositoryPort certificados = new CertificadoRepositoryPort() {
                @Override public void registrar(Long evento, Long usuario, int carga, String arquivo) { }
                @Override public void registrarPessoaProgramacao(Long evento, Long pessoa, String papel, int carga, String arquivo) { }
                @Override public RegistroCertificado registrarHistorico(Long evento, Long usuario,
                        int carga, String arquivo, String codigo) { return registro; }
                @Override public RegistroCertificado registrarPessoaHistorico(Long evento, Long pessoa,
                        String papel, int carga, String arquivo, String codigo) { return registro; }
                @Override public Optional<RegistroCertificado> buscarPorCodigo(String codigo) {
                    return CODIGO.equals(codigo) ? Optional.of(registro) : Optional.empty();
                }
                @Override public Optional<RegistroCertificado> buscarPorParticipante(Long evento, Long usuario) {
                    return Optional.empty();
                }
                @Override public Optional<RegistroCertificado> buscarPorPessoaProgramacao(Long evento, Long pessoa, String tipo) {
                    return Optional.empty();
                }
                @Override public void registrarResultadoEmail(String codigo, String destino, boolean enviado, String erro) { }
            };
            Evento evento = new Evento(EVENTO_ID, "Evento", "Descrição",
                    new Periodo(LocalDateTime.parse("2027-05-20T06:00:00"),
                            LocalDateTime.parse("2027-05-20T20:00:00")), 100,
                    false, false, false, 75,
                    "PRESENCIAL", "ENCERRADO", "America/Sao_Paulo", null);
            EventoRepositoryPort eventos = new EventoRepositoryPort() {
                @Override public Evento salvar(Evento valor) { return valor; }
                @Override public Optional<Evento> buscarPorId(Long id) {
                    return EVENTO_ID.equals(id) ? Optional.of(evento) : Optional.empty();
                }
                @Override public List<Evento> listarTodos() { return List.of(evento); }
                @Override public void deletar(Long id) { }
            };
            Usuario usuario = new Usuario(Math.toIntExact(USUARIO_ID), "Participante",
                    "participante@example.org", "hash", Perfil.USUARIO);
            UsuarioRepositoryPort usuarios = new UsuarioRepositoryPort() {
                @Override public Usuario salvar(Usuario valor) { return valor; }
                @Override public Optional<Usuario> buscarPorId(Integer id) {
                    return usuario.getId().equals(id) ? Optional.of(usuario) : Optional.empty();
                }
                @Override public Optional<Usuario> buscarPorEmail(String email) { return Optional.empty(); }
                @Override public List<Usuario> listarTodos() { return List.of(usuario); }
                @Override public void deletar(Integer id) { }
            };
            PessoaProgramacaoRepositoryPort pessoas = new PessoaProgramacaoRepositoryPort() {
                @Override public PessoaProgramacao vincular(Long atividade, PessoaProgramacao pessoa, String papel) { return pessoa; }
                @Override public PessoaProgramacao atualizarVinculo(Long atividade, Long id, PessoaProgramacao pessoa, String papel) { return pessoa; }
                @Override public void removerVinculo(Long atividade, Long id) { }
                @Override public List<VinculoPessoa> listarPorAtividade(Long atividade) { return List.of(); }
                @Override public List<VinculoPessoa> listarPorEvento(Long evento) { return List.of(); }
            };
            service = new VerificarCertificadoService(certificados, eventos, usuarios, pessoas);
        }
    }
}
