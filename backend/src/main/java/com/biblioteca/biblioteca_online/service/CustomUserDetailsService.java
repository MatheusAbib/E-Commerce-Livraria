package com.biblioteca.biblioteca_online.service;

import com.biblioteca.biblioteca_online.model.Cliente;
import com.biblioteca.biblioteca_online.repository.ClienteRepository;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.UUID;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final ClienteRepository clienteRepository;

    private final String senhaIndisponivel =
            new BCryptPasswordEncoder().encode(
                    UUID.randomUUID().toString()
            );

    public CustomUserDetailsService(
            ClienteRepository clienteRepository) {

        this.clienteRepository = clienteRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email)
            throws UsernameNotFoundException {

        Cliente cliente = clienteRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() ->
                        new UsernameNotFoundException(
                                "Usuário não encontrado."
                        )
                );

        return criarUserDetails(cliente);
    }

    public UserDetails loadUserById(Long clienteId)
            throws UsernameNotFoundException {

        Cliente cliente = clienteRepository
                .findById(clienteId)
                .orElseThrow(() ->
                        new UsernameNotFoundException(
                                "Usuário não encontrado."
                        )
                );

        return criarUserDetails(cliente);
    }

    public UserDetails loadUserById(
            Long clienteId,
            long versaoAutenticacao)
            throws UsernameNotFoundException {

        Cliente cliente = clienteRepository
                .findById(clienteId)
                .orElseThrow(() ->
                        new UsernameNotFoundException(
                                "Usuário não encontrado."
                        )
                );

        if (cliente.getVersaoAutenticacao()
                != versaoAutenticacao) {

            throw new UsernameNotFoundException(
                    "Sessão de autenticação revogada."
            );
        }

        return criarUserDetails(cliente);
    }

    private UserDetails criarUserDetails(Cliente cliente) {

        if (cliente.getEmail() == null ||
                cliente.getEmail().isBlank()) {

            throw new UsernameNotFoundException(
                    "Usuário sem e-mail válido."
            );
        }

        String senha = cliente.getSenha();

        if (senha == null || senha.isBlank()) {
            senha = senhaIndisponivel;
        }

        String perfil = cliente.getPerfil() != null
                ? cliente.getPerfil()
                : "CLIENTE";

        SimpleGrantedAuthority authority =
                new SimpleGrantedAuthority("ROLE_" + perfil);

        return new User(
                cliente.getEmail(),
                senha,
                cliente.isAtivo(),
                true,
                true,
                true,
                Collections.singletonList(authority)
        );
    }
}