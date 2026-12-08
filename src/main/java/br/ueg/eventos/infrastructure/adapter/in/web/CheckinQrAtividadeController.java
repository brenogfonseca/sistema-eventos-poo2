package br.ueg.eventos.infrastructure.adapter.in.web;

import br.ueg.eventos.application.port.in.frequencia.RegistrarCheckinQrAtividadePort;
import br.ueg.eventos.application.port.out.*;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.infrastructure.adapter.out.qrcode.ZxingQrCodeGenerator;
import com.google.zxing.WriterException;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

public final class CheckinQrAtividadeController {
    private final AtividadeRepositoryPort atividades;
    private final EventoRepositoryPort eventos;
    private final CheckinQrTokenSignerPort tokens;
    private final RegistrarCheckinQrAtividadePort registrar;
    private final EventoAuthorization autorizacao;
    private final ZxingQrCodeGenerator imagens;

    public CheckinQrAtividadeController(AtividadeRepositoryPort atividades, EventoRepositoryPort eventos,
            CheckinQrTokenSignerPort tokens, RegistrarCheckinQrAtividadePort registrar,
            EventoAuthorization autorizacao, ZxingQrCodeGenerator imagens) {
        this.atividades=atividades; this.eventos=eventos; this.tokens=tokens; this.registrar=registrar;
        this.autorizacao=autorizacao; this.imagens=imagens;
    }

    public void registerRoutes(Javalin app) {
        app.get("/atividades/{idAtividade}/checkin-qr", this::gerar);
        app.post("/frequencias/checkin-atividade", this::validar);
    }

    public static final class CheckinRequest { public String token; public String nome; public String email; public String acao; }

    private void gerar(Context ctx) {
        try {
            Long id=Long.valueOf(ctx.pathParam("idAtividade"));
            autorizacao.exigirGerenciadorDaAtividade(ctx,id);
            var atividade=atividades.buscarPorId(id).orElseThrow(()->new RegraNegocioException("Atividade não encontrada."));
            if (atividade.getTipoFrequencia() == br.ueg.eventos.domain.model.TipoFrequenciaEnum.MANUAL)
                throw new RegraNegocioException("Esta atividade usa validação manual. Registre a presença pela tela de presenças.");
            var evento=eventos.buscarPorId(atividade.getEventoId()).orElseThrow(()->new RegraNegocioException("Evento não encontrado."));
            Instant agora=Instant.now();
            Instant fim=evento.getPeriodo().getFim().atZone(java.time.ZoneId.of(evento.getFusoHorario())).toInstant();
            if (!fim.isAfter(agora)) throw new RegraNegocioException("O evento já terminou.");
            long proximaJanela=((agora.getEpochSecond()/300)+1)*300;
            Instant expira=Instant.ofEpochSecond(Math.min(proximaJanela,fim.getEpochSecond()));
            String token=tokens.emitirAtividade(id,expira);
            String base=ctx.queryParam("webBase");
            URI uri=URI.create(base == null ? "" : base);
            if (!java.util.Set.of("http","https").contains(uri.getScheme()) || uri.getHost()==null || uri.getRawPath()!=null && !uri.getRawPath().isEmpty())
                throw new RegraNegocioException("URL pública do site inválida.");
            String url=uri.toASCIIString()+"/checkin_participante.php?token="+URLEncoder.encode(token,StandardCharsets.UTF_8);
            var png=imagens.gerarPng(url);
            ctx.json(java.util.Map.of("idAtividade",id,"token",token,"expiraEm",expira.toString(),"imagemBase64",Base64.getEncoder().encodeToString(png)));
        } catch (AcessoNegadoException e) { ctx.status(403).result(e.getMessage()); }
        catch (RegraNegocioException|NumberFormatException e) { ctx.status(400).result(e.getMessage()); }
        catch (WriterException|IOException e) { ctx.status(500).result("Não foi possível gerar o QR da atividade."); }
        catch (Exception e) { ctx.status(400).result("Informe uma URL base válida para o site."); }
    }

    private void validar(Context ctx) {
        try {
            CheckinRequest r=ctx.bodyAsClass(CheckinRequest.class);
            if (r==null) throw new RegraNegocioException("Preencha nome, e-mail e token do QR.");
            ctx.status(201).json(registrar.executar(r.token,r.nome,r.email,r.acao));
        } catch (RegraNegocioException e) { ctx.status(400).result(e.getMessage()); }
        catch (Exception e) { ctx.status(400).result("Não foi possível validar o check-in. Confira os dados e o prazo do QR."); }
    }
}
