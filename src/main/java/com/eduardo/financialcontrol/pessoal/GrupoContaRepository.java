package com.eduardo.financialcontrol.pessoal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GrupoContaRepository extends JpaRepository<GrupoConta, Long> {

    List<GrupoConta> findByUsuarioIdAndTipoAndAtivoTrue(Long usuarioId, TipoGrupoConta tipo);
}
