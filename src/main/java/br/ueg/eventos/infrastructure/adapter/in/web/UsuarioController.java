package br.ueg.eventos.infrastructure.adapter.in.web;

import br.ueg.eventos.application.port.in.usuario.AlterarDadosUsuarioPort;
import br.ueg.eventos.application.port.in.usuario.AlterarDadosUsuarioPort.ComandoAlterarDados;
import br.ueg.eventos.application.port.in.usuario.AlterarPerfilUsuarioPort;
import br.ueg.eventos.application.port.in.usuario.AlterarPerfilUsuarioPort.ComandoAlterarPerfil;
import br.ueg.eventos.application.port.in.usuario.AlterarSenhaUsuarioPort;
import br.ueg.eventos.application.port.in.usuario.AlterarSenhaUsuarioPort.ComandoAlterarSenha;
import br.ueg.eventos.application.port.in.usuario.BuscarUsuarioPorEmailPort;
import br.ueg.eventos.application.port.in.usuario.BuscarUsuarioPorIdPort;
import br.ueg.eventos.application.port.in.usuario.BuscarUsuarioPorIdPort.ComandoBuscarUsuarioPorId;
import br.ueg.eventos.application.port.in.usuario.CadastrarUsuarioPort;
import br.ueg.eventos.application.port.in.usuario.CadastrarUsuarioPort.ComandoCadastrarUsuario;
import br.ueg.eventos.application.port.in.usuario.DeletarUsuarioPort;
import br.ueg.eventos.application.port.in.usuario.DeletarUsuarioPort.ComandoDeletarUsuario;
import br.ueg.eventos.application.port.in.usuario.ListarUsuariosPort;
import br.ueg.eventos.application.port.in.usuario.ListarUsuariosPort.ComandoListarUsuarios;
import br.ueg.eventos.domain.exception.AcessoNegadoException;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Perfil;
import br.ueg.eventos.domain.model.Usuario;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Adaptador de entrada (lado web): traduz requisições HTTP em comandos
 * para os ports de entrada do caso de uso de Usuario.
 *
 * <p>Controle de acesso é aplicado pela sessão Bearer validada antes da rota;
 * o identificador autenticado chega pelo atributo interno do contexto HTTP.</p>
 *
 * <p>Este controller NÃO contém lógica de negócio — toda validação de permissão
 * ocorre nos services ou no próprio domínio.</p>
 */
public class UsuarioController {

    private final CadastrarUsuarioPort cadastrarUsuarioPort;
    private final BuscarUsuarioPorEmailPort buscarUsuarioPorEmailPort;
    private final BuscarUsuarioPorIdPort buscarUsuarioPorIdPort;
    private final ListarUsuariosPort listarUsuariosPort;
    private final AlterarDadosUsuarioPort alterarDadosUsuarioPort;
    private final AlterarSenhaUsuarioPort alterarSenhaUsuarioPort;
    private final AlterarPerfilUsuarioPort alterarPerfilUsuarioPort;
    private final DeletarUsuarioPort deletarUsuarioPort;

    public UsuarioController(
            CadastrarUsuarioPort cadastrarUsuarioPort,
            BuscarUsuarioPorEmailPort buscarUsuarioPorEmailPort,
            BuscarUsuarioPorIdPort buscarUsuarioPorIdPort,
            ListarUsuariosPort listarUsuariosPort,
            AlterarDadosUsuarioPort alterarDadosUsuarioPort,
            AlterarSenhaUsuarioPort alterarSenhaUsuarioPort,
            AlterarPerfilUsuarioPort alterarPerfilUsuarioPort,
            DeletarUsuarioPort deletarUsuarioPort) {
        this.cadastrarUsuarioPort = cadastrarUsuarioPort;
        this.buscarUsuarioPorEmailPort = buscarUsuarioPorEmailPort;
        this.buscarUsuarioPorIdPort = buscarUsuarioPorIdPort;
        this.listarUsuariosPort = listarUsuariosPort;
        this.alterarDadosUsuarioPort = alterarDadosUsuarioPort;
        this.alterarSenhaUsuarioPort = alterarSenhaUsuarioPort;
        this.alterarPerfilUsuarioPort = alterarPerfilUsuarioPort;
        this.deletarUsuarioPort = deletarUsuarioPort;
    }

    public void registerRoutes(Javalin app) {
        // Rota pública: qualquer um pode se cadastrar
        app.post("/usuarios", this::cadastrarUsuario);

        // Rotas autenticadas (exigem sessão Bearer validada pelo filtro)
        app.get("/usuarios", this::listarUsuarios);
        app.get("/usuarios/{id}", this::buscarPorId);
        app.put("/usuarios/{id}/dados", this::alterarDados);
        app.patch("/usuarios/{id}/senha", this::alterarSenha);
        app.patch("/usuarios/{id}/perfil", this::alterarPerfil);
        app.delete("/usuarios/{id}", this::deletarUsuario);
    }

    // =========================================================================
    // Request bodies (DTOs de entrada — apenas na infraestrutura)
    // =========================================================================

    static class CadastrarUsuarioRequest {
        public String nome;
        public String email;
        public String senha;
        public String perfil;
        public String cpf;
    }

    static class AlterarDadosRequest {
        public String novoNome;
        public String novoEmail;
        public String novoCpf;
    }

    static class AlterarSenhaRequest {
        public String novaSenha;
    }

    static class AlterarPerfilRequest {
        public String novoPerfil;
    }

    // =========================================================================
    // Handlers
    // =========================================================================

    /** POST /usuarios — público, qualquer visitante pode se cadastrar. */
    private void cadastrarUsuario(Context ctx) {
        try {
            exigirCorpoNaoVazio(ctx, "{ \"nome\", \"email\", \"senha\", \"perfil\" }");

            CadastrarUsuarioRequest req = ctx.bodyAsClass(CadastrarUsuarioRequest.class);
            Usuario criado = cadastrarUsuarioPort.executar(
                    new ComandoCadastrarUsuario(req.nome, req.email, req.senha, Perfil.USUARIO, req.cpf));

            ctx.status(HttpStatus.CREATED).json(new UsuarioResponse(criado));

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (IllegalArgumentException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result(
                    "Perfil inválido. Valores aceitos: VISITANTE, USUARIO, ADMINISTRADOR.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    /** GET /usuarios — apenas ADMINISTRADOR. */
    private void listarUsuarios(Context ctx) {
        try {
            Integer idExecutor = extrairIdExecutor(ctx);

            List<UsuarioResponse> resposta = listarUsuariosPort
                    .executar(new ComandoListarUsuarios(idExecutor))
                    .stream()
                    .map(UsuarioResponse::new)
                    .collect(Collectors.toList());

            ctx.status(HttpStatus.OK).json(resposta);

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (IllegalArgumentException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("Os dados enviados são inválidos.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    /** GET /usuarios/{id} — ADMINISTRADOR ou o próprio usuário. */
    private void buscarPorId(Context ctx) {
        try {
            Integer idExecutor = extrairIdExecutor(ctx);
            Integer idAlvo = Integer.parseInt(ctx.pathParam("id"));

            Usuario usuario = buscarUsuarioPorIdPort.executar(
                    new ComandoBuscarUsuarioPorId(idExecutor, idAlvo));

            ctx.status(HttpStatus.OK).json(new UsuarioResponse(usuario));

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("O id deve ser um número inteiro válido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    /** GET /usuarios/email/{email} — ADMINISTRADOR. */
    private void buscarPorEmail(Context ctx) {
        try {
            String email = ctx.pathParam("email");

            Usuario usuario = buscarUsuarioPorEmailPort.executar(email)
                    .orElseThrow(() -> new RegraNegocioException(
                            "Usuário não encontrado com o e-mail: " + email));

            ctx.status(HttpStatus.OK).json(new UsuarioResponse(usuario));

        } catch (RegraNegocioException e) {
            ctx.status(HttpStatus.NOT_FOUND).result(e.getMessage());
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    /** PUT /usuarios/{id}/dados — ADMINISTRADOR ou o próprio usuário. */
    private void alterarDados(Context ctx) {
        try {
            Integer idExecutor = extrairIdExecutor(ctx);
            Integer idAlvo = Integer.parseInt(ctx.pathParam("id"));
            exigirCorpoNaoVazio(ctx, "{ \"novoNome\", \"novoEmail\" }");

            AlterarDadosRequest req = ctx.bodyAsClass(AlterarDadosRequest.class);

            Usuario atualizado = alterarDadosUsuarioPort.executar(
                    new ComandoAlterarDados(idExecutor, idAlvo, req.novoNome, req.novoEmail, req.novoCpf));

            ctx.status(HttpStatus.OK).json(new UsuarioResponse(atualizado));

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("O id deve ser um número inteiro válido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    /** PATCH /usuarios/{id}/senha — ADMINISTRADOR ou o próprio usuário. */
    private void alterarSenha(Context ctx) {
        try {
            Integer idAlvo = Integer.parseInt(ctx.pathParam("id"));
            Integer idExecutor = extrairIdExecutor(ctx);
            exigirCorpoNaoVazio(ctx, "{ \"novaSenha\": \"...\" }");

            AlterarSenhaRequest req = ctx.bodyAsClass(AlterarSenhaRequest.class);

            Usuario atualizado = alterarSenhaUsuarioPort.executar(
                    new ComandoAlterarSenha(idAlvo, idExecutor, req.novaSenha));

            ctx.status(HttpStatus.OK).json(new UsuarioResponse(atualizado));

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("O id deve ser um número inteiro válido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    /** PATCH /usuarios/{id}/perfil — apenas ADMINISTRADOR. */
    private void alterarPerfil(Context ctx) {
        try {
            Integer idExecutor = extrairIdExecutor(ctx);
            Integer idAlvo = Integer.parseInt(ctx.pathParam("id"));
            exigirCorpoNaoVazio(ctx, "{ \"novoPerfil\": \"USUARIO | ADMINISTRADOR | VISITANTE\" }");

            AlterarPerfilRequest req = ctx.bodyAsClass(AlterarPerfilRequest.class);
            Perfil novoPerfil = parsePerfil(req.novoPerfil);

            Usuario atualizado = alterarPerfilUsuarioPort.executar(
                    new ComandoAlterarPerfil(idExecutor, idAlvo, novoPerfil));

            ctx.status(HttpStatus.OK).json(new UsuarioResponse(atualizado));

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) { ApiExceptionHandler.responder(e, ctx); } catch (IllegalArgumentException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result(
                    "Perfil inválido. Valores aceitos: VISITANTE, USUARIO, ADMINISTRADOR.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    /** DELETE /usuarios/{id} — apenas ADMINISTRADOR. */
    private void deletarUsuario(Context ctx) {
        try {
            Integer idExecutor = extrairIdExecutor(ctx);
            Integer idAlvo = Integer.parseInt(ctx.pathParam("id"));

            deletarUsuarioPort.executar(new ComandoDeletarUsuario(idExecutor, idAlvo));

            ctx.status(HttpStatus.NO_CONTENT);

        } catch (AcessoNegadoException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (RegraNegocioException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (NumberFormatException e) {
            ctx.status(HttpStatus.BAD_REQUEST).result("O id deve ser um número inteiro válido.");
        } catch (Exception e) { ApiExceptionHandler.responder(e, ctx); }
    }

    // =========================================================================
    // Helpers privados
    // =========================================================================

    /**
     * Extrai o identificador validado pelo filtro de autenticação Bearer.
     */
    private Integer extrairIdExecutor(Context ctx) {
        Integer id = ctx.attribute(BearerAuthenticationFilter.ATTRIBUTE_USER_ID);
        if (id == null || id <= 0) throw new AcessoNegadoException("Sessão autenticada obrigatória.");
        return id;
    }

    /** Interrompe o handler com 400 se o corpo da requisição estiver vazio. */
    private void exigirCorpoNaoVazio(Context ctx, String exemplo) {
        if (ctx.body().isEmpty()) {
            throw new RegraNegocioException("O corpo da requisição está vazio. Informe: " + exemplo);
        }
    }

    /** Converte string para {@link Perfil}, lançando {@link IllegalArgumentException} se inválido. */
    private Perfil parsePerfil(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("O campo 'perfil' é obrigatório.");
        }
        return Perfil.valueOf(valor.trim().toUpperCase());
    }

    // =========================================================================
    // Response body (DTO de saída — omite o hash da senha por segurança)
    // =========================================================================

    static class UsuarioResponse {
        public final Integer id;
        public final String nome;
        public final String email;
        public final String perfil;
        public final String cpfMascarado;

        UsuarioResponse(Usuario usuario) {
            this.id = usuario.getId();
            this.nome = usuario.getNome();
            this.email = usuario.getEmail();
            this.perfil = usuario.getPerfil().name();
            this.cpfMascarado = usuario.getCpfMascarado();
            // senhaHash é deliberadamente omitido da resposta
        }
    }
}
