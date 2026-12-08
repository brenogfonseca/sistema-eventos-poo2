package br.ueg.eventos.application.service.questao;

import br.ueg.eventos.application.port.in.questao.RemoverQuestaoPort;
import br.ueg.eventos.application.port.out.QuestaoRepositoryPort;
import br.ueg.eventos.application.port.out.RespostaRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;

public class RemoverQuestaoService implements RemoverQuestaoPort {

    private final QuestaoRepositoryPort questaoRepository;
    private final RespostaRepositoryPort respostaRepository;

    public RemoverQuestaoService(QuestaoRepositoryPort questaoRepository) {
        this(questaoRepository, null);
    }

    public RemoverQuestaoService(QuestaoRepositoryPort questaoRepository, RespostaRepositoryPort respostaRepository) {
        this.questaoRepository = questaoRepository;
        this.respostaRepository = respostaRepository;
    }

    @Override
    public void executar(Long id) {
        if (respostaRepository != null && !respostaRepository.buscarPorIdQuestao(id).isEmpty())
            throw new RegraNegocioException("A questão não pode ser removida depois que participantes responderam.");
        questaoRepository.excluir(id);
    }
}
