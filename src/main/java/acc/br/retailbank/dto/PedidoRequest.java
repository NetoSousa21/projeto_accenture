package acc.br.retailbank.dto;

import lombok.Data;

@Data
public class PedidoRequest {

    private Long compradorId;
    private Long produtoId;
    private Integer quantidade;
}