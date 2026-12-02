package com.eduardo.financialcontrol.lancamento.dto;

import java.util.List;

public record VendasDoMesResponse(String mes, TotaisVendas totais, List<VendaResumo> vendas) {}
