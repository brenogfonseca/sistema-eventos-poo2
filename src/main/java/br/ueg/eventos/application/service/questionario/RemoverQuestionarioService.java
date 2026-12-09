package br.ueg.eventos.application.service.questionario;

import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;

import br.ueg.eventos.application.port.in.questionario.RemoverQuestionarioPort;
import br.ueg.eventos.application.port.out.QuestaoRepositoryPort;
import br.ueg.eventos.application.port.out.QuestionarioRepositoryPort;
import br.ueg.eventos.application.port.out.RespostaRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;

public class RemoverQuestionarioService implements RemoverQuestionarioPort {

    private final QuestionarioRepositoryPort questionarioRepository;
    private final QuestaoRepositoryPort questaoRepository;
    private final RespostaRepositoryPort respostaRepository;

    // Construtor para injetar a dependência do repositório.
    public RemoverQuestionarioService(QuestionarioRepositoryPort questionarioRepository) {
        this(questionarioRepository, null, null);
    }

    public RemoverQuestionarioService(QuestionarioRepositoryPort questionarioRepository,
                                      QuestaoRepositoryPort questaoRepository,
                                      RespostaRepositoryPort respostaRepository) {
        this.questionarioRepository = questionarioRepository;
        this.questaoRepository = questaoRepository;
        this.respostaRepository = respostaRepository;
    }

    // Remove um questionário existente repassando o ID para o adaptador de banco de dados.
    @Override
    public void executar(Long id) {
        if (id == null || id <= 0) throw new RegraNegocioException("ID do questionário inválido.");
        if (questionarioRepository.buscarPorId(id).isEmpty())
            throw new RecursoNaoEncontradoException("Questionário não encontrado.");
        if (questaoRepository != null && respostaRepository != null) {
            boolean possuiRespostas = questaoRepository.buscarPorIdQuestionario(id).stream()
                    .anyMatch(questao -> !respostaRepository.buscarPorIdQuestao(questao.getId().longValue()).isEmpty());
            if (possuiRespostas) {
                throw new RegraNegocioException(
                        "O questionário não pode ser removido porque já possui respostas registradas.");
            }
        }
        questionarioRepository.excluir(id);
    }
}
