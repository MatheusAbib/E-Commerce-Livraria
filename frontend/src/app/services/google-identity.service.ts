import { Injectable, NgZone, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuthService } from './auth';

interface GoogleCredentialResponse {
  credential: string;
  select_by?: string;
}

interface GoogleIdentityConfiguration {
  client_id: string;
  callback: (response: GoogleCredentialResponse) => void;
  nonce: string;
  auto_select: boolean;
  cancel_on_tap_outside: boolean;
  ux_mode: 'popup';
}

interface GoogleButtonConfiguration {
  type: 'standard';
  theme: 'outline';
  size: 'large';
  text: 'signin_with' | 'signup_with' | 'continue_with';
  shape: 'rectangular';
  logo_alignment: 'left';
  width: number;
  locale: string;
}

interface GoogleIdentityApi {
  initialize(configuration: GoogleIdentityConfiguration): void;
  renderButton(
    element: HTMLElement,
    configuration: GoogleButtonConfiguration
  ): void;
  cancel(): void;
  disableAutoSelect(): void;
}

interface GoogleWindow extends Window {
  google?: {
    accounts: {
      id: GoogleIdentityApi;
    };
  };
}

export type GoogleButtonMode =
  | 'signin_with'
  | 'signup_with'
  | 'continue_with';

@Injectable({
  providedIn: 'root'
})
export class GoogleIdentityService {
  private readonly authService = inject(AuthService);
  private readonly ngZone = inject(NgZone);

  private readonly scriptId = 'google-identity-services';
  private readonly scriptUrl = 'https://accounts.google.com/gsi/client';

  private carregamento: Promise<GoogleIdentityApi> | null = null;
  private geracao = 0;

  private obterApi(): GoogleIdentityApi | undefined {
    return (window as GoogleWindow).google?.accounts?.id;
  }

  carregarBiblioteca(): Promise<GoogleIdentityApi> {
    const api = this.obterApi();

    if (api) {
      return Promise.resolve(api);
    }

    if (this.carregamento) {
      return this.carregamento;
    }

    this.carregamento = new Promise<GoogleIdentityApi>(
      (resolve, reject) => {
        const scriptExistente = document.getElementById(
          this.scriptId
        ) as HTMLScriptElement | null;

        const script = scriptExistente ??
          document.createElement('script');

        let timeout: ReturnType<typeof setTimeout>;

        const limparEventos = (): void => {
          clearTimeout(timeout);
          script.removeEventListener('load', carregar);
          script.removeEventListener('error', falhar);
        };

        const falhar = (): void => {
          limparEventos();
          script.remove();

          reject(
            new Error(
              'Não foi possível carregar a autenticação Google.'
            )
          );
        };

        const carregar = (): void => {
          const googleApi = this.obterApi();

          if (!googleApi) {
            falhar();
            return;
          }

          limparEventos();
          resolve(googleApi);
        };

        script.addEventListener('load', carregar);
        script.addEventListener('error', falhar);

        timeout = setTimeout(falhar, 15000);

        if (!scriptExistente) {
          script.id = this.scriptId;
          script.src = this.scriptUrl;
          script.async = true;
          script.defer = true;

          document.head.appendChild(script);
        }

        if (this.obterApi()) {
          carregar();
        }
      }
    ).catch(error => {
      this.carregamento = null;
      throw error;
    });

    return this.carregamento;
  }

  async renderizarBotao(
    elemento: HTMLElement,
    modo: GoogleButtonMode,
    receberCredencial: (credential: string) => void
  ): Promise<void> {
    const geracaoAtual = ++this.geracao;

    const [api, resposta] = await Promise.all([
      this.carregarBiblioteca(),
      firstValueFrom(this.authService.gerarNonceGoogle())
    ]);

    if (
      geracaoAtual !== this.geracao ||
      !elemento.isConnected
    ) {
      return;
    }

    if (!/^[A-Za-z0-9_-]{43}$/.test(resposta.nonce)) {
      throw new Error(
        'Não foi possível iniciar uma autenticação segura.'
      );
    }

    if (!environment.googleClientId) {
      throw new Error(
        'A autenticação Google não está configurada.'
      );
    }

    let credencialRecebida = false;

    api.initialize({
      client_id: environment.googleClientId,
      nonce: resposta.nonce,
      auto_select: false,
      cancel_on_tap_outside: true,
      ux_mode: 'popup',
      callback: response => {
        if (
          geracaoAtual !== this.geracao ||
          credencialRecebida ||
          !elemento.isConnected ||
          !response?.credential
        ) {
          return;
        }

        credencialRecebida = true;

        this.ngZone.run(() => {
          receberCredencial(response.credential);
        });
      }
    });

    elemento.replaceChildren();

    const largura = Math.min(
      400,
      Math.floor(elemento.getBoundingClientRect().width)
    );

    if (largura < 120) {
      throw new Error(
        'Não foi possível renderizar o botão Google.'
      );
    }

    api.renderButton(elemento, {
      type: 'standard',
      theme: 'outline',
      size: 'large',
      text: modo,
      shape: 'rectangular',
      logo_alignment: 'left',
      width: largura,
      locale: 'pt-BR'
    });
  }

  cancelar(): void {
    this.geracao++;
    this.obterApi()?.cancel();
  }

  desabilitarSelecaoAutomatica(): void {
    this.obterApi()?.disableAutoSelect();
  }
}