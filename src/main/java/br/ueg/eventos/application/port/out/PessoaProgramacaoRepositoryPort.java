package br.ueg.eventos.application.port.out;

import br.ueg.eventos.domain.model.PessoaProgramacao;
import java.util.List;

public interface PessoaProgramacaoRepositoryPort {
    PessoaProgramacao vincular(Long idAtividade, PessoaProgramacao pessoa, String papel);
    PessoaProgramacao atualizarVinculo(Long idAtividade, Long idPessoa, PessoaProgramacao pessoa, String papel);
    void removerVinculo(Long idAtividade, Long idPessoa);
    List<VinculoPessoa> listarPorAtividade(Long idAtividade);
    List<VinculoPessoa> listarPorEvento(Long idEvento);

    record VinculoPessoa(Long idAtividade, String papel, PessoaProgramacao pessoa) { }
}
