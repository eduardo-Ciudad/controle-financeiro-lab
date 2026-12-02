package com.eduardo.financialcontrol.produto;

import com.eduardo.financialcontrol.estoque.CoberturaEstoque;
import com.eduardo.financialcontrol.estoque.EstoqueService;
import com.eduardo.financialcontrol.produto.dto.ProdutoDetalheResponse;
import com.eduardo.financialcontrol.produto.dto.ProdutoRequest;
import com.eduardo.financialcontrol.produto.dto.ProdutoResponse;
import com.eduardo.financialcontrol.produto.dto.ProdutoResumoResponse;
import com.eduardo.financialcontrol.produto.dto.ProdutosResumoResponse;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
import com.eduardo.financialcontrol.shared.exception.RecursoNaoEncontradoException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProdutoService {

    private final ProdutoRepository produtoRepository;
    private final EstoqueService estoqueService;
    private final UsuarioAutenticadoService usuarioAutenticadoService;

    @Transactional
    public ProdutoResponse criar(ProdutoRequest request) {
        Produto produto = new Produto(usuarioAutenticadoService.getUsuario());
        mapear(request, produto);
        aplicarMarkup(request, produto);
        Produto salvo = produtoRepository.save(produto);
        if (request.estoqueInicial() != null && request.estoqueInicial().signum() > 0) {
            estoqueService.registrarEstoqueInicial(salvo, request.estoqueInicial());
        }
        return toResponse(salvo);
    }

    @Transactional(readOnly = true)
    public ProdutosResumoResponse resumo(String filtro, String busca, Pageable pageable) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        List<ProdutoComEstoque> produtos = produtoRepository.buscarComEstoque(usuarioId).stream()
                .map(ProdutoComEstoque::de)
                .toList();
        List<ProdutoComEstoque> filtrados = CatalogoEstoque.filtrar(produtos, filtro, busca);
        return new ProdutosResumoResponse(
                CatalogoEstoque.indicadores(produtos),
                CatalogoEstoque.contagem(produtos),
                paginar(filtrados, pageable)
        );
    }

    @Transactional(readOnly = true)
    public ProdutoDetalheResponse detalhe(Long id) {
        Produto produto = encontrarIncluindoInativo(id);
        ProdutoComEstoque comEstoque = ProdutoComEstoque.de(produto, estoqueService.calcularEstoque(id));
        BigDecimal vendidos = estoqueService.vendidosUltimos30Dias(id);
        Integer dias = CoberturaEstoque.emDias(comEstoque.quantidade(), vendidos);
        return ProdutoDetalheResponse.de(comEstoque, vendidos, dias);
    }

    @Transactional
    public void reativar(Long id) {
        Produto produto = encontrarIncluindoInativo(id);
        if (!Boolean.TRUE.equals(produto.getAtivo())) {
            produto.setAtivo(true);
            produtoRepository.save(produto);
        }
    }

    @Transactional(readOnly = true)
    public Page<ProdutoResponse> listar(String nome, Pageable pageable) {

        Long usuarioId = usuarioAutenticadoService.getUsuarioId();

        Page<Produto> page;

        if (nome != null && !nome.isBlank()) {
            page = produtoRepository.buscarAtivosPorNome(nome, usuarioId, pageable);
        } else {
            page = produtoRepository.findByAtivoTrueAndUsuarioId(usuarioId, pageable);
        }

        return page.map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public ProdutoResponse buscarPorId(Long id) {
        return toResponse(encontrarOuLancar(id));
    }

    @Transactional
    public ProdutoResponse atualizar(Long id, ProdutoRequest request) {
        Produto produto = encontrarOuLancar(id);
        mapear(request, produto);
        aplicarMarkup(request, produto);
        return toResponse(produtoRepository.save(produto));
    }

    @Transactional
    public void inativar(Long id) {
        Produto produto = encontrarOuLancar(id);
        produto.setAtivo(false);
        produtoRepository.save(produto);
    }

    public Produto encontrarOuLancar(Long id) {
        return produtoRepository.findByIdAndUsuarioId(id, usuarioAutenticadoService.getUsuarioId())
                .filter(p -> Boolean.TRUE.equals(p.getAtivo()))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Produto não encontrado: " + id));
    }

    private Produto encontrarIncluindoInativo(Long id) {
        return produtoRepository.findByIdAndUsuarioId(id, usuarioAutenticadoService.getUsuarioId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Produto não encontrado: " + id));
    }

    private Page<ProdutoResumoResponse> paginar(List<ProdutoComEstoque> produtos, Pageable pageable) {
        if (pageable.isUnpaged()) {
            return new PageImpl<>(produtos.stream().map(ProdutoResumoResponse::de).toList());
        }
        int inicio = (int) Math.min(pageable.getOffset(), produtos.size());
        int fim = Math.min(inicio + pageable.getPageSize(), produtos.size());
        List<ProdutoResumoResponse> conteudo = produtos.subList(inicio, fim).stream()
                .map(ProdutoResumoResponse::de)
                .toList();
        return new PageImpl<>(conteudo, pageable, produtos.size());
    }

    private ProdutoResponse toResponse(Produto produto) {
        BigDecimal quantidadeAtual = estoqueService.calcularEstoque(produto.getId());
        return ProdutoResponse.de(produto, quantidadeAtual);
    }

    private void mapear(ProdutoRequest request, Produto produto) {
        produto.setNome(request.nome());
        produto.setDescricao(request.descricao());
        produto.setPrecoVenda(request.precoVenda());
        produto.setPrecoCusto(request.precoCusto());
        produto.setEstoqueMinimo(request.estoqueMinimo());
    }

    private void aplicarMarkup(ProdutoRequest request, Produto produto) {
        BigDecimal precoCusto = request.precoCusto();
        BigDecimal precoVenda = request.precoVenda();
        if (precoCusto != null && (precoVenda == null || precoVenda.compareTo(BigDecimal.ZERO) == 0)) {
            produto.setPrecoVenda(precoCusto.multiply(new BigDecimal("1.30")).setScale(2, RoundingMode.HALF_UP));
        }
    }
}
