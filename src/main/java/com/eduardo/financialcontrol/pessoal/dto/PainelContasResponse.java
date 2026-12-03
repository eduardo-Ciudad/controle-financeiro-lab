package com.eduardo.financialcontrol.pessoal.dto;

import java.util.List;

public record PainelContasResponse(
        String mes,
        IndicadoresContas indicadores,
        ContagemContas contagem,
        List<ContaPessoalResponse> vencidas,
        List<ContaPessoalResponse> aPagar,
        List<ContaPessoalResponse> pagas
) {}
