package br.ueg.eventos.infrastructure.adapter.in.web;

import br.ueg.eventos.application.port.in.pessoa.VincularPessoaProgramacaoPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.PessoaProgramacao;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

public final class PessoaProgramacaoController {
    private final VincularPessoaProgramacaoPort pessoas;
    private final EventoAuthorization autorizacao;

    public PessoaProgramacaoController(VincularPessoaProgramacaoPort pessoas, EventoAuthorization autorizacao) {
        this.pessoas = pessoas;
        this.autorizacao = autorizacao;
    }

    public PessoaProgramacaoController(VincularPessoaProgramacaoPort pessoas) {
        this(pessoas, null);
    }

    public void registerRoutes(Javalin app) {
        app.post("/atividades/{id}/pessoas", this::vincular);
        app.put("/atividades/{id}/pessoas/{idPessoa}", this::atualizar);
        app.delete("/atividades/{id}/pessoas/{idPessoa}", this::remover);
        app.get("/atividades/{id}/pessoas", this::listar);
        app.get("/eventos/{id}/pessoas-programacao", this::listarPorEvento);
    }

    public static final class PessoaRequest {
        public String nome;
        public String organizacao;
        public String biografia;
        public String fotoUrl;
        public String email;
        public String papel;
    }

    private void vincular(Context ctx) {
        try {
            PessoaRequest request = ctx.bodyAsClass(PessoaRequest.class);
            PessoaProgramacao pessoa = new PessoaProgramacao(request.nome, request.organizacao,
                    request.biografia, request.fotoUrl, request.email);
            Integer idUsuario = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
            if (idUsuario == null) throw new AcessoNegadoException("Sessão autenticada obrigatória.");
            var criado = pessoas.executar(Long.valueOf(ctx.pathParam("id")), pessoa, request.papel, idUsuario);
            ctx.status(HttpStatus.CREATED).json(criado);
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException | NumberFormatException e) { ApiExceptionHandler.responder(e, ctx); } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void listar(Context ctx) {
        try {
            Long idAtividade = Long.valueOf(ctx.pathParam("id"));
            if (autorizacao != null) autorizacao.exigirLeituraDaAtividade(ctx, idAtividade);
            ctx.status(HttpStatus.OK).json(pessoas.listar(idAtividade));
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException | NumberFormatException e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void atualizar(Context ctx) {
        try {
            PessoaRequest request = ctx.bodyAsClass(PessoaRequest.class);
            PessoaProgramacao pessoa = new PessoaProgramacao(request.nome, request.organizacao,
                    request.biografia, request.fotoUrl, request.email);
            Integer idUsuario = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
            var atualizada = pessoas.atualizar(Long.valueOf(ctx.pathParam("id")),
                    Long.valueOf(ctx.pathParam("idPessoa")), pessoa, request.papel, idUsuario);
            ctx.status(HttpStatus.OK).json(atualizada);
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException | NumberFormatException e) {
            ApiExceptionHandler.responder(e, ctx);
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void remover(Context ctx) {
        try {
            Integer idUsuario = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
            pessoas.remover(Long.valueOf(ctx.pathParam("id")),
                    Long.valueOf(ctx.pathParam("idPessoa")), idUsuario);
            ctx.status(HttpStatus.NO_CONTENT);
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException | NumberFormatException e) {
            ApiExceptionHandler.responder(e, ctx);
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void listarPorEvento(Context ctx) {
        try {
            Long idEvento = Long.valueOf(ctx.pathParam("id"));
            if (autorizacao != null) autorizacao.exigirLeituraDaProgramacao(ctx, idEvento);
            ctx.status(HttpStatus.OK).json(pessoas.listarPorEvento(idEvento));
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException | NumberFormatException e) { ApiExceptionHandler.responder(e, ctx); }
    }
}
