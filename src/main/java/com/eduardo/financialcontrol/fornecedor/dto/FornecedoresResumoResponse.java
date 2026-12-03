package com.eduardo.financialcontrol.fornecedor.dto;

import org.springframework.data.domain.Page;

public record FornecedoresResumoResponse(
        IndicadoresFornecedores indicadores,
        ContagemFornecedores contagem,
        Page<FornecedorResumoResponse> fornecedores
) {}
