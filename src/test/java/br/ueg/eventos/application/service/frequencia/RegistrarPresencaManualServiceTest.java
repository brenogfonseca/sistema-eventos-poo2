package br.ueg.eventos.application.service.frequencia;

import br.ueg.eventos.application.port.out.InscricaoEventoRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.*;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryAtividadeRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryFrequenciaRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryInscricaoRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryVinculoOrganizadorRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegistrarPresencaManualServiceTest {
    private static final Long EVENTO_ID = 3L;
    private static final Long ATIVIDADE_ID = 8L;
    private static final Long INSCRICAO_EVENTO_ID = 12L;
    private static final Integer PARTICIPANTE_ID = 5;
    private static final Integer ORGANIZADOR_ID = 6;
    private static final Integer COLABORADOR_ID = 7;
    private static final Instant AGORA = Instant.parse("2027-05-20T12:34:56Z");

    @Test
    void organizadorPodeCorrigirPresencaParaFaltaEDeixarHistoricoAuditavel() {
        Fixture fixture = new Fixture(true);

        Frequencia correcao = fixture.service.executar(
                INSCRICAO_EVENTO_ID, ATIVIDADE_ID, false, ORGANIZADOR_ID);

        assertFalse(correcao.isPresente());
        assertEquals("CORRECAO_ORGANIZADOR", correcao.getOrigem());
        assertEquals(ORGANIZADOR_ID, correcao.getIdResponsavel());
        assertEquals(Instant.now(Clock.fixed(AGORA, ZoneOffset.UTC)), correcao.getDataHora());
        assertEquals("CHECKIN", correcao.getTipo());
    }

    @Test
    void organizadorPodeCorrigirUmaFaltaERegistrarPresenca() {
        Fixture fixture = new Fixture(true);

        Frequencia correcao = fixture.service.executar(
                INSCRICAO_EVENTO_ID, ATIVIDADE_ID, true, ORGANIZADOR_ID);

        assertTrue(correcao.isPresente());
        assertEquals("CORRECAO_ORGANIZADOR", correcao.getOrigem());
        assertEquals(1, fixture.frequencias.listarPorInscricao(correcao.getIdInscricao()).size());
    }

    @Test
    void usuarioVinculadoComoColaboradorNaoPodeEditarStatusManualmente() {
        Fixture fixture = new Fixture(false);

        assertThrows(AcessoNegadoException.class, () -> fixture.service.executar(
                INSCRICAO_EVENTO_ID, ATIVIDADE_ID, false, COLABORADOR_ID));
        assertTrue(fixture.frequencias.listarPorInscricao(1).isEmpty());
    }

    @Test
    void impedeAlterarInscricaoDeAtividadeQueNaoPertenceAoEvento() {
        Fixture fixture = new Fixture(true);

        assertThrows(RegraNegocioException.class, () -> fixture.service.executar(
                INSCRICAO_EVENTO_ID, ATIVIDADE_ID + 1, true, ORGANIZADOR_ID));
        assertTrue(fixture.frequencias.listarPorInscricao(1).isEmpty());
    }

    private static final class Fixture {
        private final InMemoryInscricaoRepository inscricoes = new InMemoryInscricaoRepository();
        private final InMemoryFrequenciaRepository frequencias = new InMemoryFrequenciaRepository();
        private final RegistrarPresencaManualService service;

        private Fixture(boolean vincularOrganizador) {
            Usuario participante = usuario(PARTICIPANTE_ID, "Participante", Perfil.USUARIO);
            Usuario organizador = usuario(ORGANIZADOR_ID, "Organizador", Perfil.USUARIO);
            Usuario colaborador = usuario(COLABORADOR_ID, "Colaborador", Perfil.USUARIO);
            UsuarioRepositoryPort usuarios = new UsuarioRepositoryPort() {
                private final List<Usuario> valores = List.of(participante, organizador, colaborador);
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

            Inscricao inscricao = inscricoes.salvar(new Inscricao(
                    ATIVIDADE_ID, PARTICIPANTE_ID.longValue(), INSCRICAO_EVENTO_ID));
            Atividade atividade = new Atividade(ATIVIDADE_ID, "Oficina", EVENTO_ID, null,
                    LocalDate.of(2027, 5, 20).atTime(8, 0).toLocalTime(),
                    LocalDate.of(2027, 5, 20).atTime(9, 0).toLocalTime(),
                    LocalDate.of(2027, 5, 20), false, 0, 0, "Oficina",
                    TipoFrequenciaEnum.CHECKIN, null, MetodoIdentificacaoCheckinEnum.QR);
            InMemoryAtividadeRepository atividades = new InMemoryAtividadeRepository();
            atividades.salvar(atividade);
            atividades.salvar(new Atividade(ATIVIDADE_ID + 1, "Atividade de outro evento", EVENTO_ID + 1, null,
                    LocalTime.of(9, 0), LocalTime.of(10, 0), LocalDate.of(2027, 5, 20),
                    false, 0, 0, "Oficina", TipoFrequenciaEnum.CHECKIN,
                    null, MetodoIdentificacaoCheckinEnum.QR));

            InMemoryVinculoOrganizadorRepository organizadores = new InMemoryVinculoOrganizadorRepository();
            if (vincularOrganizador) {
                organizadores.salvar(new VinculoOrganizador(ORGANIZADOR_ID,
                        Math.toIntExact(EVENTO_ID), true));
            }
            // Este colaborador possui perfil comum, mas não vínculo organizador. O serviço de
            // correção manual não recebe permissões de portaria; elas são exercidas pelo fluxo QR.

            RegistrarFrequenciaService registrarFrequencia = new RegistrarFrequenciaService(
                    frequencias, inscricoes);
            service = new RegistrarPresencaManualService(inscricoesEvento, inscricoes,
                    atividades, usuarios, organizadores, registrarFrequencia,
                    Clock.fixed(AGORA, ZoneOffset.UTC));
            assertEquals(ATIVIDADE_ID, inscricao.getIdAtividade());
        }

        private static Usuario usuario(Integer id, String nome, Perfil perfil) {
            return new Usuario(id, nome, nome.toLowerCase() + "@example.org", "hash", perfil);
        }
    }
}
