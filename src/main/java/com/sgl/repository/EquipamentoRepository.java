package com.sgl.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sgl.model.Equipamento;

public interface EquipamentoRepository extends JpaRepository<Equipamento, Long> {

    /** Busca por publicId garantindo que o equipamento pertence à unidade informada (isolamento de tenant). */
    Optional<Equipamento> findByPublicIdAndLaboratorioUnidadePublicId(UUID id, UUID unidadeId);

    /** Lista os equipamentos de um laboratório (da unidade informada), em ordem alfabética. */
    List<Equipamento> findByLaboratorioPublicIdAndLaboratorioUnidadePublicIdOrderByNomeAsc(UUID labId, UUID unidadeId);

    /**
     * Verifica patrimônio duplicado na unidade, ignorando maiúsculas/minúsculas.
     * Na criação, passe um UUID aleatório em "ignorar"; na edição, o publicId do próprio equipamento.
     */
    boolean existsByPatrimonioIgnoreCaseAndLaboratorioUnidadePublicIdAndPublicIdNot(
            String patrimonio, UUID unidadeId, UUID ignorar);
}
