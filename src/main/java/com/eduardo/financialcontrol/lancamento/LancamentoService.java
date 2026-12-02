package com.eduardo.financialcontrol.lancamento;

import com.eduardo.financialcontrol.cliente.Cliente;
import com.eduardo.financialcontrol.cliente.ClienteService;
import com.eduardo.financialcontrol.estoque.EstoqueService;
import com.eduardo.financialcontrol.estoque.MovimentacaoEstoque;
import com.eduardo.financialcontrol.estoque.MovimentacaoEstoqueRepository;
import com.eduardo.financialcontrol.estoque.OrigemMovimentacao;
import com.eduardo.financialcontrol.lancamento.dto.*;
import com.eduardo.financialcontrol.produto.Produto;
import com.eduardo.financialcontrol.produto.ProdutoService;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
import com.eduardo.financialcontrol.shared.exception.RecursoNaoEncontradoException;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LancamentoService {

    private final LancamentoRepository lancamentoRepository;
    private final ClienteService clienteService;
    private final ProdutoService produtoService;
    private final EstoqueService estoqueService;
    private final MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;
    private final UsuarioAutenticadoService usuarioAutenticadoService;

    @Transactional
    public LancamentoResponse registrarCompra(Long clienteId, CompraRequest request) {
        Cliente cliente = clienteService.encontrarOuLancar(clienteId);
        ItensPreparados itens = prepararItens(request.itens());

        Lancamento lancamento = new Lancamento(usuarioAutenticadoService.getUsuario());
        lancamento.setCliente(cliente);
        lancamento.setNatureza(Natureza.DEBITO);
        lancamento.setCategoria(Categoria.COMPRA);
        lancamento.setValor(itens.total());
        lancamento.setDataCompetencia(request.dataCompetencia());
        lancamento.setDescricao(request.descricao());
        lancamento = lancamentoRepository.save(lancamento);

        registrarSaidas(itens, lancamento.getId(), request.dataCompetencia());
        return montarResponse(lancamento);
    }

    @Transactional
    public LancamentoResponse registrarPagamento(Long clienteId, PagamentoRequest request) {
        Cliente cliente = clienteService.encontrarOuLancar(clienteId);
        Lancamento lancamento = new Lancamento(usuarioAutenticadoService.getUsuario());
        lancamento.setCliente(cliente);
        lancamento.setNatureza(Natureza.CREDITO);
        lancamento.setCategoria(Categoria.PAGAMENTO);
        lancamento.setValor(request.valor());
        lancamento.setDataCompetencia(request.dataCompetencia());
        lancamento.setDescricao(request.descricao());
        lancamento.setFormaPagamento(request.formaPagamento());
        return montarResponse(lancamentoRepository.save(lancamento));
    }

    @Transactional
    public LancamentoResponse estornar(Long lancamentoId, EstornoRequest request) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        Lancamento original = lancamentoRepository.findByIdAndUsuarioId(lancamentoId, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Lançamento não encontrado: " + lancamentoId));

        if (original.getCategoria() == Categoria.ESTORNO) {
            throw new RegraDeNegocioException("Não é possível estornar um lançamento de estorno.");
        }
        if (lancamentoRepository.findByEstornoDeAndUsuarioId(original, usuarioId).isPresent()) {
            throw new RegraDeNegocioException("Lançamento já foi estornado.");
        }

        LocalDate dataCompetencia = request.dataCompetencia() != null ? request.dataCompetencia() : LocalDate.now();
        String descricao = request.descricao() != null ? request.descricao() : "Estorno de lançamento #" + original.getId();
        Lancamento estorno = criarEstorno(original, dataCompetencia, descricao);

        if (original.getCategoria() == Categoria.COMPRA) {
            List<MovimentacaoEstoque> itensOriginais = movimentacaoEstoqueRepository.buscarItensVenda(original.getId(), usuarioId);
            for (MovimentacaoEstoque item : itensOriginais) {
                estoqueService.registrarEntrada(item.getProduto(), item.getQuantidade(), item.getPrecoUnitario(),
                        OrigemMovimentacao.ESTORNO, estorno.getId(), dataCompetencia);
            }

            if (!ResumoDeVendas.ehFiado(original.getFormaPagamento())) {
                lancamentoRepository.findByVendaIdAndUsuarioId(original.getId(), usuarioId)
                        .filter(pagamento -> lancamentoRepository.findByEstornoDeAndUsuarioId(pagamento, usuarioId).isEmpty())
                        .ifPresent(pagamento -> criarEstorno(pagamento, dataCompetencia,
                                "Estorno do pagamento da venda #" + original.getId()));
            }
        }

        return montarResponse(estorno);
    }

    private Lancamento criarEstorno(Lancamento original, LocalDate dataCompetencia, String descricao) {
        Lancamento estorno = new Lancamento(usuarioAutenticadoService.getUsuario());
        estorno.setCliente(original.getCliente());
        estorno.setNatureza(original.getNatureza() == Natureza.DEBITO ? Natureza.CREDITO : Natureza.DEBITO);
        estorno.setCategoria(Categoria.ESTORNO);
        estorno.setValor(original.getValor());
        estorno.setDataCompetencia(dataCompetencia);
        estorno.setDescricao(descricao);
        estorno.setEstornoDe(original);
        return lancamentoRepository.save(estorno);
    }

    @Transactional
    public LancamentoResponse registrarVenda(VendaRequest request) {
        List<ItemCompraRequest> itensPedidos = itensDaVenda(request);
        boolean fiado = ResumoDeVendas.ehFiado(request.formaPagamento());
        Cliente cliente = clienteDaVenda(request.clienteId(), fiado);
        ItensPreparados itens = prepararItens(itensPedidos);

        Lancamento venda = new Lancamento(usuarioAutenticadoService.getUsuario());
        venda.setCliente(cliente);
        venda.setNatureza(Natureza.DEBITO);
        venda.setCategoria(Categoria.COMPRA);
        venda.setValor(itens.total());
        venda.setDataCompetencia(request.dataCompetencia());
        venda.setDescricao(request.descricao() != null && !request.descricao().isBlank()
                ? request.descricao()
                : itens.descricao());
        venda.setFormaPagamento(request.formaPagamento());
        venda = lancamentoRepository.save(venda);

        registrarSaidas(itens, venda.getId(), request.dataCompetencia());

        if (!fiado) {
            Lancamento pagamento = new Lancamento(usuarioAutenticadoService.getUsuario());
            pagamento.setCliente(cliente);
            pagamento.setNatureza(Natureza.CREDITO);
            pagamento.setCategoria(Categoria.PAGAMENTO);
            pagamento.setValor(itens.total());
            pagamento.setDataCompetencia(request.dataCompetencia());
            pagamento.setDescricao(limitar("Pagamento da venda: " + venda.getDescricao()));
            pagamento.setFormaPagamento(request.formaPagamento());
            pagamento.setVenda(venda);
            lancamentoRepository.save(pagamento);
        }

        return montarResponse(venda);
    }

    @Transactional(readOnly = true)
    public VendasDoMesResponse resumoDeVendas(YearMonth mes, String tipo, String busca) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        List<Lancamento> vendas = lancamentoRepository
                .buscarVendasDoPeriodo(usuarioId, mes.atDay(1), mes.atEndOfMonth());

        List<Long> ids = vendas.stream().map(Lancamento::getId).toList();
        Map<Long, List<ItemVendaResponse>> itensPorVenda = ids.isEmpty()
                ? Map.of()
                : movimentacaoEstoqueRepository.buscarItensDasVendas(ids, usuarioId).stream()
                        .collect(Collectors.groupingBy(MovimentacaoEstoque::getLancamentoClienteId,
                                Collectors.mapping(ItemVendaResponse::de, Collectors.toList())));
        Set<Long> estornadas = ids.isEmpty()
                ? Set.of()
                : new HashSet<>(lancamentoRepository.idsEstornados(ids, usuarioId));

        List<VendaResumo> resumos = vendas.stream()
                .map(venda -> new VendaResumo(
                        venda.getId(),
                        venda.getDataCompetencia(),
                        venda.getCliente().getId(),
                        venda.getCliente().getNome(),
                        Boolean.TRUE.equals(venda.getCliente().getBalcao()),
                        venda.getFormaPagamento(),
                        venda.getValor(),
                        estornadas.contains(venda.getId()),
                        itensPorVenda.getOrDefault(venda.getId(), List.of())))
                .toList();

        return ResumoDeVendas.montar(mes.toString(), resumos, tipo, busca);
    }

    private List<ItemCompraRequest> itensDaVenda(VendaRequest request) {
        if (request.itens() != null && !request.itens().isEmpty()) {
            return request.itens();
        }
        if (request.produtoId() != null && request.quantidade() != null) {
            return List.of(new ItemCompraRequest(request.produtoId(), request.quantidade(), request.precoUnitario()));
        }
        throw new RegraDeNegocioException("Informe os itens da venda.");
    }

    private Cliente clienteDaVenda(Long clienteId, boolean fiado) {
        if (clienteId == null) {
            if (fiado) {
                throw new RegraDeNegocioException("Venda no fiado precisa de um cliente.");
            }
            return clienteService.consumidorBalcao();
        }
        Cliente cliente = clienteService.encontrarOuLancar(clienteId);
        if (fiado && Boolean.TRUE.equals(cliente.getBalcao())) {
            throw new RegraDeNegocioException("Venda no fiado precisa de um cliente.");
        }
        return cliente;
    }

    private ItensPreparados prepararItens(List<ItemCompraRequest> pedidos) {
        Map<Long, Produto> produtos = new LinkedHashMap<>();
        Map<Long, BigDecimal> quantidadePorProduto = new LinkedHashMap<>();
        for (ItemCompraRequest pedido : pedidos) {
            produtos.computeIfAbsent(pedido.produtoId(), produtoService::encontrarOuLancar);
            quantidadePorProduto.merge(pedido.produtoId(), pedido.quantidade(), BigDecimal::add);
        }

        for (Map.Entry<Long, BigDecimal> entrada : quantidadePorProduto.entrySet()) {
            Produto produto = produtos.get(entrada.getKey());
            BigDecimal disponivel = estoqueService.calcularEstoque(produto.getId());
            if (disponivel.compareTo(entrada.getValue()) < 0) {
                throw new RegraDeNegocioException("Estoque insuficiente para o produto " + produto.getNome()
                        + ": disponível " + disponivel + ", solicitado " + entrada.getValue());
            }
        }

        List<ItemPreparado> itens = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (ItemCompraRequest pedido : pedidos) {
            Produto produto = produtos.get(pedido.produtoId());
            BigDecimal preco = pedido.precoUnitario() != null ? pedido.precoUnitario() : produto.getPrecoVenda();
            itens.add(new ItemPreparado(produto, pedido.quantidade(), preco));
            total = total.add(pedido.quantidade().multiply(preco));
        }
        return new ItensPreparados(itens, total.setScale(2, RoundingMode.HALF_UP));
    }

    private void registrarSaidas(ItensPreparados itens, Long lancamentoId, LocalDate dataCompetencia) {
        for (ItemPreparado item : itens.itens()) {
            estoqueService.registrarSaida(item.produto(), item.quantidade(), item.preco(),
                    OrigemMovimentacao.VENDA, lancamentoId, dataCompetencia);
        }
    }

    private static String limitar(String texto) {
        return texto.length() <= 255 ? texto : texto.substring(0, 255);
    }

    private record ItemPreparado(Produto produto, BigDecimal quantidade, BigDecimal preco) {
    }

    private record ItensPreparados(List<ItemPreparado> itens, BigDecimal total) {

        String descricao() {
            return limitar(itens.stream()
                    .map(item -> item.quantidade().stripTrailingZeros().toPlainString() + "x " + item.produto().getNome())
                    .collect(Collectors.joining(", ")));
        }
    }

    @Transactional(readOnly = true)
    public LancamentoResponse buscarPorId(Long id) {
        return montarResponse(
                lancamentoRepository.findByIdAndUsuarioId(id, usuarioAutenticadoService.getUsuarioId())
                        .orElseThrow(() -> new RecursoNaoEncontradoException("Lançamento não encontrado: " + id))
        );
    }

    private LancamentoResponse montarResponse(Lancamento lancamento) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        List<ItemVendaResponse> itens = lancamento.getCategoria() == Categoria.COMPRA
                ? movimentacaoEstoqueRepository.buscarItensVenda(lancamento.getId(), usuarioId).stream()
                        .map(ItemVendaResponse::de)
                        .toList()
                : null;
        return LancamentoResponse.de(lancamento, itens);
    }

    @Transactional(readOnly = true)
    public List<LancamentoResponse> listarVendasPorMes(String mes) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        YearMonth ym = YearMonth.parse(mes);
        LocalDate inicio = ym.atDay(1);
        LocalDate fim = ym.atEndOfMonth();

        List<Lancamento> vendas = lancamentoRepository
                .findByCategoriaAndDataCompetenciaBetweenAndUsuarioId(
                        Categoria.COMPRA, inicio, fim, usuarioId);

        return vendas.stream().map(l -> {
            List<ItemVendaResponse> itens = movimentacaoEstoqueRepository
                    .findByLancamentoClienteIdAndUsuarioId(l.getId(), usuarioId)
                    .stream()
                    .map(ItemVendaResponse::de)
                    .toList();
            return LancamentoResponse.de(l, itens);
        }).toList();

    }
}
