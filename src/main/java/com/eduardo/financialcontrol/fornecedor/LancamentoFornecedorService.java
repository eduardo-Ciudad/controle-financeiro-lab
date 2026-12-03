package com.eduardo.financialcontrol.fornecedor;

import com.eduardo.financialcontrol.estoque.EstoqueService;
import com.eduardo.financialcontrol.estoque.MovimentacaoEstoque;
import com.eduardo.financialcontrol.estoque.MovimentacaoEstoqueRepository;
import com.eduardo.financialcontrol.estoque.OrigemMovimentacao;
import com.eduardo.financialcontrol.fornecedor.dto.CompraFornecedorRequest;
import com.eduardo.financialcontrol.fornecedor.dto.EstornoFornecedorRequest;
import com.eduardo.financialcontrol.fornecedor.dto.ItemCompraFornecedorRequest;
import com.eduardo.financialcontrol.fornecedor.dto.ItemCompraFornecedorResponse;
import com.eduardo.financialcontrol.fornecedor.dto.LancamentoFornecedorResponse;
import com.eduardo.financialcontrol.fornecedor.dto.LinhaExtratoFornecedor;
import com.eduardo.financialcontrol.fornecedor.dto.PagamentoFornecedorRequest;
import com.eduardo.financialcontrol.fornecedor.dto.SaldoFornecedorResponse;
import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.Natureza;
import com.eduardo.financialcontrol.produto.Produto;
import com.eduardo.financialcontrol.produto.ProdutoService;
import com.eduardo.financialcontrol.saldo.SituacaoSaldo;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
import com.eduardo.financialcontrol.shared.exception.RecursoNaoEncontradoException;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LancamentoFornecedorService {

    private static final ZoneId FUSO_PADRAO = ZoneId.of("America/Sao_Paulo");

    private final LancamentoFornecedorRepository lancamentoFornecedorRepository;
    private final FornecedorService fornecedorService;
    private final ProdutoService produtoService;
    private final EstoqueService estoqueService;
    private final MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;
    private final UsuarioAutenticadoService usuarioAutenticadoService;

    @Transactional
    public LancamentoFornecedorResponse registrarCompra(Long fornecedorId, CompraFornecedorRequest request) {
        Fornecedor fornecedor = fornecedorService.encontrarOuLancar(fornecedorId);

        List<Produto> produtos = new ArrayList<>();
        BigDecimal valorTotal = BigDecimal.ZERO;
        for (ItemCompraFornecedorRequest item : request.itens()) {
            Produto produto = produtoService.encontrarOuLancar(item.produtoId());
            valorTotal = valorTotal.add(item.quantidade().multiply(item.custoUnitario()));
            produtos.add(produto);
        }
        valorTotal = valorTotal.setScale(2, RoundingMode.HALF_UP);

        LancamentoFornecedor lancamento = new LancamentoFornecedor(usuarioAutenticadoService.getUsuario());
        lancamento.setFornecedor(fornecedor);
        lancamento.setNatureza(Natureza.DEBITO);
        lancamento.setCategoria(Categoria.COMPRA);
        lancamento.setValor(valorTotal);
        lancamento.setDataCompetencia(request.dataCompetencia());
        lancamento.setDescricao(request.descricao());
        lancamento = lancamentoFornecedorRepository.save(lancamento);

        for (int i = 0; i < produtos.size(); i++) {
            Produto produto = produtos.get(i);
            ItemCompraFornecedorRequest item = request.itens().get(i);
            estoqueService.registrarEntradaFornecedor(produto, item.quantidade(), item.custoUnitario(),
                    OrigemMovimentacao.COMPRA, lancamento.getId(), request.dataCompetencia());
            if (request.deveAtualizarCusto()) {
                produto.setPrecoCusto(item.custoUnitario().setScale(2, RoundingMode.HALF_UP));
            }
        }

        if (request.pagoNaHora()) {
            LancamentoFornecedor pagamento = novoLancamento(fornecedor, Natureza.CREDITO, Categoria.PAGAMENTO,
                    valorTotal, request.dataCompetencia(), "Pagamento da compra #" + lancamento.getId());
            pagamento.setFormaPagamento(request.formaPagamento());
            pagamento.setCompra(lancamento);
            lancamentoFornecedorRepository.save(pagamento);
        }

        return montarResponse(lancamento);
    }

    @Transactional
    public LancamentoFornecedorResponse registrarPagamento(Long fornecedorId, PagamentoFornecedorRequest request) {
        Fornecedor fornecedor = fornecedorService.encontrarOuLancar(fornecedorId);
        LancamentoFornecedor lancamento = new LancamentoFornecedor(usuarioAutenticadoService.getUsuario());
        lancamento.setFornecedor(fornecedor);
        lancamento.setNatureza(Natureza.CREDITO);
        lancamento.setCategoria(Categoria.PAGAMENTO);
        lancamento.setValor(request.valor());
        lancamento.setDataCompetencia(request.dataCompetencia());
        lancamento.setDescricao(request.descricao());
        lancamento.setFormaPagamento(request.formaPagamento());
        return montarResponse(lancamentoFornecedorRepository.save(lancamento));
    }

    @Transactional
    public LancamentoFornecedorResponse estornar(Long lancamentoId, EstornoFornecedorRequest request) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        LancamentoFornecedor original = lancamentoFornecedorRepository.findByIdAndUsuarioId(lancamentoId, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Lançamento de fornecedor não encontrado: " + lancamentoId));

        if (original.getCategoria() == Categoria.ESTORNO) {
            throw new RegraDeNegocioException("Não é possível estornar um lançamento de estorno.");
        }
        if (lancamentoFornecedorRepository.findByEstornoDeAndUsuarioId(original, usuarioId).isPresent()) {
            throw new RegraDeNegocioException("Lançamento já foi estornado.");
        }

        LocalDate dataCompetencia = request.dataCompetencia() != null ? request.dataCompetencia() : hoje();

        List<MovimentacaoEstoque> itensOriginais = original.getCategoria() == Categoria.COMPRA
                ? movimentacaoEstoqueRepository.buscarItensCompra(original.getId(), usuarioId)
                : List.of();

        for (MovimentacaoEstoque item : itensOriginais) {
            BigDecimal disponivel = estoqueService.calcularEstoque(item.getProduto().getId());
            if (disponivel.compareTo(item.getQuantidade()) < 0) {
                throw new RegraDeNegocioException("Estoque insuficiente para estornar a compra do produto "
                        + item.getProduto().getNome() + ": disponível " + disponivel + ", necessário " + item.getQuantidade());
            }
        }

        LancamentoFornecedor estorno = criarEstorno(original, dataCompetencia,
                request.descricao() != null ? request.descricao() : "Estorno de lançamento #" + original.getId());

        for (MovimentacaoEstoque item : itensOriginais) {
            estoqueService.registrarSaidaFornecedor(item.getProduto(), item.getQuantidade(), item.getPrecoUnitario(),
                    OrigemMovimentacao.ESTORNO, estorno.getId(), dataCompetencia);
        }

        if (original.getCategoria() == Categoria.COMPRA) {
            lancamentoFornecedorRepository.findByCompraIdAndUsuarioId(original.getId(), usuarioId)
                    .filter(pagamento -> lancamentoFornecedorRepository
                            .findByEstornoDeAndUsuarioId(pagamento, usuarioId).isEmpty())
                    .ifPresent(pagamento -> criarEstorno(pagamento, dataCompetencia,
                            "Estorno do pagamento da compra #" + original.getId()));
        }

        return montarResponse(estorno);
    }

    @Transactional(readOnly = true)
    public SaldoFornecedorResponse saldoAPagar(Long fornecedorId) {
        Fornecedor fornecedor = fornecedorService.encontrarOuLancar(fornecedorId);
        BigDecimal saldo = lancamentoFornecedorRepository
                .calcularSaldoAPagar(fornecedorId, usuarioAutenticadoService.getUsuarioId());
        SituacaoSaldo situacao;
        if (saldo.compareTo(BigDecimal.ZERO) > 0) {
            situacao = SituacaoSaldo.DEVEDOR;
        } else if (saldo.compareTo(BigDecimal.ZERO) < 0) {
            situacao = SituacaoSaldo.CREDOR;
        } else {
            situacao = SituacaoSaldo.QUITADO;
        }
        return new SaldoFornecedorResponse(fornecedor.getId(), fornecedor.getNome(), saldo, situacao, saldo.abs());
    }

    @Transactional(readOnly = true)
    public Page<LinhaExtratoFornecedor> extrato(Long fornecedorId, String tipo, Pageable pageable) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        fornecedorService.encontrarIncluindoInativo(fornecedorId);
        String tipoValido = ExtratoFornecedor.tipo(tipo);
        Pageable semOrdem = pageable.isPaged()
                ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())
                : Pageable.unpaged();

        Page<ExtratoFornecedorPosicaoView> posicoes = lancamentoFornecedorRepository
                .buscarExtrato(fornecedorId, usuarioId, tipoValido, semOrdem);
        List<Long> ids = posicoes.getContent().stream().map(ExtratoFornecedorPosicaoView::getId).toList();
        if (ids.isEmpty()) {
            return new PageImpl<>(List.of(), semOrdem, posicoes.getTotalElements());
        }

        Map<Long, LancamentoFornecedor> lancamentos = lancamentoFornecedorRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(LancamentoFornecedor::getId, Function.identity()));
        Map<Long, String> itens = ExtratoFornecedor.itensPorCompra(
                movimentacaoEstoqueRepository.buscarItensDasCompras(ids, usuarioId));
        BigDecimal saldoAtual = lancamentoFornecedorRepository.calcularSaldoAPagar(fornecedorId, usuarioId);

        List<LinhaExtratoFornecedor> linhas = ExtratoFornecedor.montar(posicoes.getContent(), lancamentos, itens, saldoAtual);
        return new PageImpl<>(linhas, semOrdem, posicoes.getTotalElements());
    }

    @Transactional(readOnly = true)
    public LancamentoFornecedorResponse buscarPorId(Long id) {
        return montarResponse(
                lancamentoFornecedorRepository.findByIdAndUsuarioId(id, usuarioAutenticadoService.getUsuarioId())
                        .orElseThrow(() -> new RecursoNaoEncontradoException("Lançamento de fornecedor não encontrado: " + id))
        );
    }

    private LancamentoFornecedor criarEstorno(LancamentoFornecedor original, LocalDate dataCompetencia, String descricao) {
        Natureza naturezaOposta = original.getNatureza() == Natureza.DEBITO ? Natureza.CREDITO : Natureza.DEBITO;
        LancamentoFornecedor estorno = novoLancamento(original.getFornecedor(), naturezaOposta, Categoria.ESTORNO,
                original.getValor(), dataCompetencia, descricao);
        estorno.setEstornoDe(original);
        return lancamentoFornecedorRepository.save(estorno);
    }

    private LancamentoFornecedor novoLancamento(Fornecedor fornecedor, Natureza natureza, Categoria categoria,
                                                BigDecimal valor, LocalDate dataCompetencia, String descricao) {
        LancamentoFornecedor lancamento = new LancamentoFornecedor(usuarioAutenticadoService.getUsuario());
        lancamento.setFornecedor(fornecedor);
        lancamento.setNatureza(natureza);
        lancamento.setCategoria(categoria);
        lancamento.setValor(valor);
        lancamento.setDataCompetencia(dataCompetencia);
        lancamento.setDescricao(descricao);
        return lancamento;
    }

    private LocalDate hoje() {
        return LocalDate.now(FUSO_PADRAO);
    }

    private LancamentoFornecedorResponse montarResponse(LancamentoFornecedor lancamento) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        List<ItemCompraFornecedorResponse> itens = lancamento.getCategoria() == Categoria.COMPRA
                ? movimentacaoEstoqueRepository.buscarItensCompra(lancamento.getId(), usuarioId).stream()
                        .map(ItemCompraFornecedorResponse::de)
                        .toList()
                : null;
        return LancamentoFornecedorResponse.de(lancamento, itens);
    }
}
