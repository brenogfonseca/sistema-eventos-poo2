package br.ueg.eventos.application.service.pessoa;

import br.ueg.eventos.application.port.out.AtividadeRepositoryPort;
import br.ueg.eventos.application.port.out.CertificadoPdfGeneratorPort;
import br.ueg.eventos.application.port.out.CertificadoRepositoryPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.PessoaProgramacaoRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.*;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmitirCertificadoProgramacaoServiceTest {
    private static final Long EVENTO_ID = 21L;
    private static final Long PESSOA_ID = 55L;
    private static final Long ATIVIDADE_ID = 101L;
    private static final Instant AGORA = Instant.parse("2027-05-20T12:00:00Z");
    private static final byte[] PDF = "%PDF-programacao".getBytes(java.nio.charset.StandardCharsets.UTF_8);

    @Test
    void emiteCertificadoDePalestranteComCargaDaAtividadeECodigo() {
        Fixture fixture = new Fixture(false, true);

        var documento = fixture.service.executar(EVENTO_ID, PESSOA_ID, " palestrante ");

        assertEquals("certificado-evento-21-pessoa-55-palestrante.pdf", documento.nomeArquivo());
        assertArrayEquals(PDF, documento.conteudo());
        assertNotNull(documento.codigoVerificacao());
        assertEquals(120, fixture.certificados.registro.cargaHorariaMinutos());
        assertEquals(documento.codigoVerificacao(), fixture.certificados.registro.codigoVerificacao());
    }

    @Test
    void naoAlteraCargaOuCodigoHistoricosAoReemitirCertificado() {
        Fixture fixture = new Fixture(false, true);
        String codigoHistorico = "UEG-ABCD-EFGH-JKLM";
        fixture.certificados.registro = new CertificadoRepositoryPort.RegistroCertificado(
                EVENTO_ID, null, PESSOA_ID, "PALESTRANTE", 90, AGORA, codigoHistorico);

        var documento = fixture.service.executar(EVENTO_ID, PESSOA_ID, "PALESTRANTE");

        assertEquals(codigoHistorico, documento.codigoVerificacao());
        assertEquals(90, fixture.certificados.registro.cargaHorariaMinutos());
        assertEquals(90, fixture.gerador.cargaHorariaMinutos);
    }

    @Test
    void aceitaSomentePapeisPrevistosEExigeVinculoNoEvento() {
        Fixture fixture = new Fixture(false, false);

        assertThrows(RegraNegocioException.class,
                () -> fixture.service.executar(EVENTO_ID, PESSOA_ID, "ORGANIZADOR"));
        assertThrows(RegraNegocioException.class,
                () -> fixture.service.executar(EVENTO_ID, PESSOA_ID, "PALESTRANTE"));
    }

    @Test
    void naoLiberaCertificadoSeEventoNaoTerminouOuCertificadoEstaDesabilitado() {
        assertThrows(RegraNegocioException.class,
                () -> new Fixture(true, true).service.executar(EVENTO_ID, PESSOA_ID, "PALESTRANTE"));
        assertThrows(RegraNegocioException.class,
                () -> new Fixture(false, true, false).service.executar(EVENTO_ID, PESSOA_ID, "PALESTRANTE"));
    }

    private static final class Fixture {
        private final FakeCertificados certificados = new FakeCertificados();
        private final FakeGerador gerador = new FakeGerador();
        private final EmitirCertificadoProgramacaoService service;

        private Fixture(boolean eventoAindaAberto, boolean pessoaVinculada) {
            this(eventoAindaAberto, pessoaVinculada, true);
        }

        private Fixture(boolean eventoAindaAberto, boolean pessoaVinculada, boolean certificadoHabilitado) {
            ZoneId zone = ZoneId.of("America/Sao_Paulo");
            LocalDateTime fim = eventoAindaAberto
                    ? LocalDateTime.ofInstant(AGORA, zone).plusHours(1)
                    : LocalDateTime.ofInstant(AGORA, zone).minusHours(1);
            Evento evento = new Evento(EVENTO_ID, "Evento", "Descrição",
                    new Periodo(fim.minusHours(4), fim), 50,
                    true, false, certificadoHabilitado, 75,
                    "PRESENCIAL", "ENCERRADO", zone.getId(), null,
                    "PERCENTUAL", 75, "DINAMICA", 0,
                    "ESCOLHA_ATIVIDADES", true);
            EventoRepositoryPort eventos = new EventoRepositoryPort() {
                @Override public Evento salvar(Evento valor) { return valor; }
                @Override public Optional<Evento> buscarPorId(Long id) {
                    return EVENTO_ID.equals(id) ? Optional.of(evento) : Optional.empty();
                }
                @Override public List<Evento> listarTodos() { return List.of(evento); }
                @Override public void deletar(Long id) { }
            };
            Atividade atividade = new Atividade(ATIVIDADE_ID, "Palestra", EVENTO_ID, null,
                    LocalTime.of(6, 0), LocalTime.of(8, 0), LocalDate.of(2027, 5, 20),
                    false, 0, 0, "Palestra", TipoFrequenciaEnum.CHECKIN,
                    null, MetodoIdentificacaoCheckinEnum.QR);
            AtividadeRepositoryPort atividades = new AtividadeRepositoryPort() {
                @Override public Atividade salvar(Atividade valor) { return valor; }
                @Override public Optional<Atividade> buscarPorId(Long id) {
                    return ATIVIDADE_ID.equals(id) ? Optional.of(atividade) : Optional.empty();
                }
                @Override public List<Atividade> listarPorEvento(Long idEvento) { return List.of(atividade); }
                @Override public void excluir(Long id) { }
            };
            PessoaProgramacao pessoa = new PessoaProgramacao(PESSOA_ID, "Palestrante", "UEG",
                    "Biografia", null, "palestrante@example.org");
            PessoaProgramacaoRepositoryPort pessoas = new PessoaProgramacaoRepositoryPort() {
                private final List<VinculoPessoa> vinculos = pessoaVinculada
                        ? List.of(new VinculoPessoa(ATIVIDADE_ID, "PALESTRANTE", pessoa)) : List.of();
                @Override public PessoaProgramacao vincular(Long idAtividade, PessoaProgramacao valor, String papel) { return valor; }
                @Override public PessoaProgramacao atualizarVinculo(Long idAtividade, Long idPessoa, PessoaProgramacao valor, String papel) { return valor; }
                @Override public void removerVinculo(Long idAtividade, Long idPessoa) { }
                @Override public List<VinculoPessoa> listarPorAtividade(Long idAtividade) { return vinculos; }
                @Override public List<VinculoPessoa> listarPorEvento(Long idEvento) { return vinculos; }
            };
            service = new EmitirCertificadoProgramacaoService(eventos, atividades, pessoas,
                    certificados, gerador, Clock.fixed(AGORA, ZoneOffset.UTC));
        }
    }

    private static final class FakeCertificados implements CertificadoRepositoryPort {
        private RegistroCertificado registro;
        @Override public void registrar(Long evento, Long usuario, int minutos, String arquivo) { }
        @Override public void registrarPessoaProgramacao(Long evento, Long pessoa, String papel, int minutos, String arquivo) { }
        @Override public RegistroCertificado registrarHistorico(Long evento, Long usuario,
                int minutos, String arquivo, String codigo) { return null; }
        @Override public RegistroCertificado registrarPessoaHistorico(Long evento, Long pessoa,
                String papel, int minutos, String arquivo, String codigo) {
            if (registro == null) registro = new RegistroCertificado(evento, null, pessoa,
                    papel, minutos, AGORA, codigo);
            else if (registro.codigoVerificacao() == null) registro = new RegistroCertificado(evento, null,
                    pessoa, papel, registro.cargaHorariaMinutos(), registro.emitidoEm(), codigo);
            return registro;
        }
        @Override public Optional<RegistroCertificado> buscarPorCodigo(String codigo) {
            return registro != null && codigo.equals(registro.codigoVerificacao()) ? Optional.of(registro) : Optional.empty();
        }
        @Override public Optional<RegistroCertificado> buscarPorParticipante(Long evento, Long usuario) { return Optional.empty(); }
        @Override public Optional<RegistroCertificado> buscarPorPessoaProgramacao(Long evento, Long pessoa, String tipo) {
            return registro != null && evento.equals(registro.idEvento()) && pessoa.equals(registro.idPessoaProgramacao())
                    && tipo.equals(registro.tipo()) ? Optional.of(registro) : Optional.empty();
        }
        @Override public void registrarResultadoEmail(String codigo, String destino, boolean enviado, String erro) { }
    }

    private static final class FakeGerador implements CertificadoPdfGeneratorPort {
        private int cargaHorariaMinutos;
        @Override public byte[] gerar(String pessoa, String evento, double frequencia, int minimo,
                int cargaMinutos, LocalDateTime emitidoEm) { return PDF; }
        @Override public byte[] gerarParticipante(String pessoa, String evento, String resumo,
                int cargaMinutos, LocalDateTime emitidoEm) { return PDF; }
        @Override public byte[] gerarProgramacao(String nome, String evento, String papel,
                int cargaMinutos, LocalDateTime emitidoEm) {
            cargaHorariaMinutos = cargaMinutos;
            return PDF;
        }
        @Override public byte[] gerarProgramacao(String nome, String evento, String papel,
                int cargaMinutos, LocalDateTime emitidoEm, String codigo) {
            cargaHorariaMinutos = cargaMinutos;
            return PDF;
        }
    }
}
