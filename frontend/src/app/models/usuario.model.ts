export interface User {
  googleVinculado?: boolean;
  possuiSenha?: boolean;
  id: number;
  nome: string;
  email: string;
  perfil: string;
  token?: string;
}

export interface LoginResponse {
  token: string;
  user: User;
  expiresIn: number;
}

export interface GoogleNonceResponse {
  nonce: string;
}

export interface GoogleLoginResponse extends LoginResponse {
  status: 'AUTENTICADO' | 'CADASTRADO' | 'VINCULADO';
  message: string;
}

export interface GoogleAuthError {
  status:
    | 'VINCULACAO_NECESSARIA'
    | 'SENHA_INVALIDA'
    | 'CONTA_INATIVA'
    | 'CONFLITO_VINCULACAO'
    | 'CONFLITO_CADASTRO'
    | 'CREDENCIAL_INVALIDA'
    | 'LIMITE_EXCEDIDO'
    | 'ERRO_INTERNO';
  message: string;
  retryAfter?: number;
}
