package br.ueg.eventos.infrastructure.adapter.out.persistence;

import br.ueg.eventos.application.port.out.CertificadoRepositoryPort;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public final class PostgresCertificadoRepository implements CertificadoRepositoryPort {
    private final PostgresConnectionFactory connections;

    public PostgresCertificadoRepository(PostgresConnectionFactory connections) {
        this.connections = connections;
    }

    @Override
    public boolean existePorEvento(Long idEvento) {
        if (idEvento == null || idEvento <= 0) return false;
        try (Connection connection = connections.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT EXISTS (SELECT 1 FROM certificados WHERE evento_id = ?)")) {
            statement.setLong(1, idEvento);
            try (ResultSet rs = statement.executeQuery()) { return rs.next() && rs.getBoolean(1); }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao verificar certificados históricos do evento.", e);
        }
    }

    @Override
    public void registrar(Long idEvento, Long idUsuario, int cargaHorariaMinutos, String arquivoNome) {
        registrarHistorico(idEvento, idUsuario, cargaHorariaMinutos, arquivoNome, null);
    }

    @Override
    public void registrarPessoaProgramacao(Long idEvento, Long idPessoa, String papel,
                                           int cargaHorariaMinutos, String arquivoNome) {
        registrarPessoaHistorico(idEvento, idPessoa, papel, cargaHorariaMinutos, arquivoNome, null);
    }

    @Override
    public RegistroCertificado registrarHistorico(Long idEvento, Long idUsuario, int cargaHorariaMinutos,
                                                   String arquivoNome, String codigoVerificacao) {
        String sql = """
                INSERT INTO certificados (evento_id, usuario_id, tipo, carga_horaria_minutos, arquivo_nome, codigo_verificacao)
                VALUES (?, ?, 'PARTICIPANTE', ?, ?, ?)
                ON CONFLICT (evento_id, usuario_id, tipo) WHERE usuario_id IS NOT NULL DO NOTHING
                """;
        try (Connection connection = connections.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, idEvento); statement.setLong(2, idUsuario);
            statement.setInt(3, cargaHorariaMinutos); statement.setString(4, arquivoNome);
            statement.setString(5, codigoVerificacao); statement.executeUpdate();
            try (PreparedStatement buscar = connection.prepareStatement("""
                    UPDATE certificados SET codigo_verificacao = ?
                    WHERE evento_id = ? AND usuario_id = ? AND tipo = 'PARTICIPANTE'
                      AND codigo_verificacao IS NULL
                    """)) {
                buscar.setString(1, codigoVerificacao); buscar.setLong(2, idEvento); buscar.setLong(3, idUsuario);
                buscar.executeUpdate();
            }
            return buscar("evento_id = ? AND usuario_id = ? AND tipo = 'PARTICIPANTE'", idEvento, idUsuario)
                    .orElseThrow(() -> new SQLException("Registro de certificado não foi persistido."));
        } catch (SQLException e) {
            throw new IllegalStateException("Não foi possível registrar a emissão do certificado.", e);
        }
    }

    @Override
    public RegistroCertificado registrarPessoaHistorico(Long idEvento, Long idPessoa, String papel,
            int cargaHorariaMinutos, String arquivoNome, String codigoVerificacao) {
        String sql = """
                INSERT INTO certificados (evento_id, usuario_id, pessoa_programacao_id, tipo,
                    carga_horaria_minutos, arquivo_nome, codigo_verificacao)
                VALUES (?, NULL, ?, ?, ?, ?, ?)
                ON CONFLICT (evento_id, pessoa_programacao_id, tipo)
                    WHERE pessoa_programacao_id IS NOT NULL DO NOTHING
                """;
        try (Connection connection = connections.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, idEvento); statement.setLong(2, idPessoa); statement.setString(3, papel);
            statement.setInt(4, cargaHorariaMinutos); statement.setString(5, arquivoNome);
            statement.setString(6, codigoVerificacao); statement.executeUpdate();
            try (PreparedStatement atualizar = connection.prepareStatement("""
                    UPDATE certificados SET codigo_verificacao = ?
                    WHERE evento_id = ? AND pessoa_programacao_id = ? AND tipo = ?
                      AND codigo_verificacao IS NULL
                    """)) {
                atualizar.setString(1, codigoVerificacao); atualizar.setLong(2, idEvento);
                atualizar.setLong(3, idPessoa); atualizar.setString(4, papel); atualizar.executeUpdate();
            }
            return buscar("evento_id = ? AND pessoa_programacao_id = ? AND tipo = ?", idEvento, idPessoa, papel)
                    .orElseThrow(() -> new SQLException("Registro de certificado não foi persistido."));
        } catch (SQLException e) {
            throw new IllegalStateException("Não foi possível registrar o certificado da programação.", e);
        }
    }

    @Override
    public Optional<RegistroCertificado> buscarPorCodigo(String codigoVerificacao) {
        String sql = "SELECT evento_id, usuario_id, pessoa_programacao_id, tipo, carga_horaria_minutos, emitido_em, codigo_verificacao FROM certificados WHERE codigo_verificacao = ?";
        try (Connection connection = connections.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, codigoVerificacao);
            try (ResultSet rs = statement.executeQuery()) { return rs.next() ? Optional.of(mapear(rs)) : Optional.empty(); }
        } catch (SQLException e) {
            throw new IllegalStateException("Não foi possível consultar o código do certificado.", e);
        }
    }

    @Override
    public Optional<RegistroCertificado> buscarPorParticipante(Long idEvento, Long idUsuario) {
        try { return buscar("evento_id = ? AND usuario_id = ? AND tipo = 'PARTICIPANTE'", idEvento, idUsuario); }
        catch (SQLException e) { throw new IllegalStateException("Não foi possível consultar o certificado anterior.", e); }
    }

    @Override
    public Optional<RegistroCertificado> buscarPorPessoaProgramacao(Long idEvento, Long idPessoa, String tipo) {
        try { return buscar("evento_id = ? AND pessoa_programacao_id = ? AND tipo = ?", idEvento, idPessoa, tipo); }
        catch (SQLException e) { throw new IllegalStateException("Não foi possível consultar o certificado anterior.", e); }
    }

    @Override
    public void registrarResultadoEmail(String codigoVerificacao, String destino, boolean enviado, String erro) {
        if (codigoVerificacao == null || codigoVerificacao.isBlank()) return;
        String sql = """
                UPDATE certificados SET email_enviado = ?,
                    email_enviado_em = CASE WHEN ? THEN CURRENT_TIMESTAMP ELSE NULL END,
                    email_destino = ?, email_erro = ?
                WHERE codigo_verificacao = ?
                """;
        try (Connection connection = connections.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBoolean(1, enviado); statement.setBoolean(2, enviado);
            statement.setString(3, destino); statement.setString(4, enviado ? null : erro);
            statement.setString(5, codigoVerificacao); statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Não foi possível registrar o resultado do envio do certificado.", e);
        }
    }

    private Optional<RegistroCertificado> buscar(String condicao, Object... parametros) throws SQLException {
        String sql = "SELECT evento_id, usuario_id, pessoa_programacao_id, tipo, carga_horaria_minutos, emitido_em, codigo_verificacao FROM certificados WHERE " + condicao;
        try (Connection connection = connections.abrirConexao();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parametros.length; i++) {
                Object parametro = parametros[i];
                if (parametro instanceof Long valor) statement.setLong(i + 1, valor);
                else statement.setString(i + 1, String.valueOf(parametro));
            }
            try (ResultSet rs = statement.executeQuery()) { return rs.next() ? Optional.of(mapear(rs)) : Optional.empty(); }
        }
    }

    private RegistroCertificado mapear(ResultSet rs) throws SQLException {
        long idUsuario = rs.getLong("usuario_id"); boolean usuarioNulo = rs.wasNull();
        long idPessoa = rs.getLong("pessoa_programacao_id"); boolean pessoaNula = rs.wasNull();
        var timestamp = rs.getTimestamp("emitido_em");
        return new RegistroCertificado(rs.getLong("evento_id"), usuarioNulo ? null : idUsuario,
                pessoaNula ? null : idPessoa, rs.getString("tipo"), rs.getInt("carga_horaria_minutos"),
                timestamp == null ? null : timestamp.toInstant(), rs.getString("codigo_verificacao"));
    }
}
