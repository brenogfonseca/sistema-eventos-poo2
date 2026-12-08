package br.ueg.eventos.infrastructure.adapter.out.persistence;

import br.ueg.eventos.application.port.out.ParticipanteCheckinRepositoryPort;
import br.ueg.eventos.domain.model.Frequencia;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Consultas PostgreSQL em lote para a tela de busca e auditoria de presença. */
public final class PostgresParticipanteCheckinRepository extends PostgresRepositorySupport
        implements ParticipanteCheckinRepositoryPort {

    public PostgresParticipanteCheckinRepository(PostgresConnectionFactory factory) {
        super(factory);
    }

    @Override
    public List<ParticipanteComHistorico> listarPorAtividade(Long idAtividade) {
        String sql = """
                SELECT ie.id AS inscricao_evento_id, u.nome, u.cpf,
                       i.id AS inscricao_id, f.id AS frequencia_id,
                       f.data_hora, f.origem, f.responsavel_id, f.presente, f.tipo
                FROM inscricoes i
                JOIN inscricoes_evento ie ON ie.id = i.inscricao_evento_id
                JOIN usuarios u ON u.id = i.usuario_id
                LEFT JOIN frequencias f ON f.inscricao_id = i.id
                WHERE i.atividade_id = ? AND i.cancelada = 0 AND ie.cancelada = 0
                ORDER BY LOWER(u.nome), ie.id, f.data_hora, f.id
                """;
        Map<Long, ParticipanteBuilder> porInscricao = new LinkedHashMap<>();
        try (Connection connection = connectionFactory.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, idAtividade);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    long idInscricaoEvento = rs.getLong("inscricao_evento_id");
                    ParticipanteBuilder participante = porInscricao.get(idInscricaoEvento);
                    if (participante == null) {
                        participante = new ParticipanteBuilder(idInscricaoEvento,
                                rs.getString("nome"), rs.getString("cpf"));
                        porInscricao.put(idInscricaoEvento, participante);
                    }
                    Integer idFrequencia = rs.getObject("frequencia_id") == null
                            ? null : rs.getInt("frequencia_id");
                    if (idFrequencia == null) continue;
                    Timestamp timestamp = rs.getTimestamp("data_hora");
                    int idResponsavelBruto = rs.getInt("responsavel_id");
                    Integer idResponsavel = rs.wasNull() ? null : idResponsavelBruto;
                    participante.marcacoes.add(new Frequencia(idFrequencia, timestamp.toInstant(),
                            rs.getString("origem"), idResponsavel, rs.getInt("presente") == 1,
                            rs.getInt("inscricao_id"), rs.getString("tipo")));
                }
            }
            return porInscricao.values().stream().map(ParticipanteBuilder::construir).toList();
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao consultar participantes e frequências da atividade.", e);
        }
    }

    @Override
    public List<ParticipanteEncontrado> buscarPorNomeOuCpf(Long idAtividade,
                                                            String nome,
                                                            String cpf,
                                                            int limite) {
        String sql = """
                SELECT ie.id AS inscricao_evento_id, u.nome, u.cpf
                FROM inscricoes i
                JOIN inscricoes_evento ie ON ie.id = i.inscricao_evento_id
                JOIN usuarios u ON u.id = i.usuario_id
                WHERE i.atividade_id = ? AND i.cancelada = 0 AND ie.cancelada = 0
                  AND ((? <> '' AND translate(lower(u.nome),
                        'áàâãäéèêëíìîïóòôõöúùûüç', 'aaaaaeeeeiiiiooooouuuuc') LIKE ?)
                       OR (? <> '' AND COALESCE(u.cpf, '') LIKE ?))
                ORDER BY LOWER(u.nome), ie.id
                LIMIT ?
                """;
        String nomeTermo = nome == null || nome.isBlank() ? "" : nome.trim();
        String cpfTermo = cpf == null ? "" : cpf.replaceAll("\\D", "");
        try (Connection connection = connectionFactory.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, idAtividade);
            statement.setString(2, nomeTermo);
            statement.setString(3, "%" + nomeTermo.toLowerCase(java.util.Locale.ROOT) + "%");
            statement.setString(4, cpfTermo);
            statement.setString(5, "%" + cpfTermo + "%");
            statement.setInt(6, Math.max(1, Math.min(limite, 100)));
            try (ResultSet rs = statement.executeQuery()) {
                List<ParticipanteEncontrado> resultado = new ArrayList<>();
                while (rs.next()) {
                    resultado.add(new ParticipanteEncontrado(rs.getLong("inscricao_evento_id"),
                            rs.getString("nome"), rs.getString("cpf")));
                }
                return List.copyOf(resultado);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar participantes para check-in.", e);
        }
    }

    private static final class ParticipanteBuilder {
        private final Long idInscricaoEvento;
        private final String nome;
        private final String cpf;
        private final List<Frequencia> marcacoes = new ArrayList<>();

        private ParticipanteBuilder(Long idInscricaoEvento, String nome, String cpf) {
            this.idInscricaoEvento = idInscricaoEvento;
            this.nome = nome;
            this.cpf = cpf;
        }

        private ParticipanteComHistorico construir() {
            return new ParticipanteComHistorico(idInscricaoEvento, nome, cpf, List.copyOf(marcacoes));
        }
    }
}
