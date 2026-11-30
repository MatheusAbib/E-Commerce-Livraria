package com.biblioteca.biblioteca_online.service;

import com.biblioteca.biblioteca_online.dto.ClienteRankingDTO;
import com.biblioteca.biblioteca_online.model.Cartao;
import com.biblioteca.biblioteca_online.model.Cliente;
import com.biblioteca.biblioteca_online.model.Endereco;
import com.biblioteca.biblioteca_online.model.Log;
import com.biblioteca.biblioteca_online.model.MensagemChat;
import com.biblioteca.biblioteca_online.repository.CartaoRepository;
import com.biblioteca.biblioteca_online.repository.ClienteRepository;
import com.biblioteca.biblioteca_online.repository.EnderecoRepository;
import com.biblioteca.biblioteca_online.repository.MensagemChatRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.bcrypt.BCrypt;

import org.springframework.stereotype.Service;
import jakarta.persistence.criteria.Predicate;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class ClienteService {

    @Autowired
    private LogService logService;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private CartaoRepository cartaoRepository;

    @Autowired
    private EnderecoRepository enderecoRepository;

    @Autowired
    private MensagemChatRepository mensagemChatRepository;

    @Autowired
    private CarteiraService carteiraService;

    @Autowired
    private RecuperacaoSenhaTokenService recuperacaoSenhaTokenService;

    private BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    private Cliente bloquearCliente(Long id) {
        Cliente cliente = clienteRepository.buscarPorIdComBloqueio(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Cliente não encontrado.")
                );

        entityManager.refresh(
                cliente,
                jakarta.persistence.LockModeType.PESSIMISTIC_WRITE
        );

        return cliente;
    }

    private void validarAlteracaoEmail(Cliente cliente, String novoEmail) {
        if (cliente.isGoogleVinculado()
                && !java.util.Objects.equals(cliente.getEmail(), novoEmail)) {
            throw new IllegalArgumentException(
                "Desvincule sua conta Google antes de alterar o e-mail."
            );
        }
    }

    public boolean emailJaExiste(String email) {
        return clienteRepository.findByEmail(email) != null;
    }

        public boolean cpfJaExiste(String cpf) {
            if (cpf == null || cpf.isBlank()) return false;

            return clienteRepository.contarCpfDuplicado(
                cpf.replaceAll("\\D", ""), null
            ) > 0;
        }


        private boolean validarCpf(String cpf) {
    if (cpf == null || cpf.isBlank()) return true;

    if (!cpf.matches("\\d{11}|\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}")) {
        return false;
    }

    cpf = cpf.replaceAll("\\D", "");

    if (cpf.matches("(\\d)\\1{10}")) {
        return false;
    }

    for (int i = 9; i < 11; i++) {
        int soma = 0;

        for (int j = 0; j < i; j++) {
            soma += Character.getNumericValue(cpf.charAt(j)) * (i + 1 - j);
        }

        int digito = (soma * 10) % 11;

        if (digito == 10) digito = 0;

        if (digito != Character.getNumericValue(cpf.charAt(i))) {
            return false;
        }
    }

    return true;
}

    public String validarCpfCliente(String cpf, Long id) {
        if (cpf == null || cpf.isBlank()) {
            return null;
        }

        cpf = cpf.trim();

        if (!validarCpf(cpf)) {
            throw new IllegalArgumentException("Informe um CPF válido.");
        }

        String cpfLimpo = cpf.replaceAll("\\D", "");

        if (clienteRepository.contarCpfDuplicado(cpfLimpo, id) > 0) {
            throw new IllegalArgumentException("Este CPF já está cadastrado em outra conta.");
        }

        return cpfLimpo.replaceFirst(
            "(\\d{3})(\\d{3})(\\d{3})(\\d{2})",
            "$1.$2.$3-$4"
        );
    }
    @Transactional
    public void salvarFavoritos(Cliente cliente) {
        
        Cliente clienteExistente = clienteRepository.findById(cliente.getId())
            .orElseThrow(() -> new IllegalArgumentException("Cliente não encontrado"));
        
        
        clienteExistente.setFavoritos(cliente.getFavoritos());
        
        
        Cliente salvo = clienteRepository.save(clienteExistente);
    }

    public Cliente salvarClienteComEnderecos(Cliente cliente) {
        if (emailJaExiste(cliente.getEmail())) {
            throw new IllegalArgumentException("Este e-mail já está cadastrado");
        }
        if (cliente.getCpf() != null && !cliente.getCpf().isEmpty() && cpfJaExiste(cliente.getCpf())) {
            throw new IllegalArgumentException("Este CPF já está cadastrado");
        }

        Cliente clienteSalvo = salvarCliente(cliente);

        if (cliente.getEnderecos() != null) {
            for (Endereco endereco : cliente.getEnderecos()) {
                endereco.setCliente(clienteSalvo);
                enderecoRepository.save(endereco);
            }
        }

        if (cliente.getCartoes() != null) {
            for (Cartao cartao : cliente.getCartoes()) {
                cartao.setCliente(clienteSalvo);
                cartaoRepository.save(cartao);
            }
        }

        Log log = new Log(clienteSalvo.getId(), clienteSalvo.getNome(), "cadastro", "Cliente cadastrado", "success");
        logService.salvarLog(log);

        carteiraService.criarParaCliente(clienteSalvo);

        return clienteSalvo;
    }

    @Transactional
public void reativarAtendimento(Long pedidoId) {
    List<MensagemChat> mensagens = mensagemChatRepository.findByPedidoIdOrderByDataEnvioAsc(pedidoId);
    for (MensagemChat msg : mensagens) {
        msg.setAtendimentoAtivo(true);
    }
    mensagemChatRepository.saveAll(mensagens);
}

    @Transactional
    public Cliente atualizarClienteComEnderecos(Long id, Cliente clienteAtualizado) {

        if (clienteAtualizado.getSenha() != null) {
            throw new IllegalArgumentException(
                    "Utilize a opção específica de alteração de senha."
            );
        }

        return java.util.Optional.of(bloquearCliente(id)).map(cliente -> {
            Cliente clienteAntigo = new Cliente();
            clienteAntigo.setNome(cliente.getNome());
            clienteAntigo.setEmail(cliente.getEmail());
            clienteAntigo.setTelefone(cliente.getTelefone());
            clienteAntigo.setTipotelefone(cliente.getTipotelefone());
            clienteAntigo.setCpf(cliente.getCpf());
            clienteAntigo.setNascimento(cliente.getNascimento());
            clienteAntigo.setGenero(cliente.getGenero());

            List<Endereco> enderecosAntigos = cliente.getEnderecos();
            List<Cartao> cartoesAntigos = cliente.getCartoes();

            cliente.setNome(clienteAtualizado.getNome());
            validarAlteracaoEmail(cliente, clienteAtualizado.getEmail());

            if (!java.util.Objects.equals(
                    cliente.getEmail(),
                    clienteAtualizado.getEmail())) {

                recuperacaoSenhaTokenService.invalidarTokensDoCliente(id);
            }

            cliente.setEmail(clienteAtualizado.getEmail());
            cliente.setTelefone(clienteAtualizado.getTelefone());
            cliente.setTipotelefone(clienteAtualizado.getTipotelefone());
            cliente.setCpf(validarCpfCliente(clienteAtualizado.getCpf(), id));
            cliente.setNascimento(clienteAtualizado.getNascimento());
            cliente.setGenero(clienteAtualizado.getGenero());

            cliente.getEnderecos().clear();
            clienteRepository.save(cliente);

            cliente.getCartoes().clear();
            cartaoRepository.deleteByClienteId(id);

            if (clienteAtualizado.getCartoes() != null) {
                for (Cartao c : clienteAtualizado.getCartoes()) {
                    Cartao novo = new Cartao();
                    novo.setNumero(c.getNumero());
                    novo.setNomeTitular(c.getNomeTitular());
                    novo.setBandeira(c.getBandeira());
                    novo.setCvv(c.getCvv());
                    novo.setDataValidade(c.getDataValidade());
                    novo.setPreferencial(c.isPreferencial());
                    novo.setCliente(cliente);
                    cartaoRepository.save(novo);
                }
            }

            enderecoRepository.deleteByClienteId(id);

            for (Endereco e : clienteAtualizado.getEnderecos()) {
                Endereco novo = new Endereco();
                novo.setCep(e.getCep());
                novo.setRua(e.getRua());
                novo.setNumero(e.getNumero());
                novo.setComplemento(e.getComplemento());
                novo.setBairro(e.getBairro());
                novo.setCidade(e.getCidade());
                novo.setEstado(e.getEstado());
                novo.setPais(e.getPais());
                novo.setNomeEndereco(e.getNomeEndereco());
                novo.setTipo(e.getTipo());
                novo.setCliente(cliente);
                enderecoRepository.save(novo);
            }

            StringBuilder detalhes = new StringBuilder();
            boolean houveAlteracao = false;

            if (!clienteAntigo.getNome().equals(cliente.getNome())) {
                detalhes.append("Nome: ").append(clienteAntigo.getNome()).append(" → ").append(cliente.getNome()).append("; ");
                houveAlteracao = true;
            }
            if (!clienteAntigo.getEmail().equals(cliente.getEmail())) {
                detalhes.append("Email: ").append(clienteAntigo.getEmail()).append(" → ").append(cliente.getEmail()).append("; ");
                houveAlteracao = true;
            }
            if (clienteAntigo.getTelefone() != null && !clienteAntigo.getTelefone().equals(cliente.getTelefone())) {
                detalhes.append("Telefone: ").append(clienteAntigo.getTelefone()).append(" → ").append(cliente.getTelefone()).append("; ");
                houveAlteracao = true;
            }
            if (clienteAntigo.getCpf() != null && !clienteAntigo.getCpf().equals(cliente.getCpf())) {
                detalhes.append("CPF: ").append(clienteAntigo.getCpf()).append(" → ").append(cliente.getCpf()).append("; ");
                houveAlteracao = true;
            }

            if (houveAlteracao) {
                logService.salvarLog(new Log(id, cliente.getNome(), "edicao_dados", 
                    "Dados pessoais alterados: " + detalhes.toString(), "info"));
            }

            if (!enderecosAntigos.isEmpty() || !cliente.getEnderecos().isEmpty()) {
                StringBuilder enderecoLog = new StringBuilder();
                
                for (Endereco antigo : enderecosAntigos) {
                    boolean encontrado = cliente.getEnderecos().stream()
                        .anyMatch(novo -> novo.getId() != null && novo.getId().equals(antigo.getId()));
                    if (!encontrado && antigo.getId() != null) {
                        enderecoLog.append("Endereço \"").append(antigo.getNomeEndereco()).append("\" removido; ");
                    }
                }

                for (Endereco novo : cliente.getEnderecos()) {
                    if (novo.getId() == null) {
                        enderecoLog.append("Endereço \"").append(novo.getNomeEndereco()).append("\" adicionado: ")
                            .append(novo.getRua()).append(", ").append(novo.getNumero())
                            .append(" - ").append(novo.getCidade()).append("/").append(novo.getEstado()).append("; ");
                    }
                }

                if (enderecoLog.length() > 0) {
                    logService.salvarLog(new Log(id, cliente.getNome(), "edicao_enderecos",
                        "Alterações em endereços: " + enderecoLog.toString(), "info"));
                }
            }

            if (!cartoesAntigos.isEmpty() || !cliente.getCartoes().isEmpty()) {
                StringBuilder cartaoLog = new StringBuilder();

                for (Cartao antigo : cartoesAntigos) {
                    boolean encontrado = cliente.getCartoes().stream()
                        .anyMatch(novo -> novo.getId() != null && novo.getId().equals(antigo.getId()));
                    if (!encontrado && antigo.getId() != null) {
                        cartaoLog.append("Cartão ").append(antigo.getBandeira())
                            .append(" ****").append(antigo.getNumero().substring(Math.max(0, antigo.getNumero().length() - 4)))
                            .append(" removido; ");
                    }
                }

                for (Cartao novo : cliente.getCartoes()) {
                    if (novo.getId() == null) {
                        cartaoLog.append("Cartão ").append(novo.getBandeira())
                            .append(" ****").append(novo.getNumero().substring(Math.max(0, novo.getNumero().length() - 4)))
                            .append(" adicionado; ");
                    }
                }

                if (cartaoLog.length() > 0) {
                    logService.salvarLog(new Log(id, cliente.getNome(), "edicao_cartoes",
                        "Alterações em cartões: " + cartaoLog.toString(), "info"));
                }
            }

            return cliente;
        }).orElseThrow(() -> new IllegalArgumentException("Cliente não encontrado"));
    }

    @Transactional
    public void mudarStatusCliente(Long id, Boolean ativo, String motivo) {

        if (ativo == null) {
            throw new IllegalArgumentException("Informe o status do cliente.");
        }

        Cliente cliente = bloquearCliente(id);

        if (cliente.isAtivo() && !ativo) {
            cliente.incrementarVersaoAutenticacao();
            recuperacaoSenhaTokenService.invalidarTokensDoCliente(id);
        }

        String statusAntigo = cliente.isAtivo() ? "Ativo" : "Inativo";
        cliente.setAtivo(ativo);
        if (ativo) {
            cliente.setMotivoAtivacao(motivo);
            cliente.setMotivoInativacao(null);
        } else {
            cliente.setMotivoInativacao(motivo);
            cliente.setMotivoAtivacao(null);
        }

        clienteRepository.save(cliente);

        String statusNovo = cliente.isAtivo() ? "Ativo" : "Inativo";
        logService.salvarLog(new Log(id, cliente.getNome(), "status_cliente",
            "Status alterado: " + statusAntigo + " → " + statusNovo + ". Motivo: " + motivo, "info"));
    }

    public Cliente salvarCliente(Cliente cliente) {
        cliente.setCpf(validarCpfCliente(cliente.getCpf(), cliente.getId()));
        if (cliente.getSenha() != null && !cliente.getSenha().isEmpty()) {
            validarSenhaForte(cliente.getSenha());
            String senhaCriptografada = passwordEncoder.encode(cliente.getSenha());
            cliente.setSenha(senhaCriptografada);
        } else if (cliente.getId() != null) {
            Cliente clienteExistente = clienteRepository.findById(cliente.getId())
                .orElseThrow(() -> new IllegalArgumentException("Cliente não encontrado."));
            cliente.setSenha(clienteExistente.getSenha());
        }

        if (cliente.getDataCadastro() == null) {
            cliente.setDataCadastro(LocalDate.now());
        }

        return clienteRepository.save(cliente);
    }

    public List<Cliente> listarClientes() {
        return clienteRepository.findAll();
    }

    public Optional<Cliente> buscarPorId(Long id) {
        return clienteRepository.findById(id);  
    }

    @Transactional
    public void alterarSenha(
            Long id,
            String senhaAtual,
            String senha,
            String confirmacaoSenha) {

        if (senhaAtual == null || senhaAtual.isBlank()) {
            throw new IllegalArgumentException(
                    "Informe sua senha atual."
            );
        }

        if (senha == null || confirmacaoSenha == null) {
            throw new IllegalArgumentException(
                    "Informe a nova senha e sua confirmação."
            );
        }

        if (!senha.equals(confirmacaoSenha)) {
            throw new IllegalArgumentException(
                    "As senhas não coincidem."
            );
        }

        validarSenhaForte(senha);

        Cliente cliente = bloquearCliente(id);

        if (!cliente.isAtivo()) {
            throw new IllegalArgumentException(
                    "Sua conta não está disponível para esta operação."
            );
        }

        if (!cliente.isPossuiSenha()) {
            throw new IllegalArgumentException(
                    "A criação de senha exige confirmação por e-mail."
            );
        }

        if (senhaAtual.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(senhaAtual, cliente.getSenha())) {
            throw new IllegalArgumentException(
                    "Senha atual incorreta."
            );
        }

        if (passwordEncoder.matches(senha, cliente.getSenha())) {
            throw new IllegalArgumentException(
                    "A nova senha deve ser diferente da senha atual."
            );
        }

        cliente.setSenha(passwordEncoder.encode(senha));

        clienteRepository.saveAndFlush(cliente);

        recuperacaoSenhaTokenService.invalidarTokensDoCliente(id);

        logService.salvarLog(new Log(
                id,
                cliente.getNome(),
                "alteracao_senha",
                "Senha alterada com sucesso",
                "success"
        ));
    }
    @Transactional
    public void redefinirSenhaPorToken(
            String token,
            String senha,
            String confirmacaoSenha,
            RecuperacaoSenhaTokenService tokenService) {

        if (senha == null || confirmacaoSenha == null) {
            throw new IllegalArgumentException(
                    "Informe a nova senha e sua confirmação."
            );
        }

        if (!senha.equals(confirmacaoSenha)) {
            throw new IllegalArgumentException(
                    "As senhas não coincidem."
            );
        }

        validarSenhaForte(senha);

        Long clienteId = tokenService.identificarCliente(token)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "O link é inválido ou está expirado."
                        )
                );

        Cliente cliente = bloquearCliente(clienteId);

        if (!cliente.isAtivo()) {
            throw new IllegalArgumentException(
                    "O link é inválido ou está expirado."
            );
        }

        if (!tokenService.consumirToken(token, clienteId)) {
            throw new IllegalArgumentException(
                    "O link é inválido ou está expirado."
            );
        }

        boolean criandoSenha = !cliente.isPossuiSenha();

        if (!criandoSenha
                && passwordEncoder.matches(
                        senha,
                        cliente.getSenha())) {

            throw new IllegalArgumentException(
                    "A nova senha deve ser diferente da senha atual."
            );
        }

        cliente.setSenha(passwordEncoder.encode(senha));

        cliente.incrementarVersaoAutenticacao();

        clienteRepository.saveAndFlush(cliente);

        tokenService.invalidarTokensDoCliente(clienteId);

        logService.salvarLog(new Log(
                clienteId,
                cliente.getNome(),
                criandoSenha
                        ? "criacao_senha"
                        : "recuperacao_senha",
                criandoSenha
                        ? "Senha criada por confirmação de e-mail"
                        : "Senha redefinida por recuperação de acesso",
                "success"
        ));
    }

    private void validarSenhaForte(String senha) {

        if (senha != null &&
                senha.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException(
                    "A senha deve possuir no máximo 72 bytes."
            );
        }
        if (senha == null || senha.length() < 8) {
            throw new IllegalArgumentException("A senha deve ter no mínimo 8 caracteres.");
        }
        if (!senha.matches(".*[A-Z].*")) {
            throw new IllegalArgumentException("A senha deve conter pelo menos uma letra maiúscula.");
        }
        if (!senha.matches(".*[a-z].*")) {
            throw new IllegalArgumentException("A senha deve conter pelo menos uma letra minúscula.");
        }
        if (!senha.matches(".*\\d.*")) {
            throw new IllegalArgumentException("A senha deve conter pelo menos um número.");
        }
        if (!senha.matches(".*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>\\/?].*")) {
            throw new IllegalArgumentException("A senha deve conter pelo menos um caractere especial.");
        }
    }

    public List<Cliente> filtrarClientes(String nome, String email, String cpf, String telefone,
                                       String tipoTelefone, String genero, Boolean ativo) {
        return clienteRepository.findAll((root, query, cb) -> {
            Predicate predicate = cb.conjunction();

            if (nome != null && !nome.isBlank()) {
                predicate = cb.and(predicate,
                    cb.like(cb.lower(root.get("nome")), "%" + nome.toLowerCase() + "%"));
            }
            if (email != null && !email.isBlank()) {
                predicate = cb.and(predicate,
                    cb.like(cb.lower(root.get("email")), "%" + email.toLowerCase() + "%"));
            }
            if (cpf != null && !cpf.isBlank()) {
                predicate = cb.and(predicate,
                    cb.like(root.get("cpf"), "%" + cpf + "%"));
            }
            if (telefone != null && !telefone.isBlank()) {
                predicate = cb.and(predicate,
                    cb.like(root.get("telefone"), "%" + telefone + "%"));
            }
            if (tipoTelefone != null && !tipoTelefone.isBlank()) {
                predicate = cb.and(predicate,
                    cb.equal(root.get("tipoTelefone"), tipoTelefone));
            }
            if (genero != null && !genero.isBlank()) {
                predicate = cb.and(predicate,
                    cb.equal(root.get("genero"), genero));
            }
            if (ativo != null) {
                predicate = cb.and(predicate,
                    cb.equal(root.get("ativo"), ativo));
            }

            return predicate;
        });
    }

    @Transactional
    public void excluirCliente(Long id) {
        Cliente cliente = clienteRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Cliente não encontrado"));

        logService.salvarLog(new Log(cliente.getId(), cliente.getNome(), "exclusao", "Cliente excluído", "info"));
        clienteRepository.delete(cliente);
    }

   public Cliente login(String email, String senha) {
    Cliente cliente = clienteRepository.findByEmail(email);

    if (cliente != null
            && cliente.isAtivo()
            && senha != null
            && cliente.getSenha() != null
            && !cliente.getSenha().isBlank()
            && BCrypt.checkpw(senha, cliente.getSenha())) {
        Log log = new Log(cliente.getId(), cliente.getNome(), "login", "Login realizado com sucesso", "success");
        logService.salvarLog(log);
        
        Cliente clienteResponse = new Cliente();
        clienteResponse.setId(cliente.getId());
        clienteResponse.setNome(cliente.getNome());
        clienteResponse.setEmail(cliente.getEmail());
        clienteResponse.setGoogleSub(cliente.getGoogleSub());
        clienteResponse.setVersaoAutenticacao(cliente.getVersaoAutenticacao());
        clienteResponse.setSenha(cliente.getSenha());
        clienteResponse.setPerfil(cliente.getPerfil());
        clienteResponse.setAtivo(cliente.isAtivo());
        clienteResponse.setDataCadastro(cliente.getDataCadastro());
        clienteResponse.setCpf(cliente.getCpf());
        clienteResponse.setTelefone(cliente.getTelefone());
        clienteResponse.setTipotelefone(cliente.getTipotelefone());
        clienteResponse.setGenero(cliente.getGenero());
        clienteResponse.setNascimento(cliente.getNascimento());
        clienteResponse.setFavoritos(cliente.getFavoritos());
        
        return clienteResponse;
    }

    return null;
}

    @Transactional
    public Cliente atualizarDadosPessoais(Long id, Cliente clienteAtualizado) {
        Cliente clienteAtual = bloquearCliente(id);

        String nomeAntigo = clienteAtual.getNome();
        String emailAntigo = clienteAtual.getEmail();
        String telefoneAntigo = clienteAtual.getTelefone();
        String tipotelefoneAntigo = clienteAtual.getTipotelefone();
        String cpfAntigo = clienteAtual.getCpf();

        clienteAtual.setNome(clienteAtualizado.getNome());
        validarAlteracaoEmail(clienteAtual, clienteAtualizado.getEmail());

        if (!java.util.Objects.equals(
                clienteAtual.getEmail(),
                clienteAtualizado.getEmail())) {

            recuperacaoSenhaTokenService.invalidarTokensDoCliente(id);
        }

        clienteAtual.setEmail(clienteAtualizado.getEmail());
        clienteAtual.setTelefone(clienteAtualizado.getTelefone());
        clienteAtual.setTipotelefone(clienteAtualizado.getTipotelefone());
        clienteAtual.setCpf(validarCpfCliente(clienteAtualizado.getCpf(), id));
        clienteAtual.setNascimento(clienteAtualizado.getNascimento());
        clienteAtual.setGenero(clienteAtualizado.getGenero());

        if (clienteAtualizado.getSenha() != null) {
            throw new IllegalArgumentException(
                    "Utilize a opção específica de alteração de senha."
            );
        }

        Cliente atualizado = clienteRepository.save(clienteAtual);

        StringBuilder detalhes = new StringBuilder();
        boolean houveAlteracao = false;

        if (!nomeAntigo.equals(atualizado.getNome())) {
            detalhes.append("Nome: ").append(nomeAntigo).append(" → ").append(atualizado.getNome()).append("; ");
            houveAlteracao = true;
        }
        if (!emailAntigo.equals(atualizado.getEmail())) {
            detalhes.append("Email: ").append(emailAntigo).append(" → ").append(atualizado.getEmail()).append("; ");
            houveAlteracao = true;
        }
        if (telefoneAntigo != null && !telefoneAntigo.equals(atualizado.getTelefone())) {
            detalhes.append("Telefone: ").append(telefoneAntigo).append(" → ").append(atualizado.getTelefone()).append("; ");
            houveAlteracao = true;
        }
        if (cpfAntigo != null && !cpfAntigo.equals(atualizado.getCpf())) {
            detalhes.append("CPF: ").append(cpfAntigo).append(" → ").append(atualizado.getCpf()).append("; ");
            houveAlteracao = true;
        }

        if (houveAlteracao) {
            Log log = new Log(id, atualizado.getNome(), "edicao_dados",
                "Dados pessoais alterados: " + detalhes.toString(), "info");
            logService.salvarLog(log);
        }

        return atualizado;
    }

    public void deletarCliente(Long id) {
        Optional<Cliente> clienteOpt = clienteRepository.findById(id);
        if (clienteOpt.isPresent()) {
            Cliente cliente = clienteOpt.get();

            cliente.getEnderecos().clear();
            cliente.getCartoes().clear();

            clienteRepository.delete(cliente);
        }
    }

    public List<ClienteRankingDTO> obterRankingClientes() {
        return clienteRepository.buscarRankingClientes();
    }
}
