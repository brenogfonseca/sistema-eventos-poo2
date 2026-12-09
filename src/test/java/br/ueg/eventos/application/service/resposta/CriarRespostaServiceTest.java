package br.ueg.eventos.application.service.resposta;

import br.ueg.eventos.application.port.in.resposta.CriarRespostaPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.*;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryAtividadeRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryFrequenciaRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryInscricaoRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryQuestaoRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryQuestionarioRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryRespostaRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CriarRespostaServiceTest {
    private static final Long ATIVIDADE_ID = 70L;
    private static final Long QUESTAO_ID = 50L;
    private static final Integer USUARIO_ID = 31;

    @Test
    void criaRespostaSomenteParaParticipanteComPresencaValidada() {
        Fixture fixture = new Fixture(true, true, true);

        Resposta resposta = fixture.service.executar(new CriarRespostaPort.ComandoCriarResposta(
                QUESTAO_ID, USUARIO_ID, "A"));

        assertEquals(QUESTAO_ID.intValue(), resposta.getIdQuestao());
        assertEquals(USUARIO_ID, resposta.getIdUsuario());
        assertEquals("A", resposta.getValor());
        assertEquals(1, fixture.respostas.buscarPorIdQuestao(QUESTAO_ID).size());
    }

    @Test
    void recusaRespostaSemInscricaoOuSemPresencaValidada() {
        Fixture semInscricao = new Fixture(true, false, true);
        Fixture semFrequencia = new Fixture(true, true, false);

        assertThrows(RegraNegocioException.class, () -> semInscricao.service.executar(
                new CriarRespostaPort.ComandoCriarResposta(QUESTAO_ID, USUARIO_ID, "A")));
        assertThrows(RegraNegocioException.class, () -> semFrequencia.service.executar(
                new CriarRespostaPort.ComandoCriarResposta(QUESTAO_ID, USUARIO_ID, "A")));
    }

    @Test
    void recusaQuestionarioNaoPublicadoRespostaDuplicadaEValorForaDasOpcoes() {
        Fixture naoPublicado = new Fixture(false, true, true);
        Fixture duplicada = new Fixture(true, true, true);
        duplicada.respostas.salvar(new Resposta(QUESTAO_ID.intValue(), USUARIO_ID, "A"));
        Fixture valorInvalido = new Fixture(true, true, true);

        assertThrows(RegraNegocioException.class, () -> naoPublicado.service.executar(
                new CriarRespostaPort.ComandoCriarResposta(QUESTAO_ID, USUARIO_ID, "A")));
        assertThrows(RegraNegocioException.class, () -> duplicada.service.executar(
                new CriarRespostaPort.ComandoCriarResposta(QUESTAO_ID, USUARIO_ID, "A")));
        assertThrows(RegraNegocioException.class, () -> valorInvalido.service.executar(
                new CriarRespostaPort.ComandoCriarResposta(QUESTAO_ID, USUARIO_ID, "C")));
    }

    private static final class Fixture {
        private final InMemoryRespostaRepository respostas = new InMemoryRespostaRepository();
        private final CriarRespostaService service;

        private Fixture(boolean publicado, boolean inscrito, boolean temPresenca) {
            Questionario questionario = new Questionario(40, (int) (long) ATIVIDADE_ID,
                    "Avaliação", false, publicado);
            InMemoryQuestionarioRepository questionarios = new InMemoryQuestionarioRepository();
            questionarios.salvar(questionario);
            Questao questao = new Questao(QUESTAO_ID.intValue(), "Qual opção?",
                    Questao.TipoQuestao.ESCOLHA_UNICA, questionario.getId(),
                    List.of("A", "B"), null, null);
            InMemoryQuestaoRepository questoes = new InMemoryQuestaoRepository();
            questoes.salvar(questao);

            InMemoryInscricaoRepository inscricoes = new InMemoryInscricaoRepository();
            Inscricao inscricao = null;
            if (inscrito) inscricao = inscricoes.salvar(new Inscricao(
                    ATIVIDADE_ID, USUARIO_ID.longValue(), 12L));
            InMemoryFrequenciaRepository frequencias = new InMemoryFrequenciaRepository();
            if (temPresenca && inscricao != null) {
                frequencias.salvar(new Frequencia(Instant.parse("2027-05-20T10:00:00Z"),
                        "QR_CHECKIN", null, true, Math.toIntExact(inscricao.getId()), "CHECKIN"));
            }
            Atividade atividade = new Atividade(ATIVIDADE_ID, "Oficina", 21L, null,
                    LocalTime.of(8, 0), LocalTime.of(9, 0), LocalDate.of(2027, 5, 20),
                    false, 0, 0, "Oficina", TipoFrequenciaEnum.CHECKIN,
                    null, MetodoIdentificacaoCheckinEnum.QR);
            InMemoryAtividadeRepository atividades = new InMemoryAtividadeRepository();
            atividades.salvar(atividade);
            service = new CriarRespostaService(respostas, questoes, questionarios,
                    inscricoes, frequencias, atividades);
        }
    }
}
