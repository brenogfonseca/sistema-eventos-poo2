package br.ueg.eventos.application.port.in.atividade;

import br.ueg.eventos.domain.model.Atividade;
import java.util.List;

public interface ConsultarProgramacaoPort {
    record Filtros(Long idEvento, String data, String horaInicio, String trilha,
                   String tipo, String categoria, String local) { }
    List<Atividade> executar(Filtros filtros);
}
