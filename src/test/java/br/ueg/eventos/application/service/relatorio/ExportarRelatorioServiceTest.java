package br.ueg.eventos.application.service.relatorio;

import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.RelatorioRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.model.*;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryVinculoOrganizadorRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportarRelatorioServiceTest {
    private static final Long EVENTO_ID = 21L;
    private static final Integer ORGANIZADOR_ID = 42;
    private static final Instant MARCACAO = Instant.parse("2027-05-20T10:15:00Z");

    @Test
    void agrupaInscricoesECalculaTotalPorEventoEAtividade() {
        var linhas = List.of(
                new RelatorioRepositoryPort.InscricaoLinha(101, false, 31, "Ana", "ana@example.org",
                        "Evento", 201L, "Palestra", false),
                new RelatorioRepositoryPort.InscricaoLinha(101, false, 31, "Ana", "ana@example.org",
                        "Evento", 202L, "Oficina", false),
                new RelatorioRepositoryPort.InscricaoLinha(102, true, 32, "Bia", "bia@example.org",
                        "Evento", null, null, false));
        Fixture fixture = new Fixture(linhas, List.of());

        var relatorio = fixture.service.consultarInscricoes(EVENTO_ID, ORGANIZADOR_ID);

        assertEquals(2, relatorio.totalInscricoes());
        assertEquals(1, relatorio.inscricoesAtivas());
        assertEquals(2, relatorio.inscritos().size());
        assertEquals(List.of("Palestra", "Oficina"), relatorio.inscritos().get(0).atividades());
        assertEquals("CANCELADA", relatorio.inscritos().get(1).situacao());
        assertEquals(2, relatorio.atividades().size());
        assertEquals(1, relatorio.atividades().get(0).inscritosAtivos());
    }

    @Test
    void converteInstanteParaFusoDoEventoEConsolidaPresencaPelaPolitica() {
        RelatorioRepositoryPort.FrequenciaLinha checkin = new RelatorioRepositoryPort.FrequenciaLinha(
                101, 301, 31, "Ana", "ana@example.org", "Evento", "America/Sao_Paulo",
                201, "Palestra", "CHECKIN", 401L, MARCACAO, "QR_CHECKIN", null,
                null, true, "CHECKIN");
        RelatorioRepositoryPort.FrequenciaLinha semRegistro = new RelatorioRepositoryPort.FrequenciaLinha(
                102, 302, 32, "Bia", "bia@example.org", "Evento", "America/Sao_Paulo",
                201, "Palestra", "CHECKIN", null, null, null, null,
                null, false, "CHECKIN");
        Fixture fixture = new Fixture(List.of(), List.of(checkin, semRegistro));

        var relatorio = fixture.service.consultarFrequencias(EVENTO_ID, ORGANIZADOR_ID);

        assertEquals(2, relatorio.totalRegistros());
        assertEquals("2027-05-20 07:15:00", relatorio.frequencias().get(0).dataHora());
        assertTrue(relatorio.frequencias().get(0).presencaValidada());
        assertEquals("Sem marcação de frequência", relatorio.frequencias().get(1).situacao());
    }

    @Test
    void exportacaoERestritaAOrganizadorOuAdministrador() {
        Fixture fixture = new Fixture(List.of(), List.of());

        assertThrows(AcessoNegadoException.class,
                () -> fixture.service.consultarInscricoes(EVENTO_ID, ORGANIZADOR_ID + 1));
    }

    @Test
    void geraCsvComCabecalhoEProtegeFormulaDePlanilha() {
        RelatorioRepositoryPort.InscricaoLinha linha = new RelatorioRepositoryPort.InscricaoLinha(
                101, false, 31, "=SUM(1,1)", "ana@example.org", "Evento",
                null, null, false);
        Fixture fixture = new Fixture(List.of(linha), List.of());

        String csv = fixture.service.inscricoesCsv(EVENTO_ID, ORGANIZADOR_ID);

        assertTrue(csv.startsWith("\uFEFFevento,inscricao_id"));
        assertTrue(csv.contains("'=SUM(1,1)"));
        assertTrue(csv.contains("\"TOTAL\""));
    }

    @Test
    void agregaCincoCentosParticipantesEmCemAtividadesComUmaConsultaAoRepositorio() {
        List<RelatorioRepositoryPort.InscricaoLinha> linhas = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            long idAtividade = 201L + (i % 100);
            linhas.add(new RelatorioRepositoryPort.InscricaoLinha(1001L + i, false,
                    1001L + i, "Participante " + i, "p" + i + "@example.org", "Evento",
                    idAtividade, "Atividade " + (i % 100), false));
        }
        Fixture fixture = new Fixture(linhas, List.of());

        var relatorio = fixture.service.consultarInscricoes(EVENTO_ID, ORGANIZADOR_ID);

        assertEquals(500, relatorio.totalInscricoes());
        assertEquals(500, relatorio.inscricoesAtivas());
        assertEquals(100, relatorio.atividades().size());
        assertTrue(relatorio.atividades().stream().allMatch(a -> a.inscritosAtivos() == 5));
        assertEquals(1, fixture.consultasInscricoes.get());
    }

    @Test
    void leQuinhentasLinhasDeFrequenciaEmUmaConsultaSemNMaisUmNaCamadaDeAplicacao() {
        List<RelatorioRepositoryPort.FrequenciaLinha> linhas = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            linhas.add(new RelatorioRepositoryPort.FrequenciaLinha(1001L + i, 2001L + i,
                    1001L + i, "Participante " + i, "p" + i + "@example.org", "Evento",
                    "America/Sao_Paulo", 201L + (i % 100), "Atividade " + (i % 100),
                    "CHECKIN", null, null, null, null, null, false, "CHECKIN"));
        }
        Fixture fixture = new Fixture(List.of(), linhas);

        var relatorio = fixture.service.consultarFrequencias(EVENTO_ID, ORGANIZADOR_ID);

        assertEquals(500, relatorio.totalRegistros());
        assertTrue(relatorio.frequencias().stream().allMatch(
                linha -> "Sem marcação de frequência".equals(linha.situacao())));
        assertEquals(1, fixture.consultasFrequencias.get());
    }

    private static final class Fixture {
        private final AtomicInteger consultasInscricoes = new AtomicInteger();
        private final AtomicInteger consultasFrequencias = new AtomicInteger();
        private final ExportarRelatorioService service;

        private Fixture(List<RelatorioRepositoryPort.InscricaoLinha> inscricoes,
                        List<RelatorioRepositoryPort.FrequenciaLinha> frequencias) {
            Evento evento = new Evento(EVENTO_ID, "Evento", "Teste",
                    new Periodo(LocalDateTime.parse("2027-05-20T06:00:00"),
                            LocalDateTime.parse("2027-05-20T18:00:00")), 100,
                    true, false, false, 75,
                    "PRESENCIAL", "ENCERRADO", "America/Sao_Paulo", null);
            EventoRepositoryPort eventos = new EventoRepositoryPort() {
                @Override public Evento salvar(Evento valor) { return valor; }
                @Override public Optional<Evento> buscarPorId(Long id) {
                    return EVENTO_ID.equals(id) ? Optional.of(evento) : Optional.empty();
                }
                @Override public List<Evento> listarTodos() { return List.of(evento); }
                @Override public void deletar(Long id) { }
            };
            Usuario organizador = usuario(ORGANIZADOR_ID, "Organizador", Perfil.USUARIO);
            Usuario participante = usuario(43, "Participante", Perfil.USUARIO);
            UsuarioRepositoryPort usuarios = new UsuarioRepositoryPort() {
                private final List<Usuario> todos = List.of(organizador, participante);
                @Override public Usuario salvar(Usuario valor) { return valor; }
                @Override public Optional<Usuario> buscarPorId(Integer id) {
                    return todos.stream().filter(u -> u.getId().equals(id)).findFirst();
                }
                @Override public Optional<Usuario> buscarPorEmail(String email) {
                    return todos.stream().filter(u -> u.getEmail().equalsIgnoreCase(email)).findFirst();
                }
                @Override public List<Usuario> listarTodos() { return todos; }
                @Override public void deletar(Integer id) { }
            };
            InMemoryVinculoOrganizadorRepository organizadores = new InMemoryVinculoOrganizadorRepository();
            organizadores.salvar(new VinculoOrganizador(ORGANIZADOR_ID, EVENTO_ID.intValue(), true));
            RelatorioRepositoryPort fonte = new RelatorioRepositoryPort() {
                @Override public List<InscricaoLinha> listarInscricoes(Long idEvento) {
                    consultasInscricoes.incrementAndGet();
                    return inscricoes;
                }
                @Override public List<FrequenciaLinha> listarFrequencias(Long idEvento) {
                    consultasFrequencias.incrementAndGet();
                    return frequencias;
                }
            };
            service = new ExportarRelatorioService(eventos, usuarios, organizadores, fonte);
        }

        private static Usuario usuario(Integer id, String nome, Perfil perfil) {
            return new Usuario(id, nome, "usuario" + id + "@example.org", "hash", perfil);
        }
    }
}
