ALTER TABLE produtos ADD COLUMN estoque_minimo NUMERIC(15,3);
ALTER TABLE produtos ADD CONSTRAINT chk_produtos_estoque_minimo CHECK (estoque_minimo >= 0);

ALTER TABLE movimentacao_estoque ADD COLUMN motivo_ajuste VARCHAR(20);
ALTER TABLE movimentacao_estoque ADD COLUMN observacao VARCHAR(255);
ALTER TABLE movimentacao_estoque ADD CONSTRAINT chk_mov_motivo_ajuste
    CHECK (motivo_ajuste IN ('CONTAGEM','AVARIA','BRINDE','USO_INTERNO','OUTRO'));

CREATE INDEX idx_mov_produto_data ON movimentacao_estoque (produto_id, data_competencia DESC, id DESC);