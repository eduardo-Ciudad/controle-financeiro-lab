package com.eduardo.financialcontrol.cliente;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    Optional<Cliente> findByIdAndUsuarioId(Long id, Long usuarioId);

    Optional<Cliente> findByUsuarioIdAndBalcaoTrue(Long usuarioId);

    Optional<Cliente> findByDocumentoAndUsuarioId(String documento, Long usuarioId);

    Page<Cliente> findByAtivoTrueAndUsuarioId(Long usuarioId, Pageable pageable);

    @Query("""
SELECT c
FROM Cliente c
WHERE c.ativo = true
AND c.usuario.id = :usuarioId
AND LOWER(c.nome) LIKE LOWER(CONCAT('%', :nome, '%'))
""")
    Page<Cliente> buscarAtivosPorNome(
            @Param("nome") String nome,
            @Param("usuarioId") Long usuarioId,
            Pageable pageable);

    @Query("""
SELECT c
FROM Cliente c
LEFT JOIN Lancamento l ON l.cliente = c
WHERE c.ativo = true
AND c.usuario.id = :usuarioId
GROUP BY c
HAVING COALESCE(
SUM(
CASE
WHEN l.natureza = com.eduardo.financialcontrol.lancamento.Natureza.DEBITO
THEN l.valor
ELSE -l.valor
END
),0) > 0
""")
    Page<Cliente> buscarAtivosComDivida(
            @Param("usuarioId") Long usuarioId,
            Pageable pageable);

    @Query("""
SELECT c
FROM Cliente c
LEFT JOIN Lancamento l ON l.cliente = c
WHERE c.ativo = true
AND c.usuario.id = :usuarioId
AND LOWER(c.nome) LIKE LOWER(CONCAT('%', :nome, '%'))
GROUP BY c
HAVING COALESCE(
SUM(
CASE
WHEN l.natureza = com.eduardo.financialcontrol.lancamento.Natureza.DEBITO
THEN l.valor
ELSE -l.valor
END
),0) > 0
""")
    Page<Cliente> buscarAtivosComDividaPorNome(
            @Param("nome") String nome,
            @Param("usuarioId") Long usuarioId,
            Pageable pageable);

    @Query(value = """
        SELECT c.id AS "id",
               c.nome AS "nome",
               c.telefone AS "telefone",
               c.ativo AS "ativo",
               COALESCE(s.saldo, 0) AS "saldo",
               u.data_competencia AS "ultimaData",
               u.categoria AS "ultimaCategoria",
               u.forma_pagamento AS "ultimaForma"
        FROM clientes c
        LEFT JOIN (
            SELECT l.cliente_id, SUM(CASE WHEN l.natureza = 'DEBITO' THEN l.valor ELSE -l.valor END) AS saldo
            FROM lancamentos l
            WHERE l.usuario_id = :usuarioId
            GROUP BY l.cliente_id
        ) s ON s.cliente_id = c.id
        LEFT JOIN LATERAL (
            SELECT l.data_competencia, l.categoria, l.forma_pagamento
            FROM lancamentos l
            WHERE l.cliente_id = c.id
            ORDER BY l.data_competencia DESC, l.id DESC
            LIMIT 1
        ) u ON TRUE
        WHERE c.usuario_id = :usuarioId
        AND c.balcao = FALSE
        AND c.ativo = :ativo
        AND (:situacao = 'TODOS'
             OR (:situacao = 'DEVENDO' AND COALESCE(s.saldo, 0) > 0)
             OR (:situacao = 'CREDITO' AND COALESCE(s.saldo, 0) < 0))
        AND (:busca = ''
             OR c.nome ILIKE CONCAT('%', :busca, '%')
             OR c.telefone ILIKE CONCAT('%', :busca, '%'))
        ORDER BY CASE WHEN COALESCE(s.saldo, 0) > 0 THEN 0 ELSE 1 END,
                 COALESCE(s.saldo, 0) DESC,
                 c.nome
        """,
            countQuery = """
        SELECT COUNT(*)
        FROM clientes c
        LEFT JOIN (
            SELECT l.cliente_id, SUM(CASE WHEN l.natureza = 'DEBITO' THEN l.valor ELSE -l.valor END) AS saldo
            FROM lancamentos l
            WHERE l.usuario_id = :usuarioId
            GROUP BY l.cliente_id
        ) s ON s.cliente_id = c.id
        WHERE c.usuario_id = :usuarioId
        AND c.balcao = FALSE
        AND c.ativo = :ativo
        AND (:situacao = 'TODOS'
             OR (:situacao = 'DEVENDO' AND COALESCE(s.saldo, 0) > 0)
             OR (:situacao = 'CREDITO' AND COALESCE(s.saldo, 0) < 0))
        AND (:busca = ''
             OR c.nome ILIKE CONCAT('%', :busca, '%')
             OR c.telefone ILIKE CONCAT('%', :busca, '%'))
        """,
            nativeQuery = true)
    Page<ClienteResumoView> buscarResumo(@Param("usuarioId") Long usuarioId,
                                         @Param("ativo") boolean ativo,
                                         @Param("situacao") String situacao,
                                         @Param("busca") String busca,
                                         Pageable pageable);

    @Query(value = """
        SELECT COUNT(*) FILTER (WHERE c.ativo) AS "todos",
               COUNT(*) FILTER (WHERE c.ativo AND COALESCE(s.saldo, 0) > 0) AS "devendo",
               COUNT(*) FILTER (WHERE c.ativo AND COALESCE(s.saldo, 0) < 0) AS "credito",
               COUNT(*) FILTER (WHERE NOT c.ativo) AS "inativos"
        FROM clientes c
        LEFT JOIN (
            SELECT l.cliente_id, SUM(CASE WHEN l.natureza = 'DEBITO' THEN l.valor ELSE -l.valor END) AS saldo
            FROM lancamentos l
            WHERE l.usuario_id = :usuarioId
            GROUP BY l.cliente_id
        ) s ON s.cliente_id = c.id
        WHERE c.usuario_id = :usuarioId
        AND c.balcao = FALSE
        """, nativeQuery = true)
    ContagemClientesView contarPorSituacao(@Param("usuarioId") Long usuarioId);
}
