package br.ueg.eventos.application.service.frequencia;

import br.ueg.eventos.application.port.out.AtividadeRepositoryPort;
import br.ueg.eventos.application.port.out.CheckinQrTokenSignerPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Atividade;
import br.ueg.eventos.domain.model.Evento;
import br.ueg.eventos.domain.model.MetodoIdentificacaoCheckinEnum;
import br.ueg.eventos.domain.model.Periodo;
import br.ueg.eventos.domain.model.TipoFrequenciaEnum;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GerarQrAtividadeServiceTest {
    private static final Long EVENTO_ID = 1L;
    private static final Long ATIVIDADE_ID = 10L;
    private static final Instant AGORA = Instant.parse("2027-05-20T10:02:10Z");
    private static final String TOKEN = "v2.a+b/c==";

    @Test
    void emiteTokenDeAtividadeValidoAteProximaJanelaDeCincoMinutos() {
        FakeSigner signer = new FakeSigner();
        GerarQrAtividadeService service = criarServico(
                atividade(TipoFrequenciaEnum.CHECKIN, MetodoIdentificacaoCheckinEnum.QR),
                evento("2027-05-20T20:00:00"), signer);

        var resultado = service.executar(ATIVIDADE_ID, "http://localhost:3000");

        assertEquals(ATIVIDADE_ID, signer.idAtividade);
        assertEquals(Instant.parse("2027-05-20T10:05:00Z"), signer.expiraEm);
        assertEquals(TOKEN, resultado.token());
        assertEquals(signer.expiraEm, resultado.expiraEm());
        assertTrue(resultado.url().endsWith("/checkin_participante.php?token=v2.a%2Bb%2Fc%3D%3D"));
    }

    @Test
    void limitaExpiracaoAoFimDoEventoQuandoEleTerminaAntesDaProximaJanela() {
        FakeSigner signer = new FakeSigner();
        GerarQrAtividadeService service = criarServico(
                atividade(TipoFrequenciaEnum.CHECKIN, MetodoIdentificacaoCheckinEnum.QR),
                evento("2027-05-20T07:03:00"), signer);

        service.executar(ATIVIDADE_ID, "https://eventos.example.org");

        assertEquals(Instant.parse("2027-05-20T10:03:00Z"), signer.expiraEm);
    }

    @Test
    void naoGeraQrParaAtividadeComValidacaoManual() {
        GerarQrAtividadeService service = criarServico(
                atividade(TipoFrequenciaEnum.MANUAL, MetodoIdentificacaoCheckinEnum.QR),
                evento("2027-05-20T20:00:00"), new FakeSigner());

        assertThrows(RegraNegocioException.class,
                () -> service.executar(ATIVIDADE_ID, "http://localhost:3000"));
    }

    @Test
    void rejeitaEnderecoBaseInvalido() {
        GerarQrAtividadeService service = criarServico(
                atividade(TipoFrequenciaEnum.CHECKIN, MetodoIdentificacaoCheckinEnum.QR),
                evento("2027-05-20T20:00:00"), new FakeSigner());

        assertThrows(RegraNegocioException.class,
                () -> service.executar(ATIVIDADE_ID, "localhost:3000"));
    }

    private static GerarQrAtividadeService criarServico(Atividade atividade, Evento evento, FakeSigner signer) {
        AtividadeRepositoryPort atividades = new AtividadeRepositoryPort() {
            @Override public Atividade salvar(Atividade valor) { return valor; }
            @Override public Optional<Atividade> buscarPorId(Long id) {
                return ATIVIDADE_ID.equals(id) ? Optional.of(atividade) : Optional.empty();
            }
            @Override public List<Atividade> listarPorEvento(Long idEvento) { return List.of(atividade); }
            @Override public void excluir(Long id) { }
        };
        EventoRepositoryPort eventos = new EventoRepositoryPort() {
            @Override public Evento salvar(Evento valor) { return valor; }
            @Override public Optional<Evento> buscarPorId(Long id) {
                return EVENTO_ID.equals(id) ? Optional.of(evento) : Optional.empty();
            }
            @Override public List<Evento> listarTodos() { return List.of(evento); }
            @Override public void deletar(Long id) { }
        };
        return new GerarQrAtividadeService(atividades, eventos, signer,
                Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    private static Atividade atividade(TipoFrequenciaEnum politica, MetodoIdentificacaoCheckinEnum metodo) {
        return new Atividade(ATIVIDADE_ID, "Oficina", EVENTO_ID, null,
                LocalTime.of(6, 30), LocalTime.of(7, 0), LocalDate.of(2027, 5, 20),
                false, 0, 0, "Oficina", politica, null, metodo);
    }

    private static Evento evento(String fim) {
        return new Evento(EVENTO_ID, "Evento", "Demonstração",
                new Periodo(LocalDateTime.parse("2027-05-20T06:00:00"), LocalDateTime.parse(fim)),
                100, true, false, false, 75, "PRESENCIAL", "PUBLICADO", "America/Sao_Paulo", null);
    }

    private static final class FakeSigner implements CheckinQrTokenSignerPort {
        private Long idAtividade;
        private Instant expiraEm;

        @Override public String emitir(Long idInscricaoEvento, Instant expiracao) {
            throw new UnsupportedOperationException("O serviço deve emitir QR de atividade.");
        }

        @Override public String emitirAtividade(Long id, Instant expiracao) {
            idAtividade = id;
            expiraEm = expiracao;
            return TOKEN;
        }

        @Override public DadosToken validar(String token) {
            throw new UnsupportedOperationException("O serviço não valida tokens.");
        }
    }
}
