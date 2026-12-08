package br.ueg.eventos.application.port.out;

import br.ueg.eventos.domain.model.Frequencia;

import java.util.List;
import java.util.Optional;

public interface FrequenciaRepositoryPort {

    Frequencia salvar(Frequencia frequencia);

    Optional<Frequencia> buscarPorId(Integer id);

    List<Frequencia> listarPorInscricao(Integer idInscricao);

    default List<Frequencia> listarPorInscricoes(List<Integer> idsInscricoes) {
        if (idsInscricoes == null) return List.of();
        return idsInscricoes.stream().filter(id -> id != null && id > 0).distinct()
                .flatMap(id -> listarPorInscricao(id).stream()).toList();
    }

    default boolean existemPorInscricoes(List<Integer> idsInscricoes) {
        return idsInscricoes != null && idsInscricoes.stream()
                .filter(id -> id != null && id > 0)
                .anyMatch(id -> !listarPorInscricao(id).isEmpty());
    }
}
