package br.ueg.eventos.domain.model;

import br.ueg.eventos.domain.exception.RegraNegocioException;

import java.time.LocalDate;
import java.time.LocalTime;

public class Atividade {

    private Long id;
    private String nome;
    private Long eventoId;
    private Local local;
    private Periodo periodo;
    private boolean controlaVagas;
    private int capacidadeTotal;
    private int vagas;
    private String tipo;
    private String categoria;
    private TipoFrequenciaEnum tipoFrequencia;
    private MetodoIdentificacaoCheckinEnum metodoIdentificacaoCheckin;
    private Trilha trilha;
    private String descricao;

    public Atividade(String nome, Long eventoId, Local local, LocalTime horaInicio, LocalTime horaFim,
                     LocalDate data, boolean controlaVagas, int vagas, String tipo, 
                     TipoFrequenciaEnum tipoFrequencia, Trilha trilha) {
        this(nome, eventoId, local, horaInicio, horaFim, data, controlaVagas, vagas,
                tipo, tipoFrequencia, trilha, MetodoIdentificacaoCheckinEnum.QR);
    }

    public Atividade(String nome, Long eventoId, Local local, LocalTime horaInicio, LocalTime horaFim,
                     LocalDate data, boolean controlaVagas, int vagas, String tipo,
                     TipoFrequenciaEnum tipoFrequencia, Trilha trilha,
                     MetodoIdentificacaoCheckinEnum metodoIdentificacaoCheckin) {
        this(nome, eventoId, local, horaInicio, horaFim, data, controlaVagas,
                controlaVagas ? vagas : 0, vagas, tipo, tipoFrequencia, trilha, metodoIdentificacaoCheckin);
    }

    public Atividade(String nome, Long eventoId, Local local, LocalTime horaInicio, LocalTime horaFim,
                     LocalDate data, boolean controlaVagas, int capacidadeTotal, int vagas, String tipo,
                     TipoFrequenciaEnum tipoFrequencia, Trilha trilha,
                     MetodoIdentificacaoCheckinEnum metodoIdentificacaoCheckin) {
        setNome(nome);
        if (eventoId == null || eventoId <= 0) {
            throw new RegraNegocioException("A atividade deve pertencer a um evento válido.");
        }
        if (horaInicio == null || horaFim == null || data == null) {
            throw new RegraNegocioException("Data, horário de início e horário de fim são obrigatórios.");
        }
        if (tipoFrequencia == null) {
            throw new RegraNegocioException("Selecione um critério de presença para a atividade.");
        }
        if (metodoIdentificacaoCheckin == null) {
            throw new RegraNegocioException("Selecione como a equipe identificará os participantes.");
        }
        if (vagas < 0) {
            throw new RegraNegocioException("O número de vagas não pode ser negativo.");
        }
        if (capacidadeTotal < 0 || (controlaVagas && (capacidadeTotal == 0 || vagas > capacidadeTotal))) {
            throw new RegraNegocioException("As vagas disponíveis devem estar entre zero e a capacidade total da atividade.");
        }
        this.eventoId = eventoId;
        this.local = local;
        this.periodo = Periodo.deDataEHorarios(data, horaInicio, horaFim);
        this.controlaVagas = controlaVagas;
        this.capacidadeTotal = capacidadeTotal;
        this.vagas = vagas;
        this.tipo = tipo;
        this.tipoFrequencia = tipoFrequencia;
        this.metodoIdentificacaoCheckin = metodoIdentificacaoCheckin;
        this.trilha = trilha;
        this.descricao = null;
    }

    public Atividade(Long id, String nome, Long eventoId, Local local, LocalTime horaInicio, LocalTime horaFim,
                     LocalDate data, boolean controlaVagas, int vagas, String tipo, 
                     TipoFrequenciaEnum tipoFrequencia, Trilha trilha) {
        this(nome, eventoId, local, horaInicio, horaFim, data, controlaVagas, vagas, tipo, tipoFrequencia, trilha);
        this.id = id;
    }

    public Atividade(Long id, String nome, Long eventoId, Local local, LocalTime horaInicio, LocalTime horaFim,
                     LocalDate data, boolean controlaVagas, int vagas, String tipo,
                     TipoFrequenciaEnum tipoFrequencia, Trilha trilha,
                     MetodoIdentificacaoCheckinEnum metodoIdentificacaoCheckin) {
        this(nome, eventoId, local, horaInicio, horaFim, data, controlaVagas, vagas,
                tipo, tipoFrequencia, trilha, metodoIdentificacaoCheckin);
        this.id = id;
    }

    public Atividade(Long id, String nome, Long eventoId, Local local, LocalTime horaInicio, LocalTime horaFim,
                     LocalDate data, boolean controlaVagas, int capacidadeTotal, int vagas, String tipo,
                     TipoFrequenciaEnum tipoFrequencia, Trilha trilha,
                     MetodoIdentificacaoCheckinEnum metodoIdentificacaoCheckin) {
        this(nome, eventoId, local, horaInicio, horaFim, data, controlaVagas, capacidadeTotal, vagas,
                tipo, tipoFrequencia, trilha, metodoIdentificacaoCheckin);
        if (id == null || id <= 0) throw new RegraNegocioException("O id da atividade deve ser válido.");
        this.id = id;
    }

    private void setNome(String nome) {
        if (nome == null || nome.trim().isEmpty()) {
            throw new RegraNegocioException("O nome da atividade é obrigatório.");
        }
        this.nome = nome.trim();
    }

    // Comportamento
    public void registrarInscricao() {
        if (this.controlaVagas) {
            if (this.vagas <= 0) {
                throw new RegraNegocioException("Não há vagas disponíveis para esta atividade.");
            }
            this.vagas--;
        }
    }

    public void cancelarInscricao() {
        if (this.controlaVagas) {
            if (vagas >= capacidadeTotal) {
                throw new RegraNegocioException("Não é possível liberar uma vaga acima da capacidade total.");
            }
            this.vagas++;
        }
    }

    // Getters
    public Long getId() { return id; }
    public String getNome() { return nome; }
    public Long getEventoId() { return eventoId; }
    public Local getLocal() { return local; }
    public LocalTime getHoraInicio() { return periodo.getInicio().toLocalTime(); }
    public LocalTime getHoraFim() { return periodo.getFim().toLocalTime(); }
    public LocalDate getData() { return periodo.getInicio().toLocalDate(); }
    public Periodo getPeriodo() { return periodo; }
    public boolean isControlaVagas() { return controlaVagas; }
    public int getCapacidadeTotal() { return capacidadeTotal; }
    public int getVagas() { return vagas; }
    public String getTipo() { return tipo; }
    public String getCategoria() { return categoria; }
    public TipoFrequenciaEnum getTipoFrequencia() { return tipoFrequencia; }
    public MetodoIdentificacaoCheckinEnum getMetodoIdentificacaoCheckin() { return metodoIdentificacaoCheckin; }
    public Trilha getTrilha() { return trilha; }
    public String getDescricao() { return descricao; }
    public void alterarDescricao(String descricao) {
        if (descricao != null && descricao.length() > 4000) {
            throw new RegraNegocioException("A descrição da atividade deve ter no máximo 4000 caracteres.");
        }
        this.descricao = descricao == null || descricao.isBlank() ? null : descricao.trim();
    }

    public void alterarCategoria(String categoria) {
        if (categoria != null && categoria.trim().length() > 160)
            throw new RegraNegocioException("A categoria deve ter no máximo 160 caracteres.");
        this.categoria = categoria == null || categoria.isBlank() ? null : categoria.trim();
    }

    /** Aplica uma alteração preservando a ocupação já registrada e os invariantes da atividade. */
    public void atualizarDados(Atividade alteracao, long inscricoesAtivas) {
        if (alteracao == null) throw new RegraNegocioException("Os novos dados da atividade são obrigatórios.");
        if (inscricoesAtivas < 0) throw new RegraNegocioException("A quantidade de inscrições ativas é inválida.");
        if (!java.util.Objects.equals(id, alteracao.id) || !java.util.Objects.equals(eventoId, alteracao.eventoId))
            throw new RegraNegocioException("Não é permitido trocar a atividade de evento durante uma edição.");
        if (alteracao.controlaVagas && alteracao.capacidadeTotal < inscricoesAtivas)
            throw new RegraNegocioException("A capacidade total não pode ficar abaixo das inscrições ativas.");
        this.nome = alteracao.nome;
        this.local = alteracao.local;
        this.periodo = alteracao.periodo;
        this.controlaVagas = alteracao.controlaVagas;
        this.capacidadeTotal = alteracao.capacidadeTotal;
        this.vagas = alteracao.controlaVagas
                ? Math.toIntExact(alteracao.capacidadeTotal - inscricoesAtivas)
                : alteracao.vagas;
        this.tipo = alteracao.tipo;
        this.metodoIdentificacaoCheckin = alteracao.metodoIdentificacaoCheckin;
        this.trilha = alteracao.trilha;
        this.descricao = alteracao.descricao;
        this.categoria = alteracao.categoria;
        // A política de frequência só é trocada quando o serviço confirmou não haver histórico.
        this.tipoFrequencia = alteracao.tipoFrequencia;
    }
}
