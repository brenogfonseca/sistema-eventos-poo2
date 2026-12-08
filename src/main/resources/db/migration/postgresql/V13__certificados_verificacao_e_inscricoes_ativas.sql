ALTER TABLE certificados
    ADD COLUMN email_enviado BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN email_enviado_em TIMESTAMPTZ,
    ADD COLUMN email_destino TEXT,
    ADD COLUMN email_erro TEXT;

