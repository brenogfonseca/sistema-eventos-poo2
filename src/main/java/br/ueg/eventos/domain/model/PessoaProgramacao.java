package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import java.net.URI;
import java.util.Locale;

public class PessoaProgramacao {
    private Long id;
    private final String nome;
    private final String organizacao;
    private final String biografia;
    private final String fotoUrl;
    private final String email;

    public PessoaProgramacao(String nome, String organizacao, String biografia, String fotoUrl) {
        this(nome, organizacao, biografia, fotoUrl, null);
    }

    public PessoaProgramacao(String nome, String organizacao, String biografia, String fotoUrl, String email) {
        if (nome == null || nome.isBlank()) throw new RegraNegocioException("O nome da pessoa é obrigatório.");
        this.nome = nome.trim();
        this.organizacao = vazioComoNulo(organizacao);
        this.biografia = vazioComoNulo(biografia);
        this.fotoUrl = validarFotoUrl(fotoUrl);
        this.email = email == null || email.isBlank() ? null : new Email(email).valor();
    }

    public PessoaProgramacao(Long id, String nome, String organizacao, String biografia, String fotoUrl) {
        this(nome, organizacao, biografia, fotoUrl);
        this.id = id;
    }

    public PessoaProgramacao(Long id, String nome, String organizacao, String biografia, String fotoUrl, String email) {
        this(nome, organizacao, biografia, fotoUrl, email);
        this.id = id;
    }

    private static String vazioComoNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private static String validarFotoUrl(String valor) {
        String url = vazioComoNulo(valor);
        if (url == null) return null;
        try {
            URI uri = URI.create(url);
            String esquema = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if ((!"http".equals(esquema) && !"https".equals(esquema)) || uri.getHost() == null)
                throw new IllegalArgumentException();
            return uri.toASCIIString();
        } catch (IllegalArgumentException e) {
            throw new RegraNegocioException("A foto deve usar uma URL http ou https válida.");
        }
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getOrganizacao() { return organizacao; }
    public String getBiografia() { return biografia; }
    public String getFotoUrl() { return fotoUrl; }
    public String getEmail() { return email; }
}
