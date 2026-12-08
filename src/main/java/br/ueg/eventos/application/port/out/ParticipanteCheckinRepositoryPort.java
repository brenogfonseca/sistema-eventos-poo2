package br.ueg.eventos.application.port.out;

import br.ueg.eventos.domain.model.Frequencia;

import java.util.List;

/** Consultas em lote dos participantes inscritos em atividades para o fluxo de portaria. */
public interface ParticipanteCheckinRepositoryPort {
    List<ParticipanteComHistorico> listarPorAtividade(Long idAtividade);

    List<ParticipanteEncontrado> buscarPorNomeOuCpf(Long idAtividade, String nome, String cpf, int limite);

    record ParticipanteComHistorico(Long idInscricaoEvento, String nome, String cpf,
                                    List<Frequencia> marcacoes) { }

    record ParticipanteEncontrado(Long idInscricaoEvento, String nome, String cpf) { }
}
