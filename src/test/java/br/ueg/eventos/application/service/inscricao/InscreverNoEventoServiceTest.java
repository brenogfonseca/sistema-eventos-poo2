package br.ueg.eventos.application.service.inscricao;

import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;
import br.ueg.eventos.domain.model.*;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryInscricaoEventoRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InscreverNoEventoServiceTest {
    private static final Long EVENTO_ID = 21L;
    private static final Long USUARIO_ID = 31L;

    @Test
    void criaInscricaoERepetirOperacaoMantemUmaUnicaInscricaoAtiva() {
        Fixture fixture = new Fixture(evento(3, LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).plusDays(2)));

        InscricaoEvento primeira = fixture.service.executar(EVENTO_ID, USUARIO_ID);
        InscricaoEvento repetida = fixture.service.executar(EVENTO_ID, USUARIO_ID);

        assertEquals(primeira.getId(), repetida.getId());
        assertEquals(1, fixture.inscricoes.listarPorEvento(EVENTO_ID).size());
    }

    @Test
    void recusaInscricaoQuandoCapacidadeDoEventoJaFoiAtingida() {
        Fixture fixture = new Fixture(evento(1, LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).plusDays(2)));
        fixture.inscricoes.salvar(new InscricaoEvento(EVENTO_ID, 99L));

        assertThrows(RegraNegocioException.class,
                () -> fixture.service.executar(EVENTO_ID, USUARIO_ID));
        assertEquals(1, fixture.inscricoes.listarPorEvento(EVENTO_ID).size());
    }

    @Test
    void permiteInscricoesAcimaDaCapacidadeQuandoEventoNaoControlaVagas() {
        Fixture fixture = new Fixture(evento(1,
                LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).plusDays(2), false));
        fixture.inscricoes.salvar(new InscricaoEvento(EVENTO_ID, 98L));
        fixture.inscricoes.salvar(new InscricaoEvento(EVENTO_ID, 99L));

        fixture.service.executar(EVENTO_ID, USUARIO_ID);

        assertEquals(3, fixture.inscricoes.listarPorEvento(EVENTO_ID).size());
    }

    @Test
    void naoPermiteInscricaoDepoisDoInicioMesmoSeInscricoesEstiveremAbertas() {
        Fixture fixture = new Fixture(evento(20,
                LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).minusMinutes(1)));

        assertThrows(RegraNegocioException.class,
                () -> fixture.service.executar(EVENTO_ID, USUARIO_ID));
        assertEquals(0, fixture.inscricoes.listarPorEvento(EVENTO_ID).size());
    }

    @Test
    void exigeUsuarioEEventoExistentes() {
        Fixture fixture = new Fixture(evento(20,
                LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).plusDays(2)));

        assertThrows(RecursoNaoEncontradoException.class,
                () -> fixture.service.executar(EVENTO_ID, 999L));
        assertThrows(RecursoNaoEncontradoException.class,
                () -> fixture.service.executar(999L, USUARIO_ID));
    }

    private static Evento evento(int capacidade, LocalDateTime inicio) {
        return evento(capacidade, inicio, true);
    }

    private static Evento evento(int capacidade, LocalDateTime inicio, boolean controlaVagas) {
        Evento evento = new Evento(EVENTO_ID, "Evento", "Teste",
                new Periodo(inicio, inicio.plusHours(2)), capacidade,
                true, false, false, 75,
                "PRESENCIAL", "PUBLICADO", "America/Sao_Paulo", null,
                "PERCENTUAL", 75, "DINAMICA", 0,
                "ESCOLHA_ATIVIDADES", controlaVagas);
        evento.abrirInscricoes();
        return evento;
    }

    private static final class Fixture {
        private final InMemoryInscricaoEventoRepository inscricoes = new InMemoryInscricaoEventoRepository();
        private final InscreverNoEventoService service;

        private Fixture(Evento evento) {
            EventoRepositoryPort eventos = new EventoRepositoryPort() {
                @Override public Evento salvar(Evento valor) { return valor; }
                @Override public Optional<Evento> buscarPorId(Long id) {
                    return EVENTO_ID.equals(id) ? Optional.of(evento) : Optional.empty();
                }
                @Override public List<Evento> listarTodos() { return List.of(evento); }
                @Override public void deletar(Long id) { }
            };
            Usuario usuario = new Usuario(Math.toIntExact(USUARIO_ID), "Participante",
                    "participante@example.org", "hash-de-teste", Perfil.USUARIO);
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
            service = new InscreverNoEventoService(eventos, inscricoes, usuarios);
        }
    }
}
