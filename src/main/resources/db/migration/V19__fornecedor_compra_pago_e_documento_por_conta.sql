ALTER TABLE lancamentos_fornecedor ADD COLUMN compra_id BIGINT REFERENCES lancamentos_fornecedor (id);
CREATE INDEX idx_lancfor_compra ON lancamentos_fornecedor (compra_id) WHERE compra_id IS NOT NULL;

DROP INDEX uk_fornecedores_documento;
CREATE UNIQUE INDEX uk_fornecedores_usuario_documento ON fornecedores (usuario_id, documento) WHERE documento IS NOT NULL;