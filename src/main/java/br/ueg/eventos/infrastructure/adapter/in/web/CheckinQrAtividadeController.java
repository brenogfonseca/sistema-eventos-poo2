package br.ueg.eventos.infrastructure.adapter.in.web;

import br.ueg.eventos.application.port.in.frequencia.GerarQrAtividadePort;
import br.ueg.eventos.application.port.in.frequencia.RegistrarCheckinQrAtividadePort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.infrastructure.adapter.out.qrcode.ZxingQrCodeGenerator;
import com.google.zxing.WriterException;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.io.IOException;
import java.util.Base64;

public final class CheckinQrAtividadeController {
    private final GerarQrAtividadePort gerar;
    private final RegistrarCheckinQrAtividadePort registrar;
    private final EventoAuthorization autorizacao;
    private final ZxingQrCodeGenerator imagens;

    public CheckinQrAtividadeController(GerarQrAtividadePort gerar,
            RegistrarCheckinQrAtividadePort registrar,
            EventoAuthorization autorizacao, ZxingQrCodeGenerator imagens) {
        this.gerar=gerar; this.registrar=registrar;
        this.autorizacao=autorizacao; this.imagens=imagens;
    }

    public void registerRoutes(Javalin app) {
        app.get("/atividades/{idAtividade}/checkin-qr", this::gerar);
        app.post("/frequencias/checkin-atividade", this::validar);
    }

    public static final class CheckinRequest { public String token; public String acao; }

    private void gerar(Context ctx) {
        try {
            Long id=Long.valueOf(ctx.pathParam("idAtividade"));
            autorizacao.exigirGerenciadorDaAtividade(ctx,id);
            var resultado = gerar.executar(id, ctx.queryParam("webBase"));
            var png=imagens.gerarPng(resultado.url());
            ctx.json(java.util.Map.of("idAtividade",id,"token",resultado.token(),
                    "expiraEm",resultado.expiraEm().toString(),
                    "imagemBase64",Base64.getEncoder().encodeToString(png)));
        } catch (AcessoNegadoException e) { ctx.status(403).result(e.getMessage()); }
        catch (RegraNegocioException|NumberFormatException e) { ApiExceptionHandler.responder(e, ctx); }
        catch (WriterException|IOException e) { ctx.status(500).result("Não foi possível gerar o QR da atividade."); }
        catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void validar(Context ctx) {
        try {
            CheckinRequest r=ctx.bodyAsClass(CheckinRequest.class);
            if (r==null) throw new RegraNegocioException("Informe o token e a ação do QR.");
            Integer idUsuario = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
            if (idUsuario == null) throw new AcessoNegadoException("Entre na sua conta para confirmar a presença.");
            ctx.status(201).json(registrar.executar(r.token,idUsuario,r.acao));
        } catch (AcessoNegadoException e) { ctx.status(403).result(e.getMessage()); }
        catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); }
        catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }
}
