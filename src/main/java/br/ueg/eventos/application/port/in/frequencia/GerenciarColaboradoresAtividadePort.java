package br.ueg.eventos.application.port.in.frequencia;

import java.util.List;

/** Casos de uso de gestão dos colaboradores e das atividades que podem validar. */
public interface GerenciarColaboradoresAtividadePort {
    Colaborador adicionar(Long idAtividade, String email, Integer idExecutor);
    List<Colaborador> listar(Long idAtividade, Integer idExecutor);
    void remover(Long idAtividade, Integer idUsuario, Integer idExecutor);
    List<AtividadeValidavel> listarAtividadesValidaveis(Integer idExecutor);

    record Colaborador(Integer idUsuario, String nome, String email) { }

    record AtividadeValidavel(Long idEvento, String tituloEvento, Long idAtividade,
                              String nomeAtividade, String data, String horaInicio, String horaFim,
                              String tipoFrequencia, String metodoIdentificacaoCheckin) { }
}
