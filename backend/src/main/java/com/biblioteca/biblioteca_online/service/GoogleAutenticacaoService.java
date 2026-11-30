package com.biblioteca.biblioteca_online.service;

import com.biblioteca.biblioteca_online.dto.GoogleUsuarioDTO;
import com.biblioteca.biblioteca_online.dto.GoogleAutenticacaoResultadoDTO;
import com.biblioteca.biblioteca_online.model.Cliente;
import com.biblioteca.biblioteca_online.model.Log;
import com.biblioteca.biblioteca_online.repository.ClienteRepository;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Optional;

@Service
public class GoogleAutenticacaoService {

    @PersistenceContext
    private EntityManager entityManager;

    private final GoogleTokenService googleTokenService;
    private final ClienteRepository clienteRepository;
    private final ClienteService clienteService;
    private final LogService logService;

    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();

    public GoogleAutenticacaoService(
            GoogleTokenService googleTokenService,
            ClienteRepository clienteRepository,
            ClienteService clienteService,
            LogService logService) {

        this.googleTokenService = googleTokenService;
        this.clienteRepository = clienteRepository;
        this.clienteService = clienteService;
        this.logService = logService;
    }

    @Transactional
    public GoogleAutenticacaoResultadoDTO autenticar(
            String credential,
            String senha) {

        GoogleUsuarioDTO google =
                googleTokenService.validarToken(credential);

        Optional<Cliente> contaVinculada =
                clienteRepository.findByGoogleSub(
                        google.googleSub()
                );

        if (contaVinculada.isPresent()) {

            Cliente cliente = bloquearCliente(
                    contaVinculada.get().getId()
            );

            if (!google.googleSub().equals(
                    cliente.getGoogleSub())) {
                return erro(
                        "CONFLITO_VINCULACAO",
                        "Nao foi possivel autenticar esta conta."
                );
            }

            if (!cliente.isAtivo()) {
                return contaInativa();
            }

            return sucesso(cliente);
        }

        Optional<Cliente> contaExistente =
                clienteRepository.findByEmailIgnoreCase(
                        google.email()
                );

        if (contaExistente.isPresent()) {

            Cliente cliente = bloquearCliente(
                    contaExistente.get().getId()
            );

            if (!cliente.isAtivo()) {
                return contaInativa();
            }

            if (cliente.getEmail() == null ||
                    !cliente.getEmail().equalsIgnoreCase(
                            google.email())) {
                return erro(
                        "CONFLITO_VINCULACAO",
                        "Nao foi possivel vincular esta conta."
                );
            }

            if (cliente.getGoogleSub() != null) {

                if (google.googleSub().equals(
                        cliente.getGoogleSub())) {
                    return sucesso(cliente);
                }

                return erro(
                        "CONFLITO_VINCULACAO",
                        "Esta conta possui outro vinculo Google."
                );
            }

            if (senha == null || senha.isBlank()) {
                return erro(
                        "VINCULACAO_NECESSARIA",
                        "Confirme sua senha para vincular a conta Google."
                );
            }

            if (cliente.getSenha() == null ||
                    cliente.getSenha().isBlank() ||
                    !passwordEncoder.matches(
                            senha,
                            cliente.getSenha())) {

                return erro(
                        "SENHA_INVALIDA",
                        "Senha incorreta. Nao foi possivel vincular a conta."
                );
            }

            cliente.setGoogleSub(google.googleSub());

            clienteRepository.saveAndFlush(cliente);

            logService.salvarLog(new Log(
                    cliente.getId(),
                    cliente.getNome(),
                    "vinculacao_google",
                    "Conta Google vinculada com sucesso",
                    "success"
            ));

            return sucesso(cliente);
        }

        Cliente novoCliente = new Cliente();

        novoCliente.setNome(google.nome());
        novoCliente.setEmail(google.email());
        novoCliente.setGoogleSub(google.googleSub());
        novoCliente.setSenha(null);
        novoCliente.setPerfil("CLIENTE");
        novoCliente.setAtivo(true);
        novoCliente.setDataCadastro(LocalDate.now());
        novoCliente.setEnderecos(new ArrayList<>());
        novoCliente.setCartoes(new ArrayList<>());

        Cliente clienteSalvo =
                clienteService.salvarClienteComEnderecos(
                        novoCliente
                );

        clienteRepository.flush();

        logService.salvarLog(new Log(
                clienteSalvo.getId(),
                clienteSalvo.getNome(),
                "cadastro_google",
                "Cliente cadastrado pelo Google",
                "success"
        ));

        return new GoogleAutenticacaoResultadoDTO(
                "CADASTRADO",
                "Conta criada com sucesso.",
                prepararResposta(clienteSalvo)
        );
    }

    @Transactional
    public void vincularPeloPerfil(
            String emailAutenticado,
            String credential,
            String senha) {

        if (senha == null || senha.isBlank()) {
            throw new IllegalArgumentException(
                    "Informe sua senha atual."
            );
        }

        GoogleUsuarioDTO google =
                googleTokenService.validarToken(credential);

        Cliente conta = clienteRepository
                .findByEmailIgnoreCase(emailAutenticado)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Cliente nao encontrado."
                        )
                );

        Cliente cliente = bloquearCliente(conta.getId());

        if (!cliente.isAtivo()
                || cliente.getEmail() == null
                || !cliente.getEmail().equalsIgnoreCase(emailAutenticado)) {
            throw new IllegalArgumentException(
                    "Sua conta nao esta disponivel para vinculacao."
            );
        }

        if (cliente.isGoogleVinculado()) {
            throw new IllegalArgumentException(
                    "Sua conta ja possui uma vinculacao Google."
            );
        }

        if (!cliente.isPossuiSenha()
                || !passwordEncoder.matches(
                        senha,
                        cliente.getSenha())) {
            throw new IllegalArgumentException(
                    "Senha atual incorreta."
            );
        }

        if (!cliente.getEmail().equalsIgnoreCase(
                google.email())) {
            throw new IllegalArgumentException(
                    "O e-mail da conta Google deve ser igual ao cadastrado na Livraria."
            );
        }

        Optional<Cliente> contaVinculada =
                clienteRepository.findByGoogleSub(
                        google.googleSub()
                );

        if (contaVinculada.isPresent()) {
            throw new IllegalArgumentException(
                    "Esta conta Google ja esta vinculada a outro cadastro."
            );
        }

        cliente.setGoogleSub(google.googleSub());

        clienteRepository.saveAndFlush(cliente);

        logService.salvarLog(new Log(
                cliente.getId(),
                cliente.getNome(),
                "vinculacao_google",
                "Conta Google vinculada pelo perfil",
                "success"
        ));
    }

    @Transactional
    public void desvincularPeloPerfil(
            String emailAutenticado,
            String senha) {

        if (senha == null || senha.isBlank()) {
            throw new IllegalArgumentException(
                    "Informe sua senha atual."
            );
        }

        Cliente conta = clienteRepository
                .findByEmailIgnoreCase(emailAutenticado)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Cliente não encontrado."
                        )
                );

        Cliente cliente = bloquearCliente(conta.getId());

        if (!cliente.isAtivo()
                || cliente.getEmail() == null
                || !cliente.getEmail().equalsIgnoreCase(emailAutenticado)) {
            throw new IllegalArgumentException(
                    "Sua conta não está disponível para esta operação."
            );
        }

        if (!cliente.isGoogleVinculado()) {
            throw new IllegalArgumentException(
                    "Sua conta não possui uma vinculação Google."
            );
        }

        if (!cliente.isPossuiSenha()) {
            throw new IllegalArgumentException(
                    "Configure uma senha antes de desvincular sua conta Google."
            );
        }

        if (!passwordEncoder.matches(
                senha,
                cliente.getSenha())) {
            throw new IllegalArgumentException(
                    "Senha atual incorreta."
            );
        }

        cliente.setGoogleSub(null);

        clienteRepository.saveAndFlush(cliente);

        logService.salvarLog(new Log(
                cliente.getId(),
                cliente.getNome(),
                "desvinculacao_google",
                "Conta Google desvinculada pelo perfil",
                "success"
        ));
    }

    private Cliente bloquearCliente(Long id) {

        Cliente cliente = clienteRepository
                .buscarPorIdComBloqueio(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Cliente nao encontrado."
                        )
                );

        entityManager.refresh(
                cliente,
                LockModeType.PESSIMISTIC_WRITE
        );

        return cliente;
    }

    private GoogleAutenticacaoResultadoDTO sucesso(
            Cliente cliente) {

        return new GoogleAutenticacaoResultadoDTO(
                "AUTENTICADO",
                "Login realizado com sucesso.",
                prepararResposta(cliente)
        );
    }

    private GoogleAutenticacaoResultadoDTO contaInativa() {
        return erro(
                "CONTA_INATIVA",
                "Esta conta esta inativa."
        );
    }

    private GoogleAutenticacaoResultadoDTO erro(
            String status,
            String mensagem) {

        return new GoogleAutenticacaoResultadoDTO(
                status,
                mensagem,
                null
        );
    }

    private Cliente prepararResposta(Cliente cliente) {

        Cliente resposta = new Cliente();

        resposta.setId(cliente.getId());
        resposta.setNome(cliente.getNome());
        resposta.setEmail(cliente.getEmail());
        resposta.setGoogleSub(cliente.getGoogleSub());
        resposta.setVersaoAutenticacao(cliente.getVersaoAutenticacao());
        resposta.setSenha(cliente.getSenha());
        resposta.setPerfil(cliente.getPerfil());
        resposta.setAtivo(cliente.isAtivo());
        resposta.setDataCadastro(cliente.getDataCadastro());
        resposta.setCpf(cliente.getCpf());
        resposta.setTelefone(cliente.getTelefone());
        resposta.setTipotelefone(cliente.getTipotelefone());
        resposta.setGenero(cliente.getGenero());
        resposta.setNascimento(cliente.getNascimento());

        resposta.setFavoritos(
                cliente.getFavoritos() == null
                        ? new ArrayList<>()
                        : new ArrayList<>(cliente.getFavoritos())
        );

        return resposta;
    }
}