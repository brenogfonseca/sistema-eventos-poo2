package br.ueg.eventos.application.service.inscricao;

import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;

import br.ueg.eventos.application.port.in.inscricao.InscreverNoEventoPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.InscricaoEventoRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Evento;
import br.ueg.eventos.domain.model.InscricaoEvento;

import java.time.LocalDateTime;

public class InscreverNoEventoService implements InscreverNoEventoPort {
    private final EventoRepositoryPort eventoRepository;
    private final InscricaoEventoRepositoryPort inscricaoRepository;
    private final UsuarioRepositoryPort usuarioRepository;

    public InscreverNoEventoService(EventoRepositoryPort eventoRepository,
                                    InscricaoEventoRepositoryPort inscricaoRepository,
                                    UsuarioRepositoryPort usuarioRepository) {
        this.eventoRepository = eventoRepository;
        this.inscricaoRepository = inscricaoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public InscricaoEvento executar(Long idEvento, Long idUsuario) {
        if (idEvento == null || idEvento <= 0 || idUsuario == null || idUsuario <= 0) {
            throw new RegraNegocioException("Evento e usuário devem ser válidos.");
        }
        int idUsuarioInt;
        try {
            idUsuarioInt = Math.toIntExact(idUsuario);
        } catch (ArithmeticException e) {
            throw new RegraNegocioException("O id do usuário excede o limite aceito pelo sistema.");
        }
        usuarioRepository.buscarPorId(idUsuarioInt)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));
        Evento evento = eventoRepository.buscarPorId(idEvento)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Evento não encontrado."));
        LocalDateTime agora = LocalDateTime.now(java.time.ZoneId.of(evento.getFusoHorario()));
        if (!evento.podeReceberInscricoes(agora))
            throw new RegraNegocioException("O evento não está aceitando inscrições neste momento.");

        int capacidade = evento.isControlaVagasEvento() ? evento.getCapacidadeMaxima() : Integer.MAX_VALUE;
        return inscricaoRepository.inscreverSeDisponivel(idEvento, idUsuario, capacidade);
    }
}
