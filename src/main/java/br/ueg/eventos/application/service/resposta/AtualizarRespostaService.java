package br.ueg.eventos.application.service.resposta;

import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;

import br.ueg.eventos.application.port.in.resposta.AtualizarRespostaPort;
import br.ueg.eventos.application.port.out.RespostaRepositoryPort;
import br.ueg.eventos.application.port.out.QuestaoRepositoryPort;
import br.ueg.eventos.application.port.out.QuestionarioRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Questao;
import br.ueg.eventos.domain.model.Resposta;
import java.util.Optional;

public class AtualizarRespostaService implements AtualizarRespostaPort {

    private final RespostaRepositoryPort respostaRepository;
    private final QuestaoRepositoryPort questoes;
    private final QuestionarioRepositoryPort questionarios;

    public AtualizarRespostaService(RespostaRepositoryPort respostaRepository) {
        this(respostaRepository, null, null);
    }

    public AtualizarRespostaService(RespostaRepositoryPort respostaRepository,
                                    QuestaoRepositoryPort questoes,
                                    QuestionarioRepositoryPort questionarios) {
        this.respostaRepository = respostaRepository;
        this.questoes = questoes;
        this.questionarios = questionarios;
    }

    @Override
    public Resposta executar(ComandoAtualizarResposta comando) {
        Optional<Resposta> respostaExistente = respostaRepository.buscarPorId(comando.id);
        
        if (respostaExistente.isEmpty()) {
            throw new RecursoNaoEncontradoException("Resposta não encontrada para atualização.");
        }

        Resposta resposta = respostaExistente.get();
        if (comando.idExecutor == null || !resposta.getIdUsuario().equals(comando.idExecutor)) {
            throw new AcessoNegadoException("Só é permitido alterar a própria resposta.");
        }
        if (questoes == null || questionarios == null)
            throw new IllegalStateException("A política de edição de respostas não está configurada.");
        Questao questao = questoes.buscarPorId(resposta.getIdQuestao().longValue())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Questão não encontrada."));
        var questionario = questionarios.buscarPorId(questao.getIdQuestionario().longValue())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Questionário não encontrado."));
        if (!questionario.isPublicado())
            throw new RegraNegocioException("Não é possível editar respostas de um questionário não publicado.");
        if (!questionario.isPermiteEdicao())
            throw new RegraNegocioException("O organizador não permitiu editar respostas desta avaliação.");
        questao.validarResposta(comando.valor);
        resposta.alterarValor(comando.valor);

        return respostaRepository.salvar(resposta);
    }
}
