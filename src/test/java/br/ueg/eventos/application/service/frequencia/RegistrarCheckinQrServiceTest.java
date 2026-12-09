package br.ueg.eventos.application.service.frequencia;

import br.ueg.eventos.application.port.out.CheckinQrTokenSignerPort;
import br.ueg.eventos.application.port.out.InscricaoEventoRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.application.port.out.VinculoColaboradorRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.*;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryAtividadeRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryEventoRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryFrequenciaRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryInscricaoRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryVinculoOrganizadorRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegistrarCheckinQrServiceTest {
    private static final Long EVENTO_ID = 3L;
    private static final Long ATIVIDADE_ID = 8L;
    private static final Long INSCRICAO_EVENTO_ID = 12L;
    private static final Integer PARTICIPANTE_ID = 5;
    private static final Integer COLABORADOR_ID = 7;
    private static final Integer USUARIO_SEM_VINCULO_ID = 9;
    private static final String TOKEN = "qr-pessoal-do-evento";

    @Test
    void colaboradorVinculadoPodeRegistrarPresencaPeloQrDaInscricao() {
        Fixture fixture = new Fixture("EVENTO", true);

        Frequencia frequencia = fixture.service.executar(TOKEN, ATIVIDADE_ID, "CHECKIN", COLABORADOR_ID);

        Inscricao inscricaoAtividade = fixture.inscricoes
                .listarPorInscricaoEvento(INSCRICAO_EVENTO_ID).get(0);
        assertTrue(frequencia.isPresente());
        assertEquals("QR_CHECKIN", frequencia.getOrigem());
        assertEquals(COLABORADOR_ID, frequencia.getIdResponsavel());
        assertEquals(inscricaoAtividade.getId().intValue(), frequencia.getIdInscricao());
    }

    @Test
    void colaboradorNaoPodeUsarQrParaMarcarAusenciaOuCorrigirStatus() {
        Fixture fixture = new Fixture("EVENTO", true);
        Frequencia primeiroRegistro = fixture.service.executar(
                TOKEN, ATIVIDADE_ID, "CHECKIN", COLABORADOR_ID);

        assertThrows(RegraNegocioException.class, () -> fixture.service.executar(
                TOKEN, ATIVIDADE_ID, "AUSENTE", COLABORADOR_ID));
        List<Frequencia> historico = fixture.frequencias
                .listarPorInscricao(primeiroRegistro.getIdInscricao());
        assertEquals(1, historico.size());
        assertTrue(historico.get(0).isPresente());
        assertEquals("QR_CHECKIN", historico.get(0).getOrigem());
    }

    @Test
    void usuarioSemVinculoDeOrganizadorOuColaboradorNaoPodeRegistrarPresenca() {
        Fixture fixture = new Fixture("EVENTO", false);

        assertThrows(AcessoNegadoException.class, () -> fixture.service.executar(
                TOKEN, ATIVIDADE_ID, "CHECKIN", USUARIO_SEM_VINCULO_ID));
        assertTrue(fixture.inscricoes.listarPorInscricaoEvento(INSCRICAO_EVENTO_ID).isEmpty());
        assertTrue(fixture.frequencias.listarPorInscricao(1).isEmpty());
    }

    @Test
    void qrTemporarioDaAtividadeNaoPodeSerUsadoNoFluxoDeLeituraDaEquipe() {
        Fixture fixture = new Fixture("ATIVIDADE", true);

        assertThrows(RegraNegocioException.class, () -> fixture.service.executar(
                TOKEN, ATIVIDADE_ID, "CHECKIN", COLABORADOR_ID));
        assertTrue(fixture.frequencias.listarPorInscricao(1).isEmpty());
    }

    private static final class Fixture {
        private final InMemoryInscricaoRepository inscricoes = new InMemoryInscricaoRepository();
        private final InMemoryFrequenciaRepository frequencias = new InMemoryFrequenciaRepository();
        private final RegistrarCheckinQrService service;

        private Fixture(String escopoToken, boolean colaboradorVinculado) {
            Evento evento = new Evento(EVENTO_ID, "Evento teste", "Descrição",
                    new Periodo(LocalDateTime.parse("2027-05-20T06:00:00"),
                            LocalDateTime.parse("2027-05-20T20:00:00")),
                    100, true, false, false, 75,
                    "PRESENCIAL", "PUBLICADO", "America/Sao_Paulo", null);
            evento.configurarModoInscricao(ModoInscricaoEvento.APENAS_EVENTO.name(), false);
            InMemoryEventoRepository eventos = new InMemoryEventoRepository();
            eventos.salvar(evento);

            Atividade atividade = new Atividade(ATIVIDADE_ID, "Oficina", EVENTO_ID, null,
                    LocalTime.of(8, 0), LocalTime.of(9, 0), LocalDate.of(2027, 5, 20),
                    false, 0, 0, "Oficina", TipoFrequenciaEnum.CHECKIN, null,
                    MetodoIdentificacaoCheckinEnum.QR);
            InMemoryAtividadeRepository atividades = new InMemoryAtividadeRepository();
            atividades.salvar(atividade);

            Usuario participante = usuario(PARTICIPANTE_ID, "Participante");
            Usuario colaborador = usuario(COLABORADOR_ID, "Colaborador");
            Usuario semVinculo = usuario(USUARIO_SEM_VINCULO_ID, "Outro usuário");
            UsuarioRepositoryPort usuarios = new UsuarioRepositoryPort() {
                private final List<Usuario> valores = List.of(participante, colaborador, semVinculo);
                @Override public Usuario salvar(Usuario valor) { return valor; }
                @Override public Optional<Usuario> buscarPorId(Integer id) {
                    return valores.stream().filter(u -> u.getId().equals(id)).findFirst();
                }
                @Override public Optional<Usuario> buscarPorEmail(String email) {
                    return valores.stream().filter(u -> u.getEmail().equalsIgnoreCase(email)).findFirst();
                }
                @Override public List<Usuario> listarTodos() { return valores; }
                @Override public void deletar(Integer id) { }
            };

            InscricaoEvento inscricaoEvento = new InscricaoEvento(
                    INSCRICAO_EVENTO_ID, EVENTO_ID, PARTICIPANTE_ID.longValue(), false);
            InscricaoEventoRepositoryPort inscricoesEvento = new InscricaoEventoRepositoryPort() {
                @Override public InscricaoEvento salvar(InscricaoEvento valor) { return valor; }
                @Override public Optional<InscricaoEvento> buscarPorId(Long id) {
                    return INSCRICAO_EVENTO_ID.equals(id) ? Optional.of(inscricaoEvento) : Optional.empty();
                }
                @Override public Optional<InscricaoEvento> buscarPorEventoEUsuario(Long idEvento, Long idUsuario) {
                    return Optional.empty();
                }
                @Override public List<InscricaoEvento> listarPorEvento(Long idEvento) { return List.of(inscricaoEvento); }
                @Override public List<InscricaoEvento> listarPorUsuario(Long idUsuario) { return List.of(inscricaoEvento); }
            };

            CheckinQrTokenSignerPort signer = new CheckinQrTokenSignerPort() {
                @Override public String emitir(Long idInscricaoEvento, Instant expiraEm) {
                    throw new UnsupportedOperationException();
                }
                @Override public String emitirAtividade(Long idAtividade, Instant expiraEm) {
                    throw new UnsupportedOperationException();
                }
                @Override public DadosToken validar(String token) {
                    if (!TOKEN.equals(token)) throw new RegraNegocioException("Token inválido.");
                    return new DadosToken(INSCRICAO_EVENTO_ID,
                            Instant.parse("2027-05-20T09:00:00Z"), escopoToken);
                }
            };

            VinculoColaboradorRepositoryPort colaboradores = new VinculoColaboradorRepositoryPort() {
                @Override public void vincular(Integer idUsuario, Long idAtividade) { }
                @Override public void remover(Integer idUsuario, Long idAtividade) { }
                @Override public boolean estaVinculado(Integer idUsuario, Long idAtividade) {
                    return colaboradorVinculado && COLABORADOR_ID.equals(idUsuario)
                            && ATIVIDADE_ID.equals(idAtividade);
                }
                @Override public List<Integer> listarUsuariosPorAtividade(Long idAtividade) { return List.of(); }
                @Override public List<Long> listarAtividadesPorUsuario(Integer idUsuario) { return List.of(); }
            };

            RegistrarFrequenciaService registrarFrequencia = new RegistrarFrequenciaService(
                    frequencias, inscricoes);
            service = new RegistrarCheckinQrService(signer, eventos, inscricoesEvento,
                    inscricoes, atividades, frequencias, usuarios,
                    new InMemoryVinculoOrganizadorRepository(), colaboradores, registrarFrequencia);
        }

        private static Usuario usuario(Integer id, String nome) {
            return new Usuario(id, nome, "usuario" + id + "@example.org", "hash", Perfil.USUARIO);
        }
    }
}
