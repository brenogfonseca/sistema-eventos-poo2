package br.ueg.eventos.application.service.inscricao;

import br.ueg.eventos.application.port.in.inscricao.CalcularFrequenciaCertificadoPort;
import br.ueg.eventos.application.port.out.CertificadoPdfGeneratorPort;
import br.ueg.eventos.application.port.out.CertificadoRepositoryPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.InscricaoEventoRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.*;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryInscricaoEventoRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmitirCertificadoServiceTest {
    private static final Long EVENTO_ID = 21L;
    private static final Long USUARIO_ID = 31L;
    private static final Instant AGORA = Instant.parse("2027-05-20T12:00:00Z");
    private static final byte[] PDF = "%PDF-demo".getBytes(java.nio.charset.StandardCharsets.UTF_8);

    @Test
    void participanteElegivelRecebePdfComCodigoVerificavelEHistorico() {
        Fixture fixture = new Fixture(resultado(true, true), false);

        var documento = fixture.service.executar(fixture.inscricao.getId(), USUARIO_ID);

        assertEquals("certificado-evento-21-usuario-31.pdf", documento.nomeArquivo());
        assertArrayEquals(PDF, documento.conteudo());
        assertNotNull(documento.codigoVerificacao());
        assertTrue(documento.codigoVerificacao().matches("UEG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}"));
        assertEquals(documento.codigoVerificacao(), fixture.certificados.registro.codigoVerificacao());
        assertEquals(1, fixture.certificados.emissoes.get());
    }

    @Test
    void naoEmiteCertificadoQuandoParticipanteEstaInelegivel() {
        Fixture fixture = new Fixture(resultado(true, false), false);

        RegraNegocioException erro = assertThrows(RegraNegocioException.class,
                () -> fixture.service.executar(fixture.inscricao.getId(), USUARIO_ID));

        assertEquals("A frequência não atingiu o critério mínimo.", erro.getMessage());
        assertEquals(0, fixture.certificados.emissoes.get());
    }

    @Test
    void somenteContaInscritaPodeObterCertificado() {
        Fixture fixture = new Fixture(resultado(true, true), false);

        assertThrows(AcessoNegadoException.class,
                () -> fixture.service.executar(fixture.inscricao.getId(), 999L));
        assertEquals(0, fixture.certificados.emissoes.get());
    }

    @Test
    void naoLiberaCertificadoAntesDoEncerramentoDoEvento() {
        Fixture fixture = new Fixture(resultado(true, true), true);

        assertThrows(RegraNegocioException.class,
                () -> fixture.service.executar(fixture.inscricao.getId(), USUARIO_ID));
        assertEquals(0, fixture.certificados.emissoes.get());
    }

    @Test
    void emissaoRepetidaPreservaHistoricoEUsaMesmoCodigoSemRecalcularFrequencia() {
        Fixture fixture = new Fixture(resultado(true, true), false);
        String codigoOriginal = "UEG-AB12-CD34-EF56";
        fixture.certificados.registro = new CertificadoRepositoryPort.RegistroCertificado(
                EVENTO_ID, USUARIO_ID, null, "PARTICIPANTE", 240, AGORA, codigoOriginal);

        var documento = fixture.service.executar(fixture.inscricao.getId(), USUARIO_ID);

        assertEquals(codigoOriginal, documento.codigoVerificacao());
        assertEquals(0, fixture.calculos.get());
        assertEquals(0, fixture.certificados.emissoes.get());
    }

    private static CalcularFrequenciaCertificadoPort.Resultado resultado(boolean habilitado, boolean elegivel) {
        return new CalcularFrequenciaCertificadoPort.Resultado(habilitado, 75,
                "PERCENTUAL", 0, "DINAMICA", 240, 80.0, 240, 300, elegivel,
                elegivel ? null : "A frequência não atingiu o critério mínimo.");
    }

    private static final class Fixture {
        private final InscricaoEvento inscricao;
        private final FakeCertificados certificados = new FakeCertificados();
        private final AtomicInteger calculos = new AtomicInteger();
        private final EmitirCertificadoService service;

        private Fixture(CalcularFrequenciaCertificadoPort.Resultado resultado, boolean eventoAindaAberto) {
            ZoneId zone = ZoneId.of("America/Sao_Paulo");
            LocalDateTime fimEvento = LocalDateTime.ofInstant(AGORA, zone).minusHours(2);
            if (eventoAindaAberto) fimEvento = LocalDateTime.ofInstant(AGORA, zone).plusHours(2);
            Evento evento = new Evento(EVENTO_ID, "Evento certificado", "Descrição",
                    new Periodo(fimEvento.minusHours(4), fimEvento), 100,
                    true, false, true, 75,
                    "PRESENCIAL", "ENCERRADO", zone.getId(), null,
                    "PERCENTUAL", 75, "DINAMICA", 0,
                    "ESCOLHA_ATIVIDADES", true);
            InscricaoEventoRepositoryPort inscricoes = new InMemoryInscricaoEventoRepository();
            inscricao = inscricoes.salvar(new InscricaoEvento(EVENTO_ID, USUARIO_ID));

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
                @Override public Optional<Usuario> buscarPorEmail(String email) {
                    return usuario.getEmail().equalsIgnoreCase(email) ? Optional.of(usuario) : Optional.empty();
                }
                @Override public List<Usuario> listarTodos() { return List.of(usuario); }
                @Override public void deletar(Integer id) { }
            };
            CalcularFrequenciaCertificadoPort frequencia = (idInscricao, idUsuario) -> {
                calculos.incrementAndGet();
                return resultado;
            };
            CertificadoPdfGeneratorPort gerador = new CertificadoPdfGeneratorPort() {
                @Override public byte[] gerar(String participante, String nomeEvento, double percentual,
                        int minimo, int cargaMinutos, LocalDateTime emitidoEm) { return PDF; }
                @Override public byte[] gerarParticipante(String participante, String nomeEvento,
                        String resumo, int cargaMinutos, LocalDateTime emitidoEm) { return PDF; }
                @Override public byte[] gerarProgramacao(String nome, String nomeEvento,
                        String papel, int cargaMinutos, LocalDateTime emitidoEm) { return PDF; }
            };
            service = new EmitirCertificadoService(inscricoes, eventos, usuarios, frequencia,
                    certificados, gerador, Clock.fixed(AGORA, ZoneOffset.UTC));
        }
    }

    private static final class FakeCertificados implements CertificadoRepositoryPort {
        private final AtomicInteger emissoes = new AtomicInteger();
        private RegistroCertificado registro;

        @Override public void registrar(Long idEvento, Long idUsuario, int cargaMinutos, String arquivo) { }
        @Override public void registrarPessoaProgramacao(Long idEvento, Long idPessoa, String papel,
                int cargaMinutos, String arquivo) { }
        @Override public RegistroCertificado registrarHistorico(Long idEvento, Long idUsuario,
                int cargaMinutos, String arquivo, String codigo) {
            emissoes.incrementAndGet();
            if (registro == null) registro = new RegistroCertificado(idEvento, idUsuario, null,
                    "PARTICIPANTE", cargaMinutos, AGORA, codigo);
            return registro;
        }
        @Override public RegistroCertificado registrarPessoaHistorico(Long idEvento, Long idPessoa,
                String papel, int cargaMinutos, String arquivo, String codigo) { return null; }
        @Override public Optional<RegistroCertificado> buscarPorCodigo(String codigo) {
            return registro != null && codigo.equals(registro.codigoVerificacao())
                    ? Optional.of(registro) : Optional.empty();
        }
        @Override public Optional<RegistroCertificado> buscarPorParticipante(Long idEvento, Long idUsuario) {
            return registro != null && idEvento.equals(registro.idEvento()) && idUsuario.equals(registro.idUsuario())
                    ? Optional.of(registro) : Optional.empty();
        }
        @Override public Optional<RegistroCertificado> buscarPorPessoaProgramacao(Long idEvento,
                Long idPessoa, String tipo) { return Optional.empty(); }
        @Override public void registrarResultadoEmail(String codigo, String destino,
                boolean enviado, String erro) { }
    }
}
