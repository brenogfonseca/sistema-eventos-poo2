package br.ueg.eventos.application.service.frequencia;

import br.ueg.eventos.application.port.out.CheckinQrTokenSignerPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Evento;
import br.ueg.eventos.domain.model.InscricaoEvento;
import br.ueg.eventos.domain.model.Periodo;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryInscricaoEventoRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GerarCheckinQrServiceTest {
    private static final Long EVENTO_ID = 15L;
    private static final Long USUARIO_ID = 27L;
    private static final Long INSCRICAO_ID = 35L;
    private static final Instant AGORA = Instant.parse("2027-05-20T10:00:00Z");
    private static final Instant FIM_EVENTO = Instant.parse("2027-05-20T11:00:00Z");

    @Test
    void emiteQrDaInscricaoAutenticadaComValidadeAteFimDoEvento() {
        FakeSigner signer = new FakeSigner();
        Fixture fixture = new Fixture(false, false, signer);

        var dados = fixture.service.executar(INSCRICAO_ID, Math.toIntExact(USUARIO_ID));

        assertEquals(INSCRICAO_ID, signer.idInscricaoEvento);
        assertEquals(FIM_EVENTO, signer.expiraEm);
        assertEquals("qr-pessoal", dados.getToken());
        assertEquals(FIM_EVENTO, dados.getExpiraEm());
    }

    @Test
    void soEmiteQrParaOUsuarioDonoDaInscricaoAtiva() {
        Fixture fixture = new Fixture(false, false, new FakeSigner());

        assertThrows(AcessoNegadoException.class,
                () -> fixture.service.executar(INSCRICAO_ID, Math.toIntExact(USUARIO_ID + 1)));
        assertThrows(RegraNegocioException.class,
                () -> new Fixture(true, false, new FakeSigner()).service
                        .executar(INSCRICAO_ID, Math.toIntExact(USUARIO_ID)));
    }

    @Test
    void recusaQrQuandoEventoJaTerminou() {
        Fixture fixture = new Fixture(false, true, new FakeSigner());

        assertThrows(RegraNegocioException.class,
                () -> fixture.service.executar(INSCRICAO_ID, Math.toIntExact(USUARIO_ID)));
    }

    @Test
    void exigeSessaoAutenticadaEIdDeInscricaoValido() {
        Fixture fixture = new Fixture(false, false, new FakeSigner());

        assertThrows(AcessoNegadoException.class, () -> fixture.service.executar(INSCRICAO_ID, null));
        assertThrows(RegraNegocioException.class, () -> fixture.service.executar(0L, Math.toIntExact(USUARIO_ID)));
    }

    private static final class Fixture {
        private final GerarCheckinQrService service;

        private Fixture(boolean cancelada, boolean eventoEncerrado, FakeSigner signer) {
            InscricaoEvento inscricao = new InscricaoEvento(INSCRICAO_ID, EVENTO_ID, USUARIO_ID, cancelada);
            InMemoryInscricaoEventoRepository inscricoes = new InMemoryInscricaoEventoRepository();
            inscricoes.salvar(inscricao);
            LocalDateTime fim = eventoEncerrado
                    ? LocalDateTime.parse("2027-05-20T07:00:00")
                    : LocalDateTime.parse("2027-05-20T08:00:00");
            Evento evento = new Evento(EVENTO_ID, "Evento", "Teste",
                    new Periodo(LocalDateTime.parse("2027-05-20T06:00:00"), fim), 50,
                    true, false, false, 75,
                    "PRESENCIAL", "PUBLICADO", "America/Sao_Paulo", null);
            EventoRepositoryPort eventos = new EventoRepositoryPort() {
                @Override public Evento salvar(Evento valor) { return valor; }
                @Override public Optional<Evento> buscarPorId(Long id) {
                    return EVENTO_ID.equals(id) ? Optional.of(evento) : Optional.empty();
                }
                @Override public List<Evento> listarTodos() { return List.of(evento); }
                @Override public void deletar(Long id) { }
            };
            service = new GerarCheckinQrService(inscricoes, eventos, signer,
                    Clock.fixed(AGORA, ZoneOffset.UTC));
        }
    }

    private static final class FakeSigner implements CheckinQrTokenSignerPort {
        private Long idInscricaoEvento;
        private Instant expiraEm;

        @Override public String emitir(Long id, Instant expira) {
            idInscricaoEvento = id;
            expiraEm = expira;
            return "qr-pessoal";
        }
        @Override public String emitirAtividade(Long id, Instant expira) {
            throw new UnsupportedOperationException();
        }
        @Override public DadosToken validar(String token) { throw new UnsupportedOperationException(); }
    }
}
