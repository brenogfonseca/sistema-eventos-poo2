package br.ueg.eventos.application.service.questionario;

import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.model.Perfil;
import br.ueg.eventos.domain.model.Questao;
import br.ueg.eventos.domain.model.Questionario;
import br.ueg.eventos.domain.model.Resposta;
import br.ueg.eventos.domain.model.Usuario;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryQuestaoRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryQuestionarioRepository;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryRespostaRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportarResultadosQuestionarioServiceTest {
    private static final Integer QUESTIONARIO_ID = 40;
    private static final Integer USUARIO_ID = 31;

    @Test
    void exportacaoAnonimaAgrupaRespostasSemExporIdentidadeEProtegeFormulaCsv() {
        Fixture fixture = new Fixture(true);
        Questao questao = fixture.adicionarQuestao(50, Questao.TipoQuestao.TEXTUAL);
        fixture.respostas.salvar(new Resposta(questao.getId(), USUARIO_ID, "=HYPERLINK(\"x\")"));
        fixture.respostas.salvar(new Resposta(questao.getId(), USUARIO_ID + 1, "=HYPERLINK(\"x\")"));

        String csv = fixture.service.executar(QUESTIONARIO_ID.longValue());

        assertTrue(csv.startsWith("\uFEFFquestionario,questao_id,questao"));
        assertTrue(csv.contains("'=HYPERLINK("));
        assertTrue(csv.contains(",\"2\""));
        assertFalse(csv.contains("participante@example.org"));
        assertFalse(csv.contains("Participante Um"));
    }

    @Test
    void exportacaoIdentificadaIncluiRespondenteEEscapaAspasVirgulas() {
        Fixture fixture = new Fixture(false);
        Questao questao = fixture.adicionarQuestao(51, Questao.TipoQuestao.TEXTUAL);
        fixture.respostas.salvar(new Resposta(questao.getId(), USUARIO_ID, "Resposta, com \"aspas\""));

        String csv = fixture.service.executar(QUESTIONARIO_ID.longValue());

        assertTrue(csv.contains("Participante Um <participante@example.org>"));
        assertTrue(csv.contains("\"Resposta, com \"\"aspas\"\"\""));
    }

    @Test
    void exportacaoDeEscalaIncluiQuantidadeECalculoDaMedia() {
        Fixture fixture = new Fixture(true);
        Questao questao = fixture.adicionarQuestao(52, Questao.TipoQuestao.ESCALA_NUMERICA);
        fixture.respostas.salvar(new Resposta(questao.getId(), USUARIO_ID, "3"));
        fixture.respostas.salvar(new Resposta(questao.getId(), USUARIO_ID + 1, "5"));

        String csv = fixture.service.executar(QUESTIONARIO_ID.longValue());

        assertTrue(csv.contains("\"3\",\"\",\"1\""));
        assertTrue(csv.contains("\"5\",\"\",\"1\""));
        assertTrue(csv.contains("\"MÉDIA\",\"\",\"4.00\""));
    }

    private static final class Fixture {
        private final InMemoryQuestaoRepository questoes = new InMemoryQuestaoRepository();
        private final InMemoryRespostaRepository respostas = new InMemoryRespostaRepository();
        private final ExportarResultadosQuestionarioService service;

        private Fixture(boolean anonimo) {
            Questionario questionario = new Questionario(QUESTIONARIO_ID, 70,
                    "Pesquisa", anonimo, true);
            InMemoryQuestionarioRepository questionarios = new InMemoryQuestionarioRepository();
            questionarios.salvar(questionario);
            Usuario participante = new Usuario(USUARIO_ID, "Participante Um",
                    "participante@example.org", "hash", Perfil.USUARIO);
            Usuario segundo = new Usuario(USUARIO_ID + 1, "Participante Dois",
                    "segundo@example.org", "hash", Perfil.USUARIO);
            UsuarioRepositoryPort usuarios = new UsuarioRepositoryPort() {
                private final List<Usuario> todos = List.of(participante, segundo);
                @Override public Usuario salvar(Usuario usuario) { return usuario; }
                @Override public Optional<Usuario> buscarPorId(Integer id) {
                    return todos.stream().filter(u -> u.getId().equals(id)).findFirst();
                }
                @Override public Optional<Usuario> buscarPorEmail(String email) {
                    return todos.stream().filter(u -> u.getEmail().equalsIgnoreCase(email)).findFirst();
                }
                @Override public List<Usuario> listarTodos() { return todos; }
                @Override public void deletar(Integer id) { }
            };
            service = new ExportarResultadosQuestionarioService(questionarios,
                    questoes, respostas, usuarios);
        }

        private Questao adicionarQuestao(int id, Questao.TipoQuestao tipo) {
            Questao questao;
            if (tipo == Questao.TipoQuestao.ESCALA_NUMERICA) {
                questao = new Questao(id, "Avalie de um a cinco", tipo,
                        QUESTIONARIO_ID, null, 1, 5);
            } else {
                questao = new Questao(id, "Comentário", tipo, QUESTIONARIO_ID);
            }
            return questoes.salvar(questao);
        }
    }
}
