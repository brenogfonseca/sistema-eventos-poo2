package br.ueg.eventos.infrastructure.adapter.in.web;

import br.ueg.eventos.application.port.in.evento.AlterarEventoPort;
import br.ueg.eventos.application.port.in.evento.AlterarEventoPort.ComandoAlterarEvento;
import br.ueg.eventos.application.port.in.evento.BuscarEventoPorIdPort;
import br.ueg.eventos.application.port.in.evento.BuscarVinculoOrganizadorPort;
import br.ueg.eventos.application.port.in.evento.CriarEventoPort;
import br.ueg.eventos.application.port.in.evento.CriarEventoPort.ComandoCriarEvento;
import br.ueg.eventos.application.port.in.evento.ExcluirEventoPort;
import br.ueg.eventos.application.port.in.evento.ExcluirEventoPort.ComandoExcluirEvento;
import br.ueg.eventos.application.port.in.evento.ListarEventosPort;
import br.ueg.eventos.application.port.in.evento.GerenciarOrganizadoresEventoPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.ConflitoNegocioException;
import br.ueg.eventos.domain.model.Evento;
import br.ueg.eventos.domain.model.Usuario;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Adaptador de entrada Web (REST) para o gerenciamento de Eventos.
 * Fornece endpoints para criar, listar, buscar por ID, atualizar e excluir eventos,
 * integrando a segurança baseada no usuário executor e vínculos de organizador.
 */
public class EventoController {

    private final CriarEventoPort criarEventoPort;
    private final ListarEventosPort listarEventosPort;
    private final AlterarEventoPort alterarEventoPort;
    private final ExcluirEventoPort excluirEventoPort;
    private final BuscarEventoPorIdPort buscarEventoPorIdPort;
    private final BuscarVinculoOrganizadorPort buscarVinculoOrganizadorPort;
    private final UsuarioRepositoryPort usuarioRepository;
    private final GerenciarOrganizadoresEventoPort gerenciarOrganizadores;

    public EventoController(CriarEventoPort criarEventoPort,
                            ListarEventosPort listarEventosPort,
                            AlterarEventoPort alterarEventoPort,
                            ExcluirEventoPort excluirEventoPort,
                            BuscarEventoPorIdPort buscarEventoPorIdPort,
                            BuscarVinculoOrganizadorPort buscarVinculoOrganizadorPort,
                            UsuarioRepositoryPort usuarioRepository,
                            GerenciarOrganizadoresEventoPort gerenciarOrganizadores) {
        this.criarEventoPort = criarEventoPort;
        this.listarEventosPort = listarEventosPort;
        this.alterarEventoPort = alterarEventoPort;
        this.excluirEventoPort = excluirEventoPort;
        this.buscarEventoPorIdPort = buscarEventoPorIdPort;
        this.buscarVinculoOrganizadorPort = buscarVinculoOrganizadorPort;
        this.usuarioRepository = usuarioRepository;
        this.gerenciarOrganizadores = gerenciarOrganizadores;
    }

    public void registerRoutes(Javalin app) {
        app.post("/eventos", this::criarEvento);
        app.get("/eventos", this::listarEventos);
        app.get("/eventos/{id}", this::buscarEventoPorId);
        app.put("/eventos/{id}", this::alterarEvento);
        app.delete("/eventos/{id}", this::excluirEvento);
        app.get("/eventos/{id}/organizadores", this::listarOrganizadoresDoEvento);
        app.post("/eventos/{id}/organizadores", this::adicionarOrganizador);
        app.delete("/eventos/{id}/organizadores/{idUsuario}", this::removerOrganizador);
    }

    // DTO de requisição para criação e alteração de eventos
    static class SalvarEventoRequest {
        public String titulo;
        public String descricao;
        public String inicio;
        public String fim;
        public int capacidade;
        public Integer usuarioExecutorId; // Legado: ignorado; a identidade vem do token bearer.
        public boolean certificado;
        public int frequenciaMinima = 75;
        public String criterioFrequenciaCertificado = "PERCENTUAL";
        public int frequenciaMinimaMinutos;
        public String modoCargaHorariaCertificado = "DINAMICA";
        public int cargaHorariaFixaMinutos;
        public boolean inscricoesAbertas;
        public String modalidade = "PRESENCIAL";
        public String status = "PUBLICADO";
        public String fusoHorario = "America/Sao_Paulo";
        public String prazoCancelamento;
        public String modoInscricao = "ESCOLHA_ATIVIDADES";
        public boolean controlaVagasEvento = true;
    }

    static class AdicionarOrganizadorRequest { public String email; }

    // DTO de resposta detalhada de Evento incluindo atributos do domínio
    public static class EventoDetalheResponse {
        public Long id;
        public String titulo;
        public String descricao;
        public String inicio;
        public String fim;
        public int capacidade;
        public boolean inscricoesAbertas;
        public boolean certificado;
        public int frequenciaMinima;
        public String criterioFrequenciaCertificado;
        public int frequenciaMinimaMinutos;
        public String modoCargaHorariaCertificado;
        public int cargaHorariaFixaMinutos;
        public String modalidade;
        public String status;
        public String fusoHorario;
        public String prazoCancelamento;
        public String modoInscricao;
        public boolean controlaVagasEvento;
        public List<Integer> organizadoresIds; // Lista de IDs de organizadores

        public EventoDetalheResponse(Evento evento, List<Integer> organizadoresIds) {
            this.id = evento.getId();
            this.titulo = evento.getTitulo();
            this.descricao = evento.getDescricao();
            this.inicio = evento.getPeriodo() != null && evento.getPeriodo().getInicio() != null ? evento.getPeriodo().getInicio().toString() : null;
            this.fim = evento.getPeriodo() != null && evento.getPeriodo().getFim() != null ? evento.getPeriodo().getFim().toString() : null;
            this.capacidade = evento.getCapacidadeMaxima();
            this.inscricoesAbertas = evento.isInscricoesAbertas();
            this.certificado = evento.isCertificado();
            this.frequenciaMinima = evento.getFrequenciaMinima();
            this.criterioFrequenciaCertificado = evento.getCriterioFrequenciaCertificado();
            this.frequenciaMinimaMinutos = evento.getFrequenciaMinimaMinutos();
            this.modoCargaHorariaCertificado = evento.getModoCargaHorariaCertificado();
            this.cargaHorariaFixaMinutos = evento.getCargaHorariaFixaMinutos();
            this.modalidade = evento.getModalidade();
            this.status = evento.getStatus();
            this.modoInscricao = evento.getModoInscricao().name();
            this.controlaVagasEvento = evento.isControlaVagasEvento();
            this.fusoHorario = evento.getFusoHorario();
            this.prazoCancelamento = evento.getPrazoCancelamento() == null ? null : evento.getPrazoCancelamento().toString();
            this.organizadoresIds = organizadoresIds != null ? organizadoresIds : new ArrayList<>();
        }
    }

    public static class ErroResponse {
        public int status;
        public String erro;
        public String mensagem;

        public ErroResponse(int status, String erro, String mensagem) {
            this.status = status;
            this.erro = erro;
            this.mensagem = mensagem;
        }
    }

    private void listarEventos(Context ctx) {
        try {
            List<Evento> eventos = listarEventosPort.executar();
            List<EventoDetalheResponse> resposta = new ArrayList<>();
            List<Integer> idsEventos = eventos.stream().filter(ev -> ev.getId() != null)
                    .map(ev -> Math.toIntExact(ev.getId())).toList();
            java.util.Map<Integer, List<Integer>> porEvento = new java.util.HashMap<>();
            if (buscarVinculoOrganizadorPort != null) {
                buscarVinculoOrganizadorPort.listarPorEventos(idsEventos).forEach(v ->
                        porEvento.computeIfAbsent(v.getEventoId(), ignorado -> new ArrayList<>()).add(v.getUsuarioId()));
            }
            Integer usuarioAutenticado = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
            Usuario usuario = usuarioAutenticado == null ? null
                    : usuarioRepository.buscarPorId(usuarioAutenticado).orElse(null);
            boolean administrador = usuario != null
                    && usuario.getPerfil() == br.ueg.eventos.domain.model.Perfil.ADMINISTRADOR;
            for (Evento ev : eventos) {
                List<Integer> organizadores = ev.getId() == null ? List.of()
                        : porEvento.getOrDefault(Math.toIntExact(ev.getId()), List.of());
                boolean podeVerRascunho = administrador
                        || (usuarioAutenticado != null && organizadores.contains(usuarioAutenticado));
                if (!ev.podeConsultarPublicamente() && !podeVerRascunho) continue;
                resposta.add(new EventoDetalheResponse(ev, organizadores));
            }

            ctx.status(HttpStatus.OK).json(resposta);
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void buscarEventoPorId(Context ctx) {
        try {
            Long id = Long.parseLong(ctx.pathParam("id"));
            Evento evento = buscarEventoPorIdPort.executar(id)
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Evento não encontrado com o ID: " + id));

            List<Integer> organizadores = new ArrayList<>();
            if (buscarVinculoOrganizadorPort != null) {
                buscarVinculoOrganizadorPort.listarPorEvento(id.intValue())
                        .forEach(v -> organizadores.add(v.getUsuarioId()));
            }

            Integer usuarioAutenticado = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
            boolean podeVerRascunho = false;
            if (usuarioAutenticado != null) {
                Usuario usuario = usuarioRepository.buscarPorId(usuarioAutenticado).orElse(null);
                podeVerRascunho = (usuario != null && usuario.getPerfil().name().equals("ADMINISTRADOR"))
                        || organizadores.contains(usuarioAutenticado);
            }
            if (!evento.podeConsultarPublicamente() && !podeVerRascunho) {
                ctx.status(HttpStatus.NOT_FOUND).result("Evento não encontrado.");
                return;
            }

            ctx.status(HttpStatus.OK).json(new EventoDetalheResponse(evento, organizadores));
        } catch (RegraNegocioException e) {
            ctx.status(HttpStatus.NOT_FOUND).result(e.getMessage());
        } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("O id do evento deve ser numérico.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void criarEvento(Context ctx) {
        try {
            SalvarEventoRequest request = ctx.bodyAsClass(SalvarEventoRequest.class);

            // Identifica o usuário criador via header ou corpo (opcional para criação, mas recomendado)
            Integer idCriador = extrairIdUsuario(ctx, false);

            ComandoCriarEvento comando = new ComandoCriarEvento(
                    request.titulo,
                    request.descricao,
                    LocalDateTime.parse(request.inicio),
                    LocalDateTime.parse(request.fim),
                    request.capacidade,
                    idCriador,
                    request.certificado,
                    request.frequenciaMinima,
                    request.inscricoesAbertas,
                    request.modalidade,
                    request.status,
                    request.fusoHorario,
                    request.prazoCancelamento == null || request.prazoCancelamento.isBlank()
                            ? null : LocalDateTime.parse(request.prazoCancelamento),
                    request.criterioFrequenciaCertificado, request.frequenciaMinimaMinutos,
                    request.modoCargaHorariaCertificado, request.cargaHorariaFixaMinutos,
                    request.modoInscricao, request.controlaVagasEvento);

            Evento eventoCriado = criarEventoPort.executar(comando);

            List<Integer> organizadores = new ArrayList<>();
            if (idCriador != null) {
                organizadores.add(idCriador);
            }

            ctx.status(HttpStatus.CREATED).json(new EventoDetalheResponse(eventoCriado, organizadores));

        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void alterarEvento(Context ctx) {
        try {
            Long idEvento = Long.parseLong(ctx.pathParam("id"));
            SalvarEventoRequest request = ctx.bodyAsClass(SalvarEventoRequest.class);

            // Extrai o ID do executor (obrigatório para alteração)
            Integer idExecutor = extrairIdUsuario(ctx, true);

            // Carrega o usuário executor para verificação de permissões no domínio/serviço
            Usuario usuarioExecutor = carregarUsuario(idExecutor);

            ComandoAlterarEvento comando = new ComandoAlterarEvento(
                    idEvento,
                    request.titulo,
                    request.descricao,
                    LocalDateTime.parse(request.inicio),
                    LocalDateTime.parse(request.fim),
                    request.capacidade,
                    usuarioExecutor,
                    request.certificado,
                    request.frequenciaMinima,
                    request.inscricoesAbertas,
                    request.modalidade,
                    request.status,
                    request.fusoHorario,
                    request.prazoCancelamento == null || request.prazoCancelamento.isBlank()
                            ? null : LocalDateTime.parse(request.prazoCancelamento),
                    request.criterioFrequenciaCertificado, request.frequenciaMinimaMinutos,
                    request.modoCargaHorariaCertificado, request.cargaHorariaFixaMinutos,
                    request.modoInscricao, request.controlaVagasEvento
            );

            Evento eventoAtualizado = alterarEventoPort.executar(comando);

            List<Integer> organizadores = new ArrayList<>();
            if (buscarVinculoOrganizadorPort != null) {
                buscarVinculoOrganizadorPort.listarPorEvento(idEvento.intValue())
                        .forEach(v -> organizadores.add(v.getUsuarioId()));
            }

            ctx.status(HttpStatus.OK).json(new EventoDetalheResponse(eventoAtualizado, organizadores));

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("O id do evento deve ser um número válido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void excluirEvento(Context ctx) {
        try {
            Long idEvento = Long.parseLong(ctx.pathParam("id"));

            Integer idExecutor = extrairIdUsuario(ctx, true);
            Usuario usuarioExecutor = carregarUsuario(idExecutor);

            ComandoExcluirEvento comando = new ComandoExcluirEvento(idEvento, usuarioExecutor);
            excluirEventoPort.executar(comando);

            ctx.status(HttpStatus.NO_CONTENT);

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("O id do evento deve ser um número válido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void listarOrganizadoresDoEvento(Context ctx) {
        try {
            Long idEvento = Long.parseLong(ctx.pathParam("id"));
            Integer idUsuario = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
            ctx.status(HttpStatus.OK).json(gerenciarOrganizadores.listar(idEvento, idUsuario));
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) {
            ctx.status(HttpStatus.NOT_FOUND).result(e.getMessage());
        } catch (NumberFormatException | ArithmeticException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("O id do evento deve ser válido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void adicionarOrganizador(Context ctx) {
        try {
            Long idEvento = Long.parseLong(ctx.pathParam("id"));
            Integer idExecutor = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
            AdicionarOrganizadorRequest request = ctx.bodyAsClass(AdicionarOrganizadorRequest.class);
            ctx.status(HttpStatus.CREATED).json(
                    gerenciarOrganizadores.adicionar(idEvento, request.email, idExecutor));
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (ConflitoNegocioException e) {
            ctx.status(HttpStatus.CONFLICT).result(e.getMessage());
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("O id do evento deve ser válido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void removerOrganizador(Context ctx) {
        try {
            Long idEvento = Long.parseLong(ctx.pathParam("id"));
            Integer idOrganizador = Integer.parseInt(ctx.pathParam("idUsuario"));
            Integer idExecutor = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
            gerenciarOrganizadores.remover(idEvento, idOrganizador, idExecutor);
            ctx.status(HttpStatus.NO_CONTENT);
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("O id informado é inválido.");
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    // A identidade vem exclusivamente da sessão bearer validada no filtro global.
    private Integer extrairIdUsuario(Context ctx, boolean obrigatorio) {
        Integer autenticado = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
        if (autenticado != null && autenticado > 0) return autenticado;
        if (obrigatorio) throw new RegraNegocioException("É necessário autenticar o usuário executor.");
        return null;
    }

    private Usuario carregarUsuario(Integer usuarioId) {
        if (usuarioRepository == null) {
            throw new RegraNegocioException("Repositório de usuários não configurado.");
        }
        return usuarioRepository.buscarPorId(usuarioId)
                .orElseThrow(() -> new RegraNegocioException("Usuário executor não encontrado com o ID: " + usuarioId));
    }
}
