package br.ueg.eventos.application.service.atividade;

import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.*;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryAtividadeRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryVinculoOrganizadorRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CadastrarAtividadeServiceTest {
    private static final Long EVENTO_ID = 21L;
    private static final Integer ORGANIZADOR_ID = 42;
    private static final Integer USUARIO_ID = 43;
    private static final Long LOCAL_ID = 7L;

    @Test
    void organizadorCadastraAtividadeDentroDoPeriodoDoEvento() {
        Fixture fixture = new Fixture();
        Atividade atividade = fixture.atividade(101L, "Palestra", 9, 10, fixture.data.plusDays(1));

        Atividade salva = fixture.cadastro.executar(atividade, ORGANIZADOR_ID);

        assertEquals(101L, salva.getId());
        assertEquals(1, fixture.atividades.listarPorEvento(EVENTO_ID).size());
    }

    @Test
    void recusaAtividadeForaDoPeriodoDoEvento() {
        Fixture fixture = new Fixture();
        Atividade foraDoEvento = fixture.atividade(101L, "Palestra", 9, 10, fixture.data.plusDays(3));

        assertThrows(RegraNegocioException.class,
                () -> fixture.cadastro.executar(foraDoEvento, ORGANIZADOR_ID));
        assertTrue(fixture.atividades.listarPorEvento(EVENTO_ID).isEmpty());
    }

    @Test
    void recusaCadastroPorUsuarioSemVinculoDeOrganizador() {
        Fixture fixture = new Fixture();
        Atividade atividade = fixture.atividade(101L, "Palestra", 9, 10, fixture.data.plusDays(1));

        assertThrows(AcessoNegadoException.class,
                () -> fixture.cadastro.executar(atividade, USUARIO_ID));
        assertTrue(fixture.atividades.listarPorEvento(EVENTO_ID).isEmpty());
    }

    @Test
    void conflitoDeSalaEHorarioGeraAvisoMasPermiteCadastrar() {
        Fixture fixture = new Fixture();
        Atividade existente = fixture.atividade(201L, "Atividade já agendada", 9, 11,
                fixture.data.plusDays(1));
        fixture.atividades.salvar(existente);
        Atividade nova = fixture.atividade(202L, "Atividade simultânea", 10, 12,
                fixture.data.plusDays(1));

        List<String> avisos = new ConsultarConflitosLocalAtividadeService(fixture.atividades)
                .executar(nova);
        Atividade salva = fixture.cadastro.executar(nova, ORGANIZADOR_ID);

        assertEquals(1, avisos.size());
        assertTrue(avisos.get(0).contains("Atividade já agendada"));
        assertTrue(avisos.get(0).contains("O cadastro foi permitido"));
        assertEquals(2, fixture.atividades.listarPorEvento(EVENTO_ID).size());
        assertEquals(202L, salva.getId());
    }

    @Test
    void conflitoEmOutroLocalNaoGeraAviso() {
        Fixture fixture = new Fixture();
        fixture.atividades.salvar(fixture.atividade(201L, "Outra sala", 9, 11,
                fixture.data.plusDays(1)));
        Atividade emSalaDiferente = new Atividade(202L, "Nova atividade", EVENTO_ID,
                new Local(LOCAL_ID + 1, "Sala B"), LocalTime.of(10, 0), LocalTime.of(12, 0),
                fixture.data.plusDays(1), false, 0, 0, "Oficina", TipoFrequenciaEnum.CHECKIN,
                null, MetodoIdentificacaoCheckinEnum.QR);

        assertTrue(new ConsultarConflitosLocalAtividadeService(fixture.atividades)
                .executar(emSalaDiferente).isEmpty());
    }

    private static final class Fixture {
        private final LocalDate data = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(2);
        private final InMemoryAtividadeRepository atividades = new InMemoryAtividadeRepository();
        private final CadastrarAtividadeService cadastro;

        private Fixture() {
            LocalDateTime inicioEvento = data.minusDays(1).atTime(8, 0);
            Evento evento = new Evento(EVENTO_ID, "Evento", "Teste",
                    new Periodo(inicioEvento, inicioEvento.plusDays(3)), 100,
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
            Usuario organizador = usuario(ORGANIZADOR_ID, "organizador@example.org");
            Usuario comum = usuario(USUARIO_ID, "usuario@example.org");
            UsuarioRepositoryPort usuarios = new UsuarioRepositoryPort() {
                private final List<Usuario> valores = List.of(organizador, comum);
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
            InMemoryVinculoOrganizadorRepository vinculos = new InMemoryVinculoOrganizadorRepository();
            vinculos.salvar(new VinculoOrganizador(ORGANIZADOR_ID, Math.toIntExact(EVENTO_ID), true));
            cadastro = new CadastrarAtividadeService(atividades, eventos, usuarios, vinculos);
        }

        private Atividade atividade(Long id, String nome, int inicio, int fim, LocalDate dataAtividade) {
            return new Atividade(id, nome, EVENTO_ID, new Local(LOCAL_ID, "Auditório A"),
                    LocalTime.of(inicio, 0), LocalTime.of(fim, 0), dataAtividade,
                    false, 0, 0, "Oficina", TipoFrequenciaEnum.CHECKIN,
                    null, MetodoIdentificacaoCheckinEnum.QR);
        }

        private static Usuario usuario(Integer id, String email) {
            return new Usuario(id, "Usuário " + id, email, "hash", Perfil.USUARIO);
        }
    }
}
