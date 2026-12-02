package com.eduardo.financialcontrol.saldo;

import com.eduardo.financialcontrol.auth.Usuario;
import com.eduardo.financialcontrol.cliente.Cliente;
import com.eduardo.financialcontrol.cliente.ClienteRepository;
import com.eduardo.financialcontrol.cliente.ClienteService;
import com.eduardo.financialcontrol.fornecedor.LancamentoFornecedorRepository;
import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.Lancamento;
import com.eduardo.financialcontrol.lancamento.LancamentoRepository;
import com.eduardo.financialcontrol.lancamento.Natureza;
import com.eduardo.financialcontrol.saldo.dto.LinhaExtrato;
import com.eduardo.financialcontrol.saldo.dto.ResumoClienteResponse;
import com.eduardo.financialcontrol.saldo.dto.ResumoDashboard;
import com.eduardo.financialcontrol.saldo.dto.ResumoMensalResponse;
import com.eduardo.financialcontrol.saldo.dto.ResumoMesResponse;
import com.eduardo.financialcontrol.saldo.dto.SaldoClienteResponse;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SaldoServiceTest {

    @Mock LancamentoRepository lancamentoRepository;
    @Mock ClienteRepository clienteRepository;
    @Mock ClienteService clienteService;
    @Mock UsuarioAutenticadoService usuarioAutenticadoService;
    @Mock LancamentoFornecedorRepository lancamentoFornecedorRepository;
    @InjectMocks SaldoService saldoService;

    private Usuario usuario;

    @BeforeEach
    void setUpUsuario() {
        usuario = new Usuario("Teste", "teste@lab.com", "hash");
        ReflectionTestUtils.setField(usuario, "id", 1L);
        lenient().when(usuarioAutenticadoService.getUsuario()).thenReturn(usuario);
        lenient().when(usuarioAutenticadoService.getUsuarioId()).thenReturn(1L);
    }

    @Test
    void saldoCliente_saldoPositivo_situacaoDevedor() {
        // Arrange
        Cliente cliente = clienteComId(1L, "João");
        when(clienteService.encontrarOuLancar(1L)).thenReturn(cliente);
        when(lancamentoRepository.calcularSaldo(1L, 1L)).thenReturn(new BigDecimal("8000.00"));

        // Act
        SaldoClienteResponse response = saldoService.saldoCliente(1L);

        // Assert
        assertThat(response.situacao()).isEqualTo(SituacaoSaldo.DEVEDOR);
        assertThat(response.saldo()).isEqualByComparingTo("8000.00");
        assertThat(response.valorAbsoluto()).isEqualByComparingTo("8000.00");
    }

    @Test
    void saldoCliente_saldoNegativo_situacaoCredor() {
        // Arrange
        Cliente cliente = clienteComId(1L, "Maria");
        when(clienteService.encontrarOuLancar(1L)).thenReturn(cliente);
        when(lancamentoRepository.calcularSaldo(1L, 1L)).thenReturn(new BigDecimal("-500.00"));

        // Act
        SaldoClienteResponse response = saldoService.saldoCliente(1L);

        // Assert
        assertThat(response.situacao()).isEqualTo(SituacaoSaldo.CREDOR);
        assertThat(response.valorAbsoluto()).isEqualByComparingTo("500.00");
    }

    @Test
    void saldoCliente_saldoZero_situacaoQuitado() {
        // Arrange
        Cliente cliente = clienteComId(1L, "Pedro");
        when(clienteService.encontrarOuLancar(1L)).thenReturn(cliente);
        when(lancamentoRepository.calcularSaldo(1L, 1L)).thenReturn(BigDecimal.ZERO);

        // Act
        SaldoClienteResponse response = saldoService.saldoCliente(1L);

        // Assert
        assertThat(response.situacao()).isEqualTo(SituacaoSaldo.QUITADO);
    }

    @Test
    void dashboard_retornaTotaisCorretos() {
        // Arrange
        Cliente c1 = clienteComId(1L, "Devedor A");
        Cliente c2 = clienteComId(2L, "Devedor B");
        when(clienteRepository.findByAtivoTrueAndUsuarioId(1L, Pageable.unpaged())).thenReturn(new PageImpl<>(List.of(c1, c2)));
        when(lancamentoRepository.calcularSaldo(1L, 1L)).thenReturn(new BigDecimal("3000.00"));
        when(lancamentoRepository.calcularSaldo(2L, 1L)).thenReturn(new BigDecimal("1000.00"));

        // Act
        ResumoDashboard dashboard = saldoService.dashboard();

        // Assert
        assertThat(dashboard.totalAReceber()).isEqualByComparingTo("4000.00");
        assertThat(dashboard.qtdDevedores()).isEqualTo(2);
        assertThat(dashboard.topDevedores().get(0).nome()).isEqualTo("Devedor A");
    }

    @Test
    void extrato_primeiraPagina_primeiraLinhaMostraSaldoAtual() {
        // Arrange
        Cliente cliente = clienteComId(1L, "Mariana");
        Lancamento compra = lancamento(8L, cliente, Natureza.DEBITO, Categoria.COMPRA, "209.70");
        Lancamento pagamento = lancamento(7L, cliente, Natureza.CREDITO, Categoria.PAGAMENTO, "300.00");
        PageRequest pageable = PageRequest.of(0, 2);
        when(lancamentoRepository.calcularSaldo(1L, 1L)).thenReturn(new BigDecimal("842.50"));
        when(lancamentoRepository.findByClienteIdAndUsuarioIdOrderByDataCompetenciaDescIdDesc(1L, 1L, pageable))
                .thenReturn(new PageImpl<>(List.of(compra, pagamento), pageable, 5));

        // Act
        var page = saldoService.extrato(1L, pageable);

        // Assert
        assertThat(page.getContent()).extracting(LinhaExtrato::id).containsExactly(8L, 7L);
        assertThat(page.getContent().get(0).saldoAcumulado()).isEqualByComparingTo("842.50");
        assertThat(page.getContent().get(1).saldoAcumulado()).isEqualByComparingTo("632.80");
        assertThat(page.getTotalElements()).isEqualTo(5);
        verify(lancamentoRepository, never()).somaDosMaisRecentes(anyLong(), anyLong(), anyInt());
    }

    @Test
    void extrato_segundaPagina_descontaLancamentosDasPaginasAnteriores() {
        // Arrange
        Cliente cliente = clienteComId(1L, "Mariana");
        Lancamento compraAntiga = lancamento(6L, cliente, Natureza.DEBITO, Categoria.COMPRA, "139.90");
        PageRequest pageable = PageRequest.of(1, 2);
        when(lancamentoRepository.calcularSaldo(1L, 1L)).thenReturn(new BigDecimal("842.50"));
        when(lancamentoRepository.somaDosMaisRecentes(1L, 1L, 2)).thenReturn(new BigDecimal("-90.30"));
        when(lancamentoRepository.findByClienteIdAndUsuarioIdOrderByDataCompetenciaDescIdDesc(1L, 1L, pageable))
                .thenReturn(new PageImpl<>(List.of(compraAntiga), pageable, 3));

        // Act
        var page = saldoService.extrato(1L, pageable);

        // Assert
        assertThat(page.getContent().get(0).saldoAcumulado()).isEqualByComparingTo("932.80");
    }

    @Test
    void extrato_marcaSoOLancamentoQueFoiEstornado() {
        // Arrange
        Cliente cliente = clienteComId(1L, "Mariana");
        Lancamento compra = lancamento(5L, cliente, Natureza.DEBITO, Categoria.COMPRA, "59.90");
        Lancamento estorno = lancamento(6L, cliente, Natureza.CREDITO, Categoria.ESTORNO, "59.90");
        estorno.setEstornoDe(compra);
        PageRequest pageable = PageRequest.of(0, 10);
        when(lancamentoRepository.calcularSaldo(1L, 1L)).thenReturn(BigDecimal.ZERO);
        when(lancamentoRepository.findByClienteIdAndUsuarioIdOrderByDataCompetenciaDescIdDesc(1L, 1L, pageable))
                .thenReturn(new PageImpl<>(List.of(estorno, compra), pageable, 2));
        when(lancamentoRepository.idsEstornados(List.of(6L, 5L), 1L)).thenReturn(List.of(5L));

        // Act
        var page = saldoService.extrato(1L, pageable);

        // Assert
        assertThat(page.getContent().get(0).estornado()).isFalse();
        assertThat(page.getContent().get(1).estornado()).isTrue();
    }

    @Test
    void extrato_paginaVazia_naoConsultaEstornados() {
        // Arrange
        PageRequest pageable = PageRequest.of(0, 10);
        when(lancamentoRepository.calcularSaldo(1L, 1L)).thenReturn(BigDecimal.ZERO);
        when(lancamentoRepository.findByClienteIdAndUsuarioIdOrderByDataCompetenciaDescIdDesc(1L, 1L, pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        // Act
        var page = saldoService.extrato(1L, pageable);

        // Assert
        assertThat(page.getContent()).isEmpty();
        verify(lancamentoRepository, never()).idsEstornados(any(), anyLong());
    }

    @Test
    void resumoCliente_montaSaldoSituacaoETotais() {
        // Arrange
        Cliente cliente = clienteComId(1L, "Mariana");
        Lancamento compra = lancamento(1L, cliente, Natureza.DEBITO, Categoria.COMPRA, "500.00");
        compra.setDataCompetencia(LocalDate.of(2026, 11, 1));
        Lancamento pagamento = lancamento(2L, cliente, Natureza.CREDITO, Categoria.PAGAMENTO, "200.00");
        pagamento.setDataCompetencia(LocalDate.of(2026, 11, 10));
        when(clienteService.encontrarOuLancar(1L)).thenReturn(cliente);
        when(lancamentoRepository.findByClienteIdAndUsuarioId(1L, 1L)).thenReturn(List.of(compra, pagamento));
        when(lancamentoRepository.calcularSaldo(1L, 1L)).thenReturn(new BigDecimal("300.00"));

        // Act
        ResumoClienteResponse resumo = saldoService.resumoCliente(1L);

        // Assert
        assertThat(resumo.saldo()).isEqualByComparingTo("300.00");
        assertThat(resumo.situacao()).isEqualTo(SituacaoSaldo.DEVEDOR);
        assertThat(resumo.comprouTotal()).isEqualByComparingTo("500.00");
        assertThat(resumo.pagouTotal()).isEqualByComparingTo("200.00");
        assertThat(resumo.ultimoPagamentoData()).isEqualTo(LocalDate.of(2026, 11, 10));
        assertThat(resumo.compradoDesdeUltimoPagamento()).isEqualByComparingTo("0.00");
    }

    @Test
    void resumoMes_calculaMesPedidoEMesAnterior() {
        // Arrange
        Cliente cliente = clienteComId(1L, "João");
        when(lancamentoRepository.buscarDoPeriodo(1L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(
                        lancamento(1L, cliente, Natureza.DEBITO, Categoria.COMPRA, "500.00"),
                        lancamento(2L, cliente, Natureza.CREDITO, Categoria.PAGAMENTO, "200.00")));
        when(lancamentoRepository.buscarDoPeriodo(1L, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)))
                .thenReturn(List.of(
                        lancamento(3L, cliente, Natureza.DEBITO, Categoria.COMPRA, "400.00")));

        // Act
        ResumoMesResponse resumo = saldoService.resumoMes(YearMonth.of(2026, 11));

        // Assert
        assertThat(resumo.mes()).isEqualTo("2026-11");
        assertThat(resumo.vendido()).isEqualByComparingTo("500.00");
        assertThat(resumo.recebido()).isEqualByComparingTo("200.00");
        assertThat(resumo.vendidoMesAnterior()).isEqualByComparingTo("400.00");
        assertThat(resumo.recebidoMesAnterior()).isEqualByComparingTo("0.00");
    }

    @Test
    void resumoMes_janeiro_mesAnteriorEDezembroDoAnoAnterior() {
        // Act
        saldoService.resumoMes(YearMonth.of(2027, 1));

        // Assert
        verify(lancamentoRepository).buscarDoPeriodo(1L, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31));
        verify(lancamentoRepository).buscarDoPeriodo(1L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
    }

    @Test
    void resumoMes_montaTotaisEmAbertoDeClientesEFornecedores() {
        // Arrange
        when(lancamentoRepository.totalAReceber(1L)).thenReturn(emAberto("2637.40", 4L));
        when(lancamentoFornecedorRepository.totalAPagar(1L)).thenReturn(emAberto("3330.40", 2L));

        // Act
        ResumoMesResponse resumo = saldoService.resumoMes(YearMonth.of(2026, 11));

        // Assert
        assertThat(resumo.totalAReceber()).isEqualByComparingTo("2637.40");
        assertThat(resumo.clientesDevendo()).isEqualTo(4L);
        assertThat(resumo.totalAPagarFornecedores()).isEqualByComparingTo("3330.40");
        assertThat(resumo.fornecedoresAPagar()).isEqualTo(2L);
    }

    @Test
    void resumoMes_semDadosESemProjecao_retornaZeros() {
        // Act
        ResumoMesResponse resumo = saldoService.resumoMes(YearMonth.of(2026, 11));

        // Assert
        assertThat(resumo.vendido()).isEqualByComparingTo("0.00");
        assertThat(resumo.recebido()).isEqualByComparingTo("0.00");
        assertThat(resumo.vendidoMesAnterior()).isEqualByComparingTo("0.00");
        assertThat(resumo.recebidoMesAnterior()).isEqualByComparingTo("0.00");
        assertThat(resumo.totalAReceber()).isEqualByComparingTo("0.00");
        assertThat(resumo.clientesDevendo()).isZero();
        assertThat(resumo.totalAPagarFornecedores()).isEqualByComparingTo("0.00");
        assertThat(resumo.fornecedoresAPagar()).isZero();
    }

    @Test
    void resumoMensal_semFiltro_usaHistoricoTodoEMapeiaRecebidoEVendido() {
        // Arrange
        Cliente cliente = clienteComId(1L, "João");
        Lancamento venda = lancamento(1L, cliente, Natureza.DEBITO, Categoria.COMPRA, "300.00");
        venda.setDataCompetencia(LocalDate.of(2026, 10, 3));
        Lancamento pagamento = lancamento(2L, cliente, Natureza.CREDITO, Categoria.PAGAMENTO, "120.00");
        pagamento.setDataCompetencia(LocalDate.of(2026, 11, 4));
        when(lancamentoRepository.buscarTodos(1L)).thenReturn(List.of(pagamento, venda));

        // Act
        List<ResumoMensalResponse> resumo = saldoService.resumoMensal(null, null);

        // Assert
        assertThat(resumo).extracting(ResumoMensalResponse::mes).containsExactly("2026-10", "2026-11");
        assertThat(resumo.get(0).saidas()).isEqualByComparingTo("300.00");
        assertThat(resumo.get(0).entradas()).isEqualByComparingTo("0.00");
        assertThat(resumo.get(1).saidas()).isEqualByComparingTo("0.00");
        assertThat(resumo.get(1).entradas()).isEqualByComparingTo("120.00");
    }

    @Test
    void resumoMensal_comFiltro_buscaSoOIntervaloPedido() {
        // Act
        saldoService.resumoMensal(YearMonth.of(2026, 5), YearMonth.of(2026, 11));

        // Assert
        verify(lancamentoRepository).buscarDoPeriodo(1L, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 11, 30));
        verify(lancamentoRepository, never()).buscarTodos(anyLong());
    }

    @Test
    void resumoMensal_soComDe_lancaRegraDeNegocioSemConsultar() {
        // Act + Assert
        assertThatThrownBy(() -> saldoService.resumoMensal(YearMonth.of(2026, 5), null))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Informe de e ate juntos.");
        verifyNoInteractions(lancamentoRepository);
    }

    @Test
    void resumoMensal_deDepoisDeAte_lancaRegraDeNegocio() {
        // Act + Assert
        assertThatThrownBy(() -> saldoService.resumoMensal(YearMonth.of(2026, 12), YearMonth.of(2026, 11)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O mês inicial deve ser anterior ou igual ao final.");
        verifyNoInteractions(lancamentoRepository);
    }

    @Test
    void resumoMensal_estornoDeVenda_naoApareceComoRecebido() {
        // Arrange
        Cliente cliente = clienteComId(1L, "João");
        Lancamento venda = lancamento(1L, cliente, Natureza.DEBITO, Categoria.COMPRA, "200.00");
        venda.setDataCompetencia(LocalDate.of(2026, 11, 10));
        Lancamento estorno = lancamento(2L, cliente, Natureza.CREDITO, Categoria.ESTORNO, "200.00");
        estorno.setDataCompetencia(LocalDate.of(2026, 11, 12));
        estorno.setEstornoDe(venda);
        when(lancamentoRepository.buscarTodos(1L)).thenReturn(List.of(venda, estorno));

        // Act
        List<ResumoMensalResponse> resumo = saldoService.resumoMensal(null, null);

        // Assert
        assertThat(resumo).hasSize(1);
        assertThat(resumo.get(0).saidas()).isEqualByComparingTo("0.00");
        assertThat(resumo.get(0).entradas()).isEqualByComparingTo("0.00");
    }

    private TotalEmAberto emAberto(String total, Long quantidade) {
        return new TotalEmAberto() {
            @Override
            public BigDecimal getTotal() {
                return new BigDecimal(total);
            }

            @Override
            public Long getQuantidade() {
                return quantidade;
            }
        };
    }

    private Cliente clienteComId(Long id, String nome) {
        Cliente c = new Cliente(usuario);
        c.setId(id);
        c.setNome(nome);
        c.setAtivo(true);
        return c;
    }

    private Lancamento lancamento(Long id, Cliente cliente, Natureza natureza, Categoria categoria, String valor) {
        Lancamento l = new Lancamento(usuario);
        l.setId(id);
        l.setCliente(cliente);
        l.setNatureza(natureza);
        l.setCategoria(categoria);
        l.setValor(new BigDecimal(valor));
        l.setDataCompetencia(LocalDate.now());
        l.setCriadoEm(OffsetDateTime.now());
        return l;
    }
}
