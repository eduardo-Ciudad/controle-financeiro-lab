CREATE TABLE grupos_conta (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id     BIGINT       NOT NULL REFERENCES usuarios (id),
    tipo           VARCHAR(10)  NOT NULL,
    descricao      VARCHAR(255) NOT NULL,
    total_parcelas INT,
    ativo          BOOLEAN      NOT NULL DEFAULT TRUE,
    criado_em      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_grupo_tipo CHECK (tipo IN ('PARCELADA', 'MENSAL'))
);

ALTER TABLE contas_pessoais ADD COLUMN categoria VARCHAR(20) NOT NULL DEFAULT 'OUTROS';
ALTER TABLE contas_pessoais ADD COLUMN grupo_id BIGINT REFERENCES grupos_conta (id);
ALTER TABLE contas_pessoais ADD COLUMN numero_parcela INT;
ALTER TABLE contas_pessoais ADD COLUMN valor_pago NUMERIC(15,2);
ALTER TABLE contas_pessoais ADD COLUMN forma_pagamento VARCHAR(20);
ALTER TABLE contas_pessoais ADD COLUMN observacao VARCHAR(255);
ALTER TABLE contas_pessoais ADD CONSTRAINT chk_conta_categoria
    CHECK (categoria IN ('ALUGUEL', 'CONTAS_DA_LOJA', 'IMPOSTOS', 'SERVICOS', 'EQUIPAMENTOS', 'OUTROS'));

CREATE INDEX idx_contas_usuario_vencimento ON contas_pessoais (usuario_id, data_vencimento);
CREATE INDEX idx_contas_grupo ON contas_pessoais (grupo_id) WHERE grupo_id IS NOT NULL;