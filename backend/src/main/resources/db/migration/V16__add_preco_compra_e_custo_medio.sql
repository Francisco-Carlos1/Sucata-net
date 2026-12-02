-- Preço negociado em cada compra (entrada) e custo médio ponderado do estoque.

-- 1. Preço unitário pago em cada movimentação (preenchido apenas em ENTRADA)
ALTER TABLE movimentacao_estoque
    ADD COLUMN preco_unitario DECIMAL(10,2) NULL;

-- 2. Custo médio ponderado móvel de cada material (4 casas para não acumular arredondamento)
ALTER TABLE material
    ADD COLUMN custo_medio DECIMAL(12,4) NOT NULL DEFAULT 0;

-- 3. Histórico: compras antigas recebem o preço atual do material, que é o mesmo
--    valor que o relatório de compras já usava. Assim nada muda até a próxima compra.
UPDATE movimentacao_estoque m
    JOIN material mat ON mat.id = m.material_id
SET m.preco_unitario = mat.preco
WHERE m.tipo = 'ENTRADA';

-- 4. Com todas as compras antigas ao mesmo preço, o custo médio inicial é esse preço.
UPDATE material SET custo_medio = preco;
