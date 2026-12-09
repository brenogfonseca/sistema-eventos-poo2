package br.ueg.eventos.application.service.questionario;

import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;

import br.ueg.eventos.application.port.in.questionario.ExportarResultadosQuestionarioPort;
import br.ueg.eventos.application.port.out.QuestionarioRepositoryPort;
import br.ueg.eventos.application.port.out.QuestaoRepositoryPort;
import br.ueg.eventos.application.port.out.RespostaRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Questao;

import java.util.Map;
import java.util.TreeMap;

public final class ExportarResultadosQuestionarioService implements ExportarResultadosQuestionarioPort {
    private final QuestionarioRepositoryPort questionarios;
    private final QuestaoRepositoryPort questoes;
    private final RespostaRepositoryPort respostas;
    private final UsuarioRepositoryPort usuarios;

    public ExportarResultadosQuestionarioService(QuestionarioRepositoryPort questionarios,
                                                 QuestaoRepositoryPort questoes,
                                                 RespostaRepositoryPort respostas) {
        this(questionarios, questoes, respostas, null);
    }

    public ExportarResultadosQuestionarioService(QuestionarioRepositoryPort questionarios,
                                                 QuestaoRepositoryPort questoes,
                                                 RespostaRepositoryPort respostas,
                                                 UsuarioRepositoryPort usuarios) {
        this.questionarios = questionarios;
        this.questoes = questoes;
        this.respostas = respostas;
        this.usuarios = usuarios;
    }

    @Override
    public String executar(Long idQuestionario) {
        var questionario = questionarios.buscarPorId(idQuestionario)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Questionário não encontrado."));
        StringBuilder csv = new StringBuilder("\uFEFFquestionario,questao_id,questao,tipo,resposta,respondente,quantidade\r\n");
        Map<Integer, br.ueg.eventos.domain.model.Usuario> usuariosPorId = usuarios == null ? Map.of()
                : usuarios.listarTodos().stream().collect(java.util.stream.Collectors.toMap(
                        br.ueg.eventos.domain.model.Usuario::getId, usuario -> usuario, (a, b) -> a));
        for (Questao questao : questoes.buscarPorIdQuestionario(idQuestionario)) {
            var listaRespostas = respostas.buscarPorIdQuestao(questao.getId().longValue());
            Map<String, Long> contagens = new TreeMap<>();
            if (questionario.isAnonimo()) {
                listaRespostas.forEach(resposta -> contagens.merge(resposta.getValor(), 1L, Long::sum));
                for (var entrada : contagens.entrySet()) {
                    linha(csv, questionario.getTitulo(), questao.getId(), questao.getEnunciado(),
                            questao.getTipo().name(), entrada.getKey(), "", entrada.getValue());
                }
            } else {
                for (var resposta : listaRespostas) {
                    var usuario = usuariosPorId.get(resposta.getIdUsuario());
                    String respondente = usuario == null ? "Conta removida"
                            : usuario.getNome() + " <" + usuario.getEmail() + ">";
                    linha(csv, questionario.getTitulo(), questao.getId(), questao.getEnunciado(),
                            questao.getTipo().name(), resposta.getValor(), respondente, 1);
                }
            }
            if (questao.getTipo() == Questao.TipoQuestao.ESCALA_NUMERICA && !listaRespostas.isEmpty()) {
                double media = listaRespostas.stream()
                        .mapToInt(r -> Integer.parseInt(r.getValor())).average().orElse(0);
                linha(csv, questionario.getTitulo(), questao.getId(), questao.getEnunciado(),
                        questao.getTipo().name(), "MÉDIA", "", String.format(java.util.Locale.ROOT, "%.2f", media));
            }
        }
        return csv.toString();
    }

    private void linha(StringBuilder csv, Object... valores) {
        for (int i = 0; i < valores.length; i++) {
            if (i > 0) csv.append(',');
            String valor = valores[i] == null ? "" : String.valueOf(valores[i]);
            if (!valor.isEmpty() && "=+-@".indexOf(valor.charAt(0)) >= 0) valor = "'" + valor;
            csv.append('"').append(valor.replace("\"", "\"\"")).append('"');
        }
        csv.append("\r\n");
    }
}
