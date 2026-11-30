import {
  Component,
  OnInit,
  OnDestroy,
  ChangeDetectorRef
} from '@angular/core';

import { CommonModule, Location } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { MessageService } from 'primeng/api';

import { AuthService } from '../../services/auth';

import {
  CampoSenhaComponent,
  GrupoCampoComponent
} from '../../components/shared/forms';

import { BotaoComponent } from '../../components/shared/buttons/botao/botao';

type EstadoPagina =
  | 'validando'
  | 'formulario'
  | 'invalido'
  | 'erro'
  | 'sucesso';

@Component({
  selector: 'app-redefinir-senha',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    CampoSenhaComponent,
    GrupoCampoComponent,
    BotaoComponent
  ],
  templateUrl: './redefinir-senha.html',
  styleUrls: ['./redefinir-senha.css']
})
export class RedefinirSenhaComponent implements OnInit, OnDestroy {

  private token = '';
  private destruido = false;

  estado: EstadoPagina = 'validando';
  senha = '';
  confirmacaoSenha = '';
  processando = false;
  mensagemErro = '';

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private location: Location,
    private authService: AuthService,
    private messageService: MessageService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    const fragmento = this.route.snapshot.fragment || '';

    this.token = new URLSearchParams(fragmento).get('token') || '';

    this.location.replaceState('/redefinir-senha');

    void this.validarToken();
  }

  ngOnDestroy(): void {
    this.destruido = true;
    this.token = '';
    this.senha = '';
    this.confirmacaoSenha = '';
  }

  get requisitos() {
    return [
      {
        texto: 'Pelo menos 8 caracteres',
        valido: this.senha.length >= 8
      },
      {
        texto: 'Uma letra maiúscula',
        valido: /[A-Z]/.test(this.senha)
      },
      {
        texto: 'Uma letra minúscula',
        valido: /[a-z]/.test(this.senha)
      },
      {
        texto: 'Um número',
        valido: /[0-9]/.test(this.senha)
      },
      {
        texto: 'Um caractere especial',
        valido: /[^A-Za-z0-9\s]/.test(this.senha)
      }
    ];
  }

  get tamanhoValido(): boolean {
    return new TextEncoder().encode(this.senha).length <= 72;
  }

  get senhasIguais(): boolean {
    return this.senha.length > 0 &&
      this.senha === this.confirmacaoSenha;
  }

  get formularioValido(): boolean {
    return this.requisitos.every(item => item.valido) &&
      this.tamanhoValido &&
      this.senhasIguais;
  }

  async validarToken(): Promise<void> {
    if (!/^[A-Za-z0-9_-]{43}$/.test(this.token)) {
      this.estado = 'invalido';
      return;
    }

    this.estado = 'validando';
    this.mensagemErro = '';

    try {
      const resposta = await firstValueFrom(
        this.authService.validarTokenRecuperacao(this.token)
      );

      if (this.destruido) {
        return;
      }

      this.estado = resposta.valido
        ? 'formulario'
        : 'invalido';

    } catch (error: any) {
      if (this.destruido) {
        return;
      }

      if (error.status === 400 || error.status === 404) {
        this.estado = 'invalido';
      } else {
        this.estado = 'erro';

        this.mensagemErro = error.status === 429
          ? 'Muitas tentativas. Aguarde alguns instantes.'
          : 'Não foi possível validar o link. Tente novamente.';
      }

    } finally {
      if (!this.destruido) {
        this.cdr.detectChanges();
      }
    }
  }

  async salvarSenha(): Promise<void> {
    if (
      !this.formularioValido ||
      this.processando ||
      this.estado !== 'formulario'
    ) {
      return;
    }

    this.processando = true;
    this.mensagemErro = '';

    try {
      await firstValueFrom(
        this.authService.redefinirSenha(
          this.token,
          this.senha,
          this.confirmacaoSenha
        )
      );

      this.token = '';
      this.senha = '';
      this.confirmacaoSenha = '';

      this.authService.logout();

      if (this.destruido) {
        return;
      }

      this.estado = 'sucesso';

      this.messageService.add({
        severity: 'success',
        summary: 'Senha definida',
        detail: 'Sua senha foi definida com sucesso.',
        life: 2000
      });

    } catch (error: any) {
      if (this.destruido) {
        return;
      }

      if (error.status === 429) {
        this.mensagemErro =
          'Muitas tentativas. Aguarde alguns instantes.';
      } else if (error.status === 400) {
        this.mensagemErro =
          error.error?.message ||
          'Não foi possível definir a senha.';

        try {
          const resposta = await firstValueFrom(
            this.authService.validarTokenRecuperacao(this.token)
          );

          if (!resposta.valido) {
            this.estado = 'invalido';
          }
        } catch (validacao: any) {
          if (validacao.status === 400) {
            this.estado = 'invalido';
          }
        }
      } else {
        this.mensagemErro =
          'Não foi possível definir a senha. Tente novamente.';
      }

      this.messageService.add({
        severity: 'error',
        summary: 'Não foi possível continuar',
        detail: this.mensagemErro,
        life: 2000
      });

    } finally {
      this.processando = false;

      if (!this.destruido) {
        this.cdr.detectChanges();
      }
    }
  }

  abrirLogin(): void {
    window.dispatchEvent(new Event('livraria-abrir-login'));
  }

  voltar(): void {
    if (this.processando) {
      return;
    }

    void this.router.navigate(['/principal']);
  }
}