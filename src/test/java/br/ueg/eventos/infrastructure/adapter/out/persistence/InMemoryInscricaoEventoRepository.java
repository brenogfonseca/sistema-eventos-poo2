package br.ueg.eventos.infrastructure.adapter.out.persistence;

import br.ueg.eventos.application.port.out.InscricaoEventoRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.InscricaoEvento;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Adaptador em memória de teste para inscrições no evento. */
public final class InMemoryInscricaoEventoRepository implements InscricaoEventoRepositoryPort {
    private final Map<Long, InscricaoEvento> inscricoes = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong(1);

    @Override
    public InscricaoEvento salvar(InscricaoEvento inscricao) {
        if (inscricao.getId() == null) {
            InscricaoEvento salva = new InscricaoEvento(ids.getAndIncrement(), inscricao.getIdEvento(),
                    inscricao.getIdUsuario(), inscricao.isCancelada());
            inscricoes.put(salva.getId(), salva);
            return salva;
        }
        inscricoes.put(inscricao.getId(), inscricao);
        ids.updateAndGet(atual -> Math.max(atual, inscricao.getId() + 1));
        return inscricao;
    }

    @Override
    public Optional<InscricaoEvento> buscarPorId(Long id) {
        return Optional.ofNullable(id == null ? null : inscricoes.get(id));
    }

    @Override
    public Optional<InscricaoEvento> buscarPorEventoEUsuario(Long idEvento, Long idUsuario) {
        return inscricoes.values().stream().filter(i -> idEvento != null && idUsuario != null
                && idEvento.equals(i.getIdEvento()) && idUsuario.equals(i.getIdUsuario())).findFirst();
    }

    @Override
    public List<InscricaoEvento> listarPorEvento(Long idEvento) {
        return inscricoes.values().stream().filter(i -> idEvento != null
                && idEvento.equals(i.getIdEvento())).toList();
    }

    @Override
    public List<InscricaoEvento> listarPorUsuario(Long idUsuario) {
        return inscricoes.values().stream().filter(i -> idUsuario != null
                && idUsuario.equals(i.getIdUsuario())).toList();
    }

    @Override
    public synchronized InscricaoEvento inscreverSeDisponivel(Long idEvento, Long idUsuario, int capacidade) {
        return inscreverSeDisponivel(idEvento, idUsuario, capacidade, true);
    }

    @Override
    public synchronized InscricaoEvento inscreverSeDisponivel(Long idEvento, Long idUsuario,
                                                               int capacidade, boolean controlaVagas) {
        Optional<InscricaoEvento> existente = buscarPorEventoEUsuario(idEvento, idUsuario);
        if (existente.isPresent() && existente.get().estaAtiva()) return existente.get();
        long ativos = listarPorEvento(idEvento).stream().filter(InscricaoEvento::estaAtiva).count();
        if (controlaVagas && ativos >= capacidade)
            throw new RegraNegocioException("Não há vagas disponíveis neste evento.");
        if (existente.isPresent()) {
            InscricaoEvento reativada = existente.get();
            reativada.reativar();
            return salvar(reativada);
        }
        return salvar(new InscricaoEvento(idEvento, idUsuario));
    }

    public List<InscricaoEvento> listarTodas() {
        return new ArrayList<>(inscricoes.values());
    }
}
