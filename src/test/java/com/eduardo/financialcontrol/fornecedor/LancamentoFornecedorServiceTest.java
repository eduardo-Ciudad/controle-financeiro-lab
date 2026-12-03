package com.eduardo.financialcontrol.fornecedor;

import com.eduardo.financialcontrol.estoque.EstoqueService;
import com.eduardo.financialcontrol.estoque.MovimentacaoEstoque;
import com.eduardo.financialcontrol.estoque.MovimentacaoEstoqueRepository;
import com.eduardo.financialcontrol.estoque.OrigemMovimentacao;
import com.eduardo.financialcontrol.fornecedor.dto.CompraFornecedorRequest;
import com.eduardo.financialcontrol.fornecedor.dto.EstornoFornecedorRequest;
import com.eduardo.financialcontrol.fornecedor.dto.ItemCompraFornecedorRequest;
import com.eduardo.financialcontrol.fornecedor.dto.LinhaExtratoFornecedor;
import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.FormaPagamento;
import com.eduardo.financialcontrol.lancamento.Natureza;
import com.eduardo.financialcontrol.produto.Produto;
import com.eduardo.financialcontrol.produto.ProdutoService;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.USUARIO;
import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.compra;
import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.pagamento;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LancamentoFornecedorServiceTest {

    private static final LocalDate DIA = LocalDate.of(2026, 12, 2);

    @Mock
    private LancamentoFornecedorRepository lancamentoFornecedorRepository;

    @Mock
    private FornecedorService fornecedorService;

    @Mock
    private ProdutoService produtoService;

    @Mock
    private EstoqueService estoqueService;

    @Mock
    private MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;

    @Mock
    private UsuarioAutenticadoService usuarioAutenticadoService;

    @InjectMocks
    private LancamentoFornecedorService service;

    private Fornecedor fornecedor;
    private Produto kit;
    private Produto base;
    private final AtomicLong ids = new AtomicLong(100);

    @BeforeEach
    void setUp() {
        lenient().when(usuarioAutenticadoService.getUsuario()).thenReturn(USUARIO);
        lenient().when(usuarioAutenticadoService.getUsuarioId()).thenReturn(1L);
        fornecedor = new Fornecedor(USUARIO);
        fornecedor.setId(7L);
        fornecedor.setNome("Atacado Rio Preto");
        kit = produto(1L, "Kit Hidratação", "35.00");
        base = produto(2L, "Base Líquida", "29.00");
        lenient().when(lancamentoFornecedorRepository.save(any(LancamentoFornecedor.class))).thenAnswer(inv -> {
            LancamentoFornecedor l = inv.getArgument(0);
            if (l.getId() == null) {
                l.setId(ids.incrementAndGet());
            }
            return l;
        });
    }

    // ========== registrarCompra ==========

    @Test
    void registrarCompra_fiado_criaSoACompraEEntradaNoEstoque() {
        prepararCompra();

        service.registrarCompra(7L, compraRequest(null, null));

        ArgumentCaptor<LancamentoFornecedor> captor = ArgumentCaptor.forClass(LancamentoFornecedor.class);
        verify(lancamentoFornecedorRepository).save(captor.capture());
        LancamentoFornecedor compra = captor.getValue();
        assertThat(compra.getCategoria()).isEqualTo(Categoria.COMPRA);
        assertThat(compra.getNatureza()).isEqualTo(Natureza.DEBITO);
        assertThat(compra.getValor()).isEqualByComparingTo("630.00");
        verify(estoqueService).registrarEntradaFornecedor(eq(kit), eq(new BigDecimal("12")), eq(new BigDecimal("38.00")),
                eq(OrigemMovimentacao.COMPRA), eq(compra.getId()), eq(DIA));
    }

    @Test
    void registrarCompra_formaFiado_naoCriaPagamento() {
        prepararCompra();

        service.registrarCompra(7L, compraRequest(FormaPagamento.FIADO, null));

        verify(lancamentoFornecedorRepository, times(1)).save(any());
    }

    @Test
    void registrarCompra_pagaNaHora_criaPagamentoVinculadoComAForma() {
        prepararCompra();

        service.registrarCompra(7L, compraRequest(FormaPagamento.PIX, null));

        ArgumentCaptor<LancamentoFornecedor> captor = ArgumentCaptor.forClass(LancamentoFornecedor.class);
        verify(lancamentoFornecedorRepository, times(2)).save(captor.capture());
        LancamentoFornecedor compra = captor.getAllValues().get(0);
        LancamentoFornecedor pagamento = captor.getAllValues().get(1);
        assertThat(pagamento.getCategoria()).isEqualTo(Categoria.PAGAMENTO);
        assertThat(pagamento.getNatureza()).isEqualTo(Natureza.CREDITO);
        assertThat(pagamento.getValor()).isEqualByComparingTo("630.00");
        assertThat(pagamento.getFormaPagamento()).isEqualTo(FormaPagamento.PIX);
        assertThat(pagamento.getCompra()).isSameAs(compra);
        assertThat(pagamento.getDataCompetencia()).isEqualTo(DIA);
        assertThat(pagamento.getFornecedor()).isSameAs(fornecedor);
    }

    @Test
    void registrarCompra_atualizarCusto_mudaOPrecoDeCustoDosProdutos() {
        prepararCompra();

        service.registrarCompra(7L, compraRequest(null, true));

        assertThat(kit.getPrecoCusto()).isEqualByComparingTo("38.00");
        assertThat(base.getPrecoCusto()).isEqualByComparingTo("29.00");
    }

    @Test
    void registrarCompra_semAtualizarCusto_mantemOPreco() {
        prepararCompra();

        service.registrarCompra(7L, compraRequest(null, false));

        assertThat(kit.getPrecoCusto()).isEqualByComparingTo("35.00");
    }

    // ========== estornar ==========

    @Test
    void estornarCompra_estornaTambemOPagamentoVinculado() {
        LancamentoFornecedor compra = doFornecedor(compra(10L, "630.00", DIA));
        LancamentoFornecedor pagamento = doFornecedor(pagamento(11L, "630.00", DIA));
        pagamento.setCompra(compra);
        when(lancamentoFornecedorRepository.findByIdAndUsuarioId(10L, 1L)).thenReturn(Optional.of(compra));
        when(lancamentoFornecedorRepository.findByEstornoDeAndUsuarioId(compra, 1L)).thenReturn(Optional.empty());
        when(lancamentoFornecedorRepository.findByEstornoDeAndUsuarioId(pagamento, 1L)).thenReturn(Optional.empty());
        when(movimentacaoEstoqueRepository.buscarItensCompra(10L, 1L)).thenReturn(List.of());
        when(lancamentoFornecedorRepository.findByCompraIdAndUsuarioId(10L, 1L)).thenReturn(Optional.of(pagamento));

        service.estornar(10L, new EstornoFornecedorRequest(DIA, null));

        ArgumentCaptor<LancamentoFornecedor> captor = ArgumentCaptor.forClass(LancamentoFornecedor.class);
        verify(lancamentoFornecedorRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues().get(0).getEstornoDe()).isSameAs(compra);
        LancamentoFornecedor estornoPagamento = captor.getAllValues().get(1);
        assertThat(estornoPagamento.getEstornoDe()).isSameAs(pagamento);
        assertThat(estornoPagamento.getNatureza()).isEqualTo(Natureza.DEBITO);
        assertThat(estornoPagamento.getCategoria()).isEqualTo(Categoria.ESTORNO);
    }

    @Test
    void estornarCompra_pagamentoVinculadoJaEstornado_naoEstornaDeNovo() {
        LancamentoFornecedor compra = doFornecedor(compra(10L, "630.00", DIA));
        LancamentoFornecedor pagamento = doFornecedor(pagamento(11L, "630.00", DIA));
        when(lancamentoFornecedorRepository.findByIdAndUsuarioId(10L, 1L)).thenReturn(Optional.of(compra));
        when(lancamentoFornecedorRepository.findByEstornoDeAndUsuarioId(compra, 1L)).thenReturn(Optional.empty());
        when(lancamentoFornecedorRepository.findByEstornoDeAndUsuarioId(pagamento, 1L))
                .thenReturn(Optional.of(pagamento(12L, "630.00", DIA)));
        when(movimentacaoEstoqueRepository.buscarItensCompra(10L, 1L)).thenReturn(List.of());
        when(lancamentoFornecedorRepository.findByCompraIdAndUsuarioId(10L, 1L)).thenReturn(Optional.of(pagamento));

        service.estornar(10L, new EstornoFornecedorRequest(DIA, null));

        verify(lancamentoFornecedorRepository, times(1)).save(any());
    }

    @Test
    void estornarPagamento_naoProcuraPagamentoVinculado() {
        LancamentoFornecedor pagamento = doFornecedor(pagamento(11L, "500.00", DIA));
        when(lancamentoFornecedorRepository.findByIdAndUsuarioId(11L, 1L)).thenReturn(Optional.of(pagamento));
        when(lancamentoFornecedorRepository.findByEstornoDeAndUsuarioId(pagamento, 1L)).thenReturn(Optional.empty());

        service.estornar(11L, new EstornoFornecedorRequest(DIA, null));

        verify(lancamentoFornecedorRepository, never()).findByCompraIdAndUsuarioId(anyLong(), anyLong());
    }

    @Test
    void estornar_semData_usaHojeNoFusoDeSaoPaulo() {
        LancamentoFornecedor pagamento = doFornecedor(pagamento(11L, "500.00", DIA));
        when(lancamentoFornecedorRepository.findByIdAndUsuarioId(11L, 1L)).thenReturn(Optional.of(pagamento));
        when(lancamentoFornecedorRepository.findByEstornoDeAndUsuarioId(pagamento, 1L)).thenReturn(Optional.empty());

        service.estornar(11L, new EstornoFornecedorRequest(null, null));

        ArgumentCaptor<LancamentoFornecedor> captor = ArgumentCaptor.forClass(LancamentoFornecedor.class);
        verify(lancamentoFornecedorRepository).save(captor.capture());
        assertThat(captor.getValue().getDataCompetencia()).isEqualTo(LocalDate.now(ZoneId.of("America/Sao_Paulo")));
    }

    @Test
    void estornarCompra_estoqueInsuficiente_naoSalvaNada() {
        LancamentoFornecedor compra = doFornecedor(compra(10L, "456.00", DIA));
        MovimentacaoEstoque item = new MovimentacaoEstoque(USUARIO);
        item.setProduto(kit);
        item.setQuantidade(new BigDecimal("12"));
        when(lancamentoFornecedorRepository.findByIdAndUsuarioId(10L, 1L)).thenReturn(Optional.of(compra));
        when(lancamentoFornecedorRepository.findByEstornoDeAndUsuarioId(compra, 1L)).thenReturn(Optional.empty());
        when(movimentacaoEstoqueRepository.buscarItensCompra(10L, 1L)).thenReturn(List.of(item));
        when(estoqueService.calcularEstoque(1L)).thenReturn(new BigDecimal("5"));

        assertThatThrownBy(() -> service.estornar(10L, new EstornoFornecedorRequest(DIA, null)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("Estoque insuficiente");
        verify(lancamentoFornecedorRepository, never()).save(any());
    }

    @Test
    void estornar_umEstorno_lancaExcecao() {
        LancamentoFornecedor estorno = doFornecedor(LancamentosFornecedorFixture.estorno(12L, compra(10L, "1.00", DIA), DIA));
        when(lancamentoFornecedorRepository.findByIdAndUsuarioId(12L, 1L)).thenReturn(Optional.of(estorno));

        assertThatThrownBy(() -> service.estornar(12L, new EstornoFornecedorRequest(DIA, null)))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    // ========== extrato ==========

    @Test
    void extrato_segundaPagina_saldoVemDoSaldoAtualMenosOsMaisRecentes() {
        LancamentoFornecedor compra = doFornecedor(compra(3L, "720.00", DIA));
        Pageable pageable = PageRequest.of(1, 2, Sort.by("valor"));
        Pageable semOrdem = PageRequest.of(1, 2);
        when(fornecedorService.encontrarIncluindoInativo(7L)).thenReturn(fornecedor);
        when(lancamentoFornecedorRepository.buscarExtrato(7L, 1L, "COMPRAS", semOrdem))
                .thenReturn(new PageImpl<>(List.of(posicao(3L, "1130.00")), semOrdem, 3));
        when(lancamentoFornecedorRepository.findAllById(List.of(3L))).thenReturn(List.of(compra));
        when(movimentacaoEstoqueRepository.buscarItensDasCompras(List.of(3L), 1L)).thenReturn(List.of());
        when(lancamentoFornecedorRepository.calcularSaldoAPagar(7L, 1L)).thenReturn(new BigDecimal("1284.00"));

        Page<LinhaExtratoFornecedor> page = service.extrato(7L, "compras", pageable);

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).saldoAcumulado()).isEqualByComparingTo("154.00");
        assertThat(page.getTotalElements()).isEqualTo(3);
    }

    @Test
    void extrato_paginaVazia_naoBuscaLancamentos() {
        Pageable pageable = PageRequest.of(5, 20);
        when(fornecedorService.encontrarIncluindoInativo(7L)).thenReturn(fornecedor);
        when(lancamentoFornecedorRepository.buscarExtrato(7L, 1L, "TODOS", pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 3));

        Page<LinhaExtratoFornecedor> page = service.extrato(7L, null, pageable);

        assertThat(page.getContent()).isEmpty();
        verify(lancamentoFornecedorRepository, never()).findAllById(any());
        verify(movimentacaoEstoqueRepository, never()).buscarItensDasCompras(anyCollection(), anyLong());
    }

    @Test
    void extrato_tipoInvalido_lancaExcecao() {
        when(fornecedorService.encontrarIncluindoInativo(7L)).thenReturn(fornecedor);

        assertThatThrownBy(() -> service.extrato(7L, "ESTORNOS", PageRequest.of(0, 20)))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    private void prepararCompra() {
        when(fornecedorService.encontrarOuLancar(7L)).thenReturn(fornecedor);
        when(produtoService.encontrarOuLancar(1L)).thenReturn(kit);
        when(produtoService.encontrarOuLancar(2L)).thenReturn(base);
        when(movimentacaoEstoqueRepository.buscarItensCompra(anyLong(), eq(1L))).thenReturn(List.of());
    }

    private CompraFornecedorRequest compraRequest(FormaPagamento forma, Boolean atualizarCusto) {
        return new CompraFornecedorRequest(List.of(
                new ItemCompraFornecedorRequest(1L, new BigDecimal("12"), new BigDecimal("38.00")),
                new ItemCompraFornecedorRequest(2L, new BigDecimal("6"), new BigDecimal("29.00"))),
                DIA, null, forma, atualizarCusto);
    }

    private LancamentoFornecedor doFornecedor(LancamentoFornecedor l) {
        l.setFornecedor(fornecedor);
        return l;
    }

    private static Produto produto(Long id, String nome, String custo) {
        Produto p = new Produto(USUARIO);
        p.setId(id);
        p.setNome(nome);
        p.setPrecoVenda(new BigDecimal("69.90"));
        p.setPrecoCusto(new BigDecimal(custo));
        p.setAtivo(true);
        return p;
    }

    private static ExtratoFornecedorPosicaoView posicao(Long id, String maisRecentes) {
        return new ExtratoFornecedorPosicaoView() {
            public Long getId() { return id; }
            public BigDecimal getMaisRecentes() { return new BigDecimal(maisRecentes); }
            public Boolean getEstornado() { return false; }
            public String getCategoriaOriginal() { return null; }
        };
    }
}
