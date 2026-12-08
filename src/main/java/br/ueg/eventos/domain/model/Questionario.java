package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Questionario {

    private Integer id;
    private Integer idAtividade;
    private String titulo;
    private List<Questao> questoes;
    private boolean anonimo;
    private boolean publicado;
    private boolean permiteEdicao;

// Construtor para CRIAR um novo questionário (sem ID)
    public Questionario(Integer idAtividade, String titulo) {
        this(idAtividade, titulo, false, false);
    }

    public Questionario(Integer idAtividade, String titulo, boolean anonimo, boolean publicado) {
        this(idAtividade, titulo, anonimo, publicado, false);
    }

    public Questionario(Integer idAtividade, String titulo, boolean anonimo, boolean publicado,
                        boolean permiteEdicao) {
        if (idAtividade == null || idAtividade <= 0) {
            throw new RegraNegocioException("O questionário deve obrigatoriamente estar vinculado a um ID de atividade válido.");
        }
        setTituloComValidacao(titulo);

        this.idAtividade = idAtividade;
        this.questoes = new ArrayList<>();
        this.anonimo = anonimo;
        this.publicado = publicado;
        this.permiteEdicao = permiteEdicao;
    }

    // Construtor para RECUPERAR do banco (com ID)
    public Questionario(Integer id, Integer idAtividade, String titulo) {
        this(idAtividade, titulo); // Reaproveita as validações do construtor acima
        this.id = id;
    }

    public Questionario(Integer id, Integer idAtividade, String titulo, boolean anonimo, boolean publicado) {
        this(idAtividade, titulo, anonimo, publicado);
        this.id = id;
    }
    public Questionario(Integer id, Integer idAtividade, String titulo, boolean anonimo,
                        boolean publicado, boolean permiteEdicao) {
        this(idAtividade, titulo, anonimo, publicado, permiteEdicao);
        this.id = id;
    }
    // Permite reconfigurar/atualizar o título do questionário.
    public void alterarTitulo(String novoTitulo) {
        setTituloComValidacao(novoTitulo);
    }

    public void configurarAvaliacao(boolean anonimo, boolean publicado) {
        this.anonimo = anonimo;
        this.publicado = publicado;
    }

    public void configurarAvaliacao(boolean anonimo, boolean publicado, boolean permiteEdicao) {
        this.anonimo = anonimo;
        this.publicado = publicado;
        this.permiteEdicao = permiteEdicao;
    }

    // Centraliza a validação das invariantes do título.
    private void setTituloComValidacao(String titulo) {
        if (titulo == null || titulo.trim().isEmpty()) {
            throw new RegraNegocioException("O título do questionário não pode ser vazio.");
        }
        this.titulo = titulo;
    }

    // Adiciona uma nova questão à coleção do questionário, impedindo duplicatas.
    public void adicionarQuestao(Questao questao) {
        if (questao == null) {
            throw new RegraNegocioException("Não é possível adicionar uma questão nula ao questionário.");
        }
        if (this.questoes.contains(questao)) {
            throw new RegraNegocioException("Esta questão já foi adicionada ao questionário.");
        }
        this.questoes.add(questao);
    }

    // Remove uma questão existente da coleção do questionário.
    public void removerQuestao(Questao questao) {
        if (questao == null || !this.questoes.contains(questao)) {
            throw new RegraNegocioException("A questão informada não existe neste questionário.");
        }
        this.questoes.remove(questao);
    }

    // Retorna uma visão não modificável da lista de questões para preservar o encapsulamento.
    public List<Questao> getQuestoes() {
        return Collections.unmodifiableList(questoes);
    }

    public Integer getId() {
        return id;
    }
    public Integer getIdAtividade() {
        return idAtividade;
    }
    public String getTitulo() {
        return titulo;
    }
    public boolean isAnonimo() { return anonimo; }
    public boolean isPublicado() { return publicado; }
    public boolean isPermiteEdicao() { return permiteEdicao; }
}
