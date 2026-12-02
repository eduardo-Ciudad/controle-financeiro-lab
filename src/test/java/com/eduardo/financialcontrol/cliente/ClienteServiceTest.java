package com.eduardo.financialcontrol.cliente;

import com.eduardo.financialcontrol.auth.Usuario;
import com.eduardo.financialcontrol.cliente.dto.ClienteRequest;
import com.eduardo.financialcontrol.cliente.dto.ClienteResponse;
import com.eduardo.financialcontrol.cliente.dto.ClienteResumoResponse;
import com.eduardo.financialcontrol.cliente.dto.ContagemClientesResponse;
import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.FormaPagamento;
import com.eduardo.financialcontrol.saldo.SituacaoSaldo;
import com.eduardo.financialcontrol.lancamento.LancamentoRepository;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
import com.eduardo.financialcontrol.shared.exception.RecursoNaoEncontradoException;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClienteServiceTest {

    @Mock ClienteRepository clienteRepository;
    @Mock LancamentoRepository lancamentoRepository;
    @Mock UsuarioAutenticadoService usuarioAutenticadoService;
    @InjectMocks ClienteService clienteService;

    private Usuario usuario;

    @BeforeEach
    void setUpUsuario() {
        usuario = new Usuario("Teste", "teste@lab.com", "hash");
        ReflectionTestUtils.setField(usuario, "id", 1L);
        lenient().when(usuarioAutenticadoService.getUsuario()).thenReturn(usuario);
        lenient().when(usuarioAutenticadoService.getUsuarioId()).thenReturn(1L);
    }

    @Test
    void criar_clienteValido_retornaResponse() {
        // Arrange
        ClienteRequest request = new ClienteRequest("João Silva", null, null, null, null);
        Cliente salvo = clienteComId(1L, "João Silva");
        when(clienteRepository.save(any())).thenReturn(salvo);

        // Act
        ClienteResponse response = clienteService.criar(request);

        // Assert
        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.nome()).isEqualTo("João Silva");
    }

    @Test
    void criar_documentoDuplicado_lancaExcecao() {
        // Arrange
        ClienteRequest request = new ClienteRequest("João", "123.456.789-00", null, null, null);
        Cliente existente = clienteComId(99L, "Outro");
        existente.setDocumento("123.456.789-00");
        when(clienteRepository.findByDocumentoAndUsuarioId("123.456.789-00", 1L)).thenReturn(Optional.of(existente));

        // Act & Assert
        assertThatThrownBy(() -> clienteService.criar(request))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("Documento");
    }

    @Test
    void buscarPorId_naoEncontrado_lancaExcecao() {
        // Arrange
        when(clienteRepository.findByIdAndUsuarioId(99L, 1L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> clienteService.buscarPorId(99L))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void inativar_comSaldoZero_inativa() {
        // Arrange
        Cliente cliente = clienteComId(1L, "João");
        when(clienteRepository.findByIdAndUsuarioId(1L, 1L)).thenReturn(Optional.of(cliente));
        when(lancamentoRepository.calcularSaldo(1L, 1L)).thenReturn(BigDecimal.ZERO);

        // Act
        clienteService.inativar(1L);

        // Assert
        assertThat(cliente.getAtivo()).isFalse();
        verify(clienteRepository).save(cliente);
    }

    @Test
    void inativar_comSaldoPositivo_lancaExcecao() {
        // Arrange
        Cliente cliente = clienteComId(1L, "João");
        when(clienteRepository.findByIdAndUsuarioId(1L, 1L)).thenReturn(Optional.of(cliente));
        when(lancamentoRepository.calcularSaldo(1L, 1L)).thenReturn(new BigDecimal("500.00"));

        // Act & Assert
        assertThatThrownBy(() -> clienteService.inativar(1L))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void resumo_situacaoVemDoSaldoEUltimaMovimentacaoViraEnum() {
        // Arrange
        PageRequest pageable = PageRequest.of(0, 20);
        when(clienteRepository.buscarResumo(1L, true, "TODOS", "", pageable)).thenReturn(new PageImpl<>(List.of(
                linha(1L, "Carlos", "1290.00", LocalDate.of(2026, 12, 1), "PAGAMENTO", "PIX"),
                linha(2L, "Patrícia", "-60.00", LocalDate.of(2026, 11, 18), "PAGAMENTO", "DINHEIRO"),
                linha(3L, "Ana", "0.00", null, null, null)), pageable, 3));

        // Act
        Page<ClienteResumoResponse> page = clienteService.resumo(null, null, pageable);

        // Assert
        assertThat(page.getContent()).extracting(ClienteResumoResponse::situacao)
                .containsExactly(SituacaoSaldo.DEVEDOR, SituacaoSaldo.CREDOR, SituacaoSaldo.QUITADO);
        assertThat(page.getContent().get(0).ultimaCategoria()).isEqualTo(Categoria.PAGAMENTO);
        assertThat(page.getContent().get(0).ultimaForma()).isEqualTo(FormaPagamento.PIX);
        assertThat(page.getContent().get(2).ultimaData()).isNull();
        assertThat(page.getContent().get(2).ultimaCategoria()).isNull();
        assertThat(page.getContent().get(2).ultimaForma()).isNull();
    }

    @Test
    void resumo_situacaoInvalida_lancaRegraDeNegocioSemConsultar() {
        // Act + Assert
        assertThatThrownBy(() -> clienteService.resumo("ATRASADOS", null, PageRequest.of(0, 20)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Situação inválida: ATRASADOS");
        verifyNoInteractions(clienteRepository);
    }

    @Test
    void resumo_inativos_buscaInativosSemFiltroDeSaldo() {
        // Arrange
        PageRequest pageable = PageRequest.of(0, 20);
        when(clienteRepository.buscarResumo(1L, false, "TODOS", "", pageable)).thenReturn(Page.empty(pageable));

        // Act
        clienteService.resumo("inativos", null, pageable);

        // Assert
        verify(clienteRepository).buscarResumo(1L, false, "TODOS", "", pageable);
    }

    @Test
    void resumo_devendoComBusca_repassaFiltroEBuscaAparada() {
        // Arrange
        PageRequest pageable = PageRequest.of(2, 10);
        when(clienteRepository.buscarResumo(1L, true, "DEVENDO", "Ana", pageable)).thenReturn(Page.empty(pageable));

        // Act
        clienteService.resumo("DEVENDO", "  Ana  ", pageable);

        // Assert
        verify(clienteRepository).buscarResumo(1L, true, "DEVENDO", "Ana", pageable);
    }

    @Test
    void contagem_mapeiaValoresENuloViraZero() {
        // Arrange
        when(clienteRepository.contarPorSituacao(1L)).thenReturn(new ContagemClientesView() {
            @Override public Long getTodos() { return 24L; }
            @Override public Long getDevendo() { return 4L; }
            @Override public Long getCredito() { return null; }
            @Override public Long getInativos() { return 2L; }
        });

        // Act
        ContagemClientesResponse contagem = clienteService.contagem();

        // Assert
        assertThat(contagem.todos()).isEqualTo(24L);
        assertThat(contagem.devendo()).isEqualTo(4L);
        assertThat(contagem.credito()).isZero();
        assertThat(contagem.inativos()).isEqualTo(2L);
    }

    @Test
    void consumidorBalcao_jaExiste_reaproveitaSemCriar() {
        // Arrange
        Cliente balcao = clienteComId(50L, "Consumidor balcão");
        balcao.setBalcao(true);
        when(clienteRepository.findByUsuarioIdAndBalcaoTrue(1L)).thenReturn(Optional.of(balcao));

        // Act
        Cliente resultado = clienteService.consumidorBalcao();

        // Assert
        assertThat(resultado).isSameAs(balcao);
        verify(clienteRepository, never()).save(any());
    }

    @Test
    void consumidorBalcao_naoExiste_criaComNomePadrao() {
        // Arrange
        when(clienteRepository.findByUsuarioIdAndBalcaoTrue(1L)).thenReturn(Optional.empty());
        when(clienteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Act
        Cliente resultado = clienteService.consumidorBalcao();

        // Assert
        assertThat(resultado.getNome()).isEqualTo("Consumidor balcão");
        assertThat(resultado.getBalcao()).isTrue();
        assertThat(resultado.getAtivo()).isTrue();
        assertThat(resultado.getUsuario()).isSameAs(usuario);
    }

    @Test
    void atualizar_consumidorBalcao_lancaRegraDeNegocio() {
        // Arrange
        Cliente balcao = clienteComId(50L, "Consumidor balcão");
        balcao.setBalcao(true);
        when(clienteRepository.findByIdAndUsuarioId(50L, 1L)).thenReturn(Optional.of(balcao));
        ClienteRequest request = new ClienteRequest("Outro nome", null, null, null, null);

        // Act & Assert
        assertThatThrownBy(() -> clienteService.atualizar(50L, request))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O consumidor balcão não pode ser alterado.");
        verify(clienteRepository, never()).save(any());
    }

    @Test
    void inativar_consumidorBalcao_lancaRegraDeNegocio() {
        // Arrange
        Cliente balcao = clienteComId(50L, "Consumidor balcão");
        balcao.setBalcao(true);
        when(clienteRepository.findByIdAndUsuarioId(50L, 1L)).thenReturn(Optional.of(balcao));

        // Act & Assert
        assertThatThrownBy(() -> clienteService.inativar(50L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O consumidor balcão não pode ser alterado.");
        verify(clienteRepository, never()).save(any());
    }

    private ClienteResumoView linha(Long id, String nome, String saldo, LocalDate data, String categoria, String forma) {
        return new ClienteResumoView() {
            @Override public Long getId() { return id; }
            @Override public String getNome() { return nome; }
            @Override public String getTelefone() { return null; }
            @Override public Boolean getAtivo() { return true; }
            @Override public BigDecimal getSaldo() { return new BigDecimal(saldo); }
            @Override public LocalDate getUltimaData() { return data; }
            @Override public String getUltimaCategoria() { return categoria; }
            @Override public String getUltimaForma() { return forma; }
        };
    }

    private Cliente clienteComId(Long id, String nome) {
        Cliente c = new Cliente(usuario);
        c.setId(id);
        c.setNome(nome);
        c.setAtivo(true);
        return c;
    }
}
