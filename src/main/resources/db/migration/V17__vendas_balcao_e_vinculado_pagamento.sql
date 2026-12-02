ALTER TABLE clientes ADD COLUMN balcao BOOLEAN NOT NULL DEFAULT FALSE;
CREATE UNIQUE INDEX uk_clientes_balcao ON clientes (usuario_id) WHERE balcao;

ALTER TABLE lancamentos ADD COLUMN venda_id BIGINT REFERENCES lancamentos (id);
CREATE INDEX idx_lancamentos_venda ON lancamentos (venda_id) WHERE venda_id IS NOT NULL;