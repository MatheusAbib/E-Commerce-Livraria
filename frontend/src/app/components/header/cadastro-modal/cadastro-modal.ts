import { obterIdentidadeGoogle } from '../../../services/google-credential';
import { VinculacaoGoogleComponent } from '../../shared/modals/vinculacao-google/vinculacao-google';
import { inject } from '@angular/core';
import { ClienteService } from '../../../services/cliente.service';
import { NotificacaoComponent } from '../../../components/shared/feedback';
import { CampoSenhaComponent, ForcaSenhaComponent, MensagemValidacaoComponent } from '../../shared/forms';
import { CampoDirective, GrupoCampoComponent } from '../../shared/forms';
import { ModalBaseComponent, ModalCabecalhoComponent, ModalCorpoComponent, ModalRodapeComponent } from '../../shared/modals';
import { Component, EventEmitter, Input, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { BotaoComponent } from '../../shared/buttons/botao/botao';
import { ToastModule } from 'primeng/toast';
import { MessageService } from 'primeng/api';
import { AuthService } from '../../../services/auth';

import { firstValueFrom } from 'rxjs';
import { Router } from '@angular/router';
import { BotaoGoogleComponent } from '../../shared/buttons/botao-google/botao-google';

@Component({
  selector: 'app-cadastro-modal',
  standalone: true,
  imports: [
    NotificacaoComponent,
    CampoSenhaComponent,
    ForcaSenhaComponent,
    MensagemValidacaoComponent,
    CampoDirective,
    GrupoCampoComponent,
    CommonModule,
    FormsModule,
    BotaoComponent,
    BotaoGoogleComponent,
    VinculacaoGoogleComponent,
    ToastModule,
    ModalBaseComponent,
    ModalCabecalhoComponent,
    ModalCorpoComponent,
    ModalRodapeComponent
  ],
  providers: [MessageService],
  templateUrl: './cadastro-modal.html',
  styleUrls: ['./cadastro-modal.css']
})
export class CadastroModalComponent {
  private readonly clienteService = inject(ClienteService);
  private readonly router = inject(Router);

  @Input() visible: boolean = false;
  @Output() visibleChange = new EventEmitter<boolean>();
  @Output() loginClick = new EventEmitter<void>();

  nome: string = '';
  email: string = '';
  senha: string = '';
  confirmarSenha: string = '';
  loading: boolean = false;
  loadingGoogle = false;
  vinculacaoNecessaria = false;
  private identidadeGoogleVinculacao: string | null = null;
  emailTocado: boolean = false;

  constructor(
    private messageService: MessageService,
    private authService: AuthService
  ) {}

  verificarEmail(): void {
    this.emailTocado = true;
  }

  fechar(): void {
    if (this.loading || this.loadingGoogle) return;

    this.vinculacaoNecessaria = false;
    this.identidadeGoogleVinculacao = null;

    this.visible = false;
    this.visibleChange.emit(false);
    this.nome = '';
    this.email = '';
    this.senha = '';
    this.confirmarSenha = '';
    this.emailTocado = false;
  }

  validarEmail(email: string): boolean {
    return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim());
  }

  get temMaiuscula(): boolean {
    return /[A-Z]/.test(this.senha);
  }

  get temMinuscula(): boolean {
    return /[a-z]/.test(this.senha);
  }

  get temNumero(): boolean {
    return /[0-9]/.test(this.senha);
  }

  get temEspecial(): boolean {
    return /[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?]/.test(this.senha);
  }

  get nivelSenha(): number {
    return [
      this.senha.length >= 8,
      this.temMaiuscula,
      this.temMinuscula,
      this.temNumero,
      this.temEspecial
    ].filter(Boolean).length;
  }

  get requisitosSenha(): { rotulo: string; atendido: boolean }[] {
    return [
      { rotulo: 'Mínimo de 8 caracteres', atendido: this.senha.length >= 8 },
      { rotulo: '1 letra maiúscula', atendido: this.temMaiuscula },
      { rotulo: '1 letra minúscula', atendido: this.temMinuscula },
      { rotulo: '1 número', atendido: this.temNumero },
      { rotulo: '1 caractere especial', atendido: this.temEspecial },
      { rotulo: 'As senhas coincidem', atendido: this.senha.length > 0 && this.senha === this.confirmarSenha }
    ];
  }

  senhaValida(): boolean {
    return this.senha.length >= 8 &&
      this.temMaiuscula &&
      this.temMinuscula &&
      this.temNumero &&
      this.temEspecial;
  }

  formValido(): boolean {
    return this.nome.trim() !== '' &&
      this.validarEmail(this.email) &&
      this.senhaValida() &&
      this.confirmarSenha !== '' &&
      this.senha === this.confirmarSenha;
  }

  async fazerCadastro(): Promise<void> {
    if (this.loading || this.loadingGoogle) return;
    if (!this.nome.trim() || !this.email.trim() || !this.senha || !this.confirmarSenha) {
      this.messageService.add({
        severity: 'error',
        summary: 'Erro',
        detail: 'Preencha todos os campos obrigatórios'
      });
      return;
    }

    if (this.senha !== this.confirmarSenha) {
      this.messageService.add({
        severity: 'error',
        summary: 'Erro',
        detail: 'As senhas não conferem'
      });
      return;
    }

    if (!this.senhaValida()) {
      this.messageService.add({
        severity: 'error',
        summary: 'Erro',
        detail: 'A senha não atende aos requisitos mínimos de segurança'
      });
      return;
    }

    if (!this.validarEmail(this.email)) {
      this.messageService.add({
        severity: 'warn',
        summary: 'E-mail inválido',
        detail: 'Informe um endereço de e-mail válido.'
      });
      return;
    }

    this.loading = true;

    try {
      const response = await this.clienteService.cadastrar({
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          nome: this.nome,
          email: this.email,
          senha: this.senha,
          ativo: true
        })
      });

      if (response.ok) {
        try {
          await firstValueFrom(
            this.authService.login(this.email.trim(), this.senha)
          );

          this.authService.adicionarNotificacao(
            'Cadastro',
            'Conta criada com sucesso!',
            'success'
          );

          this.messageService.add({
            severity: 'success',
            summary: 'Bem-vindo!',
            detail: 'Sua conta foi criada e você já está conectado.'
          });

          this.loading = false;
          this.fechar();
        } catch (error) {
          this.messageService.add({
            severity: 'warn',
            summary: 'Conta criada',
            detail: 'Cadastro realizado com sucesso. Faça login para continuar.'
          });

          this.loading = false;
          this.fechar();
          this.loginClick.emit();
        }
      } else {
        let errorMsg = 'Erro ao cadastrar';

        try {
          const error = await response.json();

          if (error.message) {
            errorMsg = error.message;
          } else if (typeof error === 'string') {
            errorMsg = error;
          }
        } catch (e) {
          errorMsg = 'Erro ao processar a resposta do servidor';
        }

        if (errorMsg.toLowerCase().includes('email') || errorMsg.toLowerCase().includes('e-mail')) {
          this.messageService.add({
            severity: 'error',
            summary: 'E-mail já cadastrado',
            detail: 'Este e-mail já está sendo usado por outra conta. Tente fazer login ou use outro e-mail.'
          });
        } else if (errorMsg.toLowerCase().includes('cpf')) {
          this.messageService.add({
            severity: 'error',
            summary: 'CPF já cadastrado',
            detail: 'Este CPF já está cadastrado em outra conta. Verifique os dados e tente novamente.'
          });
        } else {
          this.messageService.add({
            severity: 'error',
            summary: 'Erro',
            detail: errorMsg
          });
        }

        this.loading = false;
      }
    } catch (error) {
      this.messageService.add({
        severity: 'error',
        summary: 'Erro',
        detail: 'Erro ao conectar ao servidor'
      });
      this.loading = false;
    }
  }

  async fazerCadastroGoogle(credential: string, senhaVinculacao?: string): Promise<void> {
    if (this.loading || this.loadingGoogle || !this.visible) {
      return;
    }

    const identidadeGoogle = obterIdentidadeGoogle(credential);

    if (
      !identidadeGoogle ||
      (
        this.vinculacaoNecessaria &&
        (
          !this.identidadeGoogleVinculacao ||
          identidadeGoogle !== this.identidadeGoogleVinculacao ||
          !senhaVinculacao
        )
      )
    ) {
      this.loadingGoogle = true;

      this.messageService.add({
        severity: 'warn',
        summary: 'Conta Google diferente',
        detail: 'Selecione a mesma conta Google utilizada inicialmente.',
        life: 2000
      });

      setTimeout(() => {
        this.loadingGoogle = false;
      }, 150);

      return;
    }

    this.loadingGoogle = true;

    try {
      const response = await firstValueFrom(
        this.authService.loginGoogle(credential, senhaVinculacao)
      );

      const novaConta = response.status === 'CADASTRADO';

      if (novaConta) {
        this.authService.adicionarNotificacao(
          'Cadastro',
          'Conta criada com sucesso!',
          'success'
        );
      }

      this.messageService.add({
        severity: 'success',
        summary: novaConta ? 'Conta criada' : 'Bem-vindo!',
        detail: novaConta
          ? 'Sua conta foi criada e você já está conectado.'
          : 'Você entrou com sua conta Google.',
        life: 2000
      });

      this.loadingGoogle = false;
      this.fechar();

      if (response.user.perfil === 'ADMIN') {
        await this.router.navigate(['/admin/dashboard']);
      } else {
        await this.router.navigate(['/principal']);
      }

    } catch (error: any) {
      const status = error.error?.status;

      if (status === 'VINCULACAO_NECESSARIA' || status === 'SENHA_INVALIDA') {
        this.vinculacaoNecessaria = true;
        this.identidadeGoogleVinculacao = identidadeGoogle;

        this.messageService.add({
          severity: status === 'SENHA_INVALIDA' ? 'error' : 'info',
          summary: status === 'SENHA_INVALIDA' ? 'Senha incorreta' : 'Conta existente',
          detail: status === 'SENHA_INVALIDA' ? 'Confira sua senha e tente novamente.' : 'Já existe uma conta com este e-mail.',
          life: 2000
        });

        return;
      }

      this.messageService.add({
        severity: status === 'LIMITE_EXCEDIDO'
          ? 'warn'
          : 'error',
        summary: 'Autenticação Google',
        detail: error.error?.message ||
          'Não foi possível autenticar com o Google.',
        life: 2000
      });

    } finally {
      this.loadingGoogle = false;
    }
  }

  cancelarVinculacao(): void {
    if (this.loadingGoogle) return;

    this.vinculacaoNecessaria = false;
    this.identidadeGoogleVinculacao = null;
  }

  tratarErroGoogle(mensagem: string): void {
    this.messageService.add({
      severity: 'warn',
      summary: 'Autenticação Google',
      detail: mensagem,
      life: 2000
    });
  }

  abrirLogin(): void {
    if (this.loading || this.loadingGoogle) return;
    this.fechar();
    this.loginClick.emit();
  }
}
