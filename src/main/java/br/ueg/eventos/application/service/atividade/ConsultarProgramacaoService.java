package br.ueg.eventos.application.service.atividade;

import br.ueg.eventos.application.port.in.atividade.ConsultarProgramacaoPort;
import br.ueg.eventos.application.port.out.AtividadeRepositoryPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.domain.model.Atividade;
import br.ueg.eventos.domain.model.Evento;

import java.util.List;
import java.util.Locale;
import java.time.LocalTime;
import java.util.Set;
import java.util.stream.Collectors;

public final class ConsultarProgramacaoService implements ConsultarProgramacaoPort {
    private final EventoRepositoryPort eventos;
    private final AtividadeRepositoryPort atividades;

    public ConsultarProgramacaoService(EventoRepositoryPort eventos, AtividadeRepositoryPort atividades) {
        this.eventos = eventos;
        this.atividades = atividades;
    }

    @Override public List<Atividade> executar(Filtros filtros) {
        Filtros f = filtros == null ? new Filtros(null, null, null, null, null, null, null) : filtros;
        List<Evento> publicos = eventos.listarTodos().stream().filter(Evento::podeConsultarPublicamente).toList();
        Set<Long> idsPublicos = publicos.stream().map(Evento::getId).collect(Collectors.toSet());
        if (f.idEvento() != null && !idsPublicos.contains(f.idEvento())) return List.of();
        LocalTime horaMinima = f.horaInicio() == null || f.horaInicio().isBlank()
                ? null : LocalTime.parse(f.horaInicio());
        if (f.data() != null && !f.data().isBlank()) java.time.LocalDate.parse(f.data());
        List<Long> ids = f.idEvento() == null ? List.copyOf(idsPublicos) : List.of(f.idEvento());
        return atividades.listarPorEventos(ids).stream()
                .filter(a -> contem(a.getData() == null ? null : a.getData().toString(), f.data()))
                .filter(a -> horaMinima == null || !a.getHoraInicio().isBefore(horaMinima))
                .filter(a -> contem(a.getTrilha() == null ? null : a.getTrilha().getNome(), f.trilha()))
                .filter(a -> contem(a.getTipo(), f.tipo()))
                .filter(a -> contem(a.getCategoria(), f.categoria()))
                .filter(a -> contem(a.getLocal() == null ? null : a.getLocal().getNome(), f.local()))
                .sorted(java.util.Comparator.comparing(Atividade::getData).thenComparing(Atividade::getHoraInicio))
                .toList();
    }

    private boolean contem(String valor, String filtro) {
        return filtro == null || filtro.isBlank()
                || (valor != null && valor.toLowerCase(Locale.ROOT).contains(filtro.trim().toLowerCase(Locale.ROOT)));
    }

}
