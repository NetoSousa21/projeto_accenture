package acc.br.retailbank.service;

import acc.br.retailbank.dto.PedidoDTO;
import acc.br.retailbank.model.ContaCorrente;
import acc.br.retailbank.model.Pedido;
import acc.br.retailbank.model.Produto;
import acc.br.retailbank.model.Usuario;
import acc.br.retailbank.model.enums.StatusPedido;
import acc.br.retailbank.model.enums.TipoTransacao;
import acc.br.retailbank.repository.ContaCorrenteRepository;

import acc.br.retailbank.repository.PedidoRepository;
import acc.br.retailbank.repository.ProdutoRepository;
import acc.br.retailbank.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final ProdutoRepository produtoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ContaCorrenteRepository contaCorrenteRepository;
    private final TransacaoService transacaoService;

    @Transactional
    public PedidoDTO comprar(Long compradorId, Long produtoId, Integer quantidade) {
        Usuario comprador = buscarUsuario(compradorId);
        Produto produto = buscarProduto(produtoId);

        validarPedido(comprador, produto, quantidade);

        Usuario vendedor = produto.getVendedor();
        BigDecimal valorTotal = calcularValorTotal(produto, quantidade);

        realizarPagamento(comprador, vendedor, valorTotal, produto.getNome());

        produto.baixarEstoque(quantidade);
        produtoRepository.save(produto);


        // Atribuir pontuação
        comprador.adicionarPontuacao(1);
        usuarioRepository.saveAndFlush(comprador); // Alterado para saveAndFlush
        
        vendedor.adicionarPontuacao(1);
        usuarioRepository.saveAndFlush(vendedor); // Alterado para saveAndFlush

        Pedido pedido = salvarPedido(comprador, vendedor, produto, quantidade, valorTotal, StatusPedido.FINALIZADO);

        return montarDTO(pedido);
    }

    @Transactional
    public PedidoDTO reservar(Long compradorId, Long produtoId, Integer quantidade) {
        Usuario comprador = buscarUsuario(compradorId);
        Produto produto = buscarProduto(produtoId);

        validarPedido(comprador, produto, quantidade);

        Usuario vendedor = produto.getVendedor();
        BigDecimal valorTotal = calcularValorTotal(produto, quantidade);

        produto.baixarEstoque(quantidade);
        produtoRepository.save(produto);

        Pedido pedido = salvarPedido(comprador, vendedor, produto, quantidade, valorTotal, StatusPedido.RESERVADO);

        return montarDTO(pedido);
    }

    @Transactional
    public PedidoDTO confirmarReserva(Long pedidoId) {
        Pedido pedido = buscarPedido(pedidoId);

        if (pedido.getStatus() != StatusPedido.RESERVADO) {
            throw new RuntimeException("Apenas pedidos reservados podem ser confirmados.");
        }

        realizarPagamento(pedido.getComprador(), pedido.getVendedor(), pedido.getValorTotal(), pedido.getProduto().getNome());

        // Atribuir pontuação na confirmação da reserva
        Usuario comprador = pedido.getComprador();
        Usuario vendedor = pedido.getVendedor();
        comprador.adicionarPontuacao(1);
        vendedor.adicionarPontuacao(1);
        usuarioRepository.saveAndFlush(comprador); // Alterado para saveAndFlush
        usuarioRepository.saveAndFlush(vendedor); // Alterado para saveAndFlush

        pedido.setStatus(StatusPedido.FINALIZADO);

        return montarDTO(pedidoRepository.save(pedido));
    }

    @Transactional
    public PedidoDTO cancelarReserva(Long pedidoId) {
        Pedido pedido = buscarPedido(pedidoId);

        if (pedido.getStatus() != StatusPedido.RESERVADO) {
            throw new RuntimeException("Apenas pedidos reservados podem ser cancelados.");
        }

        pedido.getProduto().devolverEstoque(pedido.getQuantidade());
        produtoRepository.save(pedido.getProduto());

        pedido.setStatus(StatusPedido.CANCELADO);

        return montarDTO(pedidoRepository.save(pedido));
    }

    public List<Pedido> listarTodos() {
        return pedidoRepository.findAll();
    }

    private Usuario buscarUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado."));
    }

    private Produto buscarProduto(Long id) {
        return produtoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Produto não encontrado."));
    }

    private Pedido buscarPedido(Long id) {
        return pedidoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Pedido não encontrado."));
    }

    private void validarPedido(Usuario comprador, Produto produto, Integer quantidade) {
        if (quantidade == null || quantidade <= 0) {
            throw new RuntimeException("A quantidade deve ser maior que zero.");
        }

        if (produto.getVendedor().getId().equals(comprador.getId())) {
            throw new RuntimeException("Você não pode comprar ou reservar seu próprio produto.");
        }

        if (!produto.temEstoqueDisponivel(quantidade)) {
            throw new RuntimeException("Estoque insuficiente.");
        }
    }

    private BigDecimal calcularValorTotal(Produto produto, Integer quantidade) {
        return produto.getPreco().multiply(BigDecimal.valueOf(quantidade));
    }

    private void realizarPagamento(Usuario comprador, Usuario vendedor, BigDecimal valorTotal, String nomeProduto) {
        ContaCorrente contaComprador = comprador.getConta();
        ContaCorrente contaVendedor = vendedor.getConta();

        if (!contaComprador.possuiSaldoSuficiente(valorTotal)) {
            throw new RuntimeException("Saldo insuficiente para concluir a compra.");
        }

        contaComprador.setSaldo(contaComprador.getSaldo().subtract(valorTotal));
        contaVendedor.setSaldo(contaVendedor.getSaldo().add(valorTotal));

        contaCorrenteRepository.save(contaComprador);
        contaCorrenteRepository.save(contaVendedor);

        // Registrar no histórico de transações
        transacaoService.registrarTransacao(comprador, valorTotal, TipoTransacao.COMPRA, "Compra do produto: " + nomeProduto);
        transacaoService.registrarTransacao(vendedor, valorTotal, TipoTransacao.VENDA, "Venda do produto: " + nomeProduto);
    }

    private Pedido salvarPedido(
            Usuario comprador,
            Usuario vendedor,
            Produto produto,
            Integer quantidade,
            BigDecimal valorTotal,
            StatusPedido status) {

        Pedido pedido = Pedido.builder()
                .comprador(comprador)
                .vendedor(vendedor)
                .produto(produto)
                .quantidade(quantidade)
                .valorTotal(valorTotal)
                .status(status)
                .dataPedido(LocalDateTime.now())
                .build();

        return pedidoRepository.save(pedido);
    }

    private PedidoDTO montarDTO(Pedido pedido) {
        return PedidoDTO.builder()
                .id(pedido.getId())
                .nomeComprador(pedido.getComprador().getNome())
                .nomeVendedor(pedido.getVendedor().getNome())
                .nomeProduto(pedido.getProduto().getNome())
                .quantidade(pedido.getQuantidade())
                .valorTotal(pedido.getValorTotal())
                .dataPedido(pedido.getDataPedido())
                .status(pedido.getStatus().toString())
                .build();
    }
}