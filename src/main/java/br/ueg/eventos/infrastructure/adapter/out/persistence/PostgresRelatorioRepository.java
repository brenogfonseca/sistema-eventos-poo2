package br.ueg.eventos.infrastructure.adapter.out.persistence;

import br.ueg.eventos.application.port.out.RelatorioRepositoryPort;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class PostgresRelatorioRepository implements RelatorioRepositoryPort {
    private final PostgresConnectionFactory connections;

    public PostgresRelatorioRepository(PostgresConnectionFactory connections) {
        this.connections = connections;
    }

    @Override
    public List<InscricaoLinha> listarInscricoes(Long idEvento) {
        String sql = """
                SELECT ie.id AS inscricao_evento_id, ie.cancelada AS evento_cancelado,
                       u.id AS usuario_id, u.nome, u.email, e.titulo AS evento,
                       a.id AS atividade_id, a.nome AS atividade,
                       COALESCE(i.cancelada, 0) AS atividade_cancelada
                FROM inscricoes_evento ie
                JOIN eventos e ON e.id = ie.evento_id
                JOIN usuarios u ON u.id = ie.usuario_id
                LEFT JOIN inscricoes i ON i.inscricao_evento_id = ie.id AND i.cancelada = 0
                LEFT JOIN atividades a ON a.id = i.atividade_id
                WHERE e.id = ?
                ORDER BY u.nome, ie.id, a.nome
                """;
        try (Connection connection = connections.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, idEvento);
            try (ResultSet rs = statement.executeQuery()) {
                List<InscricaoLinha> linhas = new ArrayList<>();
                while (rs.next()) {
                    long atividadeId = rs.getLong("atividade_id");
                    Long idAtividade = rs.wasNull() ? null : atividadeId;
                    linhas.add(new InscricaoLinha(rs.getLong("inscricao_evento_id"),
                            rs.getInt("evento_cancelado") == 1, rs.getLong("usuario_id"),
                            rs.getString("nome"), rs.getString("email"), rs.getString("evento"),
                            idAtividade, rs.getString("atividade"), rs.getInt("atividade_cancelada") == 1));
                }
                return linhas;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Falha ao consultar inscrições do evento.", e);
        }
    }

    @Override
    public List<FrequenciaLinha> listarFrequencias(Long idEvento) {
        String sql = """
                SELECT ie.id AS inscricao_evento_id, ie.cancelada AS evento_cancelado,
                       i.id AS inscricao_atividade_id, i.cancelada AS atividade_cancelada,
                       u.id AS usuario_id, u.nome, u.email, e.titulo AS evento, e.fuso_horario,
                       a.id AS atividade_id, a.nome AS atividade, a.tipo_frequencia,
                       f.id AS frequencia_id, f.data_hora, f.origem, f.responsavel_id,
                       ur.nome AS responsavel_nome, f.presente, f.tipo
                FROM inscricoes_evento ie
                JOIN eventos e ON e.id = ie.evento_id
                JOIN usuarios u ON u.id = ie.usuario_id
                JOIN inscricoes i ON i.inscricao_evento_id = ie.id
                JOIN atividades a ON a.id = i.atividade_id
                LEFT JOIN frequencias f ON f.inscricao_id = i.id
                LEFT JOIN usuarios ur ON ur.id = f.responsavel_id
                WHERE e.id = ?
                ORDER BY a.data, a.hora_inicio, u.nome, f.data_hora, f.id
                """;
        try (Connection connection = connections.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, idEvento);
            try (ResultSet rs = statement.executeQuery()) {
                List<FrequenciaLinha> linhas = new ArrayList<>();
                while (rs.next()) {
                    long idFrequenciaRaw = rs.getLong("frequencia_id");
                    Long idFrequencia = rs.wasNull() ? null : idFrequenciaRaw;
                    var timestamp = rs.getTimestamp("data_hora");
                    long idResponsavelRaw = rs.getLong("responsavel_id");
                    Long idResponsavel = rs.wasNull() ? null : idResponsavelRaw;
                    linhas.add(new FrequenciaLinha(rs.getLong("inscricao_evento_id"),
                            rs.getLong("inscricao_atividade_id"), rs.getLong("usuario_id"),
                            rs.getString("nome"), rs.getString("email"), rs.getString("evento"),
                            rs.getString("fuso_horario"), rs.getLong("atividade_id"),
                            rs.getString("atividade"), rs.getString("tipo_frequencia"), idFrequencia,
                            timestamp == null ? null : timestamp.toInstant(), rs.getString("origem"),
                            idResponsavel, rs.getString("responsavel_nome"),
                            rs.getInt("presente") == 1, rs.getString("tipo")));
                }
                return linhas;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Falha ao consultar marcações de frequência do evento.", e);
        }
    }

}
