package com.eduardo.financialcontrol.pessoal.dto;

import com.eduardo.financialcontrol.pessoal.CategoriaConta;
import com.eduardo.financialcontrol.pessoal.ContaPessoal;
import com.eduardo.financialcontrol.pessoal.FormaPagamentoConta;
import com.eduardo.financialcontrol.pessoal.GrupoConta;
import com.eduardo.financialcontrol.pessoal.SituacaoConta;
import com.eduardo.financialcontrol.pessoal.StatusConta;
import com.eduardo.financialcontrol.pessoal.TipoGrupoConta;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ContaPessoalResponse(
        Long id,
        String descricao,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal valor,
        StatusConta status,
        LocalDate dataVencimento,
        LocalDate dataPagamento,
        CategoriaConta categoria,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal valorPago,
        FormaPagamentoConta formaPagamento,
        String observacao,
        SituacaoConta situacao,
        long diasParaVencer,
        Long grupoId,
        TipoGrupoConta tipoGrupo,
        Integer numeroParcela,
        Integer totalParcelas
) {
    public static ContaPessoalResponse de(ContaPessoal c, LocalDate hoje) {
        GrupoConta grupo = c.getGrupo();
        return new ContaPessoalResponse(
                c.getId(), c.getDescricao(), c.getValor(), c.getStatus(), c.getDataVencimento(), c.getDataPagamento(),
                c.getCategoria(), c.getValorPago(), c.getFormaPagamento(), c.getObservacao(),
                SituacaoConta.de(c.getStatus(), c.getDataVencimento(), hoje),
                SituacaoConta.diasAteVencer(c.getDataVencimento(), hoje),
                grupo == null ? null : grupo.getId(),
                grupo == null ? null : grupo.getTipo(),
                c.getNumeroParcela(),
                grupo == null ? null : grupo.getTotalParcelas()
        );
    }
}
