package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;

public class Trilha {

    private Long id;
    private String nome;

    public Trilha(String nome) {
        renomear(nome);
    }

    public Trilha(Long id, String nome) {
        this.id = id;
        renomear(nome);
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public void renomear(String nome) {
        if (nome == null || nome.isBlank()) throw new RegraNegocioException("O nome da trilha é obrigatório.");
        if (nome.trim().length() > 160) throw new RegraNegocioException("O nome da trilha deve ter no máximo 160 caracteres.");
        this.nome = nome.trim();
    }
}
