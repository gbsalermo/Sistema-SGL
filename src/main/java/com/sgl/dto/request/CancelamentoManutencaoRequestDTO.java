package com.sgl.dto.request;

import java.io.Serializable;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Schema(description = "Dados para cancelar uma manutenção aberta.")
@Data
public class CancelamentoManutencaoRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "Motivo do cancelamento.", example = "Registrada por engano")
    @NotBlank(message = "motivo é obrigatório")
    private String motivo;
}
