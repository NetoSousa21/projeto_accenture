package acc.br.retailbank.service;

import acc.br.retailbank.model.ContaCorrente;
import acc.br.retailbank.model.Usuario;
import acc.br.retailbank.repository.ContaCorrenteRepository;
import acc.br.retailbank.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class TransacaoService {

    private final UsuarioRepository usuarioRepository;
    private final ContaCorrenteRepository contaCorrenteRepository;

    @Transactional
    public ContaCorrente depositar(Long usuarioId, BigDecimal valor) {
        validarValor(valor);

        Usuario usuario = buscarUsuario(usuarioId);
        ContaCorrente conta = usuario.getConta();

        conta.setSaldo(conta.getSaldo().add(valor));

        return contaCorrenteRepository.save(conta);
    }

    @Transactional
    public ContaCorrente sacar(Long usuarioId, BigDecimal valor) {
        validarValor(valor);

        Usuario usuario = buscarUsuario(usuarioId);
        ContaCorrente conta = usuario.getConta();

        if (!conta.possuiSaldoSuficiente(valor)) {
            throw new RuntimeException("Saldo insuficiente para saque (incluindo limite).");
        }

        conta.setSaldo(conta.getSaldo().subtract(valor));

        return contaCorrenteRepository.save(conta);
    }

    @Transactional
    public String pix(Long usuarioOrigemId, Long usuarioDestinoId, BigDecimal valor) {
        validarValor(valor);

        if (usuarioOrigemId.equals(usuarioDestinoId)) {
            throw new RuntimeException("Não é possível fazer PIX para a própria conta.");
        }

        Usuario origem = buscarUsuario(usuarioOrigemId);
        Usuario destino = buscarUsuario(usuarioDestinoId);

        ContaCorrente contaOrigem = origem.getConta();
        ContaCorrente contaDestino = destino.getConta();

        if (!contaOrigem.possuiSaldoSuficiente(valor)) {
            throw new RuntimeException("Saldo insuficiente para PIX (incluindo limite).");
        }

        contaOrigem.setSaldo(contaOrigem.getSaldo().subtract(valor));
        contaDestino.setSaldo(contaDestino.getSaldo().add(valor));

        contaCorrenteRepository.save(contaOrigem);
        contaCorrenteRepository.save(contaDestino);

        return "PIX realizado com sucesso.";
    }

    @Transactional
    public String transferir(Long usuarioOrigemId, Long usuarioDestinoId, BigDecimal valor) {
        validarValor(valor);

        if (usuarioOrigemId.equals(usuarioDestinoId)) {
            throw new RuntimeException("Não é possível fazer transferência para a própria conta.");
        }

        Usuario origem = buscarUsuario(usuarioOrigemId);
        Usuario destino = buscarUsuario(usuarioDestinoId);

        ContaCorrente contaOrigem = origem.getConta();
        ContaCorrente contaDestino = destino.getConta();

        if (!contaOrigem.possuiSaldoSuficiente(valor)) {
            throw new RuntimeException("Saldo insuficiente para transferência (incluindo limite).");
        }

        contaOrigem.setSaldo(contaOrigem.getSaldo().subtract(valor));
        contaDestino.setSaldo(contaDestino.getSaldo().add(valor));

        contaCorrenteRepository.save(contaOrigem);
        contaCorrenteRepository.save(contaDestino);

        return "Transferência realizada com sucesso.";
    }

    private Usuario buscarUsuario(Long usuarioId) {
        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado."));
    }

    private void validarValor(BigDecimal valor) {
        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("O valor deve ser maior que zero.");
        }
    }
}