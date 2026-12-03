package com.eduardo.financialcontrol.estoque;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface MovimentacaoEstoqueRepository extends JpaRepository<MovimentacaoEstoque, Long> {


    @Query("""
            SELECT COALESCE(SUM(CASE WHEN m.tipo = com.eduardo.financialcontrol.estoque.TipoMovimentacao.ENTRADA
                                     THEN m.quantidade ELSE -m.quantidade END), 0)
            FROM MovimentacaoEstoque m
            WHERE m.produto.id = :produtoId
            AND m.usuario.id = :usuarioId
            """)
    BigDecimal calcularEstoque(@Param("produtoId") Long produtoId, @Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT m FROM MovimentacaoEstoque m
            WHERE m.lancamentoClienteId = :lancamentoClienteId
              AND m.origem = com.eduardo.financialcontrol.estoque.OrigemMovimentacao.VENDA
              AND m.usuario.id = :usuarioId
            ORDER BY m.id
            """)
    List<MovimentacaoEstoque> buscarItensVenda(@Param("lancamentoClienteId") Long lancamentoClienteId,
                                               @Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT m FROM MovimentacaoEstoque m
            WHERE m.lancamentoFornecedorId = :lancamentoFornecedorId
              AND m.origem = com.eduardo.financialcontrol.estoque.OrigemMovimentacao.COMPRA
              AND m.usuario.id = :usuarioId
            ORDER BY m.id
            """)
    List<MovimentacaoEstoque> buscarItensCompra(@Param("lancamentoFornecedorId") Long lancamentoFornecedorId,
                                                @Param("usuarioId") Long usuarioId);


    @Query(value = """
            SELECT m.id AS "id",
                   m.data_competencia AS "data",
                   m.tipo AS "tipo",
                   m.origem AS "origem",
                   m.quantidade AS "quantidade",
                   c.nome AS "clienteNome",
                   f.nome AS "fornecedorNome",
                   m.motivo_ajuste AS "motivoAjuste",
                   m.observacao AS "observacao"
            FROM movimentacao_estoque m
            LEFT JOIN lancamentos l ON l.id = m.lancamento_cliente_id
            LEFT JOIN clientes c ON c.id = l.cliente_id
            LEFT JOIN lancamentos_fornecedor lf ON lf.id = m.lancamento_fornecedor_id
            LEFT JOIN fornecedores f ON f.id = lf.fornecedor_id
            WHERE m.produto_id = :produtoId
              AND m.usuario_id = :usuarioId
            ORDER BY m.data_competencia DESC, m.id DESC
            """,
            countQuery = """
            SELECT COUNT(*) FROM movimentacao_estoque m
            WHERE m.produto_id = :produtoId
              AND m.usuario_id = :usuarioId
            """,
            nativeQuery = true)
    Page<MovimentacaoEstoqueView> buscarMovimentacoes(@Param("produtoId") Long produtoId,
                                                      @Param("usuarioId") Long usuarioId,
                                                      Pageable pageable);

    @Query(value = """
            SELECT COALESCE(SUM(CASE WHEN t.tipo = 'ENTRADA' THEN t.quantidade ELSE -t.quantidade END), 0)
            FROM (
                SELECT m.tipo, m.quantidade
                FROM movimentacao_estoque m
                WHERE m.produto_id = :produtoId
                  AND m.usuario_id = :usuarioId
                ORDER BY m.data_competencia DESC, m.id DESC
                LIMIT :quantidade
            ) t
            """, nativeQuery = true)
    BigDecimal somaDosMaisRecentes(@Param("produtoId") Long produtoId,
                                   @Param("usuarioId") Long usuarioId,
                                   @Param("quantidade") int quantidade);

    @Query(value = """
            SELECT COALESCE(SUM(CASE WHEN m.origem = 'VENDA' THEN m.quantidade ELSE -m.quantidade END), 0)
            FROM movimentacao_estoque m
            WHERE m.produto_id = :produtoId
              AND m.usuario_id = :usuarioId
              AND m.data_competencia >= :desde
              AND ((m.origem = 'VENDA' AND m.tipo = 'SAIDA')
                   OR (m.origem = 'ESTORNO' AND m.tipo = 'ENTRADA' AND m.lancamento_cliente_id IS NOT NULL))
            """, nativeQuery = true)
    BigDecimal vendidosDesde(@Param("produtoId") Long produtoId,
                             @Param("usuarioId") Long usuarioId,
                             @Param("desde") LocalDate desde);

    @Query("""
            SELECT m FROM MovimentacaoEstoque m
            JOIN FETCH m.produto
            WHERE m.lancamentoFornecedorId IN :lancamentoFornecedorIds
              AND m.origem = com.eduardo.financialcontrol.estoque.OrigemMovimentacao.COMPRA
              AND m.usuario.id = :usuarioId
            ORDER BY m.id
            """)
    List<MovimentacaoEstoque> buscarItensDasCompras(@Param("lancamentoFornecedorIds") Collection<Long> lancamentoFornecedorIds,
                                                    @Param("usuarioId") Long usuarioId);

    @Query(value = """
            SELECT COALESCE(SUM(CASE WHEN m.origem = 'COMPRA' THEN m.quantidade ELSE -m.quantidade END), 0)
            FROM movimentacao_estoque m
            WHERE m.usuario_id = :usuarioId
              AND m.lancamento_fornecedor_id IS NOT NULL
              AND m.origem IN ('COMPRA', 'ESTORNO')
              AND m.data_competencia BETWEEN :de AND :ate
            """, nativeQuery = true)
    BigDecimal itensCompradosNoPeriodo(@Param("usuarioId") Long usuarioId,
                                       @Param("de") LocalDate de,
                                       @Param("ate") LocalDate ate);

    List<MovimentacaoEstoque> findByLancamentoClienteIdAndUsuarioId(Long lancamentoClienteId, Long usuarioId);

    @Query("""
            SELECT m FROM MovimentacaoEstoque m
            JOIN FETCH m.produto
            WHERE m.lancamentoClienteId IN :lancamentoClienteIds
              AND m.origem = com.eduardo.financialcontrol.estoque.OrigemMovimentacao.VENDA
              AND m.usuario.id = :usuarioId
            ORDER BY m.id
            """)
    List<MovimentacaoEstoque> buscarItensDasVendas(@Param("lancamentoClienteIds") Collection<Long> lancamentoClienteIds,
                                                   @Param("usuarioId") Long usuarioId);
}
