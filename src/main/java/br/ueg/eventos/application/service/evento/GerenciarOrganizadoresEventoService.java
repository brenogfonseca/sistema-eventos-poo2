package br.ueg.eventos.application.service.evento;

import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;

import br.ueg.eventos.application.port.in.evento.GerenciarOrganizadoresEventoPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.application.port.out.VinculoOrganizadorRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.ConflitoNegocioException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Perfil;
import br.ueg.eventos.domain.model.Usuario;
import br.ueg.eventos.domain.model.VinculoOrganizador;

import java.util.List;

public final class GerenciarOrganizadoresEventoService implements GerenciarOrganizadoresEventoPort {
    private final EventoRepositoryPort eventos;
    private final UsuarioRepositoryPort usuarios;
    private final VinculoOrganizadorRepositoryPort vinculos;

    public GerenciarOrganizadoresEventoService(EventoRepositoryPort eventos, UsuarioRepositoryPort usuarios,
                                               VinculoOrganizadorRepositoryPort vinculos) {
        this.eventos = eventos;
        this.usuarios = usuarios;
        this.vinculos = vinculos;
    }

    @Override public List<Organizador> listar(Long idEvento, Integer idExecutor) {
        exigirEvento(idEvento);
        exigirEquipe(idEvento, idExecutor, false);
        return vinculos.listarPorEvento(Math.toIntExact(idEvento)).stream()
                .map(v -> usuarios.buscarPorId(v.getUsuarioId())
                        .map(u -> new Organizador(u.getId(), u.getNome(), u.getEmail(), v.isCriadorPrincipal()))
                        .orElse(null))
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    @Override public Organizador adicionar(Long idEvento, String email, Integer idExecutor) {
        exigirEvento(idEvento);
        exigirEquipe(idEvento, idExecutor, true);
        if (email == null || email.isBlank()) throw new RegraNegocioException("Informe o e-mail do co-organizador.");
        Usuario alvo = usuarios.buscarPorEmail(email.trim())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Não existe usuário cadastrado com esse e-mail."));
        int eventoId = Math.toIntExact(idEvento);
        if (vinculos.buscarPorUsuarioEEvento(alvo.getId(), eventoId).isPresent())
            throw new ConflitoNegocioException("Esse usuário já está vinculado como organizador do evento.");
        VinculoOrganizador salvo = vinculos.salvar(new VinculoOrganizador(alvo.getId(), eventoId, false));
        return new Organizador(alvo.getId(), alvo.getNome(), alvo.getEmail(), salvo.isCriadorPrincipal());
    }

    @Override public void remover(Long idEvento, Integer idOrganizador, Integer idExecutor) {
        exigirEvento(idEvento);
        exigirEquipe(idEvento, idExecutor, true);
        int eventoId = Math.toIntExact(idEvento);
        VinculoOrganizador alvo = vinculos.buscarPorUsuarioEEvento(idOrganizador, eventoId)
                .orElseThrow(() -> new RegraNegocioException("O organizador não está vinculado a este evento."));
        if (alvo.isCriadorPrincipal())
            throw new RegraNegocioException("O criador principal não pode ser removido da equipe do evento.");
        vinculos.remover(idOrganizador, eventoId);
    }

    private void exigirEvento(Long idEvento) {
        if (idEvento == null || idEvento <= 0 || eventos.buscarPorId(idEvento).isEmpty())
            throw new RecursoNaoEncontradoException("Evento não encontrado.");
    }

    private void exigirEquipe(Long idEvento, Integer idExecutor, boolean somenteCriador) {
        if (idExecutor == null || idExecutor <= 0) throw new AcessoNegadoException("Sessão autenticada obrigatória.");
        Usuario executor = usuarios.buscarPorId(idExecutor)
                .orElseThrow(() -> new AcessoNegadoException("Usuário autenticado não encontrado."));
        if (executor.getPerfil() == Perfil.ADMINISTRADOR) return;
        VinculoOrganizador vinculo = vinculos.buscarPorUsuarioEEvento(idExecutor, Math.toIntExact(idEvento))
                .orElseThrow(() -> new AcessoNegadoException("Somente a equipe organizadora pode acessar este recurso."));
        if (somenteCriador && !vinculo.isCriadorPrincipal())
            throw new AcessoNegadoException("Somente o criador principal ou um administrador pode alterar os organizadores.");
    }
}
