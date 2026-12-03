package com.eduardo.financialcontrol.pessoal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ContaPessoalRepository extends JpaRepository<ContaPessoal, Long> {

    Optional<ContaPessoal> findByIdAndUsuarioId(Long id, Long usuarioId);

    List<ContaPessoal> findByStatusAndUsuarioIdOrderByDataVencimentoAsc(StatusConta status, Long usuarioId);

    List<ContaPessoal> findAllByUsuarioIdOrderByDataVencimentoAsc(Long usuarioId);

    List<ContaPessoal> findByDataVencimentoBetweenAndUsuarioIdOrderByDataVencimentoAsc(
            LocalDate inicio, LocalDate fim, Long usuarioId);

    List<ContaPessoal> findByDataVencimentoBetweenAndStatusAndUsuarioIdOrderByDataVencimentoAsc(
            LocalDate inicio, LocalDate fim, StatusConta status, Long usuarioId);

    List<ContaPessoal> findByStatusAndDataVencimentoBeforeAndUsuarioIdOrderByDataVencimentoAsc(
            StatusConta status, LocalDate data, Long usuarioId);

    List<ContaPessoal> findByGrupoIdOrderByNumeroParcelaAsc(Long grupoId);

    @Query("""
            SELECT c FROM ContaPessoal c
            LEFT JOIN FETCH c.grupo
            WHERE c.usuario.id = :usuarioId
              AND ((c.status = com.eduardo.financialcontrol.pessoal.StatusConta.PENDENTE
                    AND c.dataVencimento < :limiteProximos)
                   OR (c.dataVencimento BETWEEN :inicio AND :fim)
                   OR (c.status = com.eduardo.financialcontrol.pessoal.StatusConta.PAGA
                       AND c.dataPagamento BETWEEN :inicio AND :fim))
            """)
    List<ContaPessoal> buscarParaPainel(@Param("usuarioId") Long usuarioId,
                                        @Param("inicio") LocalDate inicio,
                                        @Param("fim") LocalDate fim,
                                        @Param("limiteProximos") LocalDate limiteProximos);
}
