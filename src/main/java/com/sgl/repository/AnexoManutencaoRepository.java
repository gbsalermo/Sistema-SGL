package com.sgl.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sgl.model.AnexoManutencao;

public interface AnexoManutencaoRepository extends JpaRepository<AnexoManutencao, Long> {

    List<AnexoManutencao> findByManutencaoIdOrderByEnviadoEmAsc(Long manutencaoId);

    long countByManutencaoId(Long manutencaoId);

    // Já limitado à unidade em operação: anexo de outra unidade simplesmente "não existe" (404).
    Optional<AnexoManutencao> findByPublicIdAndManutencaoEquipamentoLaboratorioUnidadePublicId(UUID id, UUID unidadeId);
}
