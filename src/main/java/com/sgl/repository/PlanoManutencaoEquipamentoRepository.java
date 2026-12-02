package com.sgl.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sgl.model.PlanoManutencaoEquipamento;

public interface PlanoManutencaoEquipamentoRepository extends JpaRepository<PlanoManutencaoEquipamento, Long> {

    /** Busca por publicId restrita à unidade do equipamento (isolamento de tenant). */
    Optional<PlanoManutencaoEquipamento> findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(UUID id, UUID unidadeId);

    List<PlanoManutencaoEquipamento> findByEquipamentoIdOrderByTipoAscCriadoEmAsc(Long equipamentoId);

    List<PlanoManutencaoEquipamento> findByEquipamentoIdAndAtivoTrue(Long equipamentoId);
}
