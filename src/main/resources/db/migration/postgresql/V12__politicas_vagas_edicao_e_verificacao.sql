ALTER TABLE eventos
    ADD COLUMN modo_inscricao TEXT NOT NULL DEFAULT 'ESCOLHA_ATIVIDADES'
        CHECK (modo_inscricao IN ('ESCOLHA_ATIVIDADES', 'APENAS_EVENTO')),
    ADD COLUMN controla_vagas_evento INTEGER NOT NULL DEFAULT 1
        CHECK (controla_vagas_evento IN (0, 1));

ALTER TABLE atividades
    ADD COLUMN capacidade_total INTEGER NOT NULL DEFAULT 0;

UPDATE atividades a
SET capacidade_total = CASE
    WHEN a.controla_vagas = 1 THEN GREATEST(1, a.vagas + (
        SELECT COUNT(*) FROM inscricoes i
        WHERE i.atividade_id = a.id AND i.cancelada = 0
    ))
    ELSE GREATEST(0, a.vagas)
END;

ALTER TABLE atividades
    ADD CONSTRAINT ck_atividade_capacidade_vagas
    CHECK (controla_vagas = 0 OR (capacidade_total > 0 AND vagas BETWEEN 0 AND capacidade_total));

ALTER TABLE questionarios
    ADD COLUMN permite_edicao INTEGER NOT NULL DEFAULT 0
        CHECK (permite_edicao IN (0, 1));

ALTER TABLE certificados
    ADD COLUMN codigo_verificacao TEXT;

CREATE UNIQUE INDEX uq_certificado_codigo_verificacao
    ON certificados(codigo_verificacao)
    WHERE codigo_verificacao IS NOT NULL;
