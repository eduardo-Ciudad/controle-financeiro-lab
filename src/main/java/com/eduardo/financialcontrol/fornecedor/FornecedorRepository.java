package com.eduardo.financialcontrol.fornecedor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FornecedorRepository extends JpaRepository<Fornecedor, Long> {

    Optional<Fornecedor> findByIdAndUsuarioId(Long id, Long usuarioId);

    Optional<Fornecedor> findByDocumentoAndUsuarioId(String documento, Long usuarioId);

    @Query("""
        SELECT f
        FROM Fornecedor f
        WHERE f.ativo = true
          AND f.usuario.id = :usuarioId
          AND LOWER(f.nome) LIKE LOWER(CONCAT('%', :nome, '%'))
        """)
    Page<Fornecedor> buscarAtivosPorNome(
            @Param("nome") String nome,
            @Param("usuarioId") Long usuarioId,
            Pageable pageable);

    Page<Fornecedor> findByAtivoTrueAndUsuarioId(Long usuarioId, Pageable pageable);

    @Query(value = """
            SELECT f.id AS "id",
                   f.nome AS "nome",
                   f.documento AS "documento",
                   f.telefone AS "telefone",
                   f.email AS "email",
                   f.ativo AS "ativo",
                   COALESCE(s.saldo, 0) AS "saldo",
                   u.data_competencia AS "ultimaData",
                   u.categoria AS "ultimaCategoria",
                   u.categoria_original AS "ultimaCategoriaOriginal",
                   u.forma_pagamento AS "ultimaForma",
                   u.itens AS "ultimaQuantidadeItens"
            FROM fornecedores f
            LEFT JOIN (
                SELECT l.fornecedor_id, SUM(CASE WHEN l.natureza = 'DEBITO' THEN l.valor ELSE -l.valor END) AS saldo
                FROM lancamentos_fornecedor l
                WHERE l.usuario_id = :usuarioId
                GROUP BY l.fornecedor_id
            ) s ON s.fornecedor_id = f.id
            LEFT JOIN LATERAL (
                SELECT l.data_competencia,
                       l.categoria,
                       l.forma_pagamento,
                       o.categoria AS categoria_original,
                       (SELECT SUM(m.quantidade)
                        FROM movimentacao_estoque m
                        WHERE m.lancamento_fornecedor_id = l.id) AS itens
                FROM lancamentos_fornecedor l
                LEFT JOIN lancamentos_fornecedor o ON o.id = l.estorno_de_id
                WHERE l.fornecedor_id = f.id
                ORDER BY l.data_competencia DESC, l.id DESC
                LIMIT 1
            ) u ON TRUE
            WHERE f.usuario_id = :usuarioId
            """, nativeQuery = true)
    List<FornecedorComSaldoView> buscarComSaldo(@Param("usuarioId") Long usuarioId);
}
