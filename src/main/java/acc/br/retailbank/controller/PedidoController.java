package acc.br.retailbank.controller;

import acc.br.retailbank.dto.PedidoDTO;
import acc.br.retailbank.dto.PedidoRequest;
import acc.br.retailbank.model.Pedido;
import acc.br.retailbank.service.PedidoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pedidos")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class PedidoController {

    private final PedidoService pedidoService;

    @PostMapping("/comprar")
    public ResponseEntity<PedidoDTO> comprar(@RequestBody PedidoRequest request) {
        return ResponseEntity.ok(
                pedidoService.comprar(request.getCompradorId(), request.getProdutoId(), request.getQuantidade())
        );
    }

    @PostMapping("/reservar")
    public ResponseEntity<PedidoDTO> reservar(@RequestBody PedidoRequest request) {
        return ResponseEntity.ok(
                pedidoService.reservar(request.getCompradorId(), request.getProdutoId(), request.getQuantidade())
        );
    }

    @PutMapping("/{pedidoId}/confirmar")
    public ResponseEntity<PedidoDTO> confirmarReserva(@PathVariable Long pedidoId) {
        return ResponseEntity.ok(pedidoService.confirmarReserva(pedidoId));
    }

    @PutMapping("/{pedidoId}/cancelar")
    public ResponseEntity<PedidoDTO> cancelarReserva(@PathVariable Long pedidoId) {
        return ResponseEntity.ok(pedidoService.cancelarReserva(pedidoId));
    }

    @GetMapping
    public ResponseEntity<List<Pedido>> listarTodos() {
        return ResponseEntity.ok(pedidoService.listarTodos());
    }
}