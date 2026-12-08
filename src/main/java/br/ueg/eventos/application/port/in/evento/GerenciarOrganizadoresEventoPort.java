package br.ueg.eventos.application.port.in.evento;

import java.util.List;

/** Casos de uso para administrar co-organizadores de um evento. */
public interface GerenciarOrganizadoresEventoPort {
    record Organizador(Integer idUsuario, String nome, String email, boolean criadorPrincipal) { }

    List<Organizador> listar(Long idEvento, Integer idExecutor);
    Organizador adicionar(Long idEvento, String email, Integer idExecutor);
    void remover(Long idEvento, Integer idOrganizador, Integer idExecutor);
}
