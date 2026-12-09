package br.ueg.eventos.application.service.inscricao;

import br.ueg.eventos.application.port.out.AtividadeRepositoryPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.FrequenciaRepositoryPort;
import br.ueg.eventos.application.port.out.InscricaoEventoRepositoryPort;
import br.ueg.eventos.application.port.out.InscricaoRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Atividade;
import br.ueg.eventos.domain.model.Evento;
import br.ueg.eventos.domain.model.Frequencia;
import br.ueg.eventos.domain.model.Inscricao;
import br.ueg.eventos.domain.model.InscricaoEvento;
import br.ueg.eventos.domain.model.MetodoIdentificacaoCheckinEnum;
import br.ueg.eventos.domain.model.Periodo;
import br.ueg.eventos.domain.model.TipoFrequenciaEnum;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalcularFrequenciaCertificadoServiceTest {
    private static final Long EVENTO_ID = 1L;
    private static final Long USUARIO_ID = 5L;
    private static final Long INSCRICAO_EVENTO_ID = 20L;
    private static final Long ATIVIDADE_A_ID = 10L;
    private static final Long ATIVIDADE_B_ID = 11L;
    private static final Long INSCRICAO_ATIVIDADE_ID = 100L;

    @Test
    void somaPeriodosDiferentesSemDuplicarAtividadesSobrepostas() {
        Fixture fixture = new Fixture(50, 0);
        fixture.atividades(List.of(
                atividade(ATIVIDADE_A_ID, 9, 11),
                atividade(ATIVIDADE_B_ID, 10, 12),
                atividade(12L, 13, 14)));
        fixture.seleciona(ATIVIDADE_A_ID, INSCRICAO_ATIVIDADE_ID);
        fixture.seleciona(12L, INSCRICAO_ATIVIDADE_ID + 1);
        fixture.checkin(INSCRICAO_ATIVIDADE_ID);
        fixture.checkin(INSCRICAO_ATIVIDADE_ID + 1);

        var resultado = fixture.servico().executar(INSCRICAO_EVENTO_ID, USUARIO_ID);

        assertEquals(240, resultado.minutosTotais);
        assertEquals(180, resultado.minutosPresentes);
        assertEquals(75.0, resultado.percentualFrequencia, 0.01);
        assertEquals(180, resultado.cargaHorariaCertificadoMinutos);
        assertTrue(resultado.elegivel);
    }

    @Test
    void naoConcedeHorasQuandoPresencaDaAtividadeNaoFoiValidada() {
        Fixture fixture = new Fixture(50, 0);
        fixture.atividades(List.of(atividade(ATIVIDADE_A_ID, 9, 11)));
        fixture.seleciona(ATIVIDADE_A_ID, INSCRICAO_ATIVIDADE_ID);

        var resultado = fixture.servico().executar(INSCRICAO_EVENTO_ID, USUARIO_ID);

        assertEquals(120, resultado.minutosTotais);
        assertEquals(0, resultado.minutosPresentes);
        assertFalse(resultado.elegivel);
    }

    @Test
    void aplicaCriterioDeHorasMinimasConfiguradoNoEvento() {
        Fixture fixture = new Fixture(50, 121);
        fixture.atividades(List.of(atividade(ATIVIDADE_A_ID, 9, 11)));
        fixture.seleciona(ATIVIDADE_A_ID, INSCRICAO_ATIVIDADE_ID);
        fixture.checkin(INSCRICAO_ATIVIDADE_ID);

        var resultado = fixture.servico().executar(INSCRICAO_EVENTO_ID, USUARIO_ID);

        assertEquals("HORAS", resultado.criterioFrequencia);
        assertEquals(120, resultado.minutosPresentes);
        assertFalse(resultado.elegivel);
    }

    @Test
    void impedeConsultarFrequenciaDeOutroParticipante() {
        Fixture fixture = new Fixture(50, 0);

        assertThrows(AcessoNegadoException.class,
                () -> fixture.servico().executar(INSCRICAO_EVENTO_ID, 999L));
    }

    @Test
    void rejeitaInscricaoNoEventoCancelada() {
        Fixture fixture = new Fixture(50, 0);
        fixture.inscricaoEvento.cancelar();

        assertThrows(RegraNegocioException.class,
                () -> fixture.servico().executar(INSCRICAO_EVENTO_ID, USUARIO_ID));
    }

    private static Atividade atividade(Long id, int horaInicio, int horaFim) {
        return new Atividade(id, "Atividade " + id, EVENTO_ID, null,
                LocalTime.of(horaInicio, 0), LocalTime.of(horaFim, 0), LocalDate.of(2027, 5, 20),
                false, 0, 0, "Palestra", TipoFrequenciaEnum.CHECKIN, null,
                MetodoIdentificacaoCheckinEnum.QR);
    }

    private static final class Fixture {
        private final InscricaoEvento inscricaoEvento = new InscricaoEvento(
                INSCRICAO_EVENTO_ID, EVENTO_ID, USUARIO_ID, false);
        private final Map<Long, Inscricao> inscricoes = new ConcurrentHashMap<>();
        private final Map<Integer, Frequencia> frequencias = new ConcurrentHashMap<>();
        private List<Atividade> atividades = List.of();

        private Fixture(int percentualMinimo, int minutosMinimos) {
            this.percentualMinimo = percentualMinimo;
            this.minutosMinimos = minutosMinimos;
        }

        private final int percentualMinimo;
        private final int minutosMinimos;

        private void atividades(List<Atividade> atividades) {
            this.atividades = atividades;
        }

        private void seleciona(Long idAtividade, Long idInscricao) {
            inscricoes.put(idInscricao,
                    new Inscricao(idInscricao, idAtividade, USUARIO_ID, false, INSCRICAO_EVENTO_ID));
        }

        private void checkin(Long idInscricao) {
            int idFrequencia = frequencias.size() + 1;
            frequencias.put(idFrequencia, new Frequencia(idFrequencia, Instant.parse("2027-05-20T12:00:00Z"),
                    "QR_CHECKIN", null, true, Math.toIntExact(idInscricao), "CHECKIN"));
        }

        private CalcularFrequenciaCertificadoService servico() {
            Periodo periodo = new Periodo(LocalDateTime.parse("2027-05-20T08:00:00"),
                    LocalDateTime.parse("2027-05-20T18:00:00"));
            Evento evento = new Evento(EVENTO_ID, "Evento", "Descrição", periodo, 100,
                    true, false, true, percentualMinimo, "PRESENCIAL", "PUBLICADO",
                    "America/Sao_Paulo", null,
                    minutosMinimos > 0 ? "HORAS" : "PERCENTUAL", minutosMinimos,
                    "DINAMICA", 0, "ESCOLHA_ATIVIDADES", true);

            InscricaoEventoRepositoryPort inscricaoEventoRepository = new InscricaoEventoRepositoryPort() {
                @Override public InscricaoEvento salvar(InscricaoEvento inscricao) { return inscricao; }
                @Override public Optional<InscricaoEvento> buscarPorId(Long id) {
                    return INSCRICAO_EVENTO_ID.equals(id) ? Optional.of(inscricaoEvento) : Optional.empty();
                }
                @Override public Optional<InscricaoEvento> buscarPorEventoEUsuario(Long idEvento, Long idUsuario) {
                    return Optional.empty();
                }
                @Override public List<InscricaoEvento> listarPorEvento(Long idEvento) { return List.of(inscricaoEvento); }
                @Override public List<InscricaoEvento> listarPorUsuario(Long idUsuario) { return List.of(inscricaoEvento); }
            };

            EventoRepositoryPort eventoRepository = new EventoRepositoryPort() {
                @Override public Evento salvar(Evento valor) { return valor; }
                @Override public Optional<Evento> buscarPorId(Long id) {
                    return EVENTO_ID.equals(id) ? Optional.of(evento) : Optional.empty();
                }
                @Override public List<Evento> listarTodos() { return List.of(evento); }
                @Override public void deletar(Long id) { }
            };

            AtividadeRepositoryPort atividadeRepository = new AtividadeRepositoryPort() {
                @Override public Atividade salvar(Atividade atividade) { return atividade; }
                @Override public Optional<Atividade> buscarPorId(Long id) {
                    return atividades.stream().filter(a -> a.getId().equals(id)).findFirst();
                }
                @Override public List<Atividade> listarPorEvento(Long idEvento) { return atividades; }
                @Override public void excluir(Long id) { }
            };

            InscricaoRepositoryPort inscricaoRepository = new InscricaoRepositoryPort() {
                @Override public Inscricao salvar(Inscricao inscricao) { return inscricao; }
                @Override public Optional<Inscricao> buscarPorId(Long id) { return Optional.ofNullable(inscricoes.get(id)); }
                @Override public List<Inscricao> listarPorAtividade(Long idAtividade) { return List.of(); }
                @Override public List<Inscricao> listarPorInscricaoEvento(Long id) {
                    return INSCRICAO_EVENTO_ID.equals(id) ? List.copyOf(inscricoes.values()) : List.of();
                }
                @Override public Optional<Inscricao> buscarAtivaPorInscricaoEventoEAtividade(Long idEvento, Long idAtividade) {
                    return Optional.empty();
                }
                @Override public List<Inscricao> listarPorUsuario(Long idUsuario) { return List.of(); }
                @Override public void excluir(Long id) { inscricoes.remove(id); }
            };

            FrequenciaRepositoryPort frequenciaRepository = new FrequenciaRepositoryPort() {
                @Override public Frequencia salvar(Frequencia frequencia) { return frequencia; }
                @Override public Optional<Frequencia> buscarPorId(Integer id) { return Optional.ofNullable(frequencias.get(id)); }
                @Override public List<Frequencia> listarPorInscricao(Integer idInscricao) {
                    return frequencias.values().stream()
                            .filter(f -> f.getIdInscricao().equals(idInscricao)).toList();
                }
            };

            return new CalcularFrequenciaCertificadoService(inscricaoEventoRepository,
                    inscricaoRepository, eventoRepository, atividadeRepository, frequenciaRepository);
        }
    }
}
