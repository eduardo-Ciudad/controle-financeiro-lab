package com.eduardo.financialcontrol.fornecedor;

import com.eduardo.financialcontrol.estoque.MovimentacaoEstoque;
import com.eduardo.financialcontrol.fornecedor.dto.LinhaExtratoFornecedor;
import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.FormaPagamento;
import com.eduardo.financialcontrol.produto.Produto;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.USUARIO;
import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.compra;
import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.estorno;
import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.pagamento;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExtratoFornecedorTest {

    private static final LocalDate DIA = LocalDate.of(2026, 11, 18);

    @Test
    void saldoDepois_eOSaldoAtualMenosOsMaisRecentes() {
        LancamentoFornecedor compra = compra(3L, "630.00", DIA);
        LancamentoFornecedor pagamento = pagamento(2L, "500.00", DIA.minusDays(4));

        List<LinhaExtratoFornecedor> linhas = ExtratoFornecedor.montar(
                List.of(posicao(3L, "0", false, null), posicao(2L, "630.00", false, null)),
                Map.of(3L, compra, 2L, pagamento), Map.of(), new BigDecimal("1284.00"));

        assertThat(linhas).extracting(LinhaExtratoFornecedor::saldoAcumulado)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("1284.00"), new BigDecimal("654.00"));
    }

    @Test
    void segundaPagina_usaASomaVindaDaConsulta() {
        LinhaExtratoFornecedor linha = ExtratoFornecedor.montar(
                List.of(posicao(1L, "1130.00", false, null)),
                Map.of(1L, compra(1L, "720.00", DIA)), Map.of(), new BigDecimal("1284.00")).get(0);

        assertThat(linha.saldoAcumulado()).isEqualByComparingTo("154.00");
    }

    @Test
    void segueAOrdemDasPosicoesEIgnoraIdsSemLancamento() {
        List<LinhaExtratoFornecedor> linhas = ExtratoFornecedor.montar(
                List.of(posicao(9L, "0", false, null), posicao(1L, "0", false, null)),
                Map.of(1L, compra(1L, "10.00", DIA)), Map.of(), BigDecimal.TEN);

        assertThat(linhas).extracting(LinhaExtratoFornecedor::id).containsExactly(1L);
    }

    @Test
    void compraComItens_descricaoViraOsItensEAObservacaoGuardaOTexto() {
        LancamentoFornecedor compra = compra(3L, "630.00", DIA);
        compra.setDescricao("Nota 4512");

        LinhaExtratoFornecedor linha = ExtratoFornecedor.montar(List.of(posicao(3L, "0", false, null)),
                Map.of(3L, compra), Map.of(3L, "12x Kit, 6x Base"), BigDecimal.ZERO).get(0);

        assertThat(linha.descricao()).isEqualTo("12x Kit, 6x Base");
        assertThat(linha.observacao()).isEqualTo("Nota 4512");
    }

    @Test
    void pagamento_mantemDescricaoEForma() {
        LancamentoFornecedor pagamento = pagamento(2L, "500.00", DIA);
        pagamento.setDescricao("Parcela 1");
        pagamento.setFormaPagamento(FormaPagamento.PIX);

        LinhaExtratoFornecedor linha = ExtratoFornecedor.montar(List.of(posicao(2L, "0", false, null)),
                Map.of(2L, pagamento), Map.of(), BigDecimal.ZERO).get(0);

        assertThat(linha.descricao()).isEqualTo("Parcela 1");
        assertThat(linha.formaPagamento()).isEqualTo(FormaPagamento.PIX);
        assertThat(linha.observacao()).isNull();
    }

    @Test
    void marcaEstornadoECategoriaOriginal() {
        LancamentoFornecedor original = compra(1L, "90.00", DIA);
        LancamentoFornecedor estorno = estorno(2L, original, DIA);

        List<LinhaExtratoFornecedor> linhas = ExtratoFornecedor.montar(
                List.of(posicao(2L, "0", false, "COMPRA"), posicao(1L, "-90.00", true, null)),
                Map.of(1L, original, 2L, estorno), Map.of(), BigDecimal.ZERO);

        assertThat(linhas.get(0).categoriaOriginal()).isEqualTo(Categoria.COMPRA);
        assertThat(linhas.get(0).estornado()).isFalse();
        assertThat(linhas.get(1).estornado()).isTrue();
    }

    @Test
    void tipo_normalizaEValida() {
        assertThat(ExtratoFornecedor.tipo(null)).isEqualTo("TODOS");
        assertThat(ExtratoFornecedor.tipo(" compras ")).isEqualTo("COMPRAS");
        assertThatThrownBy(() -> ExtratoFornecedor.tipo("ESTORNOS")).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void itensPorCompra_agrupaPorLancamentoESemZerosDecimais() {
        Map<Long, String> itens = ExtratoFornecedor.itensPorCompra(List.of(
                item(3L, "Kit Hidratação", "12.000"),
                item(3L, "Base Líquida", "6.500"),
                item(4L, "Perfume", "10")));

        assertThat(itens).containsEntry(3L, "12x Kit Hidratação, 6.5x Base Líquida").containsEntry(4L, "10x Perfume");
    }

    private static MovimentacaoEstoque item(Long compraId, String nome, String quantidade) {
        Produto produto = new Produto(USUARIO);
        produto.setNome(nome);
        MovimentacaoEstoque m = new MovimentacaoEstoque(USUARIO);
        m.setProduto(produto);
        m.setQuantidade(new BigDecimal(quantidade));
        m.setLancamentoFornecedorId(compraId);
        return m;
    }

    private static ExtratoFornecedorPosicaoView posicao(Long id, String maisRecentes, boolean estornado, String original) {
        return new Posicao(id, new BigDecimal(maisRecentes), estornado, original);
    }

    private record Posicao(Long id, BigDecimal maisRecentes, boolean estornado, String original)
            implements ExtratoFornecedorPosicaoView {
        public Long getId() { return id; }
        public BigDecimal getMaisRecentes() { return maisRecentes; }
        public Boolean getEstornado() { return estornado; }
        public String getCategoriaOriginal() { return original; }
    }
}
