package com.eduardo.financialcontrol.lancamento;

import com.eduardo.financialcontrol.auth.Usuario;
import com.eduardo.financialcontrol.cliente.Cliente;
import com.eduardo.financialcontrol.cliente.ClienteService;
import com.eduardo.financialcontrol.estoque.EstoqueService;
import com.eduardo.financialcontrol.estoque.MovimentacaoEstoque;
import com.eduardo.financialcontrol.estoque.MovimentacaoEstoqueRepository;
import com.eduardo.financialcontrol.estoque.OrigemMovimentacao;
import com.eduardo.financialcontrol.lancamento.dto.CompraRequest;
import com.eduardo.financialcontrol.lancamento.dto.EstornoRequest;
import com.eduardo.financialcontrol.lancamento.dto.ItemCompraRequest;
import com.eduardo.financialcontrol.lancamento.dto.LancamentoResponse;
import com.eduardo.financialcontrol.lancamento.dto.PagamentoRequest;
import com.eduardo.financialcontrol.lancamento.dto.VendaRequest;
import com.eduardo.financialcontrol.produto.Produto;
import com.eduardo.financialcontrol.produto.ProdutoService;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
import com.eduardo.financialcontrol.shared.exception.RecursoNaoEncontradoException;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LancamentoServiceTest {

    @Mock LancamentoRepository lancamentoRepository;
    @Mock ClienteService clienteService;
    @Mock ProdutoService produtoService;
    @Mock EstoqueService estoqueService;
    @Mock MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;
    @Mock UsuarioAutenticadoService usuarioAutenticadoService;
    @InjectMocks LancamentoService lancamentoService;

    private Usuario usuario;

    @BeforeEach
    void setUpUsuario() {
        usuario = new Usuario("Teste", "teste@lab.com", "hash");
        ReflectionTestUtils.setField(usuario, "id", 1L);
        lenient().when(usuarioAutenticadoService.getUsuario()).thenReturn(usuario);
        lenient().when(usuarioAutenticadoService.getUsuarioId()).thenReturn(1L);
    }

    @Test
    void registrarCompra_criaDebitoCompra() {
        // Arrange
        Cliente cliente = clienteComId(1L);
        when(clienteService.encontrarOuLancar(1L)).thenReturn(cliente);

        Produto produto = produtoComId(1L, "Rolo de tecido", new BigDecimal("100.00"));
        when(produtoService.encontrarOuLancar(1L)).thenReturn(produto);
        when(estoqueService.calcularEstoque(1L)).thenReturn(new BigDecimal("50.000"));

        CompraRequest request = new CompraRequest(
                List.of(new ItemCompraRequest(1L, new BigDecimal("10.000"), null)),
                LocalDate.now(), "Venda de tecido");

        when(lancamentoRepository.save(any())).thenAnswer(inv -> {
            Lancamento l = inv.getArgument(0);
            l.setId(10L);
            l.setCriadoEm(OffsetDateTime.now());
            return l;
        });
        when(movimentacaoEstoqueRepository.buscarItensVenda(10L, 1L)).thenReturn(List.of());

        // Act
        LancamentoResponse response = lancamentoService.registrarCompra(1L, request);

        // Assert
        assertThat(response.natureza()).isEqualTo(Natureza.DEBITO);
        assertThat(response.categoria()).isEqualTo(Categoria.COMPRA);
        assertThat(response.valor()).isEqualByComparingTo("1000.00");
        verify(estoqueService).registrarSaida(produto, new BigDecimal("10.000"), produto.getPrecoVenda(),
                OrigemMovimentacao.VENDA, 10L, request.dataCompetencia());
    }

    @Test
    void registrarCompra_estoqueInsuficiente_lancaExcecao() {
        // Arrange
        Cliente cliente = clienteComId(1L);
        when(clienteService.encontrarOuLancar(1L)).thenReturn(cliente);

        Produto produto = produtoComId(1L, "Rolo de tecido", new BigDecimal("100.00"));
        when(produtoService.encontrarOuLancar(1L)).thenReturn(produto);
        when(estoqueService.calcularEstoque(1L)).thenReturn(new BigDecimal("5.000"));

        CompraRequest request = new CompraRequest(
                List.of(new ItemCompraRequest(1L, new BigDecimal("10.000"), null)),
                LocalDate.now(), null);

        // Act & Assert
        assertThatThrownBy(() -> lancamentoService.registrarCompra(1L, request))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("Estoque insuficiente");
        verify(lancamentoRepository, never()).save(any());
    }

    @Test
    void registrarPagamento_criaCreditoPagamento() {
        // Arrange
        Cliente cliente = clienteComId(1L);
        when(clienteService.encontrarOuLancar(1L)).thenReturn(cliente);
        PagamentoRequest request = new PagamentoRequest(new BigDecimal("500.00"), LocalDate.now(), FormaPagamento.PIX, null);
        when(lancamentoRepository.save(any())).thenAnswer(inv -> {
            Lancamento l = inv.getArgument(0);
            l.setId(11L);
            l.setCriadoEm(OffsetDateTime.now());
            return l;
        });

        // Act
        LancamentoResponse response = lancamentoService.registrarPagamento(1L, request);

        // Assert
        assertThat(response.natureza()).isEqualTo(Natureza.CREDITO);
        assertThat(response.categoria()).isEqualTo(Categoria.PAGAMENTO);
        assertThat(response.formaPagamento()).isEqualTo(FormaPagamento.PIX);
    }

    @Test
    void estornar_lancamentoJaEstornado_lancaExcecao() {
        // Arrange
        Lancamento original = lancamentoComId(1L, Natureza.DEBITO, Categoria.COMPRA);
        when(lancamentoRepository.findByIdAndUsuarioId(1L, 1L)).thenReturn(Optional.of(original));
        when(lancamentoRepository.findByEstornoDeAndUsuarioId(original, 1L)).thenReturn(Optional.of(new Lancamento(usuario)));

        // Act & Assert
        assertThatThrownBy(() -> lancamentoService.estornar(1L, new EstornoRequest(LocalDate.now(), null)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("estornado");
    }

    @Test
    void estornar_lancamentoDeEstorno_lancaExcecao() {
        // Arrange
        Lancamento estorno = lancamentoComId(1L, Natureza.CREDITO, Categoria.ESTORNO);
        when(lancamentoRepository.findByIdAndUsuarioId(1L, 1L)).thenReturn(Optional.of(estorno));

        // Act & Assert
        assertThatThrownBy(() -> lancamentoService.estornar(1L, new EstornoRequest(LocalDate.now(), null)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("estorno");
    }

    @Test
    void estornar_lancamentoValido_criaEstorno() {
        // Arrange
        Cliente cliente = clienteComId(1L);
        Lancamento original = lancamentoComId(5L, Natureza.DEBITO, Categoria.COMPRA);
        original.setCliente(cliente);
        original.setValor(new BigDecimal("200.00"));
        when(lancamentoRepository.findByIdAndUsuarioId(5L, 1L)).thenReturn(Optional.of(original));
        when(lancamentoRepository.findByEstornoDeAndUsuarioId(original, 1L)).thenReturn(Optional.empty());
        when(movimentacaoEstoqueRepository.buscarItensVenda(5L, 1L)).thenReturn(List.of());
        when(lancamentoRepository.save(any())).thenAnswer(inv -> {
            Lancamento l = inv.getArgument(0);
            l.setId(20L);
            l.setCriadoEm(OffsetDateTime.now());
            return l;
        });

        // Act
        LancamentoResponse response = lancamentoService.estornar(5L, new EstornoRequest(LocalDate.now(), null));

        // Assert
        assertThat(response.natureza()).isEqualTo(Natureza.CREDITO);
        assertThat(response.categoria()).isEqualTo(Categoria.ESTORNO);
        assertThat(response.valor()).isEqualByComparingTo("200.00");
        assertThat(response.estornoDeId()).isEqualTo(5L);
    }

    @Test
    void estornar_compraComItens_devolveEstoque() {
        // Arrange
        Cliente cliente = clienteComId(1L);
        Lancamento original = lancamentoComId(5L, Natureza.DEBITO, Categoria.COMPRA);
        original.setCliente(cliente);
        original.setValor(new BigDecimal("1000.00"));
        when(lancamentoRepository.findByIdAndUsuarioId(5L, 1L)).thenReturn(Optional.of(original));
        when(lancamentoRepository.findByEstornoDeAndUsuarioId(original, 1L)).thenReturn(Optional.empty());

        Produto produto = produtoComId(1L, "Rolo de tecido", new BigDecimal("100.00"));
        MovimentacaoEstoque movimentacao = new MovimentacaoEstoque(usuario);
        movimentacao.setProduto(produto);
        movimentacao.setQuantidade(new BigDecimal("10.000"));
        movimentacao.setPrecoUnitario(new BigDecimal("100.00"));
        when(movimentacaoEstoqueRepository.buscarItensVenda(5L, 1L)).thenReturn(List.of(movimentacao));

        LocalDate dataCompetencia = LocalDate.now();
        when(lancamentoRepository.save(any())).thenAnswer(inv -> {
            Lancamento l = inv.getArgument(0);
            l.setId(20L);
            l.setCriadoEm(OffsetDateTime.now());
            return l;
        });

        // Act
        lancamentoService.estornar(5L, new EstornoRequest(dataCompetencia, null));

        // Assert
        verify(estoqueService).registrarEntrada(produto, new BigDecimal("10.000"), new BigDecimal("100.00"),
                OrigemMovimentacao.ESTORNO, 20L, dataCompetencia);
    }

    @Test
    void buscarPorId_naoEncontrado_lancaExcecao() {
        when(lancamentoRepository.findByIdAndUsuarioId(99L, 1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> lancamentoService.buscarPorId(99L))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void registrarVenda_comDoisItensNoFiado_criaUmLancamentoComTotalEDuasSaidasSemPagamento() {
        // Arrange
        Cliente cliente = clienteComId(1L);
        when(clienteService.encontrarOuLancar(1L)).thenReturn(cliente);
        Produto kit = produtoComId(1L, "Kit Hidratação", new BigDecimal("69.90"));
        Produto perfume = produtoComId(2L, "Perfume Floral", new BigDecimal("139.90"));
        when(produtoService.encontrarOuLancar(1L)).thenReturn(kit);
        when(produtoService.encontrarOuLancar(2L)).thenReturn(perfume);
        when(estoqueService.calcularEstoque(1L)).thenReturn(new BigDecimal("24"));
        when(estoqueService.calcularEstoque(2L)).thenReturn(new BigDecimal("8"));
        salvarComIdsSequenciais();
        VendaRequest request = vendaComItens(1L, FormaPagamento.FIADO,
                new ItemCompraRequest(1L, new BigDecimal("2"), null),
                new ItemCompraRequest(2L, BigDecimal.ONE, null));

        // Act
        LancamentoResponse response = lancamentoService.registrarVenda(request);

        // Assert
        assertThat(response.valor()).isEqualByComparingTo("279.70");
        assertThat(response.categoria()).isEqualTo(Categoria.COMPRA);
        assertThat(response.descricao()).isEqualTo("2x Kit Hidratação, 1x Perfume Floral");
        verify(lancamentoRepository, times(1)).save(any());
        verify(estoqueService).registrarSaida(kit, new BigDecimal("2"), new BigDecimal("69.90"),
                OrigemMovimentacao.VENDA, response.id(), request.dataCompetencia());
        verify(estoqueService).registrarSaida(perfume, BigDecimal.ONE, new BigDecimal("139.90"),
                OrigemMovimentacao.VENDA, response.id(), request.dataCompetencia());
    }

    @Test
    void registrarVenda_pagaNaHora_criaPagamentoVinculadoAVenda() {
        // Arrange
        Cliente cliente = clienteComId(1L);
        when(clienteService.encontrarOuLancar(1L)).thenReturn(cliente);
        Produto perfume = produtoComId(2L, "Perfume Floral", new BigDecimal("139.90"));
        when(produtoService.encontrarOuLancar(2L)).thenReturn(perfume);
        when(estoqueService.calcularEstoque(2L)).thenReturn(new BigDecimal("8"));
        salvarComIdsSequenciais();

        // Act
        lancamentoService.registrarVenda(vendaComItens(1L, FormaPagamento.PIX,
                new ItemCompraRequest(2L, BigDecimal.ONE, null)));

        // Assert
        ArgumentCaptor<Lancamento> salvos = ArgumentCaptor.forClass(Lancamento.class);
        verify(lancamentoRepository, times(2)).save(salvos.capture());
        Lancamento venda = salvos.getAllValues().get(0);
        Lancamento pagamento = salvos.getAllValues().get(1);
        assertThat(venda.getFormaPagamento()).isEqualTo(FormaPagamento.PIX);
        assertThat(pagamento.getCategoria()).isEqualTo(Categoria.PAGAMENTO);
        assertThat(pagamento.getNatureza()).isEqualTo(Natureza.CREDITO);
        assertThat(pagamento.getValor()).isEqualByComparingTo("139.90");
        assertThat(pagamento.getVenda()).isSameAs(venda);
    }

    @Test
    void registrarVenda_formatoAntigoDeUmItem_continuaFuncionando() {
        // Arrange
        Cliente cliente = clienteComId(1L);
        when(clienteService.encontrarOuLancar(1L)).thenReturn(cliente);
        Produto kit = produtoComId(1L, "Kit Hidratação", new BigDecimal("69.90"));
        when(produtoService.encontrarOuLancar(1L)).thenReturn(kit);
        when(estoqueService.calcularEstoque(1L)).thenReturn(new BigDecimal("24"));
        salvarComIdsSequenciais();
        VendaRequest request = new VendaRequest(1L, null, 1L, new BigDecimal("3"), null,
                FormaPagamento.FIADO, LocalDate.of(2026, 11, 24), null);

        // Act
        LancamentoResponse response = lancamentoService.registrarVenda(request);

        // Assert
        assertThat(response.valor()).isEqualByComparingTo("209.70");
        assertThat(response.descricao()).isEqualTo("3x Kit Hidratação");
    }

    @Test
    void registrarVenda_mesmoProdutoEmDuasLinhas_somaQuantidadesParaValidarEstoque() {
        // Arrange
        Cliente cliente = clienteComId(1L);
        when(clienteService.encontrarOuLancar(1L)).thenReturn(cliente);
        Produto kit = produtoComId(1L, "Kit Hidratação", new BigDecimal("69.90"));
        when(produtoService.encontrarOuLancar(1L)).thenReturn(kit);
        when(estoqueService.calcularEstoque(1L)).thenReturn(new BigDecimal("5"));
        VendaRequest request = vendaComItens(1L, FormaPagamento.PIX,
                new ItemCompraRequest(1L, new BigDecimal("3"), null),
                new ItemCompraRequest(1L, new BigDecimal("3"), null));

        // Act & Assert
        assertThatThrownBy(() -> lancamentoService.registrarVenda(request))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("Estoque insuficiente");
        verify(lancamentoRepository, never()).save(any());
    }

    @Test
    void registrarVenda_semClientePagaNaHora_usaConsumidorBalcao() {
        // Arrange
        Cliente balcao = clienteComId(99L);
        balcao.setBalcao(true);
        when(clienteService.consumidorBalcao()).thenReturn(balcao);
        Produto kit = produtoComId(1L, "Kit Hidratação", new BigDecimal("69.90"));
        when(produtoService.encontrarOuLancar(1L)).thenReturn(kit);
        when(estoqueService.calcularEstoque(1L)).thenReturn(new BigDecimal("24"));
        salvarComIdsSequenciais();

        // Act
        LancamentoResponse response = lancamentoService.registrarVenda(vendaComItens(null, FormaPagamento.DINHEIRO,
                new ItemCompraRequest(1L, BigDecimal.ONE, null)));

        // Assert
        assertThat(response.clienteId()).isEqualTo(99L);
        verify(clienteService, never()).encontrarOuLancar(any());
    }

    @Test
    void registrarVenda_semClienteNoFiado_lancaRegraDeNegocio() {
        // Arrange
        VendaRequest request = vendaComItens(null, FormaPagamento.FIADO,
                new ItemCompraRequest(1L, BigDecimal.ONE, null));

        // Act & Assert
        assertThatThrownBy(() -> lancamentoService.registrarVenda(request))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Venda no fiado precisa de um cliente.");
        verify(clienteService, never()).consumidorBalcao();
        verify(lancamentoRepository, never()).save(any());
    }

    @Test
    void registrarVenda_noFiadoParaOBalcao_lancaRegraDeNegocio() {
        // Arrange
        Cliente balcao = clienteComId(99L);
        balcao.setBalcao(true);
        when(clienteService.encontrarOuLancar(99L)).thenReturn(balcao);
        VendaRequest request = vendaComItens(99L, null, new ItemCompraRequest(1L, BigDecimal.ONE, null));

        // Act & Assert
        assertThatThrownBy(() -> lancamentoService.registrarVenda(request))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Venda no fiado precisa de um cliente.");
    }

    @Test
    void registrarVenda_semItensNemProduto_lancaRegraDeNegocio() {
        // Arrange
        VendaRequest request = new VendaRequest(1L, List.of(), null, null, null,
                FormaPagamento.PIX, LocalDate.of(2026, 11, 24), null);

        // Act & Assert
        assertThatThrownBy(() -> lancamentoService.registrarVenda(request))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Informe os itens da venda.");
        verifyNoInteractions(lancamentoRepository);
    }

    @Test
    void estornar_vendaPagaNaHora_estornaTambemOPagamentoVinculado() {
        // Arrange
        Cliente cliente = clienteComId(1L);
        Lancamento venda = lancamentoComId(5L, Natureza.DEBITO, Categoria.COMPRA);
        venda.setCliente(cliente);
        venda.setFormaPagamento(FormaPagamento.PIX);
        venda.setValor(new BigDecimal("139.90"));
        Lancamento pagamento = lancamentoComId(6L, Natureza.CREDITO, Categoria.PAGAMENTO);
        pagamento.setCliente(cliente);
        pagamento.setValor(new BigDecimal("139.90"));
        pagamento.setVenda(venda);
        when(lancamentoRepository.findByIdAndUsuarioId(5L, 1L)).thenReturn(Optional.of(venda));
        when(lancamentoRepository.findByEstornoDeAndUsuarioId(venda, 1L)).thenReturn(Optional.empty());
        when(lancamentoRepository.findByVendaIdAndUsuarioId(5L, 1L)).thenReturn(Optional.of(pagamento));
        when(lancamentoRepository.findByEstornoDeAndUsuarioId(pagamento, 1L)).thenReturn(Optional.empty());
        when(movimentacaoEstoqueRepository.buscarItensVenda(anyLong(), anyLong())).thenReturn(List.of());
        salvarComIdsSequenciais();

        // Act
        lancamentoService.estornar(5L, new EstornoRequest(LocalDate.of(2026, 12, 2), null));

        // Assert
        ArgumentCaptor<Lancamento> salvos = ArgumentCaptor.forClass(Lancamento.class);
        verify(lancamentoRepository, times(2)).save(salvos.capture());
        Lancamento estornoDoPagamento = salvos.getAllValues().get(1);
        assertThat(estornoDoPagamento.getCategoria()).isEqualTo(Categoria.ESTORNO);
        assertThat(estornoDoPagamento.getNatureza()).isEqualTo(Natureza.DEBITO);
        assertThat(estornoDoPagamento.getEstornoDe()).isSameAs(pagamento);
        assertThat(estornoDoPagamento.getValor()).isEqualByComparingTo("139.90");
        assertThat(estornoDoPagamento.getDataCompetencia()).isEqualTo(LocalDate.of(2026, 12, 2));
    }

    @Test
    void estornar_vendaPagaNaHoraComPagamentoJaEstornado_naoEstornaDeNovo() {
        // Arrange
        Cliente cliente = clienteComId(1L);
        Lancamento venda = lancamentoComId(5L, Natureza.DEBITO, Categoria.COMPRA);
        venda.setCliente(cliente);
        venda.setFormaPagamento(FormaPagamento.PIX);
        Lancamento pagamento = lancamentoComId(6L, Natureza.CREDITO, Categoria.PAGAMENTO);
        pagamento.setVenda(venda);
        when(lancamentoRepository.findByIdAndUsuarioId(5L, 1L)).thenReturn(Optional.of(venda));
        when(lancamentoRepository.findByEstornoDeAndUsuarioId(venda, 1L)).thenReturn(Optional.empty());
        when(lancamentoRepository.findByVendaIdAndUsuarioId(5L, 1L)).thenReturn(Optional.of(pagamento));
        when(lancamentoRepository.findByEstornoDeAndUsuarioId(pagamento, 1L)).thenReturn(Optional.of(new Lancamento(usuario)));
        when(movimentacaoEstoqueRepository.buscarItensVenda(anyLong(), anyLong())).thenReturn(List.of());
        salvarComIdsSequenciais();

        // Act
        lancamentoService.estornar(5L, new EstornoRequest(LocalDate.of(2026, 12, 2), null));

        // Assert
        verify(lancamentoRepository, times(1)).save(any());
    }

    @Test
    void estornar_vendaNoFiado_naoProcuraPagamentoVinculado() {
        // Arrange
        Cliente cliente = clienteComId(1L);
        Lancamento venda = lancamentoComId(5L, Natureza.DEBITO, Categoria.COMPRA);
        venda.setCliente(cliente);
        venda.setFormaPagamento(FormaPagamento.FIADO);
        when(lancamentoRepository.findByIdAndUsuarioId(5L, 1L)).thenReturn(Optional.of(venda));
        when(lancamentoRepository.findByEstornoDeAndUsuarioId(venda, 1L)).thenReturn(Optional.empty());
        when(movimentacaoEstoqueRepository.buscarItensVenda(anyLong(), anyLong())).thenReturn(List.of());
        salvarComIdsSequenciais();

        // Act
        lancamentoService.estornar(5L, new EstornoRequest(LocalDate.of(2026, 12, 2), null));

        // Assert
        verify(lancamentoRepository, never()).findByVendaIdAndUsuarioId(anyLong(), anyLong());
        verify(lancamentoRepository, times(1)).save(any());
    }

    private void salvarComIdsSequenciais() {
        AtomicLong ids = new AtomicLong(100L);
        when(lancamentoRepository.save(any())).thenAnswer(inv -> {
            Lancamento l = inv.getArgument(0);
            l.setId(ids.getAndIncrement());
            l.setCriadoEm(OffsetDateTime.now());
            return l;
        });
    }

    private VendaRequest vendaComItens(Long clienteId, FormaPagamento forma, ItemCompraRequest... itens) {
        return new VendaRequest(clienteId, List.of(itens), null, null, null, forma,
                LocalDate.of(2026, 11, 24), null);
    }

    private Cliente clienteComId(Long id) {
        Cliente c = new Cliente(usuario);
        c.setId(id);
        c.setNome("Cliente " + id);
        c.setAtivo(true);
        return c;
    }

    private Lancamento lancamentoComId(Long id, Natureza natureza, Categoria categoria) {
        Lancamento l = new Lancamento(usuario);
        l.setId(id);
        l.setNatureza(natureza);
        l.setCategoria(categoria);
        l.setValor(new BigDecimal("100.00"));
        l.setDataCompetencia(LocalDate.now());
        return l;
    }

    private Produto produtoComId(Long id, String nome, BigDecimal precoVenda) {
        Produto p = new Produto(usuario);
        p.setId(id);
        p.setNome(nome);
        p.setPrecoVenda(precoVenda);
        p.setAtivo(true);
        return p;
    }
}
