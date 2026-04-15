CREATE TABLE movimentacao_estoque (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    material_id BIGINT NOT NULL,
    usuario_id BIGINT NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    quantidade DECIMAL(12,2) NOT NULL,
    quantidade_anterior DECIMAL(12,2) NOT NULL,
    quantidade_posterior DECIMAL(12,2) NOT NULL,
    observacao VARCHAR(500),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_movimentacao_material FOREIGN KEY (material_id) REFERENCES material(id) ON DELETE RESTRICT,
    CONSTRAINT fk_movimentacao_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON DELETE RESTRICT,
    CONSTRAINT chk_quantidade_positiva CHECK (quantidade > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Indexes for common queries
CREATE INDEX idx_movimentacao_material ON movimentacao_estoque(material_id);
CREATE INDEX idx_movimentacao_usuario ON movimentacao_estoque(usuario_id);
CREATE INDEX idx_movimentacao_created_at ON movimentacao_estoque(created_at DESC);
CREATE INDEX idx_movimentacao_tipo ON movimentacao_estoque(tipo);
