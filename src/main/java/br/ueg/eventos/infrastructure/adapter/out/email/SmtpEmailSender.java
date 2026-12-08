package br.ueg.eventos.infrastructure.adapter.out.email;

import br.ueg.eventos.application.port.out.EmailSenderPort;
import br.ueg.eventos.infrastructure.config.ApplicationEnvironment;

import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/** SMTP adapter using the JDK socket/TLS APIs; secrets are never logged or returned. */
public final class SmtpEmailSender implements EmailSenderPort {
    @Override public Resultado enviar(String destino, String assunto, String mensagem,
                                      String nomeAnexo, byte[] conteudoAnexo) {
        String host = ApplicationEnvironment.get("EVENTOS_SMTP_HOST");
        String from = ApplicationEnvironment.get("EVENTOS_SMTP_FROM");
        String user = ApplicationEnvironment.get("EVENTOS_SMTP_USER");
        String password = ApplicationEnvironment.get("EVENTOS_SMTP_PASSWORD");
        if (host == null || from == null) return enfileirarLocal(destino, assunto, mensagem, nomeAnexo, conteudoAnexo);
        if (user != null && !user.isBlank() && (password == null || password.isBlank()))
            throw new IllegalStateException("EVENTOS_SMTP_PASSWORD deve ser configurada quando houver usuário SMTP.");
        from = new br.ueg.eventos.domain.model.Email(from).valor();
        int port;
        try { port = Integer.parseInt(ApplicationEnvironment.getOrDefault("EVENTOS_SMTP_PORT", "587")); }
        catch (NumberFormatException e) { throw new IllegalStateException("EVENTOS_SMTP_PORT inválida."); }
        try {
            enviarSmtp(host, port, from, user, password, destino, assunto, mensagem, nomeAnexo, conteudoAnexo);
            return new Resultado(true, false, "Entrega SMTP aceita pelo servidor.");
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível enviar o e-mail pelo servidor SMTP.", e);
        }
    }

    private Resultado enfileirarLocal(String destino, String assunto, String mensagem,
                                      String nomeAnexo, byte[] anexo) {
        try {
            Path caixa = Path.of(System.getProperty("user.dir"), ".data", "outbox");
            Files.createDirectories(caixa);
            String id = UUID.randomUUID().toString();
            String mime = mensagemMime("eventos@local.invalid", destino, assunto, mensagem, nomeAnexo, anexo, id);
            Files.writeString(caixa.resolve(id + ".eml"), mime, StandardCharsets.UTF_8);
            return new Resultado(false, true, "Mensagem gravada na caixa de saída local.");
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível gravar a mensagem na caixa de saída local.", e);
        }
    }

    private void enviarSmtp(String host, int port, String from, String user, String password,
                            String destino, String assunto, String mensagem,
                            String nomeAnexo, byte[] anexo) throws IOException {
        boolean sslDireto = port == 465;
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), 10000);
        if (sslDireto) {
            socket = ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(socket, host, port, true);
            ((javax.net.ssl.SSLSocket) socket).startHandshake();
        }
        try {
            socket.setSoTimeout(15000);
            BufferedReader reader = reader(socket);
            BufferedWriter writer = writer(socket);
            exigir(resposta(reader), "220");
            List<String> ehlo = comando(reader, writer, "EHLO localhost", "250");
            if (!sslDireto && ehlo.stream().anyMatch(l -> l.toUpperCase().contains("STARTTLS"))) {
                comando(reader, writer, "STARTTLS", "220");
                socket = ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(socket, host, port, true);
                ((javax.net.ssl.SSLSocket) socket).startHandshake();
                reader = reader(socket); writer = writer(socket);
                ehlo = comando(reader, writer, "EHLO localhost", "250");
            } else if (!sslDireto) {
                throw new IOException("O servidor SMTP não oferece STARTTLS; envio sem TLS foi bloqueado.");
            }
            if (user != null && !user.isBlank()) {
                comando(reader, writer, "AUTH LOGIN", "334");
                comando(reader, writer, Base64.getEncoder().encodeToString(user.getBytes(StandardCharsets.UTF_8)), "334");
                comando(reader, writer, Base64.getEncoder().encodeToString((password == null ? "" : password).getBytes(StandardCharsets.UTF_8)), "235");
            }
            comando(reader, writer, "MAIL FROM:<" + from + ">", "250");
            comando(reader, writer, "RCPT TO:<" + destino + ">", "250", "251");
            comando(reader, writer, "DATA", "354");
            writer.write(mensagemMime(from, destino, assunto, mensagem, nomeAnexo, anexo, UUID.randomUUID().toString())
                    .replace("\r\n.", "\r\n.."));
            writer.write("\r\n.\r\n"); writer.flush();
            exigir(resposta(reader), "250");
            comando(reader, writer, "QUIT", "221");
        } finally {
            try { socket.close(); } catch (IOException ignored) { }
        }
    }

    private String mensagemMime(String from, String to, String subject, String body,
                                String filename, byte[] attachment, String boundary) {
        String seguroNome = (filename == null ? "certificado.pdf" : filename)
                .replaceAll("[\\r\\n\\\"]", "_");
        String assuntoCodificado = "=?UTF-8?B?" + Base64.getEncoder().encodeToString(subject.getBytes(StandardCharsets.UTF_8)) + "?=";
        StringBuilder mail = new StringBuilder()
                .append("From: <").append(from).append(">\r\nTo: <").append(to).append(">\r\n")
                .append("Date: ").append(DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now(ZoneOffset.UTC))).append("\r\n")
                .append("Message-ID: <").append(boundary).append("@eventos.local>\r\n")
                .append("Subject: ").append(assuntoCodificado).append("\r\n")
                .append("MIME-Version: 1.0\r\nContent-Type: multipart/mixed; boundary=\"").append(boundary).append("\"\r\n\r\n")
                .append("--").append(boundary).append("\r\nContent-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: base64\r\n\r\n")
                .append(quebrar(Base64.getEncoder().encodeToString(body.getBytes(StandardCharsets.UTF_8))))
                .append("\r\n--").append(boundary).append("\r\nContent-Type: application/pdf; name=\"").append(seguroNome).append("\"\r\n")
                .append("Content-Transfer-Encoding: base64\r\nContent-Disposition: attachment; filename=\"").append(seguroNome).append("\"\r\n\r\n")
                .append(quebrar(Base64.getEncoder().encodeToString(attachment)))
                .append("\r\n--").append(boundary).append("--\r\n");
        return mail.toString();
    }

    private String quebrar(String base64) {
        StringBuilder resultado = new StringBuilder();
        for (int i = 0; i < base64.length(); i += 76)
            resultado.append(base64, i, Math.min(i + 76, base64.length())).append("\r\n");
        return resultado.toString();
    }

    private List<String> comando(BufferedReader reader, BufferedWriter writer, String comando,
                                 String... codigos) throws IOException {
        writer.write(comando); writer.write("\r\n"); writer.flush();
        List<String> linhas = resposta(reader);
        for (String codigo : codigos) if (linhas.get(linhas.size() - 1).startsWith(codigo)) return linhas;
        throw new IOException("O servidor SMTP recusou uma etapa da entrega (" + linhas.get(linhas.size() - 1).substring(0, 3) + ").");
    }

    private List<String> resposta(BufferedReader reader) throws IOException {
        java.util.ArrayList<String> linhas = new java.util.ArrayList<>();
        String linha = reader.readLine();
        if (linha == null || linha.length() < 3) throw new IOException("Resposta SMTP inválida.");
        String codigo = linha.substring(0, 3); linhas.add(linha);
        while (linha.length() > 3 && linha.charAt(3) == '-') {
            linha = reader.readLine();
            if (linha == null) throw new IOException("Resposta SMTP incompleta.");
            linhas.add(linha);
            if (linha.startsWith(codigo + " ")) break;
        }
        return linhas;
    }

    private void exigir(List<String> linhas, String esperado) throws IOException {
        if (!linhas.get(linhas.size() - 1).startsWith(esperado))
            throw new IOException("O servidor SMTP não aceitou a conexão (" + linhas.get(linhas.size() - 1).substring(0, 3) + ").");
    }
    private BufferedReader reader(Socket socket) throws IOException { return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.ISO_8859_1)); }
    private BufferedWriter writer(Socket socket) throws IOException { return new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.ISO_8859_1)); }
}
