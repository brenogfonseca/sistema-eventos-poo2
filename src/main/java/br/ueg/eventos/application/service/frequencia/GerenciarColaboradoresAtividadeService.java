package br.ueg.eventos.application.service.frequencia;

import br.ueg.eventos.application.port.in.frequencia.GerenciarColaboradoresAtividadePort;
import br.ueg.eventos.application.port.out.AtividadeRepositoryPort;
import br.ueg.eventos.application.port.out.EventoRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.application.port.out.VinculoColaboradorRepositoryPort;
import br.ueg.eventos.application.port.out.VinculoOrganizadorRepositoryPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.ConflitoNegocioException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;
import br.ueg.eventos.domain.model.Perfil;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Regras de autorização e vínculo de colaboradores de portaria. */
public final class GerenciarColaboradoresAtividadeService implements GerenciarColaboradoresAtividadePort {
    private final AtividadeRepositoryPort atividades;
    private final EventoRepositoryPort eventos;
    private final UsuarioRepositoryPort usuarios;
    private final VinculoOrganizadorRepositoryPort organizadores;
    private final VinculoColaboradorRepositoryPort colaboradores;

    public GerenciarColaboradoresAtividadeService(AtividadeRepositoryPort atividades,
            EventoRepositoryPort eventos, UsuarioRepositoryPort usuarios,
            VinculoOrganizadorRepositoryPort organizadores,
            VinculoColaboradorRepositoryPort colaboradores) {
        this.atividades = atividades;
        this.eventos = eventos;
        this.usuarios = usuarios;
        this.organizadores = organizadores;
        this.colaboradores = colaboradores;
    }

    @Override
    public Colaborador adicionar(Long idAtividade, String email, Integer idExecutor) {
        var atividade = atividadeGerenciavel(idAtividade, idExecutor);
        if (email == null || email.isBlank()) {
            throw new RegraNegocioException("Informe o e-mail da conta que será colaboradora.");
        }
        var usuario = usuarios.buscarPorEmail(email.trim())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Não há conta cadastrada com esse e-mail."));
        if (usuario.getPerfil() == Perfil.ADMINISTRADOR) {
            throw new RegraNegocioException("Administradores não precisam ser vinculados como colaboradores.");
        }
        if (colaboradores.estaVinculado(usuario.getId(), atividade.getId())) {
            throw new ConflitoNegocioException("Esta conta já está vinculada à atividade.");
        }
        colaboradores.vincular(usuario.getId(), atividade.getId());
        return new Colaborador(usuario.getId(), usuario.getNome(), usuario.getEmail());
    }

    @Override
    public List<Colaborador> listar(Long idAtividade, Integer idExecutor) {
        var atividade = atividadeGerenciavel(idAtividade, idExecutor);
        List<Colaborador> resultado = new ArrayList<>();
        for (Integer idUsuario : colaboradores.listarUsuariosPorAtividade(atividade.getId())) {
            usuarios.buscarPorId(idUsuario).ifPresent(usuario -> resultado.add(
                    new Colaborador(usuario.getId(), usuario.getNome(), usuario.getEmail())));
        }
        return List.copyOf(resultado);
    }

    @Override
    public void remover(Long idAtividade, Integer idUsuario, Integer idExecutor) {
        var atividade = atividadeGerenciavel(idAtividade, idExecutor);
        if (idUsuario == null || idUsuario <= 0) {
            throw new RegraNegocioException("Informe uma conta de colaborador válida.");
        }
        colaboradores.remover(idUsuario, atividade.getId());
    }

    @Override
    public List<AtividadeValidavel> listarAtividadesValidaveis(Integer idExecutor) {
        var executor = usuarioExecutor(idExecutor);
        boolean administrador = executor.getPerfil() == Perfil.ADMINISTRADOR;
        List<Long> atividadesVinculadas = colaboradores.listarAtividadesPorUsuario(idExecutor);
        Set<Long> eventosOrganizados = administrador ? Set.of() : organizadores.listarPorUsuario(idExecutor)
                .stream().map(vinculo -> vinculo.getEventoId().longValue()).collect(Collectors.toSet());
        var listaEventos = eventos.listarTodos().stream().filter(evento -> !evento.isDeletado()).toList();
        Map<Long, br.ueg.eventos.domain.model.Evento> eventosPorId = listaEventos.stream()
                .collect(Collectors.toMap(br.ueg.eventos.domain.model.Evento::getId, evento -> evento));
        List<Long> idsEventos = listaEventos.stream()
                .map(br.ueg.eventos.domain.model.Evento::getId).toList();
        var todasAtividades = atividades.listarPorEventos(idsEventos);
        List<AtividadeValidavel> resultado = new ArrayList<>();
        for (var atividade : todasAtividades) {
            var evento = eventosPorId.get(atividade.getEventoId());
            if (evento == null) continue;
            boolean organizador = administrador || eventosOrganizados.contains(evento.getId());
            if (!organizador && !atividadesVinculadas.contains(atividade.getId())) continue;
            resultado.add(new AtividadeValidavel(evento.getId(), evento.getTitulo(), atividade.getId(),
                    atividade.getNome(), atividade.getData().toString(), atividade.getHoraInicio().toString(),
                    atividade.getHoraFim().toString(), atividade.getTipoFrequencia() == null ? null
                    : atividade.getTipoFrequencia().name(), atividade.getMetodoIdentificacaoCheckin() == null
                    ? null : atividade.getMetodoIdentificacaoCheckin().name()));
        }
        return List.copyOf(resultado);
    }

    private br.ueg.eventos.domain.model.Atividade atividadeGerenciavel(Long idAtividade, Integer idExecutor) {
        if (idAtividade == null || idAtividade <= 0) {
            throw new RegraNegocioException("Informe uma atividade válida.");
        }
        var atividade = atividades.buscarPorId(idAtividade)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atividade não encontrada."));
        var executor = usuarioExecutor(idExecutor);
        if (executor.getPerfil() == Perfil.ADMINISTRADOR) return atividade;
        try {
            if (organizadores.buscarPorUsuarioEEvento(executor.getId(),
                    Math.toIntExact(atividade.getEventoId())).isPresent()) return atividade;
        } catch (ArithmeticException ignorado) { }
        throw new AcessoNegadoException("Somente um organizador autorizado pode gerenciar colaboradores.");
    }

    private br.ueg.eventos.domain.model.Usuario usuarioExecutor(Integer idExecutor) {
        if (idExecutor == null || idExecutor <= 0) {
            throw new AcessoNegadoException("Sessão autenticada obrigatória.");
        }
        return usuarios.buscarPorId(idExecutor)
                .orElseThrow(() -> new AcessoNegadoException("Usuário autenticado não encontrado."));
    }
}
