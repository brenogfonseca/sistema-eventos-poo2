package br.ueg.eventos.infrastructure.adapter.out.persistence;

import br.ueg.eventos.application.port.out.PessoaProgramacaoRepositoryPort;
import br.ueg.eventos.domain.exception.ConflitoNegocioException;
import br.ueg.eventos.domain.exception.RecursoNaoEncontradoException;
import br.ueg.eventos.domain.model.PessoaProgramacao;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class PostgresPessoaProgramacaoRepository implements PessoaProgramacaoRepositoryPort {
    private final PostgresConnectionFactory connections;

    public PostgresPessoaProgramacaoRepository(PostgresConnectionFactory connections) {
        this.connections = connections;
    }

    @Override
    public PessoaProgramacao vincular(Long idAtividade, PessoaProgramacao pessoa, String papel) {
        try (Connection connection = connections.abrirConexao()) {
            connection.setAutoCommit(false);
            Long idPessoa;
            try {
                String chave = (pessoa.getNome() + "|" + (pessoa.getOrganizacao() == null ? "" : pessoa.getOrganizacao()))
                        .toLowerCase(java.util.Locale.ROOT);
                try (PreparedStatement lock = connection.prepareStatement("SELECT pg_advisory_xact_lock(hashtext(?))")) {
                    lock.setString(1, chave);
                    lock.execute();
                }
                try (PreparedStatement buscarPessoa = connection.prepareStatement("""
                        SELECT id FROM pessoas_programacao
                        WHERE LOWER(nome) = LOWER(?) AND LOWER(COALESCE(organizacao, '')) = LOWER(COALESCE(?, ''))
                        ORDER BY id LIMIT 1 FOR UPDATE
                        """)) {
                    buscarPessoa.setString(1, pessoa.getNome());
                    buscarPessoa.setString(2, pessoa.getOrganizacao());
                    try (ResultSet rs = buscarPessoa.executeQuery()) {
                        if (rs.next()) idPessoa = rs.getLong(1);
                        else idPessoa = null;
                    }
                }
                if (idPessoa == null) {
                    try (PreparedStatement inserirPessoa = connection.prepareStatement("""
                            INSERT INTO pessoas_programacao(nome, organizacao, biografia, foto_url, email)
                            VALUES (?, ?, ?, ?, ?) RETURNING id
                            """)) {
                        inserirPessoa.setString(1, pessoa.getNome()); inserirPessoa.setString(2, pessoa.getOrganizacao());
                        inserirPessoa.setString(3, pessoa.getBiografia()); inserirPessoa.setString(4, pessoa.getFotoUrl());
                        inserirPessoa.setString(5, pessoa.getEmail());
                        try (ResultSet rs = inserirPessoa.executeQuery()) {
                            if (!rs.next()) throw new SQLException("Pessoa da programação não foi criada.");
                            idPessoa = rs.getLong(1);
                        }
                    }
                } else {
                    try (PreparedStatement atualizarPessoa = connection.prepareStatement("""
                            UPDATE pessoas_programacao SET biografia = ?, foto_url = ?, email = COALESCE(?, email)
                            WHERE id = ?
                            """)) {
                        atualizarPessoa.setString(1, pessoa.getBiografia()); atualizarPessoa.setString(2, pessoa.getFotoUrl());
                        atualizarPessoa.setString(3, pessoa.getEmail()); atualizarPessoa.setLong(4, idPessoa);
                        atualizarPessoa.executeUpdate();
                    }
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO atividade_pessoas(atividade_id, pessoa_id, papel) VALUES (?, ?, ?) ON CONFLICT DO NOTHING")) {
                    statement.setLong(1, idAtividade);
                    statement.setLong(2, idPessoa);
                    statement.setString(3, papel);
                    statement.executeUpdate();
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
            return new PessoaProgramacao(idPessoa, pessoa.getNome(), pessoa.getOrganizacao(), pessoa.getBiografia(), pessoa.getFotoUrl(), pessoa.getEmail());
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao vincular pessoa à atividade no PostgreSQL.", e);
        }
    }

    @Override
    public PessoaProgramacao atualizarVinculo(Long idAtividade, Long idPessoa,
                                               PessoaProgramacao pessoa, String papel) {
        try (Connection connection = connections.abrirConexao()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement("""
                        UPDATE pessoas_programacao
                        SET nome = ?, organizacao = ?, biografia = ?, foto_url = ?, email = ?
                        WHERE id = ?
                        """)) {
                    statement.setString(1, pessoa.getNome());
                    statement.setString(2, pessoa.getOrganizacao());
                    statement.setString(3, pessoa.getBiografia());
                    statement.setString(4, pessoa.getFotoUrl());
                    statement.setString(5, pessoa.getEmail());
                    statement.setLong(6, idPessoa);
                    if (statement.executeUpdate() == 0)
                        throw new RecursoNaoEncontradoException("Pessoa da programação não encontrada.");
                }
                try (PreparedStatement statement = connection.prepareStatement("""
                        UPDATE atividade_pessoas SET papel = ?
                        WHERE atividade_id = ? AND pessoa_id = ?
                        """)) {
                    statement.setString(1, papel);
                    statement.setLong(2, idAtividade);
                    statement.setLong(3, idPessoa);
                    if (statement.executeUpdate() == 0)
                        throw new RecursoNaoEncontradoException("Vínculo da pessoa com a atividade não encontrado.");
                }
                connection.commit();
                return new PessoaProgramacao(idPessoa, pessoa.getNome(), pessoa.getOrganizacao(),
                        pessoa.getBiografia(), pessoa.getFotoUrl(), pessoa.getEmail());
            } catch (SQLException | RuntimeException e) {
                try { connection.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                if (e instanceof SQLException sql && "23505".equals(sql.getSQLState()))
                    throw new ConflitoNegocioException("A pessoa já possui esse papel nesta atividade.");
                if (e instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Erro ao atualizar vínculo da pessoa da programação.", e);
            } finally {
                try { connection.setAutoCommit(true); } catch (SQLException ignored) { }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao atualizar pessoa da programação no PostgreSQL.", e);
        }
    }

    @Override
    public void removerVinculo(Long idAtividade, Long idPessoa) {
        try (Connection connection = connections.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM atividade_pessoas WHERE atividade_id = ? AND pessoa_id = ?")) {
            statement.setLong(1, idAtividade);
            statement.setLong(2, idPessoa);
            if (statement.executeUpdate() == 0)
                throw new RecursoNaoEncontradoException("Vínculo da pessoa com a atividade não encontrado.");
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao remover vínculo da programação no PostgreSQL.", e);
        }
    }

    @Override
    public List<VinculoPessoa> listarPorAtividade(Long idAtividade) {
        String sql = """
                SELECT p.id, p.nome, p.organizacao, p.biografia, p.foto_url, p.email, ap.papel
                FROM atividade_pessoas ap
                JOIN pessoas_programacao p ON p.id = ap.pessoa_id
                WHERE ap.atividade_id = ?
                ORDER BY p.nome, ap.papel
                """;
        try (Connection connection = connections.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, idAtividade);
            try (ResultSet rs = statement.executeQuery()) {
                List<VinculoPessoa> resultado = new ArrayList<>();
                while (rs.next()) {
                    PessoaProgramacao pessoa = new PessoaProgramacao(rs.getLong("id"), rs.getString("nome"),
                            rs.getString("organizacao"), rs.getString("biografia"), rs.getString("foto_url"), rs.getString("email"));
                    resultado.add(new VinculoPessoa(idAtividade, rs.getString("papel"), pessoa));
                }
                return resultado;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao listar participantes da programação.", e);
        }
    }

    @Override
    public List<VinculoPessoa> listarPorEvento(Long idEvento) {
        String sql = """
                SELECT ap.atividade_id, p.id, p.nome, p.organizacao, p.biografia, p.foto_url, p.email, ap.papel
                FROM atividade_pessoas ap
                JOIN atividades a ON a.id = ap.atividade_id
                JOIN pessoas_programacao p ON p.id = ap.pessoa_id
                WHERE a.evento_id = ?
                ORDER BY a.data, a.hora_inicio, a.id, p.nome, ap.papel
                """;
        try (Connection connection = connections.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, idEvento);
            try (ResultSet rs = statement.executeQuery()) {
                List<VinculoPessoa> resultado = new ArrayList<>();
                while (rs.next()) {
                    long idAtividade = rs.getLong("atividade_id");
                    PessoaProgramacao pessoa = new PessoaProgramacao(rs.getLong("id"), rs.getString("nome"),
                            rs.getString("organizacao"), rs.getString("biografia"), rs.getString("foto_url"), rs.getString("email"));
                    resultado.add(new VinculoPessoa(idAtividade, rs.getString("papel"), pessoa));
                }
                return resultado;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao listar pessoas da programação do evento.", e);
        }
    }
}
