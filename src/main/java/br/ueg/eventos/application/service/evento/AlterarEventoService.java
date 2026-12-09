package br.ueg.eventos.application.service.evento;

import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;


import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.application.port.in.evento.AlterarEventoPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.AtividadeRepositoryPort;
import br.ueg.eventos.application.port.out.CertificadoRepositoryPort;
import br.ueg.eventos.application.port.out.InscricaoEventoRepositoryPort;
import br.ueg.eventos.application.port.out.VinculoOrganizadorRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Evento;
import br.ueg.eventos.domain.model.Perfil;
import br.ueg.eventos.domain.model.Periodo;
import br.ueg.eventos.domain.model.Usuario;
import br.ueg.eventos.domain.model.VinculoOrganizador;

import java.util.List;
import java.util.Optional;

/**
 * Serviço de aplicação responsável por alterar os dados de um evento.
 * Implementa validação de segurança e proteção de invariantes de negócio.
 */
public class AlterarEventoService implements AlterarEventoPort {

    private final EventoRepositoryPort eventoRepository;
    private final VinculoOrganizadorRepositoryPort vinculoOrganizadorRepository;
    private final InscricaoEventoRepositoryPort inscricaoEventoRepository;
    private final AtividadeRepositoryPort atividadeRepository;
    private final CertificadoRepositoryPort certificadoRepository;

    public AlterarEventoService(EventoRepositoryPort eventoRepository,
                                VinculoOrganizadorRepositoryPort vinculoOrganizadorRepository) {
        this(eventoRepository, vinculoOrganizadorRepository, null, null, null);
    }

    public AlterarEventoService(EventoRepositoryPort eventoRepository,
                                VinculoOrganizadorRepositoryPort vinculoOrganizadorRepository,
                                InscricaoEventoRepositoryPort inscricaoEventoRepository) {
        this(eventoRepository, vinculoOrganizadorRepository, inscricaoEventoRepository, null, null);
    }

    public AlterarEventoService(EventoRepositoryPort eventoRepository,
                                VinculoOrganizadorRepositoryPort vinculoOrganizadorRepository,
                                InscricaoEventoRepositoryPort inscricaoEventoRepository,
                                AtividadeRepositoryPort atividadeRepository) {
        this(eventoRepository, vinculoOrganizadorRepository, inscricaoEventoRepository, atividadeRepository, null);
    }

    public AlterarEventoService(EventoRepositoryPort eventoRepository,
                                VinculoOrganizadorRepositoryPort vinculoOrganizadorRepository,
                                InscricaoEventoRepositoryPort inscricaoEventoRepository,
                                AtividadeRepositoryPort atividadeRepository,
                                CertificadoRepositoryPort certificadoRepository) {
        this.eventoRepository = eventoRepository;
        this.vinculoOrganizadorRepository = vinculoOrganizadorRepository;
        this.inscricaoEventoRepository = inscricaoEventoRepository;
        this.atividadeRepository = atividadeRepository;
        this.certificadoRepository = certificadoRepository;
    }

    @Override
    public Evento executar(ComandoAlterarEvento comando) {
        if (comando == null) {
            throw new RegraNegocioException("O comando de alteração de evento não pode ser nulo.");
        }

        // Validação da barreira de segurança: o usuário executor é obrigatório
        Usuario executor = comando.usuarioExecutor;
        if (executor == null) {
            throw new RegraNegocioException("Usuário executor é obrigatório para alterar o evento.");
        }

        if (comando.idEvento == null || comando.idEvento <= 0) {
            throw new RegraNegocioException("O ID do evento deve ser válido.");
        }

        // Busca o evento alvo
        Evento evento = eventoRepository.buscarPorId(comando.idEvento)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Evento não encontrado com o ID: " + comando.idEvento));

        if (evento.isDeletado()) {
            throw new RegraNegocioException("Não é possível alterar um evento excluído.");
        }

        // ── LÓGICA DE BARREIRA DE SEGURANÇA ──────────────────────────────────────────
        // 1. Se o executor for ADMINISTRADOR, a ação é irrestritamente permitida.
        // 2. Caso contrário, o sistema consulta se existe um VinculoOrganizador para
        //    aquele usuarioId e eventoId. Se não encontrar ou não for o criador, bloqueia a operação.
        if (executor.getPerfil() != Perfil.ADMINISTRADOR) {
            Optional<VinculoOrganizador> vinculoOpt = vinculoOrganizadorRepository
                    .buscarPorUsuarioEEvento(executor.getId(), comando.idEvento.intValue());

            if (vinculoOpt.isEmpty()) {
                throw new AcessoNegadoException(
                        "Acesso negado: Apenas o organizador criador ou um Administrador podem alterar este evento.");
            }

            // Co-organizadores vinculados também podem editar o evento; somente a remoção
            // de vínculos e a exclusão permanecem reservadas ao criador principal.
        }

        // Validação de período e conflito com outros eventos
        Periodo novoPeriodo = new Periodo(comando.inicio, comando.fim);
        if (atividadeRepository != null) {
            for (br.ueg.eventos.domain.model.Atividade atividade : atividadeRepository.listarPorEvento(comando.idEvento)) {
                if (!novoPeriodo.contem(atividade.getPeriodo())) {
                    throw new RegraNegocioException("O novo período do evento não pode deixar atividades fora da programação.");
                }
            }
        }
        if (inscricaoEventoRepository != null) {
            long ativas = inscricaoEventoRepository.listarPorEvento(comando.idEvento).stream()
                    .filter(br.ueg.eventos.domain.model.InscricaoEvento::estaAtiva)
                    .count();
            if (comando.controlaVagasEvento && comando.capacidade < ativas) {
                throw new RegraNegocioException("A capacidade não pode ficar menor que o número de inscrições ativas.");
            }
        }
        if (certificadoRepository != null && certificadoRepository.existePorEvento(comando.idEvento)) {
            boolean regrasAlteradas = evento.isCertificado() != comando.certificado
                    || !java.util.Objects.equals(evento.getCriterioFrequenciaCertificado(), comando.criterioFrequenciaCertificado)
                    || evento.getFrequenciaMinima() != comando.frequenciaMinima
                    || evento.getFrequenciaMinimaMinutos() != comando.frequenciaMinimaMinutos
                    || !java.util.Objects.equals(evento.getModoCargaHorariaCertificado(), comando.modoCargaHorariaCertificado)
                    || evento.getCargaHorariaFixaMinutos() != comando.cargaHorariaFixaMinutos
                    || !java.util.Objects.equals(evento.getFusoHorario(), comando.fusoHorario);
            if (regrasAlteradas) {
                throw new RegraNegocioException(
                        "As regras de certificado e o fuso horário não podem ser alterados após a emissão de certificados.");
            }
        }
        // Atualiza os dados respeitando o encapsulamento e proteção de invariantes do domínio
        evento.atualizarDados(comando.titulo, comando.descricao, novoPeriodo, comando.capacidade);
        if (comando.certificado) {
            evento.configurarPoliticaCertificado(comando.criterioFrequenciaCertificado,
                    comando.frequenciaMinima, comando.frequenciaMinimaMinutos,
                    comando.modoCargaHorariaCertificado, comando.cargaHorariaFixaMinutos);
        } else {
            evento.desabilitarCertificado();
        }
        if (comando.inscricoesAbertas) evento.abrirInscricoes();
        else evento.fecharInscricoes();
        evento.configurarPublicacao(comando.modalidade, comando.status, comando.fusoHorario);
        evento.configurarModoInscricao(comando.modoInscricao, comando.controlaVagasEvento);
        evento.configurarPrazoCancelamento(comando.prazoCancelamento);

        return eventoRepository.salvar(evento);
    }
}
