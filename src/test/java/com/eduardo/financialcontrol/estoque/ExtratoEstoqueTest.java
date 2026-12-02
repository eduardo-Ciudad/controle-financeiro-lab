package com.eduardo.financialcontrol.estoque;

import com.eduardo.financialcontrol.estoque.dto.MovimentacaoEstoqueLinha;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ExtratoEstoqueTest {

    @Test
    void primeiraPagina_saldoDepoisParteDoSaldoAtual() {
        List<MovimentacaoEstoqueLinha> linhas = ExtratoEstoque.montar(List.of(
                mov("SAIDA", "VENDA", "2").cliente("Ana Paula"),
                mov("SAIDA", "VENDA", "3").cliente("Mariana"),
                mov("ENTRADA", "COMPRA", "12").fornecedor("Atacado Rio Preto")
        ), new BigDecimal("24"), BigDecimal.ZERO);

        assertThat(linhas).extracting(MovimentacaoEstoqueLinha::saldoDepois)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("24"), new BigDecimal("26"), new BigDecimal("29"));
    }

    @Test
    void segundaPagina_descontaOsMaisRecentes() {
        List<MovimentacaoEstoqueLinha> linhas = ExtratoEstoque.montar(List.of(
                mov("SAIDA", "AJUSTE", "1")
        ), new BigDecimal("24"), new BigDecimal("7"));

        assertThat(linhas.get(0).saldoDepois()).isEqualByComparingTo("17");
    }

    @Test
    void quantidadeVemComSinal() {
        List<MovimentacaoEstoqueLinha> linhas = ExtratoEstoque.montar(List.of(
                mov("SAIDA", "VENDA", "2"),
                mov("ENTRADA", "ESTORNO", "1")
        ), new BigDecimal("10"), null);

        assertThat(linhas.get(0).quantidade()).isEqualByComparingTo("-2");
        assertThat(linhas.get(1).quantidade()).isEqualByComparingTo("1");
        assertThat(linhas.get(0).tipo()).isEqualTo(TipoMovimentacao.SAIDA);
        assertThat(linhas.get(1).origem()).isEqualTo(OrigemMovimentacao.ESTORNO);
    }

    @Test
    void origem_vendaEEstornoDeVendaMostramOCliente() {
        assertThat(descricao(mov("SAIDA", "VENDA", "1").cliente("Ana Paula"))).isEqualTo("Ana Paula");
        assertThat(descricao(mov("ENTRADA", "ESTORNO", "1").cliente("Patrícia"))).isEqualTo("Patrícia");
    }

    @Test
    void origem_compraEEstornoDeCompraMostramOFornecedor() {
        assertThat(descricao(mov("ENTRADA", "COMPRA", "1").fornecedor("Atacado"))).isEqualTo("Atacado");
        assertThat(descricao(mov("SAIDA", "ESTORNO", "1").fornecedor("Atacado"))).isEqualTo("Atacado");
    }

    @Test
    void origem_ajusteComMotivoEObservacao() {
        assertThat(descricao(mov("SAIDA", "AJUSTE", "1").ajuste("AVARIA", "Embalagem danificada")))
                .isEqualTo("Avaria ou perda: Embalagem danificada");
    }

    @Test
    void origem_ajusteSoComMotivo() {
        assertThat(descricao(mov("ENTRADA", "AJUSTE", "4").ajuste("CONTAGEM", null))).isEqualTo("Contagem do estoque");
    }

    @Test
    void origem_ajusteOutroMostraSoAObservacao() {
        assertThat(descricao(mov("SAIDA", "AJUSTE", "1").ajuste("OUTRO", "Troca de embalagem")))
                .isEqualTo("Troca de embalagem");
    }

    @Test
    void origem_ajusteAntigoSemMotivo() {
        assertThat(descricao(mov("SAIDA", "AJUSTE", "1"))).isEqualTo("Ajuste manual");
    }

    private String descricao(MovFake mov) {
        return ExtratoEstoque.montar(List.of(mov), BigDecimal.TEN, BigDecimal.ZERO).get(0).descricaoOrigem();
    }

    private MovFake mov(String tipo, String origem, String quantidade) {
        return new MovFake(tipo, origem, new BigDecimal(quantidade), null, null, null, null);
    }

    private record MovFake(String tipo, String origem, BigDecimal quantidade, String clienteNome,
                           String fornecedorNome, String motivoAjuste, String observacao)
            implements MovimentacaoEstoqueView {

        MovFake cliente(String nome) {
            return new MovFake(tipo, origem, quantidade, nome, null, null, null);
        }

        MovFake fornecedor(String nome) {
            return new MovFake(tipo, origem, quantidade, null, nome, null, null);
        }

        MovFake ajuste(String motivo, String obs) {
            return new MovFake(tipo, origem, quantidade, null, null, motivo, obs);
        }

        public Long getId() { return 1L; }
        public LocalDate getData() { return LocalDate.of(2026, 11, 25); }
        public String getTipo() { return tipo; }
        public String getOrigem() { return origem; }
        public BigDecimal getQuantidade() { return quantidade; }
        public String getClienteNome() { return clienteNome; }
        public String getFornecedorNome() { return fornecedorNome; }
        public String getMotivoAjuste() { return motivoAjuste; }
        public String getObservacao() { return observacao; }
    }
}
