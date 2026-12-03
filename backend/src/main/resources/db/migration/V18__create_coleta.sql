-- Coletas de material a fazer no endereço do cliente.

CREATE TABLE coleta (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    rua VARCHAR(150) NOT NULL,
    numero VARCHAR(20) NOT NULL,
    bairro VARCHAR(100) NOT NULL,
    telefone VARCHAR(20) NOT NULL,
    observacao VARCHAR(500) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDENTE',
    realizada_em DATETIME NULL,
    usuario_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_coleta_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_coleta_status ON coleta(status, created_at);
