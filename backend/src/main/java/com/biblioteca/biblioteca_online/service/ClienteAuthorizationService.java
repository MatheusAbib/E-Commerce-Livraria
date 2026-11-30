package com.biblioteca.biblioteca_online.service;

import com.biblioteca.biblioteca_online.repository.ClienteRepository;

import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.stereotype.Service;

@Service("clienteAuthorization")
public class ClienteAuthorizationService {

    private final ClienteRepository clienteRepository;

    public ClienteAuthorizationService(
            ClienteRepository clienteRepository) {
        this.clienteRepository = clienteRepository;
    }

    public boolean proprioCliente(
            Long id,
            Authentication authentication) {

        if (id == null ||
                authentication == null ||
                !authentication.isAuthenticated() ||
                authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }

        return clienteRepository
                .findByEmailIgnoreCase(authentication.getName())
                .filter(cliente -> cliente.isAtivo())
                .map(cliente -> id.equals(cliente.getId()))
                .orElse(false);
    }

    public boolean proprioClienteOuAdmin(
            Long id,
            Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }

        boolean admin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        "ROLE_ADMIN".equals(authority.getAuthority()) ||
                        "ADMIN".equals(authority.getAuthority())
                );

        return admin || proprioCliente(id, authentication);
    }
}