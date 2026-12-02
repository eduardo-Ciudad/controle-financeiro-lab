package com.eduardo.financialcontrol.lancamento;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.eduardo.financialcontrol.saldo.TotalEmAberto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LancamentoRepository extends JpaRepository<Lancamento, Long> {

    @Query("""
        SELECT COALESCE(SUM(CASE WHEN l.natureza = com.eduardo.financialcontrol.lancamento.Natureza.DEBITO
                                 THEN l.valor ELSE -l.valor END), 0)
        FROM Lancamento l
        WHERE l.cliente.id = :clienteId
        AND l.usuario.id = :usuarioId
        """)
    BigDecimal calcularSaldo(@Param("clienteId") Long clienteId, @Param("usuarioId") Long usuarioId);


    Page<Lancamento> findByClienteIdAndUsuarioIdOrderByDataCompetenciaAscIdAsc(
            Long clienteId, Long usuarioId, Pageable pageable);

    List<Lancamento> findByDataCompetenciaAndUsuarioIdOrderByIdAsc(LocalDate dataCompetencia, Long usuarioId);

    Optional<Lancamento> findByIdAndUsuarioId(Long id, Long usuarioId);

    Optional<Lancamento> findByEstornoDeAndUsuarioId(Lancamento lancamento, Long usuarioId);

    Page<Lancamento> findByClienteIdOrderByDataCompetenciaAscIdAsc(Long clienteId, Pageable pageable);

    List<Lancamento> findByDataCompetenciaOrderByIdAsc(LocalDate dataCompetencia);

    @Query("""
        SELECT l FROM Lancamento l
        LEFT JOIN FETCH l.estornoDe
        WHERE l.usuario.id = :usuarioId
        """)
    List<Lancamento> buscarTodos(@Param("usuarioId") Long usuarioId);

    List<Lancamento> findByCategoriaAndDataCompetenciaBetweenAndUsuarioId(
            Categoria categoria, LocalDate inicio, LocalDate fim, Long usuarioId);

    @Query("""
        SELECT l FROM Lancamento l
        LEFT JOIN FETCH l.estornoDe
        WHERE l.usuario.id = :usuarioId
        AND l.dataCompetencia BETWEEN :inicio AND :fim
        """)
    List<Lancamento> buscarDoPeriodo(@Param("usuarioId") Long usuarioId,
                                     @Param("inicio") LocalDate inicio,
                                     @Param("fim") LocalDate fim);

    @Query(value = """
        SELECT COALESCE(SUM(t.saldo), 0) AS total, COUNT(*) AS quantidade
        FROM (
            SELECT SUM(CASE WHEN l.natureza = 'DEBITO' THEN l.valor ELSE -l.valor END) AS saldo
            FROM lancamentos l
            JOIN clientes c ON c.id = l.cliente_id
            WHERE l.usuario_id = :usuarioId
            AND c.ativo = TRUE
            GROUP BY l.cliente_id
            HAVING SUM(CASE WHEN l.natureza = 'DEBITO' THEN l.valor ELSE -l.valor END) > 0
        ) t
        """, nativeQuery = true)
    TotalEmAberto totalAReceber(@Param("usuarioId") Long usuarioId);

    Page<Lancamento> findByClienteIdAndUsuarioIdOrderByDataCompetenciaDescIdDesc(
            Long clienteId, Long usuarioId, Pageable pageable);

    List<Lancamento> findByClienteIdAndUsuarioId(Long clienteId, Long usuarioId);

    @Query(value = """
        SELECT COALESCE(SUM(CASE WHEN t.natureza = 'DEBITO' THEN t.valor ELSE -t.valor END), 0)
        FROM (
            SELECT l.natureza, l.valor
            FROM lancamentos l
            WHERE l.cliente_id = :clienteId
            AND l.usuario_id = :usuarioId
            ORDER BY l.data_competencia DESC, l.id DESC
            LIMIT :quantidade
        ) t
        """, nativeQuery = true)
    BigDecimal somaDosMaisRecentes(@Param("clienteId") Long clienteId,
                                   @Param("usuarioId") Long usuarioId,
                                   @Param("quantidade") int quantidade);

    @Query("""
        SELECT l.estornoDe.id FROM Lancamento l
        WHERE l.estornoDe.id IN :ids
        AND l.usuario.id = :usuarioId
        """)
    List<Long> idsEstornados(@Param("ids") Collection<Long> ids, @Param("usuarioId") Long usuarioId);

    Optional<Lancamento> findByVendaIdAndUsuarioId(Long vendaId, Long usuarioId);

    @Query("""
        SELECT l FROM Lancamento l
        JOIN FETCH l.cliente
        WHERE l.usuario.id = :usuarioId
        AND l.categoria = com.eduardo.financialcontrol.lancamento.Categoria.COMPRA
        AND l.dataCompetencia BETWEEN :inicio AND :fim
        ORDER BY l.dataCompetencia DESC, l.id DESC
        """)
    List<Lancamento> buscarVendasDoPeriodo(@Param("usuarioId") Long usuarioId,
                                           @Param("inicio") LocalDate inicio,
                                           @Param("fim") LocalDate fim);
}
