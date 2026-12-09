-- Data da compra (permite lançar uma compra de dias anteriores) e quem marcou como paga.

ALTER TABLE compra
    ADD COLUMN data_compra DATETIME NULL,
    ADD COLUMN pago_por_id BIGINT NULL,
    ADD CONSTRAINT fk_compra_pago_por FOREIGN KEY (pago_por_id) REFERENCES usuario(id) ON DELETE RESTRICT;

-- Compras já registradas: a data da compra é a do registro
UPDATE compra SET data_compra = created_at WHERE data_compra IS NULL;

ALTER TABLE compra MODIFY COLUMN data_compra DATETIME NOT NULL;

CREATE INDEX idx_compra_data_compra ON compra(data_compra);
