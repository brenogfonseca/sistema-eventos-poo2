package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.avaliacao.PoliticaTipoQuestao;
import br.ueg.eventos.domain.model.avaliacao.PoliticaTipoQuestaoFactory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestaoEPoliticaRespostaTest {
    @Test
    void validaCadaFormatoPorEstrategia() {
        Questao textual = new Questao("Comentário", Questao.TipoQuestao.TEXTUAL, 1);
        textual.validarResposta("Muito bom");
        assertThrows(RegraNegocioException.class, () -> textual.validarResposta(" "));

        Questao escolha = new Questao("Trilha", Questao.TipoQuestao.ESCOLHA_UNICA, 1,
                List.of("Java", "Banco de dados"), null, null);
        escolha.validarResposta("Java");
        assertThrows(RegraNegocioException.class, () -> escolha.validarResposta("Outra"));

        Questao escala = new Questao("Nota", Questao.TipoQuestao.ESCALA_NUMERICA, 1,
                List.of(), 1, 5);
        escala.validarResposta("4");
        assertThrows(RegraNegocioException.class, () -> escala.validarResposta("6"));
    }

    @Test
    void trocaDeTipoLimpaConfiguracaoIncompativel() {
        Questao questao = new Questao("Escolha", Questao.TipoQuestao.ESCOLHA_UNICA, 1,
                List.of("A", "B"), null, null);

        questao.alterarTipo(Questao.TipoQuestao.TEXTUAL);

        assertTrue(questao.getOpcoes().isEmpty());
        assertNull(questao.getEscalaMinima());
        assertNull(questao.getEscalaMaxima());
    }

    @Test
    void consolidacaoTextualOcultaAutorQuandoAnonima() {
        Questao questao = new Questao("Comentário", Questao.TipoQuestao.TEXTUAL, 1);
        PoliticaTipoQuestao politica = PoliticaTipoQuestaoFactory.para(questao.getTipo());
        List<Resposta> respostas = List.of(new Resposta(1, 7, "Conteúdo da avaliação"));
        Usuario autora = new Usuario(7, "Ana", "ana@evento.local", "hash", Perfil.USUARIO);

        var resultadoAnonimo = politica.consolidar(respostas, true, Map.of(7, autora));
        var resultadoIdentificado = politica.consolidar(respostas, false, Map.of(7, autora));

        assertNull(resultadoAnonimo.comentarios().get(0).autor());
        assertEquals("Ana", resultadoIdentificado.comentarios().get(0).autor());
        assertEquals(1, resultadoAnonimo.totalRespostas());
    }
}
