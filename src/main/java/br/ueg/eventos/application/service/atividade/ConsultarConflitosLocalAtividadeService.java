package br.ueg.eventos.application.service.atividade;

import br.ueg.eventos.application.port.in.atividade.ConsultarConflitosLocalAtividadePort;
import br.ueg.eventos.application.port.out.AtividadeRepositoryPort;
import br.ueg.eventos.domain.model.Atividade;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

/** Finds room/time overlaps and reports them without rejecting the activity. */
public final class ConsultarConflitosLocalAtividadeService implements ConsultarConflitosLocalAtividadePort {
    private static final DateTimeFormatter HORARIO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final AtividadeRepositoryPort atividades;

    public ConsultarConflitosLocalAtividadeService(AtividadeRepositoryPort atividades) {
        this.atividades = atividades;
    }

    @Override
    public List<String> executar(Atividade nova) {
        if (nova == null || nova.getLocal() == null || nova.getLocal().getId() == null) return List.of();
        return atividades.listarPorLocal(nova.getLocal().getId()).stream()
                .filter(existente -> !Objects.equals(existente.getId(), nova.getId()))
                .filter(existente -> nova.getPeriodo().conflitaCom(existente.getPeriodo()))
                .map(existente -> "Já existe a atividade ‘" + existente.getNome() + "’ neste local, de "
                        + existente.getPeriodo().getInicio().format(HORARIO) + " a "
                        + existente.getPeriodo().getFim().format(HORARIO)
                        + ". O cadastro foi permitido; confirme se a sala comporta as duas atividades.")
                .toList();
    }
}
