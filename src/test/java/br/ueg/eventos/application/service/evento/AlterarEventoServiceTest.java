package br.ueg.eventos.application.service.evento;

import br.ueg.eventos.application.port.in.evento.AlterarEventoPort.ComandoAlterarEvento;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Evento;
import br.ueg.eventos.domain.model.InscricaoEvento;
import br.ueg.eventos.domain.model.Perfil;
import br.ueg.eventos.domain.model.Periodo;
import br.ueg.eventos.domain.model.Usuario;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryEventoRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryInscricaoEventoRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryVinculoOrganizadorRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AlterarEventoServiceTest {
    private static final long EVENTO_ID = 40L;
    private static final LocalDateTime INICIO = LocalDateTime.parse("2027-05-20T08:00:00");

    @Test
    void permiteDiminuirCapacidadeAbaixoDasInscricoesQuandoControleEstaDesativado() {
        Fixture fixture = new Fixture();
        fixture.adicionarInscricoesAtivas(2);

        Evento atualizado = fixture.service.executar(fixture.comando(1, false));

        assertEquals(1, atualizado.getCapacidadeMaxima());
        assertEquals(2, fixture.inscricoes.listarPorEvento(EVENTO_ID).size());
    }

    @Test
    void impedeDiminuirCapacidadeAbaixoDasInscricoesQuandoControleEstaAtivado() {
        Fixture fixture = new Fixture();
        fixture.adicionarInscricoesAtivas(2);

        assertThrows(RegraNegocioException.class,
                () -> fixture.service.executar(fixture.comando(1, true)));
    }

    private static final class Fixture {
        private final InMemoryEventoRepository eventos = new InMemoryEventoRepository();
        private final InMemoryInscricaoEventoRepository inscricoes = new InMemoryInscricaoEventoRepository();
        private final AlterarEventoService service;

        private Fixture() {
            eventos.salvar(new Evento(EVENTO_ID, "Evento", "Teste",
                    new Periodo(INICIO, INICIO.plusHours(8)), 10,
                    true, false, false, 75, "PRESENCIAL", "PUBLICADO",
                    "America/Sao_Paulo", null, "PERCENTUAL", 75,
                    "DINAMICA", 0, "ESCOLHA_ATIVIDADES", true));
            service = new AlterarEventoService(eventos,
                    new InMemoryVinculoOrganizadorRepository(), inscricoes);
        }

        private void adicionarInscricoesAtivas(int quantidade) {
            for (int i = 0; i < quantidade; i++) {
                inscricoes.salvar(new InscricaoEvento(EVENTO_ID, 100L + i));
            }
        }

        private ComandoAlterarEvento comando(int capacidade, boolean controlaVagas) {
            Usuario administrador = new Usuario(1, "Admin", "admin@example.org",
                    "hash-de-teste", Perfil.ADMINISTRADOR);
            return new ComandoAlterarEvento(EVENTO_ID, "Evento atualizado", "Teste",
                    INICIO, INICIO.plusHours(8), capacidade, administrador,
                    false, 75, true, "PRESENCIAL", "PUBLICADO", "America/Sao_Paulo",
                    null, "PERCENTUAL", 0, "DINAMICA", 0,
                    "ESCOLHA_ATIVIDADES", controlaVagas);
        }
    }
}
