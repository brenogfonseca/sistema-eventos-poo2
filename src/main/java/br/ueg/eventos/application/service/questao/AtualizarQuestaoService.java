package br.ueg.eventos.application.service.questao;

import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;

import br.ueg.eventos.application.port.in.questao.AtualizarQuestaoPort;
import br.ueg.eventos.application.port.out.QuestaoRepositoryPort;
import br.ueg.eventos.application.port.out.RespostaRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Questao;
import java.util.Optional;

public class AtualizarQuestaoService implements AtualizarQuestaoPort {

    private final QuestaoRepositoryPort questaoRepository;
    private final RespostaRepositoryPort respostaRepository;

    public AtualizarQuestaoService(QuestaoRepositoryPort questaoRepository) {
        this(questaoRepository, null);
    }

    public AtualizarQuestaoService(QuestaoRepositoryPort questaoRepository,
                                   RespostaRepositoryPort respostaRepository) {
        this.questaoRepository = questaoRepository;
        this.respostaRepository = respostaRepository;
    }

    @Override
    public Questao executar(ComandoAtualizarQuestao comando) {
        Optional<Questao> questaoExistente = questaoRepository.buscarPorId(comando.id);
        
        if (questaoExistente.isEmpty()) {
            throw new RecursoNaoEncontradoException("Questão não encontrada para atualização.");
        }

        Questao questao = questaoExistente.get();
        if (respostaRepository != null && !respostaRepository.buscarPorIdQuestao(comando.id).isEmpty()) {
            throw new RegraNegocioException("A questão não pode ser alterada depois que participantes responderam.");
        }
        questao.alterarEnunciado(comando.enunciado);
        questao.alterarTipo(comando.tipo);
        questao.configurarFormato(comando.opcoes, comando.escalaMinima, comando.escalaMaxima);

        return questaoRepository.salvar(questao);
    }
}
