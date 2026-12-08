package br.ueg.eventos.infrastructure.adapter.out.persistence;

import br.ueg.eventos.application.port.out.InscricaoRepositoryPort;
import br.ueg.eventos.domain.model.Inscricao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;

public class PostgresInscricaoRepository extends PostgresRepositorySupport
        implements InscricaoRepositoryPort {

    private static final String INSERT = """
            INSERT INTO inscricoes (atividade_id, usuario_id, cancelada, inscricao_evento_id)
            VALUES (?, ?, ?, ?)
            """;

    private static final String UPDATE = """
            UPDATE inscricoes
            SET atividade_id = ?, usuario_id = ?, cancelada = ?, inscricao_evento_id = ?
            WHERE id = ?
            """;

    public PostgresInscricaoRepository(
            PostgresConnectionFactory connectionFactory) {
        super(connectionFactory);
    }

    @Override
    public Inscricao salvar(Inscricao inscricao) {
        if (inscricao == null) {
            throw new IllegalArgumentException(
                    "A inscrição não pode ser nula."
            );
        }

        try (Connection connection = connectionFactory.abrirConexao()) {
            if (inscricao.getId() == null) {
                try (PreparedStatement statement =
                             connection.prepareStatement(INSERT)) {
                    preencherParametros(statement, inscricao);
                    statement.executeUpdate();
                }
                long id = ultimoIdInserido(connection);
                return buscarPorId(connection, id)
                        .orElseThrow(() -> new SQLException(
                                "A inscrição inserida não foi encontrada."
                        ));
            }

            try (PreparedStatement statement =
                         connection.prepareStatement(UPDATE)) {
                preencherParametros(statement, inscricao);
                statement.setLong(5, inscricao.getId());
                if (statement.executeUpdate() == 0) {
                    throw new SQLException(
                            "Não existe inscrição com id " + inscricao.getId()
                    );
                }
            }
            return buscarPorId(connection, inscricao.getId())
                    .orElseThrow(() -> new SQLException(
                            "A inscrição atualizada não foi encontrada."
                    ));
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Erro ao salvar inscrição no PostgreSQL.", e
            );
        }
    }

    @Override
    public Optional<Inscricao> buscarPorId(Long id) {
        if (id == null || id <= 0) {
            return Optional.empty();
        }
        try (Connection connection = connectionFactory.abrirConexao()) {
            return buscarPorId(connection, id);
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Erro ao buscar inscrição no PostgreSQL.", e
            );
        }
    }

    @Override
    public List<Inscricao> listarPorAtividade(Long idAtividade) {
        return listarPorCampo("atividade_id", idAtividade);
    }

    @Override
    public long contarAtivasPorAtividade(Long idAtividade) {
        if (idAtividade == null || idAtividade <= 0) return 0;
        try (Connection connection = connectionFactory.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM inscricoes WHERE atividade_id = ? AND cancelada = 0")) {
            statement.setLong(1, idAtividade);
            try (ResultSet rs = statement.executeQuery()) { return rs.next() ? rs.getLong(1) : 0; }
        } catch (SQLException e) {
            throw new IllegalStateException("Não foi possível contar as inscrições ativas da atividade.", e);
        }
    }

    @Override
    public List<Inscricao> listarPorInscricaoEvento(Long idInscricaoEvento) {
        return listarPorCampo("inscricao_evento_id", idInscricaoEvento);
    }

    @Override
    public Optional<Inscricao> buscarAtivaPorInscricaoEventoEAtividade(
            Long idInscricaoEvento, Long idAtividade) {
        if (idInscricaoEvento == null || idAtividade == null) return Optional.empty();
        String sql = "SELECT * FROM inscricoes WHERE inscricao_evento_id=? "
                + "AND atividade_id=? AND cancelada=0 ORDER BY id DESC LIMIT 1";
        try (Connection connection = connectionFactory.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, idInscricaoEvento);
            statement.setLong(2, idAtividade);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(mapearInscricao(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar atividade escolhida no PostgreSQL.", e);
        }
    }

    @Override
    public List<Inscricao> listarPorUsuario(Long idUsuario) {
        return listarPorCampo("usuario_id", idUsuario);
    }

    @Override
    public void excluir(Long id) {
        if (id == null || id <= 0) {
            return;
        }
        try (Connection connection = connectionFactory.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM inscricoes WHERE id = ?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Erro ao excluir inscrição no PostgreSQL.", e
            );
        }
    }

    @Override
    public Optional<List<Inscricao>> substituirSelecaoAtividadesAtomico(
            Long idInscricaoEvento, Collection<Long> idsAtividades) {
        if (idInscricaoEvento == null || idInscricaoEvento <= 0 || idsAtividades == null) return Optional.empty();
        try (Connection connection = connectionFactory.abrirConexao()) {
            connection.setAutoCommit(false);
            try {
                long idEvento;
                long idUsuario;
                try (PreparedStatement lock = connection.prepareStatement(
                        "SELECT evento_id, usuario_id, cancelada FROM inscricoes_evento WHERE id = ? FOR UPDATE")) {
                    lock.setLong(1, idInscricaoEvento);
                    try (ResultSet rs = lock.executeQuery()) {
                        if (!rs.next()) throw new IllegalArgumentException("Inscrição no evento não encontrada.");
                        idEvento = rs.getLong("evento_id");
                        idUsuario = rs.getLong("usuario_id");
                        if (rs.getInt("cancelada") != 0) throw new IllegalArgumentException("A inscrição no evento está cancelada.");
                    }
                }

                Set<Long> alvo = new HashSet<>(idsAtividades);
                if (alvo.contains(null) || alvo.size() != idsAtividades.size())
                    throw new IllegalArgumentException("A seleção contém atividades duplicadas ou inválidas.");
                Map<Long, Long> atuais = new java.util.LinkedHashMap<>();
                try (PreparedStatement query = connection.prepareStatement(
                        "SELECT id, atividade_id FROM inscricoes WHERE inscricao_evento_id = ? AND cancelada = 0 FOR UPDATE")) {
                    query.setLong(1, idInscricaoEvento);
                    try (ResultSet rs = query.executeQuery()) {
                        while (rs.next()) atuais.put(rs.getLong("atividade_id"), rs.getLong("id"));
                    }
                }

                for (var atual : atuais.entrySet()) {
                    if (alvo.contains(atual.getKey())) continue;
                    try (PreparedStatement cancelar = connection.prepareStatement(
                            "UPDATE inscricoes SET cancelada = 1 WHERE id = ? AND cancelada = 0")) {
                        cancelar.setLong(1, atual.getValue());
                        cancelar.executeUpdate();
                    }
                    try (PreparedStatement liberar = connection.prepareStatement(
                            "UPDATE atividades SET vagas = LEAST(capacidade_total, vagas + 1) "
                                    + "WHERE id = ? AND controla_vagas = 1")) {
                        liberar.setLong(1, atual.getKey());
                        liberar.executeUpdate();
                    }
                }

                for (Long idAtividade : alvo) {
                    if (atuais.containsKey(idAtividade)) continue;
                    boolean limitaVagas;
                    try (PreparedStatement atividade = connection.prepareStatement(
                            "SELECT evento_id, controla_vagas FROM atividades WHERE id = ? FOR UPDATE")) {
                        atividade.setLong(1, idAtividade);
                        try (ResultSet rs = atividade.executeQuery()) {
                            if (!rs.next()) throw new IllegalArgumentException("Atividade não encontrada: " + idAtividade);
                            if (rs.getLong("evento_id") != idEvento)
                                throw new IllegalArgumentException("A atividade não pertence ao evento desta inscrição.");
                            limitaVagas = rs.getInt("controla_vagas") != 0;
                        }
                    }
                    if (limitaVagas) {
                        try (PreparedStatement reservar = connection.prepareStatement(
                                "UPDATE atividades SET vagas = vagas - 1 WHERE id = ? AND controla_vagas = 1 AND vagas > 0")) {
                            reservar.setLong(1, idAtividade);
                            if (reservar.executeUpdate() != 1)
                                throw new IllegalArgumentException("Não há vagas disponíveis para a atividade " + idAtividade + ".");
                        }
                    }
                    try (PreparedStatement inserir = connection.prepareStatement(
                            "INSERT INTO inscricoes (atividade_id, usuario_id, cancelada, inscricao_evento_id) VALUES (?, ?, 0, ?)")) {
                        inserir.setLong(1, idAtividade); inserir.setLong(2, idUsuario); inserir.setLong(3, idInscricaoEvento);
                        inserir.executeUpdate();
                    }
                }
                List<Inscricao> selecionadas = new ArrayList<>();
                try (PreparedStatement query = connection.prepareStatement(
                        "SELECT * FROM inscricoes WHERE inscricao_evento_id = ? AND cancelada = 0 ORDER BY atividade_id")) {
                    query.setLong(1, idInscricaoEvento);
                    try (ResultSet rs = query.executeQuery()) {
                        while (rs.next()) selecionadas.add(mapearInscricao(rs));
                    }
                }
                connection.commit();
                return Optional.of(List.copyOf(selecionadas));
            } catch (SQLException | RuntimeException e) {
                try { connection.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Não foi possível atualizar a seleção de atividades.", e);
        }
    }

    @Override
    public Optional<Inscricao> inscreverAtividadeAtomico(Long idInscricaoEvento,
            Long idUsuario, Long idAtividade) {
        if (idInscricaoEvento == null || idUsuario == null || idAtividade == null) return Optional.empty();
        try (Connection connection = connectionFactory.abrirConexao()) {
            connection.setAutoCommit(false);
            try {
                long idEvento;
                try (PreparedStatement lock = connection.prepareStatement(
                        "SELECT evento_id, usuario_id, cancelada FROM inscricoes_evento WHERE id = ? FOR UPDATE")) {
                    lock.setLong(1, idInscricaoEvento);
                    try (ResultSet rs = lock.executeQuery()) {
                        if (!rs.next()) throw new IllegalArgumentException("Inscrição no evento não encontrada.");
                        if (rs.getInt("cancelada") != 0 || rs.getLong("usuario_id") != idUsuario)
                            throw new IllegalArgumentException("A inscrição no evento não está ativa para este usuário.");
                        idEvento = rs.getLong("evento_id");
                    }
                }
                try (PreparedStatement existente = connection.prepareStatement(
                        "SELECT * FROM inscricoes WHERE inscricao_evento_id = ? AND atividade_id = ? AND cancelada = 0 ORDER BY id LIMIT 1 FOR UPDATE")) {
                    existente.setLong(1, idInscricaoEvento); existente.setLong(2, idAtividade);
                    try (ResultSet rs = existente.executeQuery()) {
                        if (rs.next()) {
                            Inscricao inscricao = mapearInscricao(rs);
                            connection.commit();
                            return Optional.of(inscricao);
                        }
                    }
                }
                boolean controlaVagas;
                try (PreparedStatement atividade = connection.prepareStatement(
                        "SELECT evento_id, controla_vagas FROM atividades WHERE id = ? FOR UPDATE")) {
                    atividade.setLong(1, idAtividade);
                    try (ResultSet rs = atividade.executeQuery()) {
                        if (!rs.next()) throw new IllegalArgumentException("Atividade não encontrada.");
                        if (rs.getLong("evento_id") != idEvento)
                            throw new IllegalArgumentException("A atividade não pertence ao evento da inscrição.");
                        controlaVagas = rs.getInt("controla_vagas") != 0;
                    }
                }
                if (controlaVagas) {
                    try (PreparedStatement reservar = connection.prepareStatement(
                            "UPDATE atividades SET vagas = vagas - 1 WHERE id = ? AND controla_vagas = 1 AND vagas > 0")) {
                        reservar.setLong(1, idAtividade);
                        if (reservar.executeUpdate() != 1)
                            throw new IllegalArgumentException("Não há vagas disponíveis para esta atividade.");
                    }
                }
                long idInscricao;
                try (PreparedStatement inserir = connection.prepareStatement(
                        "INSERT INTO inscricoes (atividade_id, usuario_id, cancelada, inscricao_evento_id) "
                                + "VALUES (?, ?, 0, ?) RETURNING id")) {
                    inserir.setLong(1, idAtividade); inserir.setLong(2, idUsuario); inserir.setLong(3, idInscricaoEvento);
                    try (ResultSet rs = inserir.executeQuery()) {
                        if (!rs.next()) throw new SQLException("A inscrição da atividade não foi criada.");
                        idInscricao = rs.getLong(1);
                    }
                }
                Inscricao criada = buscarPorId(connection, idInscricao)
                        .orElseThrow(() -> new SQLException("A inscrição da atividade não foi encontrada."));
                connection.commit();
                return Optional.of(criada);
            } catch (SQLException | RuntimeException e) {
                try { connection.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Não foi possível vincular o participante à atividade.", e);
        }
    }

    private List<Inscricao> listarPorCampo(String campo, Long valor) {
        if (valor == null || valor <= 0) {
            return List.of();
        }
        String sql = "SELECT * FROM inscricoes WHERE " + campo + " = ? "
                + "ORDER BY id";
        try (Connection connection = connectionFactory.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, valor);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<Inscricao> inscricoes = new ArrayList<>();
                while (resultSet.next()) {
                    inscricoes.add(mapearInscricao(resultSet));
                }
                return inscricoes;
            }
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Erro ao listar inscrições no PostgreSQL.", e
            );
        }
    }

    private Optional<Inscricao> buscarPorId(
            Connection connection,
            Long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM inscricoes WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(mapearInscricao(resultSet))
                        : Optional.empty();
            }
        }
    }

    private void preencherParametros(
            PreparedStatement statement,
            Inscricao inscricao) throws SQLException {
        statement.setLong(1, inscricao.getIdAtividade());
        statement.setLong(2, inscricao.getIdUsuario());
        statement.setInt(3, inscricao.isCancelada() ? 1 : 0);
        if (inscricao.getIdInscricaoEvento() == null) {
            statement.setNull(4, java.sql.Types.INTEGER);
        } else {
            statement.setLong(4, inscricao.getIdInscricaoEvento());
        }
    }

    private Inscricao mapearInscricao(ResultSet resultSet)
            throws SQLException {
        long idInscricaoEvento = resultSet.getLong("inscricao_evento_id");
        Long idInscricaoEventoNulo = resultSet.wasNull() ? null : idInscricaoEvento;
        return new Inscricao(
                resultSet.getLong("id"),
                resultSet.getLong("atividade_id"),
                resultSet.getLong("usuario_id"),
                resultSet.getInt("cancelada") == 1,
                idInscricaoEventoNulo
        );
    }
}
