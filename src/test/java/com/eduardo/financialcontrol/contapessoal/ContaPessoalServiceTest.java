package com.eduardo.financialcontrol.contapessoal;

import com.eduardo.financialcontrol.auth.Usuario;
import com.eduardo.financialcontrol.pessoal.CategoriaConta;
import com.eduardo.financialcontrol.pessoal.ContaPessoal;
import com.eduardo.financialcontrol.pessoal.ContaPessoalRepository;
import com.eduardo.financialcontrol.pessoal.ContaPessoalService;
import com.eduardo.financialcontrol.pessoal.EscopoConta;
import com.eduardo.financialcontrol.pessoal.FormaPagamentoConta;
import com.eduardo.financialcontrol.pessoal.GrupoConta;
import com.eduardo.financialcontrol.pessoal.GrupoContaRepository;
import com.eduardo.financialcontrol.pessoal.Repeticao;
import com.eduardo.financialcontrol.pessoal.SituacaoConta;
import com.eduardo.financialcontrol.pessoal.StatusConta;
import com.eduardo.financialcontrol.pessoal.TipoGrupoConta;
import com.eduardo.financialcontrol.pessoal.dto.AtualizarContaRequest;
import com.eduardo.financialcontrol.pessoal.dto.ContaPessoalRequest;
import com.eduardo.financialcontrol.pessoal.dto.ContaPessoalResponse;
import com.eduardo.financialcontrol.pessoal.dto.PagamentoContaRequest;
import com.eduardo.financialcontrol.pessoal.dto.PainelContasResponse;
import com.eduardo.financialcontrol.pessoal.dto.ParcelamentoRequest;
import com.eduardo.financialcontrol.pessoal.dto.ResumoMensalPessoalResponse;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
import com.eduardo.financialcontrol.shared.exception.RecursoNaoEncontradoException;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(SpringExtension.class)
class ContaPessoalServiceTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");

    @Mock
    ContaPessoalRepository contaPessoalRepository;

    @Mock
    UsuarioAutenticadoService usuarioAutenticadoService;

    @Mock
    GrupoContaRepository grupoContaRepository;

    @InjectMocks
    ContaPessoalService contaPessoalService;

    private Usuario usuario;

    @BeforeEach
    void setUpUsuario() {
        usuario = new Usuario("Teste", "teste@lab.com", "hash");
        ReflectionTestUtils.setField(usuario, "id", 1L);
        lenient().when(usuarioAutenticadoService.getUsuario()).thenReturn(usuario);
        lenient().when(usuarioAutenticadoService.getUsuarioId()).thenReturn(1L);
    }

    @Test
    void criar_contaValida_retornaResponse() {
        ContaPessoalRequest request = new ContaPessoalRequest(
                "Aluguel", new BigDecimal("1500.00"),
                LocalDate.of(2026, 7, 10)
        );
        when(contaPessoalRepository.save(any())).thenAnswer(inv -> {
            ContaPessoal c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });

        // Act
        ContaPessoalResponse response = contaPessoalService.criar(request);

        // Assert
        assertThat(response.descricao()).isEqualTo("Aluguel");
        assertThat(response.valor()).isEqualByComparingTo("1500.00");
        assertThat(response.status()).isEqualTo(StatusConta.PENDENTE);
    }

   // ========== PAGAR ==========

    @Test

    void pagar_contaPendente_marcaComoPaga() {
        // Arrange
        ContaPessoal conta = contaComId(1L, "Internet", "120.00",
                StatusConta.PENDENTE);
        when(contaPessoalRepository.findByIdAndUsuarioId(1L, 1L))
                .thenReturn(Optional.of(conta));

        // Act
        ContaPessoalResponse response = contaPessoalService.pagar(1L);

        // Assert
        assertThat(response.status()).isEqualTo(StatusConta.PAGA);
        assertThat(response.dataPagamento()).isEqualTo(LocalDate.now(SP));
    }

    @Test

    void pagar_contaJaPaga_lancaExcecao() {
        // Arrange
        ContaPessoal conta = contaComId(1L, "Internet", "120.00",
                StatusConta.PAGA);
        when(contaPessoalRepository.findByIdAndUsuarioId(1L, 1L))
                .thenReturn(Optional.of(conta));

        // Act & Assert
        assertThatThrownBy(() -> contaPessoalService.pagar(1L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("já está paga");
    }

    @Test
    void pagar_contaInexistente_lancaExcecao() {
        when(contaPessoalRepository.findByIdAndUsuarioId(99L, 1L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> contaPessoalService.pagar(99L))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

     // ========== PARCELAMENTO ==========

    @Test

    void criarParcelamento_divisaoExata_todasParcelasIguais() {
        // Arrange — R$ 300,00 / 3 = R$ 100,00 exatos
        ParcelamentoRequest request = new ParcelamentoRequest(
                "Notebook", new BigDecimal("300.00"),
                3, LocalDate.of(2026, 7, 10)
        );

        when(contaPessoalRepository.saveAll(any()))
                .thenAnswer(inv -> {
                    List<ContaPessoal> lista = inv.getArgument(0);
                    long id = 1;
                    for (ContaPessoal c : lista) c.setId(id++);
                    return lista;
                });

        // Act
        List<ContaPessoalResponse> parcelas =
                contaPessoalService.criarParcelamento(request);

        // Assert
        assertThat(parcelas).hasSize(3);
        assertThat(parcelas.get(0).valor()).isEqualByComparingTo("100.00");
        assertThat(parcelas.get(1).valor()).isEqualByComparingTo("100.00");
        assertThat(parcelas.get(2).valor()).isEqualByComparingTo("100.00");
    }

   @Test

    void criarParcelamento_divisaoComResto_centavosNaUltimaParcela() {
        // Arrange — R$ 100,00 / 3 = R$ 33,33...
        // Parcelas 1 e 2: R$ 33,33
        // Parcela 3:       R$ 33,34 (absorve o centavo)
        ParcelamentoRequest request = new ParcelamentoRequest(
                "Curso Java", new BigDecimal("100.00"),
                3, LocalDate.of(2026, 8, 1)
        );

        when(contaPessoalRepository.saveAll(any()))
                .thenAnswer(inv -> {
                    List<ContaPessoal> lista = inv.getArgument(0);
                    long id = 1;
                    for (ContaPessoal c : lista) c.setId(id++);
                    return lista;
                });

        // Act
        List<ContaPessoalResponse> parcelas =
                contaPessoalService.criarParcelamento(request);

        // Assert
        assertThat(parcelas).hasSize(3);
        assertThat(parcelas.get(0).valor()).isEqualByComparingTo("33.33");
        assertThat(parcelas.get(1).valor()).isEqualByComparingTo("33.33");
        assertThat(parcelas.get(2).valor()).isEqualByComparingTo("33.34");

        // Garantia extra: soma das parcelas == valor total
        BigDecimal soma = parcelas.stream()
                .map(ContaPessoalResponse::valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(soma).isEqualByComparingTo("100.00");
    }

    @Test

    void criarParcelamento_datasIncrementaisMensais() {
        // Arrange
        ParcelamentoRequest request = new ParcelamentoRequest(
                "Celular", new BigDecimal("600.00"),
                3, LocalDate.of(2026, 7, 15)
        );

        when(contaPessoalRepository.saveAll(any()))
                .thenAnswer(inv -> {
                    List<ContaPessoal> lista = inv.getArgument(0);
                    long id = 1;
                    for (ContaPessoal c : lista) c.setId(id++);
                    return lista;
                });

        // Act
        List<ContaPessoalResponse> parcelas =
                contaPessoalService.criarParcelamento(request);

        // Assert
        assertThat(parcelas.get(0).dataVencimento())
                .isEqualTo(LocalDate.of(2026, 7, 15));
        assertThat(parcelas.get(1).dataVencimento())
                .isEqualTo(LocalDate.of(2026, 8, 15));
        assertThat(parcelas.get(2).dataVencimento())
                .isEqualTo(LocalDate.of(2026, 9, 15));
    }

   @Test

    void criarParcelamento_descricaoComNumeracao() {
        // Arrange
        ParcelamentoRequest request = new ParcelamentoRequest(
                "Monitor", new BigDecimal("900.00"),
                3, LocalDate.of(2026, 7, 1)
        );

        when(contaPessoalRepository.saveAll(any()))
                .thenAnswer(inv -> {
                    List<ContaPessoal> lista = inv.getArgument(0);
                    long id = 1;
                    for (ContaPessoal c : lista) c.setId(id++);
                    return lista;
                });

        // Act
        List<ContaPessoalResponse> parcelas =
                contaPessoalService.criarParcelamento(request);

        // Assert
        assertThat(parcelas.get(0).descricao()).isEqualTo("Monitor (1/3)");
        assertThat(parcelas.get(1).descricao()).isEqualTo("Monitor (2/3)");
        assertThat(parcelas.get(2).descricao()).isEqualTo("Monitor (3/3)");
    }

       // ========== RESUMO ==========

    @Test

    void resumo_contasMistas_calculaTotaisCorretos() {
        // Arrange
        ContaPessoal paga = contaComId(1L, "Internet", "120.00",
                StatusConta.PAGA);
        ContaPessoal pendente = contaComId(2L, "Aluguel", "1500.00",
                StatusConta.PENDENTE);

        YearMonth mesAtual = YearMonth.now(SP);
        paga.setDataVencimento(mesAtual.atDay(5));
        pendente.setDataVencimento(mesAtual.atDay(10));

        when(contaPessoalRepository
                .findByDataVencimentoBetweenAndUsuarioIdOrderByDataVencimentoAsc(
                        mesAtual.atDay(1), mesAtual.atEndOfMonth(), 1L))
                .thenReturn(List.of(paga, pendente));

        // Act
        ResumoMensalPessoalResponse resumo =
                contaPessoalService.resumo(null); // null = mês atual

        // Assert
        assertThat(resumo.totalMes()).isEqualByComparingTo("1620.00");
        assertThat(resumo.totalPago()).isEqualByComparingTo("120.00");
        assertThat(resumo.totalPendente()).isEqualByComparingTo("1500.00");

    }
 // ========== DELETAR ==========

    @Test

    void deletar_contaExistente_chamaDelete() {
        // Arrange
        ContaPessoal conta = contaComId(1L, "Internet", "120.00",
                StatusConta.PENDENTE);
        when(contaPessoalRepository.findByIdAndUsuarioId(1L, 1L))
                .thenReturn(Optional.of(conta));

        // Act
        contaPessoalService.deletar(1L);

        // Assert
        verify(contaPessoalRepository).delete(conta);
    }

    @Test
    void deletar_contaInexistente_lancaExcecao() {
        when(contaPessoalRepository.findByIdAndUsuarioId(99L, 1L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> contaPessoalService.deletar(99L))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

      // ========== LISTAR ==========

    @Test

    void listar_comMesEStatus_filtraCorretamente() {
        // Arrange
        when(contaPessoalRepository
                .findByDataVencimentoBetweenAndStatusAndUsuarioIdOrderByDataVencimentoAsc(
                        LocalDate.of(2026, 6, 1),
                        LocalDate.of(2026, 6, 30),
                        StatusConta.PENDENTE, 1L))
                .thenReturn(List.of());

        // Act
        List<ContaPessoalResponse> result =
                contaPessoalService.listar("2026-06", StatusConta.PENDENTE);

        // Assert
        assertThat(result).isEmpty();
        verify(contaPessoalRepository, never())
                .findByDataVencimentoBetweenAndUsuarioIdOrderByDataVencimentoAsc(any(), any(), any());
    }

    @Test
    void listar_semMes_usaMesAtual() {
        // Arrange
        YearMonth atual = YearMonth.now(SP);
        when(contaPessoalRepository
                .findByDataVencimentoBetweenAndUsuarioIdOrderByDataVencimentoAsc(
                        atual.atDay(1), atual.atEndOfMonth(), 1L))
                .thenReturn(List.of());

        // Act
        contaPessoalService.listar(null, null);

        // Assert — confirma que usou o mês atual como fallback
        verify(contaPessoalRepository)
                .findByDataVencimentoBetweenAndUsuarioIdOrderByDataVencimentoAsc(
                        atual.atDay(1), atual.atEndOfMonth(), 1L);
    }


    // ========== CRIAR COM REPETIÇÃO ==========

    @Test
    void criar_parcelada_criaGrupoEParcelasSemNumerarADescricao() {
        salvarGrupoEContas();
        ContaPessoalRequest request = new ContaPessoalRequest("Vitrine refrigerada", new BigDecimal("4500.00"),
                LocalDate.of(2026, 12, 15), CategoriaConta.EQUIPAMENTOS, Repeticao.PARCELADA, 10);

        ContaPessoalResponse response = contaPessoalService.criar(request);

        List<ContaPessoal> parcelas = capturarSaveAll();
        assertThat(parcelas).hasSize(10);
        assertThat(parcelas).allSatisfy(c -> {
            assertThat(c.getDescricao()).isEqualTo("Vitrine refrigerada");
            assertThat(c.getCategoria()).isEqualTo(CategoriaConta.EQUIPAMENTOS);
            assertThat(c.getValor()).isEqualByComparingTo("450.00");
        });
        assertThat(parcelas.get(9).getNumeroParcela()).isEqualTo(10);
        assertThat(parcelas.get(9).getDataVencimento()).isEqualTo(LocalDate.of(2027, 9, 15));
        assertThat(response.tipoGrupo()).isEqualTo(TipoGrupoConta.PARCELADA);
        assertThat(response.totalParcelas()).isEqualTo(10);
        assertThat(response.numeroParcela()).isEqualTo(1);
    }

    @Test
    void criar_parceladaSemQuantidade_lancaExcecao() {
        ContaPessoalRequest request = new ContaPessoalRequest("Vitrine", new BigDecimal("4500.00"),
                LocalDate.of(2026, 12, 15), null, Repeticao.PARCELADA, null);

        assertThatThrownBy(() -> contaPessoalService.criar(request)).isInstanceOf(RegraDeNegocioException.class);
        verify(contaPessoalRepository, never()).saveAll(any());
    }

    @Test
    void criar_mensal_geraOcorrenciasAteOHorizonteDeDozeMeses() {
        salvarGrupoEContas();
        LocalDate hoje = LocalDate.now(SP);
        ContaPessoalRequest request = new ContaPessoalRequest("Aluguel da loja", new BigDecimal("1800.00"),
                hoje.withDayOfMonth(5), CategoriaConta.ALUGUEL, Repeticao.MENSAL, null);

        ContaPessoalResponse response = contaPessoalService.criar(request);

        List<ContaPessoal> contas = capturarSaveAll();
        assertThat(contas).hasSize(12);
        assertThat(contas.get(11).getDataVencimento()).isEqualTo(YearMonth.now(SP).plusMonths(11).atDay(5));
        assertThat(contas).extracting(ContaPessoal::getNumeroParcela).startsWith(1, 2, 3);
        assertThat(response.tipoGrupo()).isEqualTo(TipoGrupoConta.MENSAL);
        assertThat(response.totalParcelas()).isNull();
    }

    @Test
    void criar_semRepeticao_categoriaPadraoOutros() {
        when(contaPessoalRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ContaPessoalResponse response = contaPessoalService.criar(
                new ContaPessoalRequest("Boleto avulso", new BigDecimal("10.00"), LocalDate.now(SP)));

        assertThat(response.categoria()).isEqualTo(CategoriaConta.OUTROS);
        assertThat(response.grupoId()).isNull();
        verify(grupoContaRepository, never()).save(any());
    }

    // ========== PAGAR COM DADOS ==========

    @Test
    void pagar_comDados_guardaValorFormaDataEObservacao() {
        ContaPessoal conta = contaComId(1L, "Energia elétrica", "342.18", StatusConta.PENDENTE);
        when(contaPessoalRepository.findByIdAndUsuarioId(1L, 1L)).thenReturn(Optional.of(conta));
        LocalDate ontem = LocalDate.now(SP).minusDays(1);

        ContaPessoalResponse response = contaPessoalService.pagar(1L, new PagamentoContaRequest(
                new BigDecimal("348.91"), ontem, FormaPagamentoConta.PIX, "  com multa "));

        assertThat(response.valorPago()).isEqualByComparingTo("348.91");
        assertThat(response.dataPagamento()).isEqualTo(ontem);
        assertThat(response.formaPagamento()).isEqualTo(FormaPagamentoConta.PIX);
        assertThat(response.observacao()).isEqualTo("com multa");
        assertThat(response.situacao()).isEqualTo(SituacaoConta.PAGA);
    }

    @Test
    void pagar_semDados_usaValorDaConta() {
        ContaPessoal conta = contaComId(1L, "Internet", "119.90", StatusConta.PENDENTE);
        when(contaPessoalRepository.findByIdAndUsuarioId(1L, 1L)).thenReturn(Optional.of(conta));

        ContaPessoalResponse response = contaPessoalService.pagar(1L);

        assertThat(response.valorPago()).isEqualByComparingTo("119.90");
        assertThat(response.formaPagamento()).isNull();
    }

    @Test
    void pagar_dataFutura_lancaExcecao() {
        ContaPessoal conta = contaComId(1L, "Internet", "119.90", StatusConta.PENDENTE);
        when(contaPessoalRepository.findByIdAndUsuarioId(1L, 1L)).thenReturn(Optional.of(conta));

        assertThatThrownBy(() -> contaPessoalService.pagar(1L, new PagamentoContaRequest(
                null, LocalDate.now(SP).plusDays(1), null, null)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("futura");
        assertThat(conta.getStatus()).isEqualTo(StatusConta.PENDENTE);
    }

    // ========== DESFAZER PAGAMENTO ==========

    @Test
    void desfazerPagamento_voltaParaPendenteELimpaOsDados() {
        ContaPessoal conta = contaComId(1L, "Internet", "119.90", StatusConta.PAGA);
        conta.setDataPagamento(LocalDate.now(SP));
        conta.setValorPago(new BigDecimal("119.90"));
        conta.setFormaPagamento(FormaPagamentoConta.BOLETO);
        when(contaPessoalRepository.findByIdAndUsuarioId(1L, 1L)).thenReturn(Optional.of(conta));

        ContaPessoalResponse response = contaPessoalService.desfazerPagamento(1L);

        assertThat(response.status()).isEqualTo(StatusConta.PENDENTE);
        assertThat(conta.getDataPagamento()).isNull();
        assertThat(conta.getValorPago()).isNull();
        assertThat(conta.getFormaPagamento()).isNull();
    }

    @Test
    void desfazerPagamento_contaPendente_lancaExcecao() {
        ContaPessoal conta = contaComId(1L, "Internet", "119.90", StatusConta.PENDENTE);
        when(contaPessoalRepository.findByIdAndUsuarioId(1L, 1L)).thenReturn(Optional.of(conta));

        assertThatThrownBy(() -> contaPessoalService.desfazerPagamento(1L)).isInstanceOf(RegraDeNegocioException.class);
    }

    // ========== EDITAR E EXCLUIR EM GRUPO ==========

    @Test
    void atualizar_aplicarNasProximas_mudaSoAsPendentesSeguintes() {
        GrupoConta grupo = grupo(TipoGrupoConta.MENSAL);
        ContaPessoal paga = noGrupo(contaComId(1L, "Aluguel", "1800.00", StatusConta.PAGA), grupo, 1);
        ContaPessoal atual = noGrupo(contaComId(2L, "Aluguel", "1800.00", StatusConta.PENDENTE), grupo, 2);
        ContaPessoal proxima = noGrupo(contaComId(3L, "Aluguel", "1800.00", StatusConta.PENDENTE), grupo, 3);
        when(contaPessoalRepository.findByIdAndUsuarioId(2L, 1L)).thenReturn(Optional.of(atual));
        when(contaPessoalRepository.findByGrupoIdOrderByNumeroParcelaAsc(50L)).thenReturn(List.of(paga, atual, proxima));

        contaPessoalService.atualizar(2L, new AtualizarContaRequest("Aluguel da loja", CategoriaConta.ALUGUEL,
                new BigDecimal("1950.00"), LocalDate.of(2027, 1, 5), true));

        assertThat(atual.getValor()).isEqualByComparingTo("1950.00");
        assertThat(proxima.getValor()).isEqualByComparingTo("1950.00");
        assertThat(proxima.getDescricao()).isEqualTo("Aluguel da loja");
        assertThat(paga.getValor()).isEqualByComparingTo("1800.00");
    }

    @Test
    void atualizar_semAplicarNasProximas_mudaSoEsta() {
        GrupoConta grupo = grupo(TipoGrupoConta.MENSAL);
        ContaPessoal atual = noGrupo(contaComId(2L, "Aluguel", "1800.00", StatusConta.PENDENTE), grupo, 2);
        when(contaPessoalRepository.findByIdAndUsuarioId(2L, 1L)).thenReturn(Optional.of(atual));

        contaPessoalService.atualizar(2L, new AtualizarContaRequest("Aluguel", null,
                new BigDecimal("1950.00"), LocalDate.of(2027, 1, 5), false));

        verify(contaPessoalRepository, never()).findByGrupoIdOrderByNumeroParcelaAsc(any());
        assertThat(atual.getCategoria()).isEqualTo(CategoriaConta.OUTROS);
    }

    @Test
    void deletar_proximas_apagaEstaEAsPendentesSeguintesEEncerraOGrupo() {
        GrupoConta grupo = grupo(TipoGrupoConta.MENSAL);
        ContaPessoal paga = noGrupo(contaComId(1L, "Aluguel", "1800.00", StatusConta.PAGA), grupo, 1);
        ContaPessoal atual = noGrupo(contaComId(2L, "Aluguel", "1800.00", StatusConta.PENDENTE), grupo, 2);
        ContaPessoal proxima = noGrupo(contaComId(3L, "Aluguel", "1800.00", StatusConta.PENDENTE), grupo, 3);
        when(contaPessoalRepository.findByIdAndUsuarioId(2L, 1L)).thenReturn(Optional.of(atual));
        when(contaPessoalRepository.findByGrupoIdOrderByNumeroParcelaAsc(50L)).thenReturn(List.of(paga, atual, proxima));

        contaPessoalService.deletar(2L, EscopoConta.PROXIMAS);

        verify(contaPessoalRepository).deleteAll(List.of(atual, proxima));
        assertThat(grupo.getAtivo()).isFalse();
    }

    @Test
    void deletar_proximasSemGrupo_apagaSoEsta() {
        ContaPessoal conta = contaComId(1L, "Avulsa", "10.00", StatusConta.PENDENTE);
        when(contaPessoalRepository.findByIdAndUsuarioId(1L, 1L)).thenReturn(Optional.of(conta));

        contaPessoalService.deletar(1L, EscopoConta.PROXIMAS);

        verify(contaPessoalRepository).delete(conta);
    }

    // ========== COMPLETAR MENSAIS ==========

    @Test
    void completarMensais_geraOsMesesQueFaltamComOValorDaUltimaEODiaOriginal() {
        GrupoConta grupo = grupo(TipoGrupoConta.MENSAL);
        ContaPessoal jan = noGrupo(contaComId(1L, "Aluguel", "1800.00", StatusConta.PAGA), grupo, 1);
        jan.setDataVencimento(LocalDate.of(2027, 1, 31));
        ContaPessoal fev = noGrupo(contaComId(2L, "Aluguel", "1950.00", StatusConta.PENDENTE), grupo, 2);
        fev.setDataVencimento(LocalDate.of(2027, 2, 28));
        when(grupoContaRepository.findByUsuarioIdAndTipoAndAtivoTrue(1L, TipoGrupoConta.MENSAL)).thenReturn(List.of(grupo));
        when(contaPessoalRepository.findByGrupoIdOrderByNumeroParcelaAsc(50L)).thenReturn(List.of(jan, fev));
        when(contaPessoalRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        contaPessoalService.completarMensais(1L, YearMonth.of(2027, 4));

        List<ContaPessoal> novas = capturarSaveAll();
        assertThat(novas).extracting(ContaPessoal::getDataVencimento)
                .containsExactly(LocalDate.of(2027, 3, 31), LocalDate.of(2027, 4, 30));
        assertThat(novas).extracting(ContaPessoal::getNumeroParcela).containsExactly(3, 4);
        assertThat(novas).allSatisfy(c -> assertThat(c.getValor()).isEqualByComparingTo("1950.00"));
    }

    @Test
    void completarMensais_jaCompleto_naoSalvaNada() {
        GrupoConta grupo = grupo(TipoGrupoConta.MENSAL);
        ContaPessoal abr = noGrupo(contaComId(1L, "Aluguel", "1800.00", StatusConta.PENDENTE), grupo, 4);
        abr.setDataVencimento(LocalDate.of(2027, 4, 5));
        when(grupoContaRepository.findByUsuarioIdAndTipoAndAtivoTrue(1L, TipoGrupoConta.MENSAL)).thenReturn(List.of(grupo));
        when(contaPessoalRepository.findByGrupoIdOrderByNumeroParcelaAsc(50L)).thenReturn(List.of(abr));

        contaPessoalService.completarMensais(1L, YearMonth.of(2027, 4));

        verify(contaPessoalRepository, never()).saveAll(any());
    }

    // ========== PAINEL E VENCIDAS ==========

    @Test
    void painel_completaMensaisAteOHorizonteEBuscaOMes() {
        LocalDate hoje = LocalDate.now(SP);
        YearMonth mes = YearMonth.from(hoje);
        when(grupoContaRepository.findByUsuarioIdAndTipoAndAtivoTrue(1L, TipoGrupoConta.MENSAL)).thenReturn(List.of());
        when(contaPessoalRepository.buscarParaPainel(1L, mes.atDay(1), mes.atEndOfMonth(), hoje.plusDays(7)))
                .thenReturn(List.of());

        PainelContasResponse painel = contaPessoalService.painel(null, null, null);

        assertThat(painel.mes()).isEqualTo(mes.toString());
        assertThat(painel.contagem().todas()).isZero();
    }

    @Test
    void vencidas_pendentesAntesDeHojeEmSaoPaulo() {
        LocalDate hoje = LocalDate.now(SP);
        ContaPessoal energia = contaComId(1L, "Energia", "342.18", StatusConta.PENDENTE);
        energia.setDataVencimento(hoje.minusDays(5));
        when(contaPessoalRepository.findByStatusAndDataVencimentoBeforeAndUsuarioIdOrderByDataVencimentoAsc(
                StatusConta.PENDENTE, hoje, 1L)).thenReturn(List.of(energia));

        List<ContaPessoalResponse> vencidas = contaPessoalService.vencidas();

        assertThat(vencidas).hasSize(1);
        assertThat(vencidas.get(0).situacao()).isEqualTo(SituacaoConta.VENCIDA);
        assertThat(vencidas.get(0).diasParaVencer()).isEqualTo(-5);
    }

    private void salvarGrupoEContas() {
        when(grupoContaRepository.save(any())).thenAnswer(inv -> {
            GrupoConta g = inv.getArgument(0);
            g.setId(50L);
            return g;
        });
        when(contaPessoalRepository.saveAll(any())).thenAnswer(inv -> {
            List<ContaPessoal> lista = inv.getArgument(0);
            long id = 1;
            for (ContaPessoal c : lista) c.setId(id++);
            return lista;
        });
    }

    @SuppressWarnings("unchecked")
    private List<ContaPessoal> capturarSaveAll() {
        ArgumentCaptor<List<ContaPessoal>> captor = ArgumentCaptor.forClass(List.class);
        verify(contaPessoalRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    private GrupoConta grupo(TipoGrupoConta tipo) {
        GrupoConta g = new GrupoConta(usuario);
        g.setId(50L);
        g.setTipo(tipo);
        g.setDescricao("Aluguel");
        return g;
    }

    private static ContaPessoal noGrupo(ContaPessoal conta, GrupoConta grupo, int numero) {
        conta.setGrupo(grupo);
        conta.setNumeroParcela(numero);
        return conta;
    }

    private ContaPessoal contaComId(Long id, String descricao,
                                    String valor, StatusConta status) {
        ContaPessoal c = new ContaPessoal(usuario);
        c.setId(id);
        c.setDescricao(descricao);
        c.setValor(new BigDecimal(valor));
        c.setStatus(status);
        c.setDataVencimento(LocalDate.now(SP));
        return c;


    }
}