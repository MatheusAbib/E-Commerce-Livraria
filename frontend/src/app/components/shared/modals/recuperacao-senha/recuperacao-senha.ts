import {
  Component,
  Input,
  Output,
  EventEmitter,
  OnInit,
  ChangeDetectorRef
} from '@angular/core';

import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { MessageService } from 'primeng/api';

import { AuthService } from '../../../../services/auth';

import {
  ModalBaseComponent,
  ModalCabecalhoComponent,
  ModalCorpoComponent,
  ModalRodapeComponent
} from '../index';

import {
  CampoDirective,
  GrupoCampoComponent
} from '../../forms';

import { BotaoComponent } from '../../buttons/botao/botao';

@Component({
  selector: 'app-recuperacao-senha',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    ModalBaseComponent,
    ModalCabecalhoComponent,
    ModalCorpoComponent,
    ModalRodapeComponent,
    CampoDirective,
    GrupoCampoComponent,
    BotaoComponent
  ],
  templateUrl: './recuperacao-senha.html',
  styleUrls: ['./recuperacao-senha.css']
})
export class RecuperacaoSenhaComponent implements OnInit {

  @Input() emailInicial = '';
  @Input() modo: 'recuperar' | 'criar' = 'recuperar';

  @Output() cancelar = new EventEmitter<void>();

  email = '';
  processando = false;
  enviado = false;
  emailTocado = false;
  mensagemErro = '';

  constructor(
    private authService: AuthService,
    private messageService: MessageService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.email = this.emailInicial;
  }

  get criandoSenha(): boolean {
    return this.modo === 'criar';
  }

  get emailValido(): boolean {
    const email = this.email.trim();

    return email.length <= 255 &&
      /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
  }

  get titulo(): string {
    if (this.enviado) {
      return 'Solicitação realizada';
    }

    return this.criandoSenha
      ? 'Criar senha'
      : 'Recuperar senha';
  }

  get subtitulo(): string {
    if (this.enviado) {
      return 'Verifique sua caixa de entrada';
    }

    return this.criandoSenha
      ? 'Adicione uma senha à sua conta'
      : 'Recupere o acesso à sua conta';
  }

  async solicitar(): Promise<void> {
    this.emailTocado = true;

    if (!this.emailValido || this.processando || this.enviado) {
      return;
    }

    this.processando = true;
    this.mensagemErro = '';

    try {
      await firstValueFrom(
        this.authService.solicitarRecuperacaoSenha(
          this.email.trim()
        )
      );

      this.enviado = true;

      this.messageService.add({
        severity: 'success',
        summary: 'Solicitação realizada',
        detail: 'Confira sua caixa de entrada.',
        life: 2000
      });

    } catch (error: any) {

      if (error.status === 429) {
        this.mensagemErro =
          'Muitas solicitações. Aguarde alguns minutos antes de tentar novamente.';
      } else if (error.status === 503) {
        this.mensagemErro =
          'O serviço está temporariamente indisponível. Tente novamente em instantes.';
      } else {
        this.mensagemErro =
          'Não foi possível realizar a solicitação. Tente novamente.';
      }

      this.messageService.add({
        severity: 'error',
        summary: 'Não foi possível continuar',
        detail: this.mensagemErro,
        life: 2000
      });

    } finally {
      this.processando = false;
      this.cdr.detectChanges();
    }
  }

  fechar(): void {
    if (this.processando) {
      return;
    }

    this.cancelar.emit();
  }
}