-- Compras: agrupam as entradas de estoque de uma mesma negociação com o vendedor,
-- com forma e situação do pagamento. Compras não são apagadas, só canceladas.

CREATE TABLE compra (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    vendedor_nome VARCHAR(120) NULL,
    chave_pix VARCHAR(140) NULL,
    forma_pagamento VARCHAR(20) NOT NULL,
    status_pagamento VARCHAR(20) NOT NULL,
    valor_total DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    observacao VARCHAR(500) NULL,
    usuario_id BIGINT NOT NULL,
    pago_em DATETIME NULL,
    cancelada BOOLEAN NOT NULL DEFAULT FALSE,
    cancelada_em DATETIME NULL,
    cancelada_por_id BIGINT NULL,
    motivo_cancelamento VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_compra_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON DELETE RESTRICT,
    CONSTRAINT fk_compra_cancelada_por FOREIGN KEY (cancelada_por_id) REFERENCES usuario(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_compra_created_at ON compra(created_at);
CREATE INDEX idx_compra_status ON compra(status_pagamento, cancelada);

-- Cada entrada (e o estorno de um cancelamento) aponta para a sua compra
ALTER TABLE movimentacao_estoque
    ADD COLUMN compra_id BIGINT NULL,
    ADD CONSTRAINT fk_movimentacao_compra FOREIGN KEY (compra_id) REFERENCES compra(id) ON DELETE RESTRICT;

CREATE INDEX idx_movimentacao_compra ON movimentacao_estoque(compra_id);

-- Materiais usados no controle de compras da Clara Metais. Os que já existem
-- (comparação sem diferenciar maiúsculas e acentos) ficam como estão.
INSERT IGNORE INTO material (nome, unidade_medida, quantidade_atual, estoque_minimo, ativo, preco, custo_medio, created_at, updated_at) VALUES
    ('Cobre mel',     'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Cobre misto',   'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Metal',         'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Bateria',       'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Bloco limpo',   'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Bloco sujo',    'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Chaparia',      'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Chumbo',        'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Ferro',         'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Fio com capa',  'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Inox',          'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Inox ferroso',  'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Latinha',       'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Magnésio',      'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Panela limpa',  'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Perfil limpo',  'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Perfil misto',  'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
    ('Zamac',         'KG', 0, 0, TRUE, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP());
