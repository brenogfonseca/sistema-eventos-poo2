package br.ueg.eventos.infrastructure.adapter.in.web;

import br.ueg.eventos.application.port.in.frequencia.ConsultarPresencasAtividadePort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

/** Adaptador HTTP para busca, consulta de auditoria e registro de presença. */
public final class CheckinParticipanteController {
    private final ConsultarPresencasAtividadePort presencas;

    public CheckinParticipanteController(ConsultarPresencasAtividadePort presencas) {
        this.presencas = presencas;
    }

    public void registerRoutes(Javalin app) {
        app.get("/atividades/{idAtividade}/participantes-checkin", this::buscarParticipantes);
        app.post("/frequencias/checkin-participante", this::registrarCheckin);
        app.get("/frequencias/atividade/{idAtividade}/participantes", this::listarParaOrganizador);
    }

    public static final class RegistrarRequest {
        public Long idInscricaoEvento;
        public Long idAtividade;
        public String acao;
    }

    private void listarParaOrganizador(Context ctx) {
        try {
            ctx.json(presencas.listar(Long.valueOf(ctx.pathParam("idAtividade")), usuarioAutenticado(ctx)));
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void buscarParticipantes(Context ctx) {
        try {
            ctx.json(presencas.buscar(Long.valueOf(ctx.pathParam("idAtividade")),
                    ctx.queryParam("q"), usuarioAutenticado(ctx)));
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void registrarCheckin(Context ctx) {
        try {
            RegistrarRequest request = ctx.bodyAsClass(RegistrarRequest.class);
            if (request == null || request.idAtividade == null || request.idInscricaoEvento == null) {
                throw new RegraNegocioException("Selecione uma atividade e um participante.");
            }
            var frequencia = presencas.registrar(request.idAtividade, request.idInscricaoEvento,
                    request.acao, usuarioAutenticado(ctx));
            ctx.status(HttpStatus.CREATED).json(frequencia);
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private Integer usuarioAutenticado(Context ctx) {
        Integer id = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
        if (id == null || id <= 0) {
            throw new br.ueg.eventos.domain.exception.AcessoNegadoException("Sessão autenticada obrigatória.");
        }
        return id;
    }
}
