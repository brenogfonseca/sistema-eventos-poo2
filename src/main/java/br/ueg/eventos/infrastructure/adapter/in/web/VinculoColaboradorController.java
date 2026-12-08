package br.ueg.eventos.infrastructure.adapter.in.web;

import br.ueg.eventos.application.port.in.frequencia.GerenciarColaboradoresAtividadePort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

/** Adaptador HTTP dos casos de uso de colaboradores de portaria. */
public final class VinculoColaboradorController {
    private final GerenciarColaboradoresAtividadePort gerenciar;

    public VinculoColaboradorController(GerenciarColaboradoresAtividadePort gerenciar) {
        this.gerenciar = gerenciar;
    }

    public void registerRoutes(Javalin app) {
        app.post("/atividades/{idAtividade}/colaboradores", this::vincular);
        app.get("/atividades/{idAtividade}/colaboradores", this::listar);
        app.delete("/atividades/{idAtividade}/colaboradores/{idUsuario}", this::remover);
        app.get("/frequencias/atividades-validaveis", this::listarAtividadesValidaveis);
    }

    public static final class VincularRequest { public String email; }

    private void vincular(Context ctx) {
        try {
            VincularRequest body = ctx.bodyAsClass(VincularRequest.class);
            if (body == null) throw new RegraNegocioException("Informe o e-mail da conta colaboradora.");
            var resultado = gerenciar.adicionar(Long.valueOf(ctx.pathParam("idAtividade")), body.email,
                    usuarioAutenticado(ctx));
            ctx.status(HttpStatus.CREATED).json(resultado);
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void listar(Context ctx) {
        try {
            ctx.json(gerenciar.listar(Long.valueOf(ctx.pathParam("idAtividade")), usuarioAutenticado(ctx)));
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void remover(Context ctx) {
        try {
            gerenciar.remover(Long.valueOf(ctx.pathParam("idAtividade")),
                    Integer.valueOf(ctx.pathParam("idUsuario")), usuarioAutenticado(ctx));
            ctx.status(HttpStatus.NO_CONTENT);
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void listarAtividadesValidaveis(Context ctx) {
        try {
            ctx.json(gerenciar.listarAtividadesValidaveis(usuarioAutenticado(ctx)));
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private Integer usuarioAutenticado(Context ctx) {
        Integer id = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
        if (id == null || id <= 0) throw new AcessoNegadoException("Sessão autenticada obrigatória.");
        return id;
    }
}
