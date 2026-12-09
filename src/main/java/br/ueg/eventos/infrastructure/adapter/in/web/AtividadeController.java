package br.ueg.eventos.infrastructure.adapter.in.web;

import br.ueg.eventos.application.port.in.atividade.*;
import br.ueg.eventos.application.port.in.atividade.ConsultarProgramacaoPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.exception.ConflitoNegocioException;
import br.ueg.eventos.domain.model.Atividade;
import br.ueg.eventos.domain.model.Local;
import br.ueg.eventos.domain.model.TipoFrequenciaEnum;
import br.ueg.eventos.domain.model.MetodoIdentificacaoCheckinEnum;
import br.ueg.eventos.domain.model.Trilha;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AtividadeController {
    private static final Logger LOGGER = LoggerFactory.getLogger(AtividadeController.class);

    private final CadastrarAtividadePort cadastrarAtividadePort;
    private final AtualizarAtividadePort atualizarAtividadePort;
    private final ExcluirAtividadePort excluirAtividadePort;
    private final BuscarAtividadePorIdPort buscarAtividadePorIdPort;
    private final ListarAtividadesPorEventoPort listarAtividadesPorEventoPort;
    private final EventoAuthorization autorizacao;
    private final ConsultarConflitosLocalAtividadePort consultarConflitosPort;
    private final ConsultarProgramacaoPort consultarProgramacaoPort;

    public AtividadeController(
            CadastrarAtividadePort cadastrarAtividadePort,
            AtualizarAtividadePort atualizarAtividadePort,
            ExcluirAtividadePort excluirAtividadePort,
            BuscarAtividadePorIdPort buscarAtividadePorIdPort,
            ListarAtividadesPorEventoPort listarAtividadesPorEventoPort,
            EventoAuthorization autorizacao,
            ConsultarConflitosLocalAtividadePort consultarConflitosPort,
            ConsultarProgramacaoPort consultarProgramacaoPort) {

        this.cadastrarAtividadePort = cadastrarAtividadePort;
        this.atualizarAtividadePort = atualizarAtividadePort;
        this.excluirAtividadePort = excluirAtividadePort;
        this.buscarAtividadePorIdPort = buscarAtividadePorIdPort;
        this.listarAtividadesPorEventoPort = listarAtividadesPorEventoPort;
        this.autorizacao = autorizacao;
        this.consultarConflitosPort = consultarConflitosPort;
        this.consultarProgramacaoPort = consultarProgramacaoPort;
    }

    public void registerRoutes(Javalin app) {
        app.post("/atividades", this::cadastrar);
        app.put("/atividades/{id}", this::atualizar);
        app.delete("/atividades/{id}", this::excluir);
        app.get("/atividades/{id}", this::buscarPorId);
        app.get("/atividades/evento/{idEvento}",
                this::listarPorEvento);
        app.get("/programacao", this::consultarProgramacaoPublica);
    }

    static class AtividadeRequest {
        public String nome;
        public String descricao;
        public Long eventoId;
        public Local local;
        public String horaInicio;
        public String horaFim;
        public String data;
        public boolean controlaVagas;
        public int capacidadeTotal;
        public int vagas;
        public String tipo;
        public String categoria;
        public TipoFrequenciaEnum tipoFrequencia;
        public MetodoIdentificacaoCheckinEnum metodoIdentificacaoCheckin;
        public Trilha trilha;
    }

    private Atividade converter(AtividadeRequest request, Long id) {
        int capacidadeTotal = request.capacidadeTotal > 0 ? request.capacidadeTotal : request.vagas;
        int vagas = request.controlaVagas ? Math.min(request.vagas, capacidadeTotal) : request.vagas;
        Atividade atividade = new Atividade(
                id,
                request.nome,
                request.eventoId,
                request.local,
                LocalTime.parse(request.horaInicio),
                LocalTime.parse(request.horaFim),
                LocalDate.parse(request.data),
                request.controlaVagas,
                capacidadeTotal,
                vagas,
                request.tipo,
                request.tipoFrequencia,
                request.trilha,
                request.metodoIdentificacaoCheckin == null
                        ? MetodoIdentificacaoCheckinEnum.QR
                        : request.metodoIdentificacaoCheckin
        );
        atividade.alterarDescricao(request.descricao);
        atividade.alterarCategoria(request.categoria);
        return atividade;
    }

    private void cadastrar(Context ctx) {
        try {
            AtividadeRequest request =
                    ctx.bodyAsClass(AtividadeRequest.class);

            Atividade atividade = converter(request, null);

            Atividade cadastrada =
                    cadastrarAtividadePort.executar(atividade, extrairUsuarioId(ctx));

            ctx.status(HttpStatus.CREATED).json(respostaAtividade(cadastrada));

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (ConflitoNegocioException e) {
            ctx.status(HttpStatus.CONFLICT).result(e.getMessage());
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (java.time.format.DateTimeParseException e) {
            ctx.status(HttpStatus.BAD_REQUEST)
                    .result("Data ou horário inválido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void atualizar(Context ctx) {
        try {
            Long id = Long.parseLong(ctx.pathParam("id"));

            AtividadeRequest request =
                    ctx.bodyAsClass(AtividadeRequest.class);

            Atividade atividade = converter(request, id);

            Atividade atualizada =
                    atualizarAtividadePort.executar(id, atividade, extrairUsuarioId(ctx));

            ctx.status(HttpStatus.OK).json(respostaAtividade(atualizada));

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (ConflitoNegocioException e) {
            ctx.status(HttpStatus.CONFLICT).result(e.getMessage());
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST)
                    .result("O id da atividade deve ser válido.");
        } catch (java.time.format.DateTimeParseException e) {
            ctx.status(HttpStatus.BAD_REQUEST)
                    .result("Data ou horário inválido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private Map<String, Object> respostaAtividade(Atividade atividade) {
        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("id", atividade.getId());
        resposta.put("nome", atividade.getNome());
        resposta.put("descricao", atividade.getDescricao());
        resposta.put("eventoId", atividade.getEventoId());
        resposta.put("local", atividade.getLocal());
        resposta.put("horaInicio", atividade.getHoraInicio() == null ? null : atividade.getHoraInicio().toString());
        resposta.put("horaFim", atividade.getHoraFim() == null ? null : atividade.getHoraFim().toString());
        resposta.put("data", atividade.getData() == null ? null : atividade.getData().toString());
        resposta.put("controlaVagas", atividade.isControlaVagas());
        resposta.put("vagas", atividade.getVagas());
        resposta.put("tipo", atividade.getTipo());
        resposta.put("categoria", atividade.getCategoria());
        resposta.put("capacidadeTotal", atividade.getCapacidadeTotal());
        resposta.put("tipoFrequencia", atividade.getTipoFrequencia());
        resposta.put("metodoIdentificacaoCheckin", atividade.getMetodoIdentificacaoCheckin());
        resposta.put("trilha", atividade.getTrilha());
        resposta.put("avisos", consultarConflitosPort.executar(atividade));
        return resposta;
    }

    private Integer extrairUsuarioId(Context ctx) {
        Integer id = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
        if (id == null || id <= 0) throw new AcessoNegadoException("Sessão autenticada obrigatória.");
        return id;
    }

    private void excluir(Context ctx) {
        try {
            Long id = Long.parseLong(ctx.pathParam("id"));

            autorizacao.exigirGerenciadorDaAtividade(ctx, id);

            excluirAtividadePort.executar(id);

            ctx.status(HttpStatus.NO_CONTENT);

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST)
                    .result("O id da atividade deve ser válido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void buscarPorId(Context ctx) {
        try {
            Long id = Long.parseLong(ctx.pathParam("id"));

            Atividade atividade =
                    buscarAtividadePorIdPort.executar(id);
            autorizacao.exigirLeituraDaProgramacao(ctx, atividade.getEventoId());

            ctx.status(HttpStatus.OK).json(respostaAtividade(atividade));

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST)
                    .result("O id da atividade deve ser válido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void listarPorEvento(Context ctx) {
        try {
            Long idEvento =
                    Long.parseLong(ctx.pathParam("idEvento"));

            autorizacao.exigirLeituraDaProgramacao(ctx, idEvento);

            ctx.status(HttpStatus.OK)
                    .json(filtrar(listarAtividadesPorEventoPort.executar(idEvento), ctx).stream()
                            .map(this::respostaAtividade)
                            .toList());

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST)
                    .result("O id do evento deve ser válido.");
        } catch (java.time.format.DateTimeParseException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("Data ou horário de filtro inválido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void consultarProgramacaoPublica(Context ctx) {
        try {
            if (consultarProgramacaoPort == null) {
                ctx.status(HttpStatus.SERVICE_UNAVAILABLE).result("Consulta geral da programação não está configurada.");
                return;
            }
            String evento = ctx.queryParam("eventoId");
            Long idEvento = evento == null || evento.isBlank() ? null : Long.valueOf(evento);
            var filtros = new ConsultarProgramacaoPort.Filtros(idEvento,
                    ctx.queryParam("data"), ctx.queryParam("horaInicio"), ctx.queryParam("trilha"),
                    ctx.queryParam("tipo"), ctx.queryParam("categoria"), ctx.queryParam("local"));
            ctx.status(HttpStatus.OK).json(consultarProgramacaoPort.executar(filtros).stream()
                    .map(this::respostaAtividade)
                    .toList());
        } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("O filtro eventoId deve ser numérico.");
        } catch (java.time.format.DateTimeParseException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("Data ou horário de filtro inválido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private List<Atividade> filtrar(List<Atividade> atividades, Context ctx) {
        String data = ctx.queryParam("data");
        if (data != null && !data.isBlank()) java.time.LocalDate.parse(data);
        String hora = ctx.queryParam("horaInicio");
        LocalTime horaMinima = hora == null || hora.isBlank() ? null : LocalTime.parse(hora);
        String trilha = ctx.queryParam("trilha");
        String tipo = ctx.queryParam("tipo");
        String categoria = ctx.queryParam("categoria");
        String local = ctx.queryParam("local");
        return atividades.stream()
                .filter(a -> data == null || data.isBlank() || a.getData().toString().equals(data))
                .filter(a -> horaMinima == null || !a.getHoraInicio().isBefore(horaMinima))
                .filter(a -> corresponde(a.getTrilha() == null ? null : a.getTrilha().getNome(), trilha))
                .filter(a -> corresponde(a.getTipo(), tipo))
                .filter(a -> corresponde(a.getCategoria(), categoria))
                .filter(a -> corresponde(a.getLocal() == null ? null : a.getLocal().getNome(), local))
                .toList();
    }

    private boolean corresponde(String valor, String filtro) {
        return filtro == null || filtro.isBlank() || valor != null
                && valor.toLowerCase(java.util.Locale.ROOT).contains(filtro.trim().toLowerCase(java.util.Locale.ROOT));
    }
}
