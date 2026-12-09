package br.ueg.eventos.application.service.frequencia;

import br.ueg.eventos.application.port.out.CheckinQrTokenSignerPort;
import br.ueg.eventos.application.port.out.InscricaoEventoRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.*;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryAtividadeRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryEventoRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryFrequenciaRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryInscricaoRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryUsuarioRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegistrarCheckinQrAtividadeServiceTest {
    private static final Long EVENTO_ID = 3L;
    private static final Long ATIVIDADE_ID = 8L;
    private static final Long INSCRICAO_EVENTO_ID = 12L;
    private static final Integer USUARIO_ID = 5;
    private static final String TOKEN = "qr-da-atividade";

    @Test
    void inscritoNoEventoConfirmaCheckinQrERecebeInscricaoNaAtividade() {
        Fixture fixture = new Fixture("ATIVIDADE", TipoFrequenciaEnum.CHECKIN,
                MetodoIdentificacaoCheckinEnum.QR, ModoInscricaoEvento.APENAS_EVENTO, true);

        Frequencia frequencia = fixture.service.executar(TOKEN, USUARIO_ID, "CHECKIN");

        Inscricao inscricao = fixture.inscricoes.listarPorInscricaoEvento(INSCRICAO_EVENTO_ID)
                .get(0);
        assertEquals(ATIVIDADE_ID, inscricao.getIdAtividade());
        assertEquals(USUARIO_ID.longValue(), inscricao.getIdUsuario());
        assertTrue(inscricao.estaAtiva());
        assertTrue(frequencia.isPresente());
        assertEquals(inscricao.getId().intValue(), frequencia.getIdInscricao());
        assertEquals("QR_CHECKIN", frequencia.getOrigem());
        assertEquals("CHECKIN", frequencia.getTipo());
        assertEquals(1, fixture.frequencias.listarPorInscricao(inscricao.getId().intValue()).size());
    }

    @Test
    void rejeitaQrDeEventoOuEscopoDiferenteDeAtividade() {
        Fixture fixture = new Fixture("EVENTO", TipoFrequenciaEnum.CHECKIN,
                MetodoIdentificacaoCheckinEnum.QR, ModoInscricaoEvento.APENAS_EVENTO, true);

        assertThrows(RegraNegocioException.class,
                () -> fixture.service.executar(TOKEN, USUARIO_ID, "CHECKIN"));
        assertTrue(fixture.frequencias.listarPorInscricao(1).isEmpty());
    }

    @Test
    void exigeUsuarioAutenticado() {
        Fixture fixture = new Fixture("ATIVIDADE", TipoFrequenciaEnum.CHECKIN,
                MetodoIdentificacaoCheckinEnum.QR, ModoInscricaoEvento.APENAS_EVENTO, true);

        assertThrows(RegraNegocioException.class,
                () -> fixture.service.executar(TOKEN, null, "CHECKIN"));
    }

    @Test
    void exigeInscricaoAtivaNoEvento() {
        Fixture fixture = new Fixture("ATIVIDADE", TipoFrequenciaEnum.CHECKIN,
                MetodoIdentificacaoCheckinEnum.QR, ModoInscricaoEvento.APENAS_EVENTO, false);

        assertThrows(RegraNegocioException.class,
                () -> fixture.service.executar(TOKEN, USUARIO_ID, "CHECKIN"));
        assertTrue(fixture.inscricoes.listarPorInscricaoEvento(INSCRICAO_EVENTO_ID).isEmpty());
    }

    @Test
    void rejeitaQrQuandoAtividadeExigeValidacaoManual() {
        Fixture fixture = new Fixture("ATIVIDADE", TipoFrequenciaEnum.MANUAL,
                MetodoIdentificacaoCheckinEnum.QR, ModoInscricaoEvento.APENAS_EVENTO, true);

        assertThrows(RegraNegocioException.class,
                () -> fixture.service.executar(TOKEN, USUARIO_ID, "CHECKIN"));
        assertTrue(fixture.frequencias.listarPorInscricao(1).isEmpty());
    }

    @Test
    void rejeitaQrSeAtividadeFoiConfiguradaParaBuscaPorNomeOuCpf() {
        Fixture fixture = new Fixture("ATIVIDADE", TipoFrequenciaEnum.CHECKIN,
                MetodoIdentificacaoCheckinEnum.NOME_CPF, ModoInscricaoEvento.APENAS_EVENTO, true);

        assertThrows(RegraNegocioException.class,
                () -> fixture.service.executar(TOKEN, USUARIO_ID, "CHECKIN"));
        assertFalse(fixture.inscricoes.listarPorInscricaoEvento(INSCRICAO_EVENTO_ID).stream()
                .anyMatch(i -> ATIVIDADE_ID.equals(i.getIdAtividade())));
    }

    private static final class Fixture {
        private final InMemoryInscricaoRepository inscricoes = new InMemoryInscricaoRepository();
        private final InMemoryFrequenciaRepository frequencias = new InMemoryFrequenciaRepository();
        private final RegistrarCheckinQrAtividadeService service;

        private Fixture(String escopo, TipoFrequenciaEnum politica,
                        MetodoIdentificacaoCheckinEnum metodo,
                        ModoInscricaoEvento modoInscricao, boolean inscritoNoEvento) {
            Evento evento = new Evento(EVENTO_ID, "Evento teste", "Descrição",
                    new Periodo(LocalDateTime.parse("2027-05-20T06:00:00"),
                            LocalDateTime.parse("2027-05-20T20:00:00")),
                    100, true, false, false, 75,
                    "PRESENCIAL", "PUBLICADO", "America/Sao_Paulo", null);
            evento.configurarModoInscricao(modoInscricao.name(), false);
            InMemoryEventoRepository eventos = new InMemoryEventoRepository();
            eventos.salvar(evento);

            Atividade atividade = new Atividade(ATIVIDADE_ID, "Oficina", EVENTO_ID, null,
                    LocalTime.of(8, 0), LocalTime.of(9, 0), LocalDate.of(2027, 5, 20),
                    false, 0, 0, "Oficina", politica, null, metodo);
            InMemoryAtividadeRepository atividades = new InMemoryAtividadeRepository();
            atividades.salvar(atividade);

            Usuario usuario = new Usuario(USUARIO_ID, "Participante", "aluno@example.org",
                    "hash-de-teste", Perfil.USUARIO);
            UsuarioRepositoryPort usuarios = new UsuarioRepositoryPort() {
                @Override public Usuario salvar(Usuario valor) { return valor; }
                @Override public Optional<Usuario> buscarPorId(Integer id) {
                    return USUARIO_ID.equals(id) ? Optional.of(usuario) : Optional.empty();
                }
                @Override public Optional<Usuario> buscarPorEmail(String email) {
                    return usuario.getEmail().equalsIgnoreCase(email)
                            ? Optional.of(usuario) : Optional.empty();
                }
                @Override public List<Usuario> listarTodos() { return List.of(usuario); }
                @Override public void deletar(Integer id) { }
            };

            InscricaoEvento inscricaoEvento = new InscricaoEvento(
                    INSCRICAO_EVENTO_ID, EVENTO_ID, USUARIO_ID.longValue(), false);
            InscricaoEventoRepositoryPort inscricoesEvento = new InscricaoEventoRepositoryPort() {
                @Override public InscricaoEvento salvar(InscricaoEvento valor) { return valor; }
                @Override public Optional<InscricaoEvento> buscarPorId(Long id) {
                    return INSCRICAO_EVENTO_ID.equals(id) ? Optional.of(inscricaoEvento) : Optional.empty();
                }
                @Override public Optional<InscricaoEvento> buscarPorEventoEUsuario(Long idEvento, Long idUsuario) {
                    return inscritoNoEvento && EVENTO_ID.equals(idEvento)
                            && USUARIO_ID.longValue() == idUsuario
                            ? Optional.of(inscricaoEvento) : Optional.empty();
                }
                @Override public List<InscricaoEvento> listarPorEvento(Long idEvento) {
                    return inscritoNoEvento ? List.of(inscricaoEvento) : List.of();
                }
                @Override public List<InscricaoEvento> listarPorUsuario(Long idUsuario) {
                    return inscritoNoEvento ? List.of(inscricaoEvento) : List.of();
                }
            };

            CheckinQrTokenSignerPort signer = new CheckinQrTokenSignerPort() {
                @Override public String emitir(Long idInscricaoEvento, Instant expiraEm) {
                    throw new UnsupportedOperationException();
                }
                @Override public String emitirAtividade(Long idAtividade, Instant expiraEm) {
                    throw new UnsupportedOperationException();
                }
                @Override public DadosToken validar(String recebido) {
                    if (!TOKEN.equals(recebido)) throw new RegraNegocioException("Token inválido.");
                    return new DadosToken(ATIVIDADE_ID, Instant.parse("2027-05-20T09:00:00Z"), escopo);
                }
            };

            RegistrarFrequenciaService registrarFrequencia = new RegistrarFrequenciaService(
                    frequencias, inscricoes);
            service = new RegistrarCheckinQrAtividadeService(signer, atividades, eventos,
                    usuarios, inscricoesEvento, inscricoes, frequencias, registrarFrequencia);
        }
    }
}
