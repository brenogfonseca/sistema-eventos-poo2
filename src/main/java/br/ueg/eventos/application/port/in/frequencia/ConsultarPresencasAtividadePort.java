package br.ueg.eventos.application.port.in.frequencia;

import br.ueg.eventos.domain.model.Frequencia;

import java.util.List;

/** Consulta e ações de check-in disponibilizadas à equipe autorizada da atividade. */
public interface ConsultarPresencasAtividadePort {
    List<Participante> listar(Long idAtividade, Integer idExecutor);
    List<ParticipanteEncontrado> buscar(Long idAtividade, String termo, Integer idExecutor);
    Frequencia registrar(Long idAtividade, Long idInscricaoEvento, String acao, Integer idExecutor);

    record Participante(Long idInscricaoEvento, String nome, String cpfMascarado,
                        boolean presente, List<Marcacao> historico) { }

    record ParticipanteEncontrado(Long idInscricaoEvento, String nome, String cpfMascarado) { }

    record Marcacao(String dataHora, String origem, Integer idResponsavel,
                    boolean presente, String tipo) { }
}
