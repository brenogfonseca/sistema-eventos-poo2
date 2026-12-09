package br.ueg.eventos.application.service.certificado;

import br.ueg.eventos.application.port.in.inscricao.EmitirCertificadoPort;
import br.ueg.eventos.application.port.in.pessoa.EmitirCertificadoProgramacaoPort;
import br.ueg.eventos.application.port.out.*;
import br.ueg.eventos.domain.model.*;
import br.ueg.eventos.infrastructure.adapter.out.persistence.InMemoryInscricaoEventoRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnviarCertificadoEmailServiceTest {
    private static final Long EVENTO_ID = 21L;
    private static final Long USUARIO_ID = 31L;
    private static final String CODIGO = "UEG-ABCD-EFGH-JKLM";

    @Test
    void falhaDoProvedorNaoFazFalharAEmissaoERegistraDetalhe() {
        Fixture fixture = new Fixture((destino, assunto, mensagem, arquivo, conteudo) -> {
            throw new IllegalStateException("SMTP indisponível");
        });

        var resultado = fixture.service.enviarParticipante(fixture.inscricao.getId(), USUARIO_ID);

        assertFalse(resultado.enviado());
        assertFalse(resultado.simulado());
        assertTrue(fixture.certificados.resultadoRegistrado);
        assertFalse(fixture.certificados.enviado);
        assertTrue(fixture.certificados.erro.contains("Falha no envio"));
        assertTrue(fixture.certificados.destino.equals("participante@example.org"));
    }

    @Test
    void modoSimuladoRetornaAvisoDeCaixaDeSaidaERastreiaResultado() {
        Fixture fixture = new Fixture((destino, assunto, mensagem, arquivo, conteudo) ->
                new EmailSenderPort.Resultado(false, true, "SMTP não configurado"));

        var resultado = fixture.service.enviarParticipante(fixture.inscricao.getId(), USUARIO_ID);

        assertFalse(resultado.enviado());
        assertTrue(resultado.simulado());
        assertTrue(resultado.mensagem().contains("caixa de saída local"));
        assertTrue(fixture.certificados.resultadoRegistrado);
        assertFalse(fixture.certificados.enviado);
        assertTrue(fixture.certificados.erro.contains("SMTP não configurado"));
    }

    @Test
    void sucessoDoProvedorFicaRegistrado() {
        Fixture fixture = new Fixture((destino, assunto, mensagem, arquivo, conteudo) ->
                new EmailSenderPort.Resultado(true, false, "OK"));

        var resultado = fixture.service.enviarParticipante(fixture.inscricao.getId(), USUARIO_ID);

        assertTrue(resultado.enviado());
        assertFalse(resultado.simulado());
        assertTrue(fixture.certificados.enviado);
        assertTrue(fixture.certificados.erro == null);
        assertTrue(fixture.certificados.resultadoRegistrado);
    }

    private static final class Fixture {
        private final InscricaoEvento inscricao;
        private final FakeCertificados certificados = new FakeCertificados();
        private final EnviarCertificadoEmailService service;

        private Fixture(EmailSenderPort emailSender) {
            InMemoryInscricaoEventoRepository inscricoes = new InMemoryInscricaoEventoRepository();
            inscricao = inscricoes.salvar(new InscricaoEvento(EVENTO_ID, USUARIO_ID));
            Usuario usuario = new Usuario(Math.toIntExact(USUARIO_ID), "Participante",
                    "participante@example.org", "hash", Perfil.USUARIO);
            UsuarioRepositoryPort usuarios = new UsuarioRepositoryPort() {
                @Override public Usuario salvar(Usuario valor) { return valor; }
                @Override public Optional<Usuario> buscarPorId(Integer id) {
                    return usuario.getId().equals(id) ? Optional.of(usuario) : Optional.empty();
                }
                @Override public Optional<Usuario> buscarPorEmail(String email) {
                    return usuario.getEmail().equalsIgnoreCase(email) ? Optional.of(usuario) : Optional.empty();
                }
                @Override public List<Usuario> listarTodos() { return List.of(usuario); }
                @Override public void deletar(Integer id) { }
            };
            EmitirCertificadoPort emitirParticipante = (idInscricao, idUsuario) ->
                    new EmitirCertificadoPort.Documento("certificado.pdf", new byte[]{1, 2, 3}, CODIGO);
            EmitirCertificadoProgramacaoPort emitirPessoa = (idEvento, idPessoa, papel) ->
                    new EmitirCertificadoProgramacaoPort.Documento("programacao.pdf", new byte[]{1, 2, 3}, CODIGO);
            PessoaProgramacaoRepositoryPort pessoas = new PessoaProgramacaoRepositoryPort() {
                @Override public PessoaProgramacao vincular(Long idAtividade, PessoaProgramacao pessoa, String papel) { return pessoa; }
                @Override public PessoaProgramacao atualizarVinculo(Long idAtividade, Long idPessoa, PessoaProgramacao pessoa, String papel) { return pessoa; }
                @Override public void removerVinculo(Long idAtividade, Long idPessoa) { }
                @Override public List<VinculoPessoa> listarPorAtividade(Long idAtividade) { return List.of(); }
                @Override public List<VinculoPessoa> listarPorEvento(Long idEvento) { return List.of(); }
            };
            service = new EnviarCertificadoEmailService(emitirParticipante, emitirPessoa,
                    inscricoes, usuarios, pessoas, certificados, emailSender);
        }
    }

    private static final class FakeCertificados implements CertificadoRepositoryPort {
        private boolean resultadoRegistrado;
        private boolean enviado;
        private String destino;
        private String erro;
        @Override public void registrar(Long idEvento, Long idUsuario, int carga, String arquivo) { }
        @Override public void registrarPessoaProgramacao(Long idEvento, Long idPessoa, String papel, int carga, String arquivo) { }
        @Override public RegistroCertificado registrarHistorico(Long idEvento, Long idUsuario,
                int carga, String arquivo, String codigo) { return null; }
        @Override public RegistroCertificado registrarPessoaHistorico(Long idEvento, Long idPessoa,
                String papel, int carga, String arquivo, String codigo) { return null; }
        @Override public Optional<RegistroCertificado> buscarPorCodigo(String codigo) { return Optional.empty(); }
        @Override public Optional<RegistroCertificado> buscarPorParticipante(Long idEvento, Long idUsuario) { return Optional.empty(); }
        @Override public Optional<RegistroCertificado> buscarPorPessoaProgramacao(Long idEvento, Long idPessoa, String tipo) { return Optional.empty(); }
        @Override public void registrarResultadoEmail(String codigo, String destino,
                boolean enviado, String erro) {
            resultadoRegistrado = true;
            this.destino = destino;
            this.enviado = enviado;
            this.erro = enviado ? null : erro;
        }
    }
}
