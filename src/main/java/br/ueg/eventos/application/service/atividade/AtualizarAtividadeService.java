package br.ueg.eventos.application.service.atividade;

import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;

import br.ueg.eventos.application.port.in.atividade.AtualizarAtividadePort;
import br.ueg.eventos.application.port.out.AtividadeRepositoryPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.FrequenciaRepositoryPort;
import br.ueg.eventos.application.port.out.InscricaoRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.application.port.out.VinculoOrganizadorRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.exception.ConflitoNegocioException;
import br.ueg.eventos.domain.model.Atividade;
import br.ueg.eventos.domain.model.Evento;
import br.ueg.eventos.domain.model.Perfil;

public class AtualizarAtividadeService
        implements AtualizarAtividadePort {

    private final AtividadeRepositoryPort atividadeRepository;
    private final EventoRepositoryPort eventoRepository;
    private final UsuarioRepositoryPort usuarioRepository;
    private final VinculoOrganizadorRepositoryPort vinculoRepository;
    private final InscricaoRepositoryPort inscricoes;
    private final FrequenciaRepositoryPort frequencias;

    public AtualizarAtividadeService(
            AtividadeRepositoryPort atividadeRepository,
            EventoRepositoryPort eventoRepository,
            UsuarioRepositoryPort usuarioRepository,
            VinculoOrganizadorRepositoryPort vinculoRepository) {
        this(atividadeRepository, eventoRepository, usuarioRepository, vinculoRepository, null, null);
    }

    public AtualizarAtividadeService(
            AtividadeRepositoryPort atividadeRepository,
            EventoRepositoryPort eventoRepository,
            UsuarioRepositoryPort usuarioRepository,
            VinculoOrganizadorRepositoryPort vinculoRepository,
            InscricaoRepositoryPort inscricoes,
            FrequenciaRepositoryPort frequencias) {
        this.atividadeRepository = atividadeRepository;
        this.eventoRepository = eventoRepository;
        this.usuarioRepository = usuarioRepository;
        this.vinculoRepository = vinculoRepository;
        this.inscricoes = inscricoes;
        this.frequencias = frequencias;
    }

    @Override
    public Atividade executar(Long id, Atividade atividade, Integer idExecutor) {
        if (id == null || id <= 0) {
            throw new RegraNegocioException(
                    "O id da atividade deve ser válido.");
        }

        if (atividade == null) {
            throw new RegraNegocioException(
                    "A atividade é obrigatória.");
        }

        Atividade existente = atividadeRepository.buscarPorId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Atividade não encontrada."));

        Evento evento = eventoRepository
                .buscarPorId(atividade.getEventoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Evento não encontrado."));

        if (evento.isDeletado()) {
            throw new RegraNegocioException(
                    "Não é possível vincular a atividade a um evento excluído.");
        }

        autorizar(idExecutor, evento.getId());
        CadastrarAtividadeService.validarPeriodoNoEvento(atividade, evento);

        if (!evento.getId().equals(existente.getEventoId()))
            throw new RegraNegocioException("Não é permitido transferir a atividade para outro evento.");

        if (atividade.getId() != null
                && !id.equals(atividade.getId())) {
            throw new RegraNegocioException(
                    "O id da atividade não corresponde ao id informado.");
        }

        long inscricoesAtivas = inscricoes == null ? 0 : inscricoes.contarAtivasPorAtividade(id);
        if (frequencias != null && inscricoes != null) {
            var idsInscricoes = inscricoes.listarPorAtividade(id).stream()
                    .map(inscricao -> Math.toIntExact(inscricao.getId())).toList();
            if (frequencias.existemPorInscricoes(idsInscricoes)) {
                boolean criterioMudou = !java.util.Objects.equals(existente.getTipoFrequencia(), atividade.getTipoFrequencia());
                boolean periodoMudou = !java.util.Objects.equals(existente.getPeriodo(), atividade.getPeriodo());
                if (criterioMudou || periodoMudou)
                    throw new ConflitoNegocioException(
                            "O critério de frequência e o horário não podem ser alterados após o primeiro registro de presença.");
            }
        }
        existente.atualizarDados(atividade, inscricoesAtivas);
        return atividadeRepository.salvar(existente);
    }

    private void autorizar(Integer idExecutor, Long idEvento) {
        if (idExecutor == null || idExecutor <= 0) throw new AcessoNegadoException("É necessário autenticar o organizador.");
        var usuario = usuarioRepository.buscarPorId(idExecutor)
                .orElseThrow(() -> new AcessoNegadoException("Usuário organizador não encontrado."));
        if (usuario.getPerfil() == Perfil.ADMINISTRADOR) return;
        try {
            if (vinculoRepository.buscarPorUsuarioEEvento(idExecutor, Math.toIntExact(idEvento)).isPresent()) return;
        } catch (ArithmeticException ignored) { }
        throw new AcessoNegadoException("Somente um administrador ou organizador do evento pode configurar atividades.");
    }
}
