package com.eduardo.financialcontrol.fornecedor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.eduardo.financialcontrol.saldo.TotalEmAberto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface LancamentoFornecedorRepository extends JpaRepository<LancamentoFornecedor, Long> {

    Optional<LancamentoFornecedor> findByIdAndUsuarioId(Long id, Long usuarioId);

    Optional<LancamentoFornecedor> findByEstornoDeAndUsuarioId(LancamentoFornecedor lancamento, Long usuarioId);

    List<LancamentoFornecedor> findByDataCompetenciaAndUsuarioIdOrderByIdAsc(
            LocalDate dataCompetencia, Long usuarioId);

    @Query("""
            SELECT COALESCE(SUM(CASE WHEN l.natureza = com.eduardo.financialcontrol.lancamento.Natureza.DEBITO
                                     THEN l.valor ELSE -l.valor END), 0)
            FROM LancamentoFornecedor l
            WHERE l.fornecedor.id = :fornecedorId
            AND l.usuario.id = :usuarioId
            """)
    BigDecimal calcularSaldoAPagar(@Param("fornecedorId") Long fornecedorId, @Param("usuarioId") Long usuarioId);

    List<LancamentoFornecedor> findByFornecedorIdAndUsuarioId(Long fornecedorId, Long usuarioId);

    Optional<LancamentoFornecedor> findByCompraIdAndUsuarioId(Long compraId, Long usuarioId);

    @Query("""
            SELECT l FROM LancamentoFornecedor l
            LEFT JOIN FETCH l.estornoDe
            WHERE l.usuario.id = :usuarioId
              AND l.dataCompetencia BETWEEN :de AND :ate
            """)
    List<LancamentoFornecedor> buscarDoPeriodo(@Param("usuarioId") Long usuarioId,
                                               @Param("de") LocalDate de,
                                               @Param("ate") LocalDate ate);

    @Query(value = """
            SELECT t.id AS "id",
                   t.mais_recentes AS "maisRecentes",
                   t.estornado AS "estornado",
                   t.categoria_original AS "categoriaOriginal"
            FROM (
                SELECT l.id,
                       l.data_competencia,
                       l.categoria,
                       o.categoria AS categoria_original,
                       COALESCE(SUM(CASE WHEN l.natureza = 'DEBITO' THEN l.valor ELSE -l.valor END)
                                OVER (ORDER BY l.data_competencia DESC, l.id DESC
                                      ROWS BETWEEN UNBOUNDED PRECEDING AND 1 PRECEDING), 0) AS mais_recentes,
                       EXISTS (SELECT 1 FROM lancamentos_fornecedor e WHERE e.estorno_de_id = l.id) AS estornado
                FROM lancamentos_fornecedor l
                LEFT JOIN lancamentos_fornecedor o ON o.id = l.estorno_de_id
                WHERE l.fornecedor_id = :fornecedorId
                  AND l.usuario_id = :usuarioId
            ) t
            WHERE (:tipo = 'TODOS'
                   OR (:tipo = 'COMPRAS' AND (t.categoria = 'COMPRA' OR t.categoria_original = 'COMPRA'))
                   OR (:tipo = 'PAGAMENTOS' AND (t.categoria = 'PAGAMENTO' OR t.categoria_original = 'PAGAMENTO')))
            ORDER BY t.data_competencia DESC, t.id DESC
            """,
            countQuery = """
            SELECT COUNT(*)
            FROM lancamentos_fornecedor l
            LEFT JOIN lancamentos_fornecedor o ON o.id = l.estorno_de_id
            WHERE l.fornecedor_id = :fornecedorId
              AND l.usuario_id = :usuarioId
              AND (:tipo = 'TODOS'
                   OR (:tipo = 'COMPRAS' AND (l.categoria = 'COMPRA' OR o.categoria = 'COMPRA'))
                   OR (:tipo = 'PAGAMENTOS' AND (l.categoria = 'PAGAMENTO' OR o.categoria = 'PAGAMENTO')))
            """,
            nativeQuery = true)
    Page<ExtratoFornecedorPosicaoView> buscarExtrato(@Param("fornecedorId") Long fornecedorId,
                                                     @Param("usuarioId") Long usuarioId,
                                                     @Param("tipo") String tipo,
                                                     Pageable pageable);

    @Query(value = """
            SELECT COALESCE(SUM(t.saldo), 0) AS total, COUNT(*) AS quantidade
            FROM (
                SELECT SUM(CASE WHEN l.natureza = 'DEBITO' THEN l.valor ELSE -l.valor END) AS saldo
                FROM lancamentos_fornecedor l
                JOIN fornecedores f ON f.id = l.fornecedor_id
                WHERE l.usuario_id = :usuarioId
                AND f.ativo = TRUE
                GROUP BY l.fornecedor_id
                HAVING SUM(CASE WHEN l.natureza = 'DEBITO' THEN l.valor ELSE -l.valor END) > 0
            ) t
            """, nativeQuery = true)
    TotalEmAberto totalAPagar(@Param("usuarioId") Long usuarioId);
}
