import { RecuperacaoSenhaComponent } from '../../shared/modals/recuperacao-senha/recuperacao-senha';
import { obterIdentidadeGoogle } from '../../../services/google-credential';
import { VinculacaoGoogleComponent } from '../../shared/modals/vinculacao-google/vinculacao-google';
import { NotificacaoComponent } from '../../../components/shared/feedback';
import { CampoSenhaComponent } from '../../shared/forms';
import { CampoDirective, GrupoCampoComponent } from '../../shared/forms';
import { ModalBaseComponent, ModalCabecalhoComponent, ModalCorpoComponent, ModalRodapeComponent } from '../../shared/modals';
import { Component, EventEmitter, Input, Output, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ToastModule } from 'primeng/toast';
import { MessageService } from 'primeng/api';
import { AppComponent } from '../../../app';
import { AuthService } from '../../../services/auth';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { BotaoGoogleComponent } from '../../shared/buttons/botao-google/botao-google';
import { BotaoComponent } from '../../shared/buttons/botao/botao';

@Component({
  selector: 'app-login-modal',
  standalone: true,
  imports: [
    NotificacaoComponent,
    CampoSenhaComponent,
    CampoDirective,
    GrupoCampoComponent,
    CommonModule,
    FormsModule,
    ToastModule,
    BotaoComponent,
    BotaoGoogleComponent,
    VinculacaoGoogleComponent,
    RecuperacaoSenhaComponent,
    ModalBaseComponent,
    ModalCabecalhoComponent,
    ModalCorpoComponent,
    ModalRodapeComponent
  ],
  providers: [MessageService],
  templateUrl: './login-modal.html',
  styleUrls: ['./login-modal.css']
})
export class LoginModalComponent implements OnInit {
  @Input() visible: boolean = false;
  @Output() visibleChange = new EventEmitter<boolean>();
  @Output() loginSuccess = new EventEmitter<any>();
  @Output() cadastroClick = new EventEmitter<void>();

  email: string = '';
  senha: string = '';
  lembrarMe: boolean = false;
  loading: boolean = false;
  loadingGoogle = false;
  vinculacaoNecessaria = false;
  recuperacaoSenhaVisivel = false;
  private identidadeGoogleVinculacao: string | null = null;
  dadosCarregados: boolean = false;

  private readonly REMEMBER_KEY = 'login_remember';

  constructor(
    private messageService: MessageService,
    private appComponent: AppComponent,
    private authService: AuthService,
    private router: Router
  ) {}

  abrirRecuperacaoSenha(): void {
    if (this.loading || this.loadingGoogle) {
      return;
    }

    this.senha = '';
    this.recuperacaoSenhaVisivel = true;
  }

  fecharRecuperacaoSenha(): void {
    this.recuperacaoSenhaVisivel = false;
  }

  ngOnInit(): void {
    this.carregarDadosLembrar();
  }

  carregarDadosLembrar(): void {
    this.senha = '';

    const dados = localStorage.getItem(this.REMEMBER_KEY);

    if (!dados) {
      this.lembrarMe = false;
      return;
    }

    try {
      const parsed = JSON.parse(dados);

      if (
        typeof parsed.email !== 'string' ||
        !parsed.email.trim()
      ) {
        localStorage.removeItem(this.REMEMBER_KEY);
        this.lembrarMe = false;
        return;
      }

      this.email = parsed.email.trim();
      this.lembrarMe = true;
      this.dadosCarregados = true;

      localStorage.setItem(
        this.REMEMBER_KEY,
        JSON.stringify({
          email: this.email
        })
      );
    } catch {
      localStorage.removeItem(this.REMEMBER_KEY);
      this.lembrarMe = false;
      this.dadosCarregados = false;
    }
  }

  salvarDadosLembrar(): void {
    if (this.lembrarMe && this.email.trim()) {
      localStorage.setItem(
        this.REMEMBER_KEY,
        JSON.stringify({
          email: this.email.trim()
        })
      );
    } else {
      localStorage.removeItem(this.REMEMBER_KEY);
    }
  }

  formValido(): boolean {
    return this.email.trim() !== '' && this.senha.trim() !== '';
  }

  fechar(): void {
    if (this.loadingGoogle) return;

    this.vinculacaoNecessaria = false;
    this.identidadeGoogleVinculacao = null;
    this.visible = false;
    this.visibleChange.emit(false);

    this.senha = '';

    if (!this.lembrarMe) {
      this.email = '';
      this.senha = '';
      this.dadosCarregados = false;
      localStorage.removeItem(this.REMEMBER_KEY);
    }

    this.loading = false;
  }

  async fazerLogin(): Promise<void> {
    if (this.loading || this.loadingGoogle) return;
    if (!this.email || !this.senha) {
      this.messageService.add({
        severity: 'error',
        summary: 'Erro',
        detail: 'Preencha todos os campos'
      });
      return;
    }

    this.loading = true;

    try {
      const response = await this.authService.login(this.email, this.senha).toPromise();

      if (response) {
        const user = response.user;

        this.salvarDadosLembrar();

        this.messageService.add({
          severity: 'success',
          summary: 'Sucesso',
          detail: 'Bem-vindo, ' + user.nome + '!'
        });

        this.appComponent.loading = true;
        this.loginSuccess.emit(user);
        this.fechar();

        setTimeout(() => {
          this.appComponent.loading = false;

          if (user.perfil === 'ADMIN') {
            this.router.navigate(['/admin/dashboard']);
          } else {
            this.router.navigate(['/principal']);
          }
        }, 1000);
      }
    } catch (error: any) {
      this.loading = false;

      let errorMsg = 'Email ou senha inválidos';

      if (error.error?.message) {
        errorMsg = error.error.message;
      } else if (error.message) {
        errorMsg = error.message;
      }

      this.messageService.add({
        severity: 'error',
        summary: 'Erro',
        detail: errorMsg
      });
    }
  }

  async fazerLoginGoogle(credential: string, senhaVinculacao?: string): Promise<void> {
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

      const user = response.user;

      this.messageService.add({
        severity: 'success',
        summary: response.status === 'CADASTRADO'
          ? 'Conta criada'
          : 'Sucesso',
        detail: response.status === 'CADASTRADO'
          ? 'Sua conta foi criada e você já está conectado.'
          : 'Bem-vindo, ' + user.nome + '!',
        life: 2000
      });

      this.loadingGoogle = false;
      this.senha = '';

      this.appComponent.loading = true;
      this.loginSuccess.emit(user);
      this.fechar();

      setTimeout(() => {
        this.appComponent.loading = false;

        if (user.perfil === 'ADMIN') {
          this.router.navigate(['/admin/dashboard']);
        } else {
          this.router.navigate(['/principal']);
        }
      }, 1000);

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
          'Não foi possível entrar com o Google.',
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

  abrirCadastro(): void {
    if (this.loading || this.loadingGoogle) return;
    this.fechar();
    this.cadastroClick.emit();
  }
}
