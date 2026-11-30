package com.sgl.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.enums.StatusManutencao;

public interface ManutencaoEquipamentoRepository extends JpaRepository<ManutencaoEquipamento, Long> {

    /** Busca por publicId restrita à unidade do equipamento (isolamento de tenant). */
    Optional<ManutencaoEquipamento> findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(UUID id, UUID unidadeId);

    /** Histórico do equipamento, da manutenção mais recente para a mais antiga. */
    List<ManutencaoEquipamento> findByEquipamentoIdOrderByDataAberturaDescCriadoEmDesc(Long equipamentoId);

    /** Existe manutenção no status dado que mantém o equipamento parado? */
    boolean existsByEquipamentoIdAndStatusAndEquipamentoParadoTrue(Long equipamentoId, StatusManutencao status);

    boolean existsByEquipamentoIdAndStatus(Long equipamentoId, StatusManutencao status);

    boolean existsByEquipamentoId(Long equipamentoId);

    /** Manutenções do equipamento que não estão no status dado (usado para achar a última data do histórico). */
    List<ManutencaoEquipamento> findByEquipamentoIdAndStatusNot(Long equipamentoId, StatusManutencao status);
}
