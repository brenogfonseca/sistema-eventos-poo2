package br.ueg.eventos.application.port.out;

import br.ueg.eventos.domain.model.Inscricao;
import java.util.List;
import java.util.Optional;
import java.util.Collection;

public interface InscricaoRepositoryPort {

    Inscricao salvar(Inscricao inscricao);

    Optional<Inscricao> buscarPorId(Long id);

    List<Inscricao> listarPorAtividade(Long idAtividade);

    default long contarAtivasPorAtividade(Long idAtividade) {
        return listarPorAtividade(idAtividade).stream().filter(Inscricao::estaAtiva).count();
    }

    List<Inscricao> listarPorInscricaoEvento(Long idInscricaoEvento);

    Optional<Inscricao> buscarAtivaPorInscricaoEventoEAtividade(
            Long idInscricaoEvento, Long idAtividade);

    List<Inscricao> listarPorUsuario(Long idUsuario);

    void excluir(Long id);

    /** Implementações com transação JDBC podem substituir toda a seleção atomicamente. */
    default Optional<List<Inscricao>> substituirSelecaoAtividadesAtomico(
            Long idInscricaoEvento, Collection<Long> idsAtividades) {
        return Optional.empty();
    }

    default Optional<Inscricao> inscreverAtividadeAtomico(Long idInscricaoEvento,
            Long idUsuario, Long idAtividade) {
        return Optional.empty();
    }
}
