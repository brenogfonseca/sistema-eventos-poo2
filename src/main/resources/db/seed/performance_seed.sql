-- Carga sintética local para RNF-10: 500 participantes, 100 atividades e 500 inscrições.
-- Executar apenas depois das migrações V1-V14 e em banco de desenvolvimento.
BEGIN;
DO $$
BEGIN
    IF current_database() NOT ILIKE '%eventos%' THEN
        RAISE EXCEPTION 'Carga de desempenho bloqueada: banco atual (%) não parece ser do projeto eventos.', current_database();
    END IF;
END $$;

INSERT INTO eventos (titulo, descricao, inicio, fim, capacidade_maxima, inscricoes_abertas, deletado,
    certificado, frequencia_minima, modalidade, status, fuso_horario, criterio_frequencia_certificado,
    frequencia_minima_minutos, modo_carga_horaria_certificado, carga_horaria_fixa_minutos,
    modo_inscricao, controla_vagas_evento)
SELECT 'PERF RNF-10 - 500 participantes e 100 atividades',
       'Dados sintéticos para medir consultas em lote, check-in e relatórios.',
       '2027-05-20T08:00:00', '2027-05-29T18:00:00', 1000, 1, 0, 1, 50,
       'PRESENCIAL', 'PUBLICADO', 'America/Sao_Paulo', 'PERCENTUAL', 0, 'DINAMICA', 0,
       'ESCOLHA_ATIVIDADES', 1
WHERE NOT EXISTS (SELECT 1 FROM eventos WHERE titulo = 'PERF RNF-10 - 500 participantes e 100 atividades');

INSERT INTO usuarios (nome, email, senha_hash, perfil)
SELECT 'Participante Performance ' || lpad(g.n::text, 4, '0'),
       'perf' || lpad(g.n::text, 4, '0') || '@evento.local',
       'pbkdf2-sha256$210000$ZGVtby1zZWVkLXNhbHQwMQ$kIoJhCJqffEmgJxVNrHhDPX-4mWXpabQHJFZTwKjGPM',
       'USUARIO'
FROM generate_series(1, 500) AS g(n)
ON CONFLICT (email) DO NOTHING;

INSERT INTO atividades (nome, evento_id, local_nome, hora_inicio, hora_fim, data, controla_vagas,
    vagas, capacidade_total, tipo, tipo_frequencia, trilha_nome, metodo_identificacao_checkin)
SELECT 'Atividade performance ' || lpad(g.n::text, 3, '0'), e.id, 'Sala Performance',
       to_char(time '08:00' + (((g.n - 1) % 10) * interval '1 hour'), 'HH24:MI'),
       to_char(time '08:50' + (((g.n - 1) % 10) * interval '1 hour'), 'HH24:MI'),
       to_char(date '2027-05-20' + ((g.n - 1) / 10), 'YYYY-MM-DD'), 1,
       CASE WHEN g.n = 1 THEN 500 ELSE 500 END, 500, 'Oficina', 'CHECKIN', 'Performance', 'NOME_CPF'
FROM eventos e CROSS JOIN generate_series(1, 100) AS g(n)
WHERE e.titulo = 'PERF RNF-10 - 500 participantes e 100 atividades'
  AND NOT EXISTS (SELECT 1 FROM atividades a WHERE a.evento_id = e.id
      AND a.nome = 'Atividade performance ' || lpad(g.n::text, 3, '0'));

INSERT INTO inscricoes_evento (evento_id, usuario_id, cancelada)
SELECT e.id, u.id, 0 FROM eventos e JOIN usuarios u ON u.email LIKE 'perf%@evento.local'
WHERE e.titulo = 'PERF RNF-10 - 500 participantes e 100 atividades'
ON CONFLICT (evento_id, usuario_id) DO NOTHING;

INSERT INTO inscricoes (atividade_id, usuario_id, cancelada, inscricao_evento_id)
SELECT a.id, u.id, 0, ie.id
FROM eventos e JOIN atividades a ON a.evento_id = e.id
JOIN usuarios u ON u.email LIKE 'perf%@evento.local'
JOIN inscricoes_evento ie ON ie.evento_id = e.id AND ie.usuario_id = u.id AND ie.cancelada = 0
WHERE e.titulo = 'PERF RNF-10 - 500 participantes e 100 atividades'
  AND a.nome = 'Atividade performance 001'
ON CONFLICT DO NOTHING;

UPDATE atividades a SET vagas = GREATEST(0, a.capacidade_total - (
    SELECT COUNT(*) FROM inscricoes i WHERE i.atividade_id = a.id AND i.cancelada = 0
)) WHERE a.evento_id = (SELECT id FROM eventos WHERE titulo = 'PERF RNF-10 - 500 participantes e 100 atividades');

INSERT INTO frequencias (data_hora, origem, responsavel_id, presente, inscricao_id, tipo)
SELECT '2027-05-20 08:05:00-03:00'::timestamptz, 'BUSCA_CHECKIN', NULL, 1, i.id, 'CHECKIN'
FROM eventos e JOIN inscricoes_evento ie ON ie.evento_id = e.id
JOIN inscricoes i ON i.inscricao_evento_id = ie.id AND i.cancelada = 0
JOIN usuarios u ON u.id = ie.usuario_id
WHERE e.titulo = 'PERF RNF-10 - 500 participantes e 100 atividades'
  AND i.atividade_id = (SELECT id FROM atividades WHERE evento_id = e.id AND nome = 'Atividade performance 001')
  AND mod(substring(u.email from 5 for 4)::integer, 2) = 0
  AND NOT EXISTS (SELECT 1 FROM frequencias f WHERE f.inscricao_id = i.id AND f.origem = 'BUSCA_CHECKIN');

COMMIT;
