-- V55: optimistic lock column for maintenances. Existing rows start at version 0.
ALTER TABLE manutencoes_equipamento ADD COLUMN versao BIGINT NOT NULL DEFAULT 0;
