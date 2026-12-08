package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;

public class Local {

    private Long id;
    private String nome;

    public Local(String nome) {
        renomear(nome);
    }

    public Local(Long id, String nome) {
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
        if (nome == null || nome.isBlank()) throw new RegraNegocioException("O nome do local é obrigatório.");
        if (nome.trim().length() > 160) throw new RegraNegocioException("O nome do local deve ter no máximo 160 caracteres.");
        this.nome = nome.trim();
    }
}
