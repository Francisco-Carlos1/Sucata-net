-- Correção de item de compra: a entrada antiga fica marcada como substituída (sai do comprovante
-- e dos relatórios) e as movimentações geradas pela correção ficam identificadas.

ALTER TABLE movimentacao_estoque
    ADD COLUMN substituida BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN correcao BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE compra
    ADD COLUMN corrigida_em DATETIME NULL,
    ADD COLUMN corrigida_por_id BIGINT NULL,
    ADD CONSTRAINT fk_compra_corrigida_por FOREIGN KEY (corrigida_por_id) REFERENCES usuario(id) ON DELETE RESTRICT;
