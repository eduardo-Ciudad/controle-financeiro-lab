package com.eduardo.financialcontrol.fornecedor;

import com.eduardo.financialcontrol.estoque.MovimentacaoEstoqueRepository;
import com.eduardo.financialcontrol.fornecedor.dto.FornecedorDetalheResponse;
import com.eduardo.financialcontrol.fornecedor.dto.FornecedorRequest;
import com.eduardo.financialcontrol.fornecedor.dto.FornecedorResumoResponse;
import com.eduardo.financialcontrol.fornecedor.dto.FornecedoresResumoResponse;
import com.eduardo.financialcontrol.saldo.SituacaoSaldo;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
import com.eduardo.financialcontrol.shared.exception.RecursoNaoEncontradoException;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.USUARIO;
import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.compra;
import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.pagamento;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FornecedorServiceTest {

    @Mock
    private FornecedorRepository fornecedorRepository;

    @Mock
    private LancamentoFornecedorRepository lancamentoFornecedorRepository;

    @Mock
    private UsuarioAutenticadoService usuarioAutenticadoService;

    @Mock
    private MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;

    @InjectMocks
    private FornecedorService service;

    private Fornecedor fornecedor;

    @BeforeEach
    void setUp() {
        lenient().when(usuarioAutenticadoService.getUsuario()).thenReturn(USUARIO);
        lenient().when(usuarioAutenticadoService.getUsuarioId()).thenReturn(1L);
        fornecedor = new Fornecedor(USUARIO);
        fornecedor.setId(7L);
        fornecedor.setNome("Atacado Rio Preto");
    }

    // ========== reativar ==========

    @Test
    void reativar_inativo_ficaAtivoESalva() {
        fornecedor.setAtivo(false);
        when(fornecedorRepository.findByIdAndUsuarioId(7L, 1L)).thenReturn(Optional.of(fornecedor));

        service.reativar(7L);

        assertThat(fornecedor.getAtivo()).isTrue();
        verify(fornecedorRepository).save(fornecedor);
    }

    @Test
    void reativar_jaAtivo_naoSalva() {
        when(fornecedorRepository.findByIdAndUsuarioId(7L, 1L)).thenReturn(Optional.of(fornecedor));

        service.reativar(7L);

        verify(fornecedorRepository, never()).save(any());
    }

    @Test
    void reativar_inexistente_lancaExcecao() {
        when(fornecedorRepository.findByIdAndUsuarioId(99L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reativar(99L)).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void encontrarOuLancar_inativo_continuaBloqueadoParaNovasCompras() {
        fornecedor.setAtivo(false);
        when(fornecedorRepository.findByIdAndUsuarioId(7L, 1L)).thenReturn(Optional.of(fornecedor));

        assertThatThrownBy(() -> service.encontrarOuLancar(7L)).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    // ========== detalhe ==========

    @Test
    void detalhe_abreInativoComSaldoETotais() {
        fornecedor.setAtivo(false);
        LocalDate dia = LocalDate.of(2026, 11, 18);
        when(fornecedorRepository.findByIdAndUsuarioId(7L, 1L)).thenReturn(Optional.of(fornecedor));
        when(lancamentoFornecedorRepository.calcularSaldoAPagar(7L, 1L)).thenReturn(new BigDecimal("130.00"));
        when(lancamentoFornecedorRepository.findByFornecedorIdAndUsuarioId(7L, 1L)).thenReturn(List.of(
                compra(1L, "630.00", dia.minusDays(10)), pagamento(2L, "500.00", dia)));

        FornecedorDetalheResponse detalhe = service.detalhe(7L);

        assertThat(detalhe.ativo()).isFalse();
        assertThat(detalhe.saldo()).isEqualByComparingTo("130.00");
        assertThat(detalhe.situacao()).isEqualTo(SituacaoSaldo.DEVEDOR);
        assertThat(detalhe.compradoTotal()).isEqualByComparingTo("630.00");
        assertThat(detalhe.pagoTotal()).isEqualByComparingTo("500.00");
        assertThat(detalhe.ultimoPagamentoData()).isEqualTo(dia);
    }

    // ========== resumo ==========

    @Test
    void resumo_indicadoresContagemEPagina() {
        YearMonth mes = YearMonth.now(ZoneId.of("America/Sao_Paulo"));
        LocalDate dia = mes.atDay(1);
        when(fornecedorRepository.buscarComSaldo(1L)).thenReturn(List.of(
                view(1L, "Atacado Rio Preto", true, "1284.00"),
                view(2L, "Distribuidora Beleza Sul", true, "648.50"),
                view(3L, "Perfumaria Central", true, "0"),
                view(4L, "Cosméticos Vale", false, "300.00")));
        when(lancamentoFornecedorRepository.buscarDoPeriodo(1L, mes.atDay(1), mes.atEndOfMonth())).thenReturn(List.of(
                compra(10L, "630.00", dia), pagamento(11L, "500.00", dia)));
        when(movimentacaoEstoqueRepository.itensCompradosNoPeriodo(1L, mes.atDay(1), mes.atEndOfMonth()))
                .thenReturn(new BigDecimal("18"));

        FornecedoresResumoResponse resumo = service.resumo(null, null, PageRequest.of(0, 2));

        assertThat(resumo.indicadores().voceDeve()).isEqualByComparingTo("1932.50");
        assertThat(resumo.indicadores().fornecedoresDevendo()).isEqualTo(2);
        assertThat(resumo.indicadores().maiorDividaNome()).isEqualTo("Atacado Rio Preto");
        assertThat(resumo.indicadores().compradoNoMes()).isEqualByComparingTo("630.00");
        assertThat(resumo.indicadores().pagoNoMes()).isEqualByComparingTo("500.00");
        assertThat(resumo.indicadores().itensCompradosNoMes()).isEqualByComparingTo("18");
        assertThat(resumo.indicadores().mes()).isEqualTo(mes.toString());
        assertThat(resumo.contagem().todos()).isEqualTo(3);
        assertThat(resumo.contagem().inativos()).isEqualTo(1);
        assertThat(resumo.fornecedores().getContent()).extracting(FornecedorResumoResponse::nome)
                .containsExactly("Atacado Rio Preto", "Distribuidora Beleza Sul");
        assertThat(resumo.fornecedores().getTotalElements()).isEqualTo(3);
    }

    @Test
    void resumo_semDividas_maiorDividaVazia() {
        when(fornecedorRepository.buscarComSaldo(1L)).thenReturn(List.of(view(3L, "Perfumaria Central", true, "0")));
        when(lancamentoFornecedorRepository.buscarDoPeriodo(any(), any(), any())).thenReturn(List.of());
        when(movimentacaoEstoqueRepository.itensCompradosNoPeriodo(any(), any(), any())).thenReturn(null);

        FornecedoresResumoResponse resumo = service.resumo("TODOS", null, PageRequest.of(0, 20));

        assertThat(resumo.indicadores().maiorDividaNome()).isNull();
        assertThat(resumo.indicadores().voceDeve()).isEqualByComparingTo("0");
        assertThat(resumo.indicadores().itensCompradosNoMes()).isEqualByComparingTo("0");
    }

    // ========== documento ==========

    @Test
    void criar_documentoDuplicadoNaMesmaConta_lancaExcecao() {
        Fornecedor outro = new Fornecedor(USUARIO);
        outro.setId(8L);
        when(fornecedorRepository.findByDocumentoAndUsuarioId("12.345.678/0001-90", 1L)).thenReturn(Optional.of(outro));

        assertThatThrownBy(() -> service.criar(new FornecedorRequest("Atacado", "12.345.678/0001-90", null, null, null)))
                .isInstanceOf(RegraDeNegocioException.class);
        verify(fornecedorRepository, never()).save(any());
    }

    private static FornecedorComSaldoView view(Long id, String nome, boolean ativo, String saldo) {
        return new ViewFake(id, nome, ativo, new BigDecimal(saldo));
    }

    private record ViewFake(Long id, String nome, boolean ativo, BigDecimal saldo) implements FornecedorComSaldoView {
        public Long getId() { return id; }
        public String getNome() { return nome; }
        public String getDocumento() { return null; }
        public String getTelefone() { return null; }
        public String getEmail() { return null; }
        public Boolean getAtivo() { return ativo; }
        public BigDecimal getSaldo() { return saldo; }
        public LocalDate getUltimaData() { return null; }
        public String getUltimaCategoria() { return null; }
        public String getUltimaCategoriaOriginal() { return null; }
        public String getUltimaForma() { return null; }
        public BigDecimal getUltimaQuantidadeItens() { return null; }
    }
}
