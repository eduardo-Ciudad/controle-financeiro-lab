package com.eduardo.financialcontrol.estoque;

import com.eduardo.financialcontrol.estoque.dto.AjusteEstoqueRequest;
import com.eduardo.financialcontrol.estoque.dto.EstoqueResponse;
import com.eduardo.financialcontrol.estoque.dto.MovimentacaoEstoqueLinha;
import com.eduardo.financialcontrol.produto.CatalogoEstoque;
import com.eduardo.financialcontrol.produto.ProdutoComEstoque;
import com.eduardo.financialcontrol.produto.dto.IndicadoresEstoque;
import com.eduardo.financialcontrol.produto.Produto;
import com.eduardo.financialcontrol.produto.ProdutoRepository;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
import com.eduardo.financialcontrol.shared.exception.RecursoNaoEncontradoException;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
@Slf4j
@Service
@RequiredArgsConstructor
public class EstoqueService {

    private static final ZoneId FUSO_PADRAO = ZoneId.of("America/Sao_Paulo");
    private static final int DIAS_DE_GIRO = 30;

    private final MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;
    private final ProdutoRepository produtoRepository;
    private final UsuarioAutenticadoService usuarioAutenticadoService;

    @Transactional(readOnly = true)
    public BigDecimal calcularEstoque(Long produtoId) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        return movimentacaoEstoqueRepository.calcularEstoque(produtoId, usuarioId);
    }

    @Transactional
    public MovimentacaoEstoque registrarEntrada(Produto produto, BigDecimal quantidade, BigDecimal precoUnitario,
                                                OrigemMovimentacao origem, Long lancamentoClienteId, LocalDate dataCompetencia) {
        return salvar(produto, TipoMovimentacao.ENTRADA, quantidade, precoUnitario, origem, lancamentoClienteId, null, dataCompetencia);
    }

    @Transactional
    public MovimentacaoEstoque registrarSaida(Produto produto, BigDecimal quantidade, BigDecimal precoUnitario,
                                              OrigemMovimentacao origem, Long lancamentoClienteId, LocalDate dataCompetencia) {
        return salvar(produto, TipoMovimentacao.SAIDA, quantidade, precoUnitario, origem, lancamentoClienteId, null, dataCompetencia);
    }

    @Transactional
    public MovimentacaoEstoque registrarEntradaFornecedor(Produto produto, BigDecimal quantidade, BigDecimal precoUnitario,
                                                          OrigemMovimentacao origem, Long lancamentoFornecedorId, LocalDate dataCompetencia) {
        return salvar(produto, TipoMovimentacao.ENTRADA, quantidade, precoUnitario, origem, null, lancamentoFornecedorId, dataCompetencia);
    }

    @Transactional
    public MovimentacaoEstoque registrarSaidaFornecedor(Produto produto, BigDecimal quantidade, BigDecimal precoUnitario,
                                                        OrigemMovimentacao origem, Long lancamentoFornecedorId, LocalDate dataCompetencia) {
        return salvar(produto, TipoMovimentacao.SAIDA, quantidade, precoUnitario, origem, null, lancamentoFornecedorId, dataCompetencia);
    }

    @Transactional(readOnly = true)
    public BigDecimal valorEmEstoque(Produto produto) {
        return calcularEstoque(produto.getId()).multiply(produto.getPrecoVenda()).setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional(readOnly = true)
    public Map<String, BigDecimal> calcularValorTotalEstoque() {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        List<ProdutoComEstoque> produtos = produtoRepository.buscarComEstoque(usuarioId).stream()
                .map(ProdutoComEstoque::de)
                .toList();
        IndicadoresEstoque indicadores = CatalogoEstoque.indicadores(produtos);
        return Map.of(
                "totalCusto", indicadores.valorCusto(),
                "totalVenda", indicadores.valorVenda()
        );
    }

    @Transactional(readOnly = true)
    public Page<MovimentacaoEstoqueLinha> movimentacoes(Long produtoId, Pageable pageable) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        produtoRepository.findByIdAndUsuarioId(produtoId, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Produto não encontrado: " + produtoId));

        Page<MovimentacaoEstoqueView> page = movimentacaoEstoqueRepository.buscarMovimentacoes(produtoId, usuarioId, pageable);
        BigDecimal saldoAtual = movimentacaoEstoqueRepository.calcularEstoque(produtoId, usuarioId);
        BigDecimal maisRecentes = pageable.getOffset() > 0
                ? movimentacaoEstoqueRepository.somaDosMaisRecentes(produtoId, usuarioId, (int) pageable.getOffset())
                : BigDecimal.ZERO;

        List<MovimentacaoEstoqueLinha> linhas = ExtratoEstoque.montar(page.getContent(), saldoAtual, maisRecentes);
        return new PageImpl<>(linhas, pageable, page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public BigDecimal vendidosUltimos30Dias(Long produtoId) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        LocalDate desde = hoje().minusDays(DIAS_DE_GIRO - 1L);
        BigDecimal vendidos = movimentacaoEstoqueRepository.vendidosDesde(produtoId, usuarioId, desde);
        return vendidos == null || vendidos.signum() < 0 ? BigDecimal.ZERO : vendidos;
    }

    @Transactional
    public MovimentacaoEstoque registrarEstoqueInicial(Produto produto, BigDecimal quantidade) {
        BigDecimal preco = produto.getPrecoCusto() != null ? produto.getPrecoCusto() : produto.getPrecoVenda();
        MovimentacaoEstoque movimentacao = montar(produto, TipoMovimentacao.ENTRADA, quantidade, preco,
                OrigemMovimentacao.AJUSTE, null, null, hoje());
        movimentacao.setMotivoAjuste(MotivoAjuste.CONTAGEM);
        movimentacao.setObservacao("Estoque inicial");
        return movimentacaoEstoqueRepository.save(movimentacao);
    }

    @Transactional(readOnly = true)
    public EstoqueResponse consultarEstoque(Long produtoId) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        Produto produto = produtoRepository.findByIdAndUsuarioId(produtoId, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Produto não encontrado: " + produtoId));
        BigDecimal quantidadeAtual = movimentacaoEstoqueRepository.calcularEstoque(produtoId, usuarioId);
        BigDecimal valor = quantidadeAtual.multiply(produto.getPrecoVenda()).setScale(2, RoundingMode.HALF_UP);
        return new EstoqueResponse(produto.getId(), produto.getNome(), quantidadeAtual, valor);
    }

    @Transactional
    public EstoqueResponse registrarAjuste(Long produtoId, AjusteEstoqueRequest request) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        Produto produto = produtoRepository.findByIdAndUsuarioId(produtoId, usuarioId)
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Produto não encontrado: " + produtoId));

        if (request.tipo() == TipoMovimentacao.SAIDA) {
            BigDecimal disponivel = movimentacaoEstoqueRepository.calcularEstoque(produtoId, usuarioId);
            if (disponivel.compareTo(request.quantidade()) < 0) {
                throw new RegraDeNegocioException("Estoque insuficiente para o produto " + produto.getNome()
                        + ": disponível " + disponivel + ", solicitado " + request.quantidade());
            }
        }
        MovimentacaoEstoque movimentacao = montar(produto, request.tipo(), request.quantidade(), produto.getPrecoVenda(),
                OrigemMovimentacao.AJUSTE, null, null, hoje());
        movimentacao.setMotivoAjuste(request.categoria() != null ? request.categoria() : MotivoAjuste.OUTRO);
        movimentacao.setObservacao(request.motivo() == null || request.motivo().isBlank() ? null : request.motivo().trim());
        movimentacaoEstoqueRepository.save(movimentacao);
        log.info("Ajuste de estoque: produto={} tipo={} quantidade={} categoria={}",
                produtoId, request.tipo(), request.quantidade(), movimentacao.getMotivoAjuste());
        return consultarEstoque(produtoId);
    }

    private MovimentacaoEstoque salvar(Produto produto, TipoMovimentacao tipo, BigDecimal quantidade, BigDecimal precoUnitario,
                                       OrigemMovimentacao origem, Long lancamentoClienteId, Long lancamentoFornecedorId,
                                       LocalDate dataCompetencia) {
        return movimentacaoEstoqueRepository.save(montar(produto, tipo, quantidade, precoUnitario, origem,
                lancamentoClienteId, lancamentoFornecedorId, dataCompetencia));
    }

    private MovimentacaoEstoque montar(Produto produto, TipoMovimentacao tipo, BigDecimal quantidade, BigDecimal precoUnitario,
                                       OrigemMovimentacao origem, Long lancamentoClienteId, Long lancamentoFornecedorId,
                                       LocalDate dataCompetencia) {
        MovimentacaoEstoque movimentacao = new MovimentacaoEstoque(usuarioAutenticadoService.getUsuario());
        movimentacao.setProduto(produto);
        movimentacao.setTipo(tipo);
        movimentacao.setQuantidade(quantidade);
        movimentacao.setPrecoUnitario(precoUnitario);
        movimentacao.setOrigem(origem);
        movimentacao.setLancamentoClienteId(lancamentoClienteId);
        movimentacao.setLancamentoFornecedorId(lancamentoFornecedorId);
        movimentacao.setDataCompetencia(dataCompetencia);
        return movimentacao;
    }

    private LocalDate hoje() {
        return LocalDate.now(FUSO_PADRAO);
    }
}
