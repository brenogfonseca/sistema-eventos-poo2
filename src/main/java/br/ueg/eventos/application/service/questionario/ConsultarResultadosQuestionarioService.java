package br.ueg.eventos.application.service.questionario;

import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;

import br.ueg.eventos.application.port.in.questionario.ConsultarResultadosQuestionarioPort;
import br.ueg.eventos.application.port.out.QuestaoRepositoryPort;
import br.ueg.eventos.application.port.out.QuestionarioRepositoryPort;
import br.ueg.eventos.application.port.out.RespostaRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Questao;
import br.ueg.eventos.domain.model.Resposta;
import br.ueg.eventos.domain.model.Usuario;
import br.ueg.eventos.domain.model.avaliacao.PoliticaTipoQuestaoFactory;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class ConsultarResultadosQuestionarioService implements ConsultarResultadosQuestionarioPort {
    private final QuestionarioRepositoryPort questionarios;
    private final QuestaoRepositoryPort questoes;
    private final RespostaRepositoryPort respostas;
    private final UsuarioRepositoryPort usuarios;

    public ConsultarResultadosQuestionarioService(QuestionarioRepositoryPort questionarios,
            QuestaoRepositoryPort questoes, RespostaRepositoryPort respostas,
            UsuarioRepositoryPort usuarios) {
        this.questionarios = questionarios;
        this.questoes = questoes;
        this.respostas = respostas;
        this.usuarios = usuarios;
    }

    @Override public ResultadoQuestionario executar(Long idQuestionario) {
        var questionario = questionarios.buscarPorId(idQuestionario)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Questionário não encontrado."));
        List<Questao> listaQuestoes = questoes.buscarPorIdQuestionario(idQuestionario);
        List<List<Resposta>> respostasPorQuestao = listaQuestoes.stream()
                .map(q -> respostas.buscarPorIdQuestao(q.getId().longValue())).toList();
        Set<Integer> idsRespondentes = respostasPorQuestao.stream().flatMap(List::stream)
                .map(Resposta::getIdUsuario).collect(Collectors.toSet());
        Map<Integer, Usuario> porId = questionario.isAnonimo() ? Map.of()
                : usuarios.listarTodos().stream().filter(u -> idsRespondentes.contains(u.getId()))
                        .collect(Collectors.toMap(Usuario::getId, usuario -> usuario, (a, b) -> a));
        List<ResultadoQuestao> resultados = new java.util.ArrayList<>();
        for (int i = 0; i < listaQuestoes.size(); i++) {
            Questao questao = listaQuestoes.get(i);
            var politica = PoliticaTipoQuestaoFactory.para(questao.getTipo());
            resultados.add(new ResultadoQuestao(questao.getId().longValue(), questao.getEnunciado(),
                    questao.getTipo().name(), politica.consolidar(respostasPorQuestao.get(i),
                    questionario.isAnonimo(), porId)));
        }
        return new ResultadoQuestionario(questionario.getId().longValue(), questionario.getTitulo(),
                questionario.isAnonimo(), idsRespondentes.size(), List.copyOf(resultados));
    }

    @Override public ResultadoQuestao executarPorQuestao(Long idQuestao) {
        Questao questao = questoes.buscarPorId(idQuestao)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Questão não encontrada."));
        var questionario = questionarios.buscarPorId(questao.getIdQuestionario().longValue())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Questionário não encontrado."));
        List<Resposta> respostasQuestao = respostas.buscarPorIdQuestao(idQuestao);
        Map<Integer, Usuario> porId = questionario.isAnonimo() ? Map.of()
                : usuarios.listarTodos().stream()
                        .filter(usuario -> respostasQuestao.stream().anyMatch(r -> r.getIdUsuario().equals(usuario.getId())))
                        .collect(Collectors.toMap(Usuario::getId, usuario -> usuario, (a, b) -> a));
        var politica = PoliticaTipoQuestaoFactory.para(questao.getTipo());
        return new ResultadoQuestao(questao.getId().longValue(), questao.getEnunciado(),
                questao.getTipo().name(), politica.consolidar(respostasQuestao, questionario.isAnonimo(), porId));
    }

    @Override public Optional<Resposta> minhaResposta(Long idQuestao, Integer idUsuario) {
        if (idQuestao == null || idQuestao <= 0 || idUsuario == null || idUsuario <= 0)
            throw new RegraNegocioException("Questão e usuário autenticado devem ser válidos.");
        questoes.buscarPorId(idQuestao)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Questão não encontrada."));
        return respostas.buscarPorIdQuestao(idQuestao).stream()
                .filter(resposta -> resposta.getIdUsuario().equals(idUsuario)).findFirst();
    }
}
