package br.ueg.eventos.application.service.inscricao;

import br.ueg.eventos.application.port.out.AtividadeRepositoryPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.*;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryAtividadeRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryEventoRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryInscricaoEventoRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryInscricaoRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SelecionarAtividadesServiceTest {
    private static final Long EVENTO_ID = 21L;
    private static final Long USUARIO_ID = 31L;

    @Test
    void selecionaAtividadeEConsomeUmaVaga() {
        Fixture fixture = new Fixture(ModoInscricaoEvento.ESCOLHA_ATIVIDADES);
        Atividade atividade = fixture.adicionarAtividade(101L, EVENTO_ID, 9, 10, 2, 2);

        List<Inscricao> resultado = fixture.service.executar(
                fixture.inscricaoEvento.getId(), USUARIO_ID, List.of(atividade.getId()));

        assertEquals(1, resultado.size());
        assertEquals(atividade.getId(), resultado.get(0).getIdAtividade());
        assertEquals(1, atividade.getVagas());
        assertTrue(resultado.get(0).estaAtiva());
    }

    @Test
    void impedeEscolherDuasAtividadesComHorarioSobreposto() {
        Fixture fixture = new Fixture(ModoInscricaoEvento.ESCOLHA_ATIVIDADES);
        Atividade primeira = fixture.adicionarAtividade(101L, EVENTO_ID, 9, 10, 5, 5);
        Atividade segunda = fixture.adicionarAtividade(102L, EVENTO_ID, 9, 11, 5, 5);

        assertThrows(RegraNegocioException.class, () -> fixture.service.executar(
                fixture.inscricaoEvento.getId(), USUARIO_ID,
                List.of(primeira.getId(), segunda.getId())));
        assertTrue(fixture.inscricoesAtividade.listarPorInscricaoEvento(
                fixture.inscricaoEvento.getId()).isEmpty());
        assertEquals(5, primeira.getVagas());
        assertEquals(5, segunda.getVagas());
    }

    @Test
    void recusaAtividadeSemVagasSemCriarInscricao() {
        Fixture fixture = new Fixture(ModoInscricaoEvento.ESCOLHA_ATIVIDADES);
        Atividade lotada = fixture.adicionarAtividade(101L, EVENTO_ID, 9, 10, 2, 0);

        assertThrows(RegraNegocioException.class, () -> fixture.service.executar(
                fixture.inscricaoEvento.getId(), USUARIO_ID, List.of(lotada.getId())));
        assertTrue(fixture.inscricoesAtividade.listarPorInscricaoEvento(
                fixture.inscricaoEvento.getId()).isEmpty());
        assertEquals(0, lotada.getVagas());
    }

    @Test
    void rejeitaAtividadeDeOutroEventoEListaDuplicada() {
        Fixture fixture = new Fixture(ModoInscricaoEvento.ESCOLHA_ATIVIDADES);
        Atividade externa = fixture.adicionarAtividade(101L, EVENTO_ID + 1, 9, 10, 2, 2);
        Atividade interna = fixture.adicionarAtividade(102L, EVENTO_ID, 11, 12, 2, 2);

        assertThrows(RegraNegocioException.class, () -> fixture.service.executar(
                fixture.inscricaoEvento.getId(), USUARIO_ID, List.of(externa.getId())));
        assertThrows(RegraNegocioException.class, () -> fixture.service.executar(
                fixture.inscricaoEvento.getId(), USUARIO_ID,
                List.of(interna.getId(), interna.getId())));
    }

    @Test
    void substituiSelecaoCancelandoAnteriorELiberandoSuaVaga() {
        Fixture fixture = new Fixture(ModoInscricaoEvento.ESCOLHA_ATIVIDADES);
        Atividade anterior = fixture.adicionarAtividade(101L, EVENTO_ID, 9, 10, 2, 1);
        Atividade escolhida = fixture.adicionarAtividade(102L, EVENTO_ID, 11, 12, 2, 2);
        Inscricao antiga = fixture.inscricoesAtividade.salvar(new Inscricao(
                anterior.getId(), USUARIO_ID, fixture.inscricaoEvento.getId()));

        List<Inscricao> resultado = fixture.service.executar(
                fixture.inscricaoEvento.getId(), USUARIO_ID, List.of(escolhida.getId()));

        assertFalse(antiga.estaAtiva());
        assertEquals(2, anterior.getVagas());
        assertEquals(1, escolhida.getVagas());
        assertEquals(1, resultado.size());
        assertEquals(escolhida.getId(), resultado.get(0).getIdAtividade());
    }

    @Test
    void naoPermiteEscolhaQuandoEventoUsaInscricaoGeral() {
        Fixture fixture = new Fixture(ModoInscricaoEvento.APENAS_EVENTO);

        assertThrows(RegraNegocioException.class, () -> fixture.service.executar(
                fixture.inscricaoEvento.getId(), USUARIO_ID, List.of()));
    }

    private static final class Fixture {
        private final InMemoryInscricaoRepository inscricoesAtividade = new InMemoryInscricaoRepository();
        private final InMemoryAtividadeRepository atividades = new InMemoryAtividadeRepository();
        private final InscricaoEvento inscricaoEvento;
        private final SelecionarAtividadesService service;
        private final LocalDate dataAtividade = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(2);

        private Fixture(ModoInscricaoEvento modo) {
            LocalDateTime inicioEvento = dataAtividade.minusDays(1).atTime(6, 0);
            Evento evento = new Evento(EVENTO_ID, "Evento", "Teste",
                    new Periodo(inicioEvento, inicioEvento.plusDays(3)), 100,
                    true, false, false, 75,
                    "PRESENCIAL", "PUBLICADO", "America/Sao_Paulo", null,
                    "PERCENTUAL", 75, "DINAMICA", 0,
                    modo.name(), true);
            evento.abrirInscricoes();
            EventoRepositoryPort eventos = new InMemoryEventoRepository();
            eventos.salvar(evento);

            InMemoryInscricaoEventoRepository inscricoesEvento = new InMemoryInscricaoEventoRepository();
            inscricaoEvento = inscricoesEvento.salvar(new InscricaoEvento(EVENTO_ID, USUARIO_ID));
            service = new SelecionarAtividadesService(inscricoesEvento,
                    inscricoesAtividade, atividades, eventos);
        }

        private Atividade adicionarAtividade(Long id, Long eventoId, int inicio, int fim,
                                             int capacidade, int vagas) {
            Atividade atividade = new Atividade(id, "Atividade " + id, eventoId, null,
                    LocalTime.of(inicio, 0), LocalTime.of(fim, 0), dataAtividade,
                    true, capacidade, vagas, "Oficina", TipoFrequenciaEnum.CHECKIN,
                    null, MetodoIdentificacaoCheckinEnum.QR);
            return atividades.salvar(atividade);
        }
    }
}
