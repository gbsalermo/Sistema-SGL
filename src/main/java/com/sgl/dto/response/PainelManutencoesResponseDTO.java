package com.sgl.dto.response;

import java.io.Serializable;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "Painel de manutenções: o que está atrasado e o que vence em breve, por data crescente.")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PainelManutencoesResponseDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<ItemPainelManutencaoDTO> atrasadas;
    private List<ItemPainelManutencaoDTO> proximas;
}
