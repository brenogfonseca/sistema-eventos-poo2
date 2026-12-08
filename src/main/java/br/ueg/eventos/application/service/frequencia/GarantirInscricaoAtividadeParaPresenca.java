package br.ueg.eventos.application.service.frequencia;

import br.ueg.eventos.application.port.out.AtividadeRepositoryPort;
import br.ueg.eventos.application.port.out.InscricaoRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Atividade;
import br.ueg.eventos.domain.model.Evento;
import br.ueg.eventos.domain.model.Inscricao;
import br.ueg.eventos.domain.model.InscricaoEvento;
import br.ueg.eventos.domain.model.ModoInscricaoEvento;

/** Cria a inscrição da atividade na primeira presença quando o evento usa inscrição geral. */
final class GarantirInscricaoAtividadeParaPresenca {
    private final InscricaoRepositoryPort inscricoes;
    private final AtividadeRepositoryPort atividades;

    GarantirInscricaoAtividadeParaPresenca(InscricaoRepositoryPort inscricoes,
                                           AtividadeRepositoryPort atividades) {
        this.inscricoes = inscricoes;
        this.atividades = atividades;
    }

    Inscricao obter(InscricaoEvento inscricaoEvento, Evento evento, Atividade atividade,
                    Long idUsuario) {
        var existente = inscricoes.buscarAtivaPorInscricaoEventoEAtividade(
                inscricaoEvento.getId(), atividade.getId());
        if (existente.isPresent()) return existente.get();

        if (evento.getModoInscricao() != ModoInscricaoEvento.APENAS_EVENTO) {
            throw new RegraNegocioException("O participante não escolheu esta atividade.");
        }

        var resultadoAtomico = inscricoes.inscreverAtividadeAtomico(
                inscricaoEvento.getId(), idUsuario, atividade.getId());
        if (resultadoAtomico.isPresent()) return resultadoAtomico.get();

        boolean vagaReservada = atividade.isControlaVagas()
                && !atividades.consumirVaga(atividade.getId());
        if (vagaReservada) {
            throw new RegraNegocioException("Não há vagas disponíveis para esta atividade.");
        }
        try {
            return inscricoes.salvar(new Inscricao(
                    atividade.getId(), idUsuario, inscricaoEvento.getId()));
        } catch (RuntimeException erro) {
            if (atividade.isControlaVagas()) {
                try {
                    atividades.liberarVaga(atividade.getId());
                } catch (RuntimeException falhaLiberacao) {
                    erro.addSuppressed(falhaLiberacao);
                }
            }
            // Uma requisição concorrente pode ter criado a mesma inscrição primeiro.
            var concorrente = inscricoes.buscarAtivaPorInscricaoEventoEAtividade(
                    inscricaoEvento.getId(), atividade.getId());
            if (concorrente.isPresent()) return concorrente.get();
            throw erro;
        }
    }
}
