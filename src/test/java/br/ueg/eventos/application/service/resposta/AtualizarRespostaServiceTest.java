package br.ueg.eventos.application.service.resposta;

import br.ueg.eventos.application.port.in.resposta.AtualizarRespostaPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Questao;
import br.ueg.eventos.domain.model.Questionario;
import br.ueg.eventos.domain.model.Resposta;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryQuestaoRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryQuestionarioRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryRespostaRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AtualizarRespostaServiceTest {
    private static final Integer USUARIO_ID = 31;

    @Test
    void participantePodeEditarRespostaPropriaQuandoQuestionarioPermiteEdicao() {
        Fixture fixture = new Fixture(true, true);

        Resposta atualizada = fixture.service.executar(
                new AtualizarRespostaPort.ComandoAtualizarResposta(1L, "B", USUARIO_ID));

        assertEquals("B", atualizada.getValor());
        assertEquals(USUARIO_ID, atualizada.getIdUsuario());
    }

    @Test
    void bloqueiaEdicaoDeRespostaAlheiaOuSemPermissaoDoOrganizador() {
        Fixture fixture = new Fixture(true, false);

        assertThrows(AcessoNegadoException.class, () -> fixture.service.executar(
                new AtualizarRespostaPort.ComandoAtualizarResposta(1L, "B", USUARIO_ID + 1)));
        assertThrows(RegraNegocioException.class, () -> fixture.service.executar(
                new AtualizarRespostaPort.ComandoAtualizarResposta(1L, "B", USUARIO_ID)));
        assertEquals("A", fixture.resposta.getValor());
    }

    @Test
    void bloqueiaEdicaoDeQuestionarioNaoPublicadoEValorInvalido() {
        Fixture naoPublicado = new Fixture(false, true);
        Fixture valorInvalido = new Fixture(true, true);

        assertThrows(RegraNegocioException.class, () -> naoPublicado.service.executar(
                new AtualizarRespostaPort.ComandoAtualizarResposta(1L, "B", USUARIO_ID)));
        assertThrows(RegraNegocioException.class, () -> valorInvalido.service.executar(
                new AtualizarRespostaPort.ComandoAtualizarResposta(1L, "NAO EXISTE", USUARIO_ID)));
    }

    private static final class Fixture {
        private final Resposta resposta = new Resposta(50, USUARIO_ID, "A");
        private final InMemoryRespostaRepository respostas = new InMemoryRespostaRepository();
        private final AtualizarRespostaService service;

        private Fixture(boolean publicado, boolean permiteEdicao) {
            respostas.salvar(resposta);
            Questionario questionario = new Questionario(40, 70, "Avaliação", false,
                    publicado, permiteEdicao);
            InMemoryQuestionarioRepository questionarios = new InMemoryQuestionarioRepository();
            questionarios.salvar(questionario);
            Questao questao = new Questao(50, "Escolha", Questao.TipoQuestao.ESCOLHA_UNICA,
                    40, List.of("A", "B"), null, null);
            InMemoryQuestaoRepository questoes = new InMemoryQuestaoRepository();
            questoes.salvar(questao);
            service = new AtualizarRespostaService(respostas, questoes, questionarios);
        }
    }
}
