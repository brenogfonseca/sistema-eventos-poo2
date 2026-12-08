-- Somente para bancos locais/de demonstração após aplicar as migrações V1-V14.
-- O usuário admin@evento.local terá a senha de demonstração documentada no README.
BEGIN;

DO $$
BEGIN
    IF current_database() NOT ILIKE '%eventos%' THEN
        RAISE EXCEPTION 'Carga demo bloqueada: banco atual (%) não parece ser do projeto eventos.', current_database();
    END IF;
END $$;

-- Hash PBKDF2-HMAC-SHA256 (210.000 iterações), senha: EventoDemo#2026.
INSERT INTO usuarios (nome, email, senha_hash, perfil, cpf) VALUES
    ('Administrador de Demonstração', 'admin@evento.local', 'pbkdf2-sha256$210000$ZGVtby1zZWVkLXNhbHQwMQ$kIoJhCJqffEmgJxVNrHhDPX-4mWXpabQHJFZTwKjGPM', 'ADMINISTRADOR', '52998224725'),
    ('Organizador Um', 'organizador1@evento.local', 'pbkdf2-sha256$210000$ZGVtby1zZWVkLXNhbHQwMQ$kIoJhCJqffEmgJxVNrHhDPX-4mWXpabQHJFZTwKjGPM', 'USUARIO', '11144477735'),
    ('Organizador Dois', 'organizador2@evento.local', 'pbkdf2-sha256$210000$ZGVtby1zZWVkLXNhbHQwMQ$kIoJhCJqffEmgJxVNrHhDPX-4mWXpabQHJFZTwKjGPM', 'USUARIO', '93541134780'),
    ('Colaborador Portaria', 'colaborador@evento.local', 'pbkdf2-sha256$210000$ZGVtby1zZWVkLXNhbHQwMQ$kIoJhCJqffEmgJxVNrHhDPX-4mWXpabQHJFZTwKjGPM', 'USUARIO', '01234567890'),
    ('Ana Participante Elegível', 'ana@evento.local', 'pbkdf2-sha256$210000$ZGVtby1zZWVkLXNhbHQwMQ$kIoJhCJqffEmgJxVNrHhDPX-4mWXpabQHJFZTwKjGPM', 'USUARIO', '16899535009'),
    ('Bruno Participante Parcial', 'bruno@evento.local', 'pbkdf2-sha256$210000$ZGVtby1zZWVkLXNhbHQwMQ$kIoJhCJqffEmgJxVNrHhDPX-4mWXpabQHJFZTwKjGPM', 'USUARIO', '23456789092'),
    ('Caio Sem CPF', 'caio@evento.local', 'pbkdf2-sha256$210000$ZGVtby1zZWVkLXNhbHQwMQ$kIoJhCJqffEmgJxVNrHhDPX-4mWXpabQHJFZTwKjGPM', 'USUARIO', NULL),
    ('Dora Não Inscrita', 'dora@evento.local', 'pbkdf2-sha256$210000$ZGVtby1zZWVkLXNhbHQwMQ$kIoJhCJqffEmgJxVNrHhDPX-4mWXpabQHJFZTwKjGPM', 'USUARIO', '39053344705'),
    ('Elias Participante', 'elias@evento.local', 'pbkdf2-sha256$210000$ZGVtby1zZWVkLXNhbHQwMQ$kIoJhCJqffEmgJxVNrHhDPX-4mWXpabQHJFZTwKjGPM', 'USUARIO', '12345678909'),
    ('Fabiola Participante', 'fabiola@evento.local', 'pbkdf2-sha256$210000$ZGVtby1zZWVkLXNhbHQwMQ$kIoJhCJqffEmgJxVNrHhDPX-4mWXpabQHJFZTwKjGPM', 'USUARIO', '98765432100')
ON CONFLICT (email) DO UPDATE SET
    nome = EXCLUDED.nome,
    senha_hash = EXCLUDED.senha_hash,
    perfil = EXCLUDED.perfil,
    cpf = EXCLUDED.cpf;

INSERT INTO locais (nome)
SELECT v.nome FROM (VALUES ('Auditório Central Demo'), ('Laboratório Demo'), ('Sala Simultânea Demo')) v(nome)
WHERE NOT EXISTS (SELECT 1 FROM locais l WHERE lower(l.nome) = lower(v.nome));

-- Os quatro eventos mostram publicado, encerrado, rascunho e inscrição sem escolha de atividades.
INSERT INTO eventos (titulo, descricao, inicio, fim, capacidade_maxima, inscricoes_abertas, deletado,
    certificado, frequencia_minima, modalidade, status, fuso_horario, prazo_cancelamento,
    criterio_frequencia_certificado, frequencia_minima_minutos, modo_carga_horaria_certificado,
    carga_horaria_fixa_minutos, modo_inscricao, controla_vagas_evento)
SELECT v.titulo, v.descricao, v.inicio, v.fim, v.capacidade, v.abertas, 0, v.certificado,
    v.percentual, v.modalidade, v.status, 'America/Sao_Paulo', NULL, v.criterio,
    v.minutos, v.modo_carga, v.fixa, v.modo_inscricao, 1
FROM (VALUES
    ('DEMO CA-01..CA-08 - Evento publicado', 'Demonstração de programação, inscrição, QR, frequência, avaliação e certificado.', '2027-07-20T08:00:00', '2027-07-21T18:00:00', 200, 1, 1, 75, 'HIBRIDO', 'PUBLICADO', 'PERCENTUAL', 0, 'DINAMICA', 0, 'ESCOLHA_ATIVIDADES'),
    ('DEMO CA-05..CA-08 - Evento encerrado', 'Demonstração histórica com presenças, correções, avaliação e certificados.', '2026-10-10T08:00:00', '2026-10-11T18:00:00', 100, 0, 1, 75, 'PRESENCIAL', 'ENCERRADO', 'HORAS', 300, 'DINAMICA', 0, 'ESCOLHA_ATIVIDADES'),
    ('DEMO RN-04 - Evento rascunho', 'Evento privado de demonstração para validar restrição de visibilidade.', '2027-08-01T08:00:00', '2027-08-01T18:00:00', 50, 0, 0, 75, 'ONLINE', 'RASCUNHO', 'PERCENTUAL', 0, 'FIXA', 240, 'ESCOLHA_ATIVIDADES'),
    ('DEMO RF-13 - Inscrição apenas no evento', 'Evento publicado que não exige seleção prévia de atividade.', '2027-09-01T08:00:00', '2027-09-02T18:00:00', 100, 1, 1, 50, 'ONLINE', 'PUBLICADO', 'PERCENTUAL', 0, 'DINAMICA', 0, 'APENAS_EVENTO')
) AS v(titulo, descricao, inicio, fim, capacidade, abertas, certificado, percentual, modalidade,
       status, criterio, minutos, modo_carga, fixa, modo_inscricao)
WHERE NOT EXISTS (SELECT 1 FROM eventos e WHERE e.titulo = v.titulo);

INSERT INTO vinculos_organizadores (usuario_id, evento_id, criador_principal)
SELECT u.id, e.id, 1 FROM usuarios u CROSS JOIN eventos e
WHERE u.email = 'organizador1@evento.local'
  AND e.titulo IN ('DEMO CA-01..CA-08 - Evento publicado', 'DEMO CA-05..CA-08 - Evento encerrado', 'DEMO RN-04 - Evento rascunho', 'DEMO RF-13 - Inscrição apenas no evento')
ON CONFLICT (usuario_id, evento_id) DO UPDATE SET criador_principal = EXCLUDED.criador_principal;

INSERT INTO vinculos_organizadores (usuario_id, evento_id, criador_principal)
SELECT u.id, e.id, 0 FROM usuarios u CROSS JOIN eventos e
WHERE u.email = 'organizador2@evento.local'
  AND e.titulo IN ('DEMO CA-01..CA-08 - Evento publicado', 'DEMO CA-05..CA-08 - Evento encerrado')
ON CONFLICT (usuario_id, evento_id) DO NOTHING;

INSERT INTO categorias (evento_id, nome)
SELECT e.id, v.nome FROM eventos e CROSS JOIN (VALUES ('Tecnologia'), ('Formação')) v(nome)
WHERE e.titulo = 'DEMO CA-01..CA-08 - Evento publicado'
ON CONFLICT DO NOTHING;

INSERT INTO trilhas (evento_id, nome, descricao)
SELECT e.id, v.nome, v.descricao FROM eventos e CROSS JOIN (VALUES
    ('Desenvolvimento', 'Atividades práticas e técnicas.'), ('Gestão', 'Organização e processos.')
) v(nome, descricao)
WHERE e.titulo = 'DEMO CA-01..CA-08 - Evento publicado'
ON CONFLICT DO NOTHING;

INSERT INTO atividades (nome, evento_id, local_id, local_nome, hora_inicio, hora_fim, data,
    controla_vagas, vagas, capacidade_total, tipo, tipo_frequencia, trilha_id, trilha_nome,
    trilha_evento_id, categoria_id, descricao, metodo_identificacao_checkin)
SELECT v.nome, e.id, l.id, l.nome, v.inicio, v.fim, v.data, 1, v.capacidade, v.capacidade,
    v.tipo, v.frequencia, NULL, v.trilha, t.id, c.id, v.descricao, v.metodo
FROM eventos e
CROSS JOIN (VALUES
    ('Palestra de abertura - QR', '2027-07-20', '09:00', '12:00', 2, 'Palestra', 'CHECKIN', 'Desenvolvimento', 'Tecnologia', 'Presença por check-in único via QR.', 'QR', 'Auditório Central Demo'),
    ('Atividade simultânea em outra sala', '2027-07-20', '09:00', '12:00', 30, 'Mesa-redonda', 'CHECKIN', 'Gestão', 'Formação', 'Ocorre simultaneamente em outro espaço.', 'NOME_CPF', 'Sala Simultânea Demo'),
    ('Atividade simultânea no mesmo local - aviso', '2027-07-20', '09:00', '12:00', 20, 'Oficina', 'CHECKIN', 'Desenvolvimento', 'Tecnologia', 'Demonstra o aviso não bloqueante de conflito de local e horário.', 'QR', 'Auditório Central Demo'),
    ('Oficina - entrada e saída', '2027-07-20', '13:00', '15:00', 40, 'Oficina', 'ENTRADA_SAIDA', 'Desenvolvimento', 'Tecnologia', 'Exige marcação de entrada e saída.', 'NOME_CPF', 'Laboratório Demo'),
    ('Minicurso - validação manual', '2027-07-21', '09:00', '12:00', 40, 'Minicurso', 'MANUAL', 'Gestão', 'Formação', 'Presença validada manualmente pelo organizador.', 'NOME_CPF', 'Auditório Central Demo'),
    ('Atividade lotada - capacidade 1', '2027-07-21', '13:00', '15:00', 1, 'Palestra', 'CHECKIN', 'Gestão', 'Tecnologia', 'Demonstra controle de vagas e atividade esgotada.', 'QR', 'Sala Simultânea Demo')
) v(nome, data, inicio, fim, capacidade, tipo, frequencia, trilha, categoria, descricao, metodo, local_nome)
JOIN locais l ON l.nome = v.local_nome
LEFT JOIN trilhas t ON t.evento_id = e.id AND t.nome = v.trilha
LEFT JOIN categorias c ON c.evento_id = e.id AND c.nome = v.categoria
WHERE e.titulo = 'DEMO CA-01..CA-08 - Evento publicado'
  AND NOT EXISTS (SELECT 1 FROM atividades a WHERE a.evento_id = e.id AND a.nome = v.nome);

INSERT INTO atividades (nome, evento_id, local_id, local_nome, hora_inicio, hora_fim, data,
    controla_vagas, vagas, capacidade_total, tipo, tipo_frequencia, trilha_id, trilha_nome,
    trilha_evento_id, categoria_id, descricao, metodo_identificacao_checkin)
SELECT v.nome, e.id, l.id, l.nome, v.inicio, v.fim, v.data, 1, 50, 50, v.tipo, v.frequencia,
    NULL, v.trilha, NULL, NULL, v.descricao, 'NOME_CPF'
FROM eventos e
CROSS JOIN (VALUES
    ('Conferência de abertura - demonstração histórica', '2026-10-10', '09:00', '12:00', 'Palestra', 'CHECKIN', 'Conferência', 'Check-in validado.'),
    ('Painel de pesquisa - demonstração histórica', '2026-10-10', '13:00', '15:00', 'Mesa-redonda', 'ENTRADA_SAIDA', 'Painel', 'Entrada e saída registradas.'),
    ('Oficina aplicada - demonstração histórica', '2026-10-11', '09:00', '11:00', 'Oficina', 'MANUAL', 'Oficina', 'Correções do organizador registradas no histórico.')
) v(nome, data, inicio, fim, tipo, frequencia, trilha, descricao)
JOIN locais l ON l.nome = 'Auditório Central Demo'
WHERE e.titulo = 'DEMO CA-05..CA-08 - Evento encerrado'
  AND NOT EXISTS (SELECT 1 FROM atividades a WHERE a.evento_id = e.id AND a.nome = v.nome);

-- O modo APENAS_EVENTO também precisa de uma atividade para registrar presença.
INSERT INTO atividades (nome, evento_id, local_nome, hora_inicio, hora_fim, data,
    controla_vagas, vagas, capacidade_total, tipo, tipo_frequencia, metodo_identificacao_checkin)
SELECT 'Atividade vinculada no check-in', e.id, 'Auditório Central Demo', '09:00', '11:00',
       '2027-09-01', 1, 100, 100, 'Palestra', 'CHECKIN', 'QR'
FROM eventos e
WHERE e.titulo = 'DEMO RF-13 - Inscrição apenas no evento'
  AND NOT EXISTS (SELECT 1 FROM atividades a WHERE a.evento_id = e.id
      AND a.nome = 'Atividade vinculada no check-in');

INSERT INTO pessoas_programacao (nome, organizacao, biografia, foto_url, email)
SELECT 'Dra. Helena Exemplo', 'UEG', 'Pesquisadora convidada para a demonstração.', 'https://example.org/helena.jpg', 'helena@evento.local'
WHERE NOT EXISTS (SELECT 1 FROM pessoas_programacao p WHERE p.email = 'helena@evento.local');

INSERT INTO atividade_pessoas (atividade_id, pessoa_id, papel)
SELECT a.id, p.id, 'PALESTRANTE' FROM atividades a CROSS JOIN pessoas_programacao p
JOIN eventos e ON e.id = a.evento_id
WHERE e.titulo IN ('DEMO CA-01..CA-08 - Evento publicado', 'DEMO CA-05..CA-08 - Evento encerrado')
  AND a.nome IN ('Palestra de abertura - QR', 'Conferência de abertura - demonstração histórica')
  AND p.email = 'helena@evento.local'
ON CONFLICT DO NOTHING;

INSERT INTO vinculos_colaboradores (usuario_id, atividade_id)
SELECT u.id, a.id FROM usuarios u CROSS JOIN atividades a
JOIN eventos e ON e.id = a.evento_id
WHERE u.email = 'colaborador@evento.local'
  AND e.titulo = 'DEMO CA-01..CA-08 - Evento publicado'
  AND a.nome IN ('Palestra de abertura - QR', 'Oficina - entrada e saída')
ON CONFLICT DO NOTHING;

-- Inscrição no evento vem antes da escolha de atividades.
INSERT INTO inscricoes_evento (evento_id, usuario_id, cancelada)
SELECT e.id, u.id, 0 FROM eventos e CROSS JOIN usuarios u
WHERE e.titulo IN ('DEMO CA-01..CA-08 - Evento publicado', 'DEMO CA-05..CA-08 - Evento encerrado', 'DEMO RF-13 - Inscrição apenas no evento')
  AND u.email IN ('ana@evento.local', 'bruno@evento.local', 'caio@evento.local', 'elias@evento.local', 'fabiola@evento.local')
ON CONFLICT (evento_id, usuario_id) DO UPDATE SET cancelada = 0;

INSERT INTO inscricoes (atividade_id, usuario_id, cancelada, inscricao_evento_id)
SELECT a.id, u.id, 0, ie.id
FROM eventos e
JOIN atividades a ON a.evento_id = e.id
JOIN usuarios u ON u.email IN ('ana@evento.local', 'bruno@evento.local', 'caio@evento.local', 'elias@evento.local', 'fabiola@evento.local')
JOIN inscricoes_evento ie ON ie.evento_id = e.id AND ie.usuario_id = u.id AND ie.cancelada = 0
WHERE (e.titulo = 'DEMO CA-01..CA-08 - Evento publicado' AND (
          (a.nome = 'Palestra de abertura - QR' AND u.email IN ('ana@evento.local', 'bruno@evento.local'))
       OR (a.nome = 'Atividade simultânea em outra sala' AND u.email = 'caio@evento.local')
       OR (a.nome = 'Oficina - entrada e saída' AND u.email IN ('ana@evento.local', 'bruno@evento.local'))
       OR (a.nome = 'Minicurso - validação manual' AND u.email IN ('ana@evento.local', 'bruno@evento.local'))
       OR (a.nome = 'Atividade lotada - capacidade 1' AND u.email = 'elias@evento.local')))
   OR (e.titulo = 'DEMO CA-05..CA-08 - Evento encerrado' AND u.email IN ('ana@evento.local', 'bruno@evento.local', 'caio@evento.local')
       AND a.nome IN ('Conferência de abertura - demonstração histórica', 'Painel de pesquisa - demonstração histórica', 'Oficina aplicada - demonstração histórica'))
ON CONFLICT DO NOTHING;

-- Recalcula saldo a partir das inscrições ativas, sem ultrapassar a capacidade.
UPDATE atividades a SET vagas = GREATEST(0, a.capacidade_total - (
    SELECT COUNT(*) FROM inscricoes i WHERE i.atividade_id = a.id AND i.cancelada = 0
)) WHERE a.controla_vagas = 1 AND a.evento_id IN (SELECT id FROM eventos WHERE titulo LIKE 'DEMO %');

-- Presenças históricas: Ana é elegível; Bruno fica abaixo do limite por horas.
INSERT INTO frequencias (data_hora, origem, responsavel_id, presente, inscricao_id, tipo)
SELECT v.data_hora::timestamptz, v.origem, org.id, v.presente, i.id, v.tipo
FROM (VALUES
    ('DEMO CA-05..CA-08 - Evento encerrado', 'Conferência de abertura - demonstração histórica', 'ana@evento.local', '2026-10-10T09:00:00-03:00', 'BUSCA_CHECKIN', 1, 'CHECKIN'),
    ('DEMO CA-05..CA-08 - Evento encerrado', 'Conferência de abertura - demonstração histórica', 'bruno@evento.local', '2026-10-10T09:01:00-03:00', 'BUSCA_CHECKIN', 1, 'CHECKIN'),
    ('DEMO CA-05..CA-08 - Evento encerrado', 'Painel de pesquisa - demonstração histórica', 'ana@evento.local', '2026-10-10T13:00:00-03:00', 'BUSCA_ENTRADA', 1, 'ENTRADA_SAIDA'),
    ('DEMO CA-05..CA-08 - Evento encerrado', 'Painel de pesquisa - demonstração histórica', 'ana@evento.local', '2026-10-10T15:00:00-03:00', 'BUSCA_SAIDA', 1, 'ENTRADA_SAIDA'),
    ('DEMO CA-05..CA-08 - Evento encerrado', 'Painel de pesquisa - demonstração histórica', 'bruno@evento.local', '2026-10-10T13:01:00-03:00', 'BUSCA_ENTRADA', 1, 'ENTRADA_SAIDA'),
    ('DEMO CA-05..CA-08 - Evento encerrado', 'Oficina aplicada - demonstração histórica', 'ana@evento.local', '2026-10-11T09:00:00-03:00', 'CORRECAO_ORGANIZADOR', 1, 'MANUAL'),
    ('DEMO CA-05..CA-08 - Evento encerrado', 'Oficina aplicada - demonstração histórica', 'bruno@evento.local', '2026-10-11T09:05:00-03:00', 'CORRECAO_ORGANIZADOR', 0, 'MANUAL')
) v(evento_titulo, atividade_nome, participante_email, data_hora, origem, presente, tipo)
JOIN eventos e ON e.titulo = v.evento_titulo
JOIN atividades a ON a.evento_id = e.id AND a.nome = v.atividade_nome
JOIN usuarios u ON u.email = v.participante_email
JOIN inscricoes i ON i.atividade_id = a.id AND i.usuario_id = u.id AND i.cancelada = 0
LEFT JOIN usuarios org ON org.email = 'organizador1@evento.local'
WHERE NOT EXISTS (SELECT 1 FROM frequencias f WHERE f.inscricao_id = i.id AND f.origem = v.origem AND f.tipo = v.tipo);

INSERT INTO questionarios (atividade_id, titulo, anonimo, publicado, permite_edicao)
SELECT a.id, v.titulo, v.anonimo, 1, 0 FROM atividades a JOIN eventos e ON e.id = a.evento_id
CROSS JOIN (VALUES
    ('Conferência de abertura - demonstração histórica', 'Avaliação anônima de demonstração', 1),
    ('Painel de pesquisa - demonstração histórica', 'Avaliação identificada de demonstração', 0)
) v(atividade_nome, titulo, anonimo)
WHERE e.titulo = 'DEMO CA-05..CA-08 - Evento encerrado' AND a.nome = v.atividade_nome
ON CONFLICT (atividade_id) DO UPDATE SET titulo = EXCLUDED.titulo, anonimo = EXCLUDED.anonimo,
    publicado = EXCLUDED.publicado, permite_edicao = EXCLUDED.permite_edicao;

INSERT INTO questoes (enunciado, tipo, questionario_id, opcoes, escala_minima, escala_maxima)
SELECT 'Como você avalia esta atividade?', 'ESCALA_NUMERICA', q.id, NULL, 1, 5
FROM questionarios q WHERE q.titulo IN ('Avaliação anônima de demonstração', 'Avaliação identificada de demonstração')
  AND NOT EXISTS (SELECT 1 FROM questoes x WHERE x.questionario_id = q.id);

INSERT INTO respostas (questao_id, usuario_id, valor)
SELECT qn.id, u.id, v.valor FROM questoes qn
JOIN questionarios q ON q.id = qn.questionario_id
CROSS JOIN (VALUES ('ana@evento.local', '5'), ('bruno@evento.local', '3')) v(email, valor)
JOIN usuarios u ON u.email = v.email
WHERE q.titulo = 'Avaliação anônima de demonstração'
ON CONFLICT (questao_id, usuario_id) DO NOTHING;

INSERT INTO respostas (questao_id, usuario_id, valor)
SELECT qn.id, u.id, '4' FROM questoes qn
JOIN questionarios q ON q.id = qn.questionario_id
JOIN usuarios u ON u.email = 'ana@evento.local'
WHERE q.titulo = 'Avaliação identificada de demonstração'
ON CONFLICT (questao_id, usuario_id) DO NOTHING;

INSERT INTO certificados (evento_id, usuario_id, tipo, carga_horaria_minutos, arquivo_nome, codigo_verificacao)
SELECT e.id, u.id, 'PARTICIPANTE', 420, 'certificado-demo-ana.pdf', 'UEG-DEMA-2345-ABCD'
FROM eventos e CROSS JOIN usuarios u
WHERE e.titulo = 'DEMO CA-05..CA-08 - Evento encerrado' AND u.email = 'ana@evento.local'
ON CONFLICT (evento_id, usuario_id, tipo) WHERE usuario_id IS NOT NULL DO NOTHING;

INSERT INTO certificados (evento_id, pessoa_programacao_id, tipo, carga_horaria_minutos, arquivo_nome, codigo_verificacao)
SELECT e.id, p.id, 'PALESTRANTE', 180, 'certificado-demo-palestrante.pdf', 'UEG-HELE-6789-WXYZ'
FROM eventos e CROSS JOIN pessoas_programacao p
WHERE e.titulo = 'DEMO CA-05..CA-08 - Evento encerrado' AND p.email = 'helena@evento.local'
ON CONFLICT (evento_id, pessoa_programacao_id, tipo) WHERE pessoa_programacao_id IS NOT NULL DO NOTHING;

-- Exemplo de outbox: demonstra falha sem bloquear a emissão local do arquivo.
UPDATE certificados SET email_enviado = FALSE, email_destino = 'ana@evento.local',
    email_erro = 'Demonstração: SMTP não configurado.'
WHERE codigo_verificacao = 'UEG-DEMA-2345-ABCD';

COMMIT;
