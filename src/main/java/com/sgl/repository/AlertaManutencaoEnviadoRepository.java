package com.sgl.repository;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sgl.model.AlertaManutencaoEnviado;

public interface AlertaManutencaoEnviadoRepository extends JpaRepository<AlertaManutencaoEnviado, Long> {

    boolean existsByManutencaoIdAndTipoAlertaAndDataPrevista(Long manutencaoId, String tipoAlerta,
            LocalDate dataPrevista);
}
