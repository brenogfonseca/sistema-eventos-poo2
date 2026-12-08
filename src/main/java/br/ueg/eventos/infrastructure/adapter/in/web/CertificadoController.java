package br.ueg.eventos.infrastructure.adapter.in.web;

import br.ueg.eventos.application.port.in.inscricao.EmitirCertificadoPort;
import br.ueg.eventos.application.port.in.pessoa.EmitirCertificadoProgramacaoPort;
import br.ueg.eventos.application.port.in.certificado.VerificarCertificadoPort;
import br.ueg.eventos.application.port.in.certificado.EnviarCertificadoEmailPort;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

public final class CertificadoController {
    private final EmitirCertificadoPort emitir;
    private final EmitirCertificadoProgramacaoPort emitirProgramacao;
    private final EventoAuthorization autorizacao;
    private final VerificarCertificadoPort verificar;
    private final EnviarCertificadoEmailPort enviarEmail;

    public CertificadoController(EmitirCertificadoPort emitir, EventoAuthorization autorizacao) {
        this(emitir, null, null, null, autorizacao);
    }

    public CertificadoController(EmitirCertificadoPort emitir,
                                 EmitirCertificadoProgramacaoPort emitirProgramacao,
                                 EventoAuthorization autorizacao) {
        this(emitir, emitirProgramacao, null, null, autorizacao);
    }

    public CertificadoController(EmitirCertificadoPort emitir,
                                 EmitirCertificadoProgramacaoPort emitirProgramacao,
                                 VerificarCertificadoPort verificar,
                                 EventoAuthorization autorizacao) {
        this(emitir, emitirProgramacao, verificar, null, autorizacao);
    }

    public CertificadoController(EmitirCertificadoPort emitir,
                                 EmitirCertificadoProgramacaoPort emitirProgramacao,
                                 VerificarCertificadoPort verificar,
                                 EnviarCertificadoEmailPort enviarEmail,
                                 EventoAuthorization autorizacao) {
        this.emitir = emitir;
        this.emitirProgramacao = emitirProgramacao;
        this.verificar = verificar;
        this.enviarEmail = enviarEmail;
        this.autorizacao = autorizacao;
    }

    public void registerRoutes(Javalin app) {
        app.get("/inscricoes/evento/{id}/certificado.pdf", this::emitir);
        app.get("/eventos/{idEvento}/pessoas-programacao/{idPessoa}/certificado.pdf",
                this::emitirProgramacao);
        app.get("/certificados/verificar/{codigo}", this::verificarCertificado);
        app.post("/inscricoes/evento/{id}/certificado/enviar-email", this::enviarParticipantePorEmail);
        app.post("/eventos/{idEvento}/pessoas-programacao/{idPessoa}/certificado/enviar-email",
                this::enviarPessoaPorEmail);
    }

    private void emitir(Context ctx) {
        try {
            long idInscricao = Long.parseLong(ctx.pathParam("id"));
            int idUsuario = autorizacao.usuarioAutenticado(ctx);
            EmitirCertificadoPort.Documento documento = emitir.executar(idInscricao, (long) idUsuario);
            ctx.status(HttpStatus.OK).contentType("application/pdf")
                    .header("Content-Disposition", "attachment; filename=\"" + documento.nomeArquivo() + "\"")
                    .result(documento.conteudo());
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (NumberFormatException | RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void emitirProgramacao(Context ctx) {
        try {
            long idEvento = Long.parseLong(ctx.pathParam("idEvento"));
            long idPessoa = Long.parseLong(ctx.pathParam("idPessoa"));
            autorizacao.exigirGerenciadorDoEvento(ctx, idEvento);
            if (emitirProgramacao == null) {
                throw new IllegalStateException("Emissão de certificados da programação não configurada.");
            }
            EmitirCertificadoProgramacaoPort.Documento documento = emitirProgramacao.executar(
                    idEvento, idPessoa, ctx.queryParam("papel"));
            ctx.status(HttpStatus.OK).contentType("application/pdf")
                    .header("Content-Disposition", "attachment; filename=\"" + documento.nomeArquivo() + "\"")
                    .result(documento.conteudo());
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (NumberFormatException | RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void verificarCertificado(Context ctx) {
        try {
            if (verificar == null) throw new IllegalStateException("Verificação de certificados não configurada.");
            var resultado = verificar.executar(ctx.pathParam("codigo"));
            if (resultado.isEmpty()) {
                ctx.status(HttpStatus.NOT_FOUND).json(java.util.Map.of("erro", "Código de certificado não encontrado."));
                return;
            }
            ctx.status(HttpStatus.OK).json(resultado.get());
        } catch (RegraNegocioException e) {
            ctx.status(HttpStatus.BAD_REQUEST).json(java.util.Map.of("erro", e.getMessage()));
        }
    }

    private void enviarParticipantePorEmail(Context ctx) {
        try {
            if (enviarEmail == null) throw new IllegalStateException("Envio de certificados por e-mail não configurado.");
            long idInscricao = Long.parseLong(ctx.pathParam("id"));
            int idUsuario = autorizacao.usuarioAutenticado(ctx);
            ctx.status(HttpStatus.OK).json(enviarEmail.enviarParticipante(idInscricao, (long) idUsuario));
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (NumberFormatException | RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); }
    }

    private void enviarPessoaPorEmail(Context ctx) {
        try {
            if (enviarEmail == null) throw new IllegalStateException("Envio de certificados por e-mail não configurado.");
            long idEvento = Long.parseLong(ctx.pathParam("idEvento"));
            long idPessoa = Long.parseLong(ctx.pathParam("idPessoa"));
            autorizacao.exigirGerenciadorDoEvento(ctx, idEvento);
            ctx.status(HttpStatus.OK).json(enviarEmail.enviarPessoaProgramacao(
                    idEvento, idPessoa, ctx.queryParam("papel")));
        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (NumberFormatException | RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); }
    }
}
