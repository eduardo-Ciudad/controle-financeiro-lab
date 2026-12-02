package com.eduardo.financialcontrol.estoque;

import com.eduardo.financialcontrol.estoque.dto.MovimentacaoEstoqueLinha;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class ExtratoEstoque {

    private ExtratoEstoque() {
    }

    public static List<MovimentacaoEstoqueLinha> montar(List<? extends MovimentacaoEstoqueView> pagina,
                                                        BigDecimal saldoAtual,
                                                        BigDecimal somaDosMaisRecentes) {
        BigDecimal saldo = valorOuZero(saldoAtual).subtract(valorOuZero(somaDosMaisRecentes));
        List<MovimentacaoEstoqueLinha> linhas = new ArrayList<>();
        for (MovimentacaoEstoqueView mov : pagina) {
            TipoMovimentacao tipo = TipoMovimentacao.valueOf(mov.getTipo());
            OrigemMovimentacao origem = OrigemMovimentacao.valueOf(mov.getOrigem());
            BigDecimal comSinal = tipo == TipoMovimentacao.ENTRADA ? mov.getQuantidade() : mov.getQuantidade().negate();
            linhas.add(new MovimentacaoEstoqueLinha(
                    mov.getId(), mov.getData(), tipo, origem, comSinal, descricaoOrigem(origem, mov), saldo));
            saldo = saldo.subtract(comSinal);
        }
        return linhas;
    }

    static String descricaoOrigem(OrigemMovimentacao origem, MovimentacaoEstoqueView mov) {
        if (origem == OrigemMovimentacao.AJUSTE) {
            return descricaoAjuste(mov.getMotivoAjuste(), mov.getObservacao());
        }
        if (mov.getClienteNome() != null) {
            return mov.getClienteNome();
        }
        return mov.getFornecedorNome();
    }

    private static String descricaoAjuste(String motivo, String observacao) {
        boolean temObservacao = observacao != null && !observacao.isBlank();
        if (motivo == null || MotivoAjuste.valueOf(motivo) == MotivoAjuste.OUTRO) {
            return temObservacao ? observacao.trim() : "Ajuste manual";
        }
        String rotulo = MotivoAjuste.valueOf(motivo).rotulo();
        return temObservacao ? rotulo + ": " + observacao.trim() : rotulo;
    }

    private static BigDecimal valorOuZero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }
}
