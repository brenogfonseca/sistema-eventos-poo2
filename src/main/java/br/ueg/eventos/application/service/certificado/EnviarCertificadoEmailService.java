package br.ueg.eventos.application.service.certificado;

import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;

import br.ueg.eventos.application.port.in.certificado.EnviarCertificadoEmailPort;
import br.ueg.eventos.application.port.in.inscricao.EmitirCertificadoPort;
import br.ueg.eventos.application.port.in.pessoa.EmitirCertificadoProgramacaoPort;
import br.ueg.eventos.application.port.out.CertificadoRepositoryPort;
import br.ueg.eventos.application.port.out.EmailSenderPort;
import br.ueg.eventos.application.port.out.InscricaoEventoRepositoryPort;
import br.ueg.eventos.application.port.out.PessoaProgramacaoRepositoryPort;
import br.ueg.eventos.application.port.out.UsuarioRepositoryPort;
import br.ueg.eventos.domain.exception.RegraNegocioException;
import br.ueg.eventos.domain.model.Email;

import java.nio.charset.StandardCharsets;

public final class EnviarCertificadoEmailService implements EnviarCertificadoEmailPort {
    private final EmitirCertificadoPort emitirParticipante;
    private final EmitirCertificadoProgramacaoPort emitirProgramacao;
    private final InscricaoEventoRepositoryPort inscricoes;
    private final UsuarioRepositoryPort usuarios;
    private final PessoaProgramacaoRepositoryPort pessoas;
    private final CertificadoRepositoryPort certificados;
    private final EmailSenderPort emailSender;

    public EnviarCertificadoEmailService(EmitirCertificadoPort emitirParticipante,
            EmitirCertificadoProgramacaoPort emitirProgramacao, InscricaoEventoRepositoryPort inscricoes,
            UsuarioRepositoryPort usuarios, PessoaProgramacaoRepositoryPort pessoas,
            CertificadoRepositoryPort certificados, EmailSenderPort emailSender) {
        this.emitirParticipante = emitirParticipante;
        this.emitirProgramacao = emitirProgramacao;
        this.inscricoes = inscricoes;
        this.usuarios = usuarios;
        this.pessoas = pessoas;
        this.certificados = certificados;
        this.emailSender = emailSender;
    }

    @Override public Resultado enviarParticipante(Long idInscricaoEvento, Long idUsuario) {
        var inscricao = inscricoes.buscarPorId(idInscricaoEvento)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Inscrição no evento não encontrada."));
        var usuario = usuarios.buscarPorId(Math.toIntExact(idUsuario))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Participante não encontrado."));
        var documento = emitirParticipante.executar(idInscricaoEvento, idUsuario);
        return enviar(usuario.getEmail(), "Seu certificado do evento", "Olá, " + usuario.getNome()
                + ". Seu certificado do evento está anexado.", documento.nomeArquivo(), documento.conteudo(),
                documento.codigoVerificacao());
    }

    @Override public Resultado enviarPessoaProgramacao(Long idEvento, Long idPessoa, String papel) {
        String papelNormalizado = papel == null ? "" : papel.trim().toUpperCase(java.util.Locale.ROOT);
        var vinculo = pessoas.listarPorEvento(idEvento).stream()
                .filter(item -> item.pessoa().getId().equals(idPessoa) && item.papel().equals(papelNormalizado))
                .findFirst().orElseThrow(() -> new RegraNegocioException("Pessoa não vinculada a este evento com esse papel."));
        if (vinculo.pessoa().getEmail() == null)
            throw new RegraNegocioException("Cadastre um e-mail para esta pessoa da programação antes do envio.");
        var documento = emitirProgramacao.executar(idEvento, idPessoa, papelNormalizado);
        return enviar(vinculo.pessoa().getEmail(), "Seu certificado de participação na programação",
                "Olá, " + vinculo.pessoa().getNome() + ". Seu certificado está anexado.",
                documento.nomeArquivo(), documento.conteudo(), documento.codigoVerificacao());
    }

    private Resultado enviar(String destino, String assunto, String mensagem,
                             String nomeArquivo, byte[] conteudo, String codigo) {
        Email email = new Email(destino);
        EmailSenderPort.Resultado resultado;
        try {
            resultado = emailSender.enviar(email.valor(), assunto, mensagem, nomeArquivo, conteudo);
        } catch (RuntimeException erro) {
            String detalhe = "Falha no envio de e-mail.";
            certificados.registrarResultadoEmail(codigo, email.valor(), false, detalhe);
            return new Resultado(false, false, detalhe);
        }
        certificados.registrarResultadoEmail(codigo, email.valor(), resultado.enviado(), resultado.detalhe());
        String detalhe = resultado.simulado()
                ? "E-mail colocado na caixa de saída local; configure SMTP para entrega real."
                : resultado.enviado() ? "Certificado enviado por e-mail." : resultado.detalhe();
        return new Resultado(resultado.enviado(), resultado.simulado(), detalhe);
    }
}
