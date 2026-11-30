import { inject as injectHeader } from '@angular/core';
import { Router as HeaderRouter } from '@angular/router';
import { ChatApiService } from '../../services/chat-api.service';
import { ClienteService } from '../../services/cliente.service';
import { inject } from '@angular/core';
import { CupomService } from '../../services/cupom.service';
import { FavoritoService } from '../../services/favorito.service';
import { NotificacaoComponent } from '../../components/shared/feedback';
import {
  Component,
  OnInit,
  OnDestroy,
  ChangeDetectorRef,
  ViewChild,
  HostListener
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, Router } from '@angular/router';
import { AvatarModule } from 'primeng/avatar';
import { BotaoComponent } from '../shared/buttons/botao/botao';
import { BotaoIconeComponent } from '../shared/buttons/botao-icone/botao-icone';
import { ToastModule } from 'primeng/toast';
import { MenuModule } from 'primeng/menu';
import { MenuItem, MessageService } from 'primeng/api';
import { Subscription } from 'rxjs';
import { LoginModalComponent } from './login-modal/login-modal';
import { CadastroModalComponent } from './cadastro-modal/cadastro-modal';
import { PerfilModalComponent } from './perfil-modal/perfil-modal';
import { NotificacoesModalComponent } from './notificacoes-modal/notificacoes-modal';
import { LogoutModalComponent } from './logout-modal/logout-modal';
import { FavoritosModalComponent } from './favoritos-modal/favoritos-modal';
import { CupomModalComponent } from './cupom-modal/cupom-modal';
import { ChatModalComponent } from './chat-modal/chat-modal';
import { CarrinhoService } from '../../services/carrinho';
import { AuthService } from '../../services/auth';
import type { Notificacao } from '../../models/notificacao.model';
import { ChatService } from '../../services/chat.service';

import { AppComponent } from '../../app';
import { Menu } from 'primeng/menu';

@Component({
  selector: 'app-header',
  standalone: true,
  imports: [NotificacaoComponent, 
    CommonModule,
    RouterModule,
    AvatarModule,
    BotaoComponent,
    BotaoIconeComponent,
    ToastModule,
    MenuModule,
    FavoritosModalComponent,
    LoginModalComponent,
    CadastroModalComponent,
    PerfilModalComponent,
    NotificacoesModalComponent,
    LogoutModalComponent,
    CupomModalComponent,
    ChatModalComponent
  ],
  providers: [MessageService],
  templateUrl: './header.html',
  styleUrls: ['./header.css']
})
export class HeaderComponent implements OnInit, OnDestroy {

  @HostListener('window:livraria-abrir-login')
  abrirLoginRecuperacao(): void {
    this.displayCadastro = false;
    this.displayLogin = true;
  }
  private readonly headerRouter = injectHeader(HeaderRouter);

  headerPaginaInicial(): boolean {
    const rota = this.headerRouter.url.split(/[?#]/)[0];
    return rota === '/' || rota === '/principal';
  }

  private readonly chatApiService = inject(ChatApiService);

  private readonly clienteService = inject(ClienteService);

  private readonly cupomService = inject(CupomService);
  private readonly favoritoService = inject(FavoritoService);

  @ViewChild(FavoritosModalComponent)
  favoritosModal!: FavoritosModalComponent;

  @ViewChild(CupomModalComponent)
  cupomModal!: CupomModalComponent;

  @ViewChild('menuContaPopup')
  menuContaPopup!: Menu;

  isLoggedIn: boolean = false;
  usuario: any = null;
  carrinhoItens: number = 0;
  notificacoes: Notificacao[] = [];
  notificacoesNaoLidas: number = 0;
  favoritosCount: number = 0;

  displayLogin: boolean = false;
  displayCadastro: boolean = false;
  displayPerfil: boolean = false;
  displayNotificacoes: boolean = false;
  displayLogout: boolean = false;
  displayFavoritos: boolean = false;
  displayCupons: boolean = false;

  cuponsDisponiveisCount: number = 0;
  menuContaAberto: boolean = false;

  displayChatsModal: boolean = false;
  chatsTabAtivo: string = 'ativos';
  chatsAtivos: any[] = [];
  chatsEncerrados: any[] = [];
  loadingChats: boolean = false;
  totalChatsNaoLidas: number = 0;
  menuAberto: boolean = false;

  itensMenuConta: MenuItem[] = [
    {
      label: 'Meu perfil',
      icon: 'pi pi-user',
      command: () => this.abrirPerfil()
    },
    {
      separator: true
    },
    {
      label: 'Sair da conta',
      icon: 'pi pi-sign-out',
      command: () => this.abrirLogout()
    }
  ];

  menuContaItems: MenuItem[] = this.itensMenuConta;

  private ultimoStatusPorPedido: Map<number, boolean> = new Map();
  private ultimosChats: any[] = [];
  private subscriptions = new Subscription();
  private intervaloContadores: ReturnType<typeof setInterval> | null = null;
  private abrindoCarrinho = false;
  private usuarioNotificacoesId: number | null = null;

  constructor(
    private carrinhoService: CarrinhoService,
    private messageService: MessageService,
    private cdr: ChangeDetectorRef,
    private router: Router,
    private appComponent: AppComponent,
    private authService: AuthService,
    private chatService: ChatService
  ) {}

  ngOnInit(): void {
  this.subscriptions.add(
    this.carrinhoService.carrinhoItens$.subscribe(total => {
      this.carrinhoItens = total;
      this.cdr.detectChanges();
    })
  );

  this.subscriptions.add(
    this.carrinhoService.expiracao$.subscribe(() => {
      if (!this.authService.isAuthenticated()) return;

      this.messageService.add({
        severity: 'warn',
        summary: 'Reserva expirada',
        detail: 'O prazo da reserva terminou. Os livros foram liberados para outros clientes.',
        life: 2000
      });
      this.cdr.markForCheck();
    })
  );

  this.subscriptions.add(
    this.authService.favoritosCount$.subscribe(count => {
      this.favoritosCount = count;
      this.cdr.detectChanges();
    })
  );

  this.subscriptions.add(
    this.authService.cuponsCount$.subscribe(count => {
      this.cuponsDisponiveisCount = count;
      this.cdr.detectChanges();
    })
  );

  this.subscriptions.add(
    this.authService.usuario$.subscribe(usuario => {
      if (!usuario) {
        this.pendenciasPerfil = [];
        this.cdr.detectChanges();
        return;
      }

      if (this.usuario && usuario.id === this.usuario.id) {
        this.usuario.nome = usuario.nome;
      }

      if (
        Array.isArray(usuario.enderecos) &&
        Array.isArray(usuario.cartoes)
      ) {
        this.pendenciasPerfil =
          this.authService.obterPendenciasPerfil(usuario);
      } else {
        void this.atualizarPendenciasPerfil();
      }

      this.cdr.detectChanges();
    })
  );

  this.subscriptions.add(
    this.authService.notificacoes$.subscribe(notificacoes => {
      if (this.isLoggedIn && this.usuario) {
        this.notificacoes = notificacoes;
        this.notificacoesNaoLidas = notificacoes.filter(
          notificacao => !notificacao.lida
        ).length;
      } else {
        this.notificacoes = [];
        this.notificacoesNaoLidas = 0;
      }

      this.cdr.detectChanges();
    })
  );

  this.subscriptions.add(
    this.authService.loginStatus$.subscribe(logado => {
      if (!logado) {
        this.isLoggedIn = false;
        this.carrinhoItens = 0;
        this.usuario = null;
        this.usuarioNotificacoesId = null;
        this.notificacoes = [];
        this.notificacoesNaoLidas = 0;
        this.pendenciasPerfil = [];
        this.ultimoStatusPorPedido.clear();
        this.ultimosChats = [];
        this.totalChatsNaoLidas = 0;
        this.cdr.detectChanges();
        return;
      }

      const usuario = this.authService.getUser();

      if (!usuario) {
        return;
      }

      if (
        this.usuarioNotificacoesId !== usuario.id ||
        !this.isLoggedIn
      ) {
        this.atualizarUI(usuario);
      }
    })
  );

  if (this.authService.isAuthenticated()) {
    const user = this.authService.getUser();

    if (user && !this.isLoggedIn) {
      this.atualizarUI(user);
    }
  }

  this.carregarContadorChats();
  this.carregarContadorCupons();

  this.intervaloContadores = setInterval(() => {
    this.carregarContadorChats();
    this.carregarContadorCupons();
  }, 2000);
}

  ngOnDestroy(): void {
    if (this.intervaloContadores) {
      clearInterval(this.intervaloContadores);
      this.intervaloContadores = null;
    }

    this.subscriptions.unsubscribe();
  }

@HostListener('window:livraria:abrir-atalho', ['$event'])
abrirAtalhoDaPrincipal(event: Event): void {
  if (!this.isLoggedIn) {
    return;
  }

  const tipo = (event as CustomEvent<string>).detail;

  if (tipo === 'favoritos') {
    this.abrirFavoritos();
  }

  if (tipo === 'carrinho') {
    void this.abrirCarrinho();
  }

  if (tipo === 'cupons') {
    this.abrirCupons();
  }

  if (tipo === 'perfil') {
    this.abrirPerfil();
  }
}
  toggleMenu(): void {
    this.menuAberto = !this.menuAberto;
  }

  fecharMenu(): void {
    this.menuAberto = false;
  }

  abrirChatsModal(): void {
    this.chatService.limparUltimoPedido();
    this.displayChatsModal = true;
  }

  @HostListener('document:click', ['$event'])
  fecharMenuContaAoClicarFora(event: MouseEvent): void {
    const alvo = event.target as HTMLElement;

    if (!alvo.closest('.account-dropdown')) {
      this.menuContaAberto = false;
    }
  }

  async carregarContadorChats(): Promise<void> {
    const user = this.authService.getUser();

    if (!user || !this.authService.isAuthenticated()) {
      return;
    }

    try {
      const token = this.authService.getToken();

      const response = await this.chatApiService.listarConversasCliente(user.id, {
          headers: {
            Authorization: 'Bearer ' + token
          }
        });

      if (!response.ok || this.authService.getUser()?.id !== user.id) {
        return;
      }

      const data = await response.json();
      const ativos = data.ativos || [];
      const encerrados = data.encerrados || [];

      const novoTotal = ativos.reduce(
        (sum: number, chat: any) => sum + (chat.naoLidas || 0),
        0
      );

      const todosChats = [...ativos, ...encerrados];

      for (const chat of todosChats) {
        const statusAnterior = this.ultimoStatusPorPedido.get(
          chat.pedidoId
        );

        const statusAtual = chat.ativo !== false;

        if (
          statusAnterior !== undefined &&
          statusAnterior !== statusAtual
        ) {
          let titulo: string;
          let mensagem: string;

          if (!statusAtual) {
            titulo = 'Atendimento encerrado';
            mensagem = `O vendedor encerrou o atendimento do pedido #${chat.pedidoId}`;
          } else {
            titulo = 'Atendimento reativado';
            mensagem = `Reativado a conversa do pedido #${chat.pedidoId}`;
          }

          this.messageService.add({
            severity: 'info',
            summary: titulo,
            detail: mensagem
          });
        }

        this.ultimoStatusPorPedido.set(
          chat.pedidoId,
          statusAtual
        );
      }

      let temNovaMensagem = false;

      for (const chat of ativos) {
        const chatAnterior = this.ultimosChats.find(
          (c: any) => c.id === chat.pedidoId
        );

        if (
          chatAnterior &&
          chatAnterior.ultima !== chat.ultimaMensagem
        ) {
          temNovaMensagem = true;
          break;
        }

        if (!chatAnterior) {
          temNovaMensagem = true;
          break;
        }
      }

      if (temNovaMensagem && this.ultimosChats.length > 0) {
        const totalAnterior = this.ultimosChats.reduce(
          (sum: number, chat: any) => sum + (chat.lidas || 0),
          0
        );

        if (novoTotal > totalAnterior) {
          this.messageService.add({
            severity: 'info',
            summary: 'Nova mensagem',
            detail: 'Você recebeu uma nova mensagem no chat'
          });
        }
      }

      this.ultimosChats = ativos.map((c: any) => ({
        id: c.pedidoId,
        ultima: c.ultimaMensagem,
        lidas: c.naoLidas
      }));

      this.totalChatsNaoLidas = novoTotal;
      this.cdr.detectChanges();
    } catch (error) {
      console.error('Erro ao carregar contador de chats:', error);
    }
  }


  pendenciasPerfil: string[] = [];

get perfilIncompleto(): boolean {
  return this.isLoggedIn && this.pendenciasPerfil.length > 0;
}

async atualizarPendenciasPerfil(): Promise<void> {
  const usuario = this.authService.getUser();

  if (!usuario || !this.authService.isAuthenticated()) {
    this.pendenciasPerfil = [];
    return;
  }

  try {
    const response = await this.clienteService.buscarPorId(usuario.id, {
        headers: {
          Authorization: 'Bearer ' + this.authService.getToken()
        }
      });

    if (!response.ok) return;

    const dados = await response.json();

    if (this.authService.getUser()?.id !== usuario.id) return;

    this.pendenciasPerfil = this.authService.obterPendenciasPerfil(dados);
    this.cdr.detectChanges();
  } catch (error) {
    console.error('Erro ao verificar pendências do perfil:', error);
  }
}

  abrirChatDrawer(event: {
    pedidoId: number;
    pedido: any;
  }): void {
    this.chatService.limparUltimoPedido();

    setTimeout(() => {
      this.chatService.abrirChat(
        event.pedidoId,
        event.pedido
      );
    }, 100);
  }

  atualizarUI(usuario: any): void {
    if (usuario && usuario.id) {
      const usuarioMudou =
        this.usuarioNotificacoesId !== usuario.id;

      this.isLoggedIn = true;
      this.usuario = usuario;

      if (usuarioMudou) {
        this.usuarioNotificacoesId = usuario.id;
        this.notificacoes = [];
        this.notificacoesNaoLidas = 0;
        this.ultimoStatusPorPedido.clear();
        this.ultimosChats = [];

        this.authService.notificacoesSubject.next([]);
      }

      this.carrinhoService.atualizarContador();
      this.carregarNotificacoes(usuario.id);
      this.carregarContadorFavoritos();
      this.carregarContadorCupons();
      this.authService.atualizarLoginStatus(true);
    } else {
      this.isLoggedIn = false;
      this.usuario = null;
      this.usuarioNotificacoesId = null;
      this.carrinhoItens = 0;
      this.notificacoes = [];
      this.notificacoesNaoLidas = 0;
      this.favoritosCount = 0;
      this.cuponsDisponiveisCount = 0;
      this.ultimoStatusPorPedido.clear();
      this.ultimosChats = [];
      this.totalChatsNaoLidas = 0;

      this.authService.notificacoesSubject.next([]);
      this.authService.atualizarFavoritosCount(0);
      this.authService.atualizarCuponsCount(0);
      this.authService.atualizarLoginStatus(false);
    }

    this.cdr.detectChanges();
  }

  public atualizarNomeDoUsuario(usuario: any): void {
    if (
      usuario &&
      this.usuario &&
      usuario.id === this.usuario.id
    ) {
      this.usuario.nome = usuario.nome;
      this.cdr.detectChanges();
    }
  }

  carregarNotificacoes(usuarioId: number): void {
    if (
      !this.authService.isAuthenticated() ||
      this.authService.getUser()?.id !== usuarioId
    ) {
      return;
    }

    this.authService.buscarNotificacoes().subscribe({
      next: notificacoes => {
        if (this.authService.getUser()?.id !== usuarioId) {
          return;
        }

        this.notificacoes = notificacoes;
        this.notificacoesNaoLidas = notificacoes.filter(
          notificacao => !notificacao.lida
        ).length;

        this.cdr.detectChanges();
      },
      error: error => {
        console.error('Erro ao carregar notificações:', error);
      }
    });
  }

  abrirCupons(): void {
    this.displayCupons = true;
    this.carregarContadorCupons();
  }

  async carregarContadorCupons(): Promise<void> {
    const user = this.authService.getUser();

    if (!user || !this.authService.isAuthenticated()) {
      this.cuponsDisponiveisCount = 0;
      this.authService.atualizarCuponsCount(0);
      return;
    }

    try {
      const token = this.authService.getToken();

      const response = await this.cupomService.listarDisponiveis(user.id, {
          headers: {
            Authorization: 'Bearer ' + token
          }
        });

      if (
        response.ok &&
        this.authService.getUser()?.id === user.id
      ) {
        const cupons = await response.json();

        this.cuponsDisponiveisCount = cupons.length;
        this.authService.atualizarCuponsCount(cupons.length);
        this.cdr.detectChanges();
      }
    } catch (error) {
      console.error('Erro ao carregar contador de cupons:', error);
    }
  }

  async carregarContadorFavoritos(): Promise<void> {
    if (!this.usuario) {
      this.authService.atualizarFavoritosCount(0);
      return;
    }

    const usuarioId = this.usuario.id;

    try {
      const token = this.authService.getToken();

      const headers: any = {
        'Content-Type': 'application/json'
      };

      if (token) {
        headers['Authorization'] = 'Bearer ' + token;
      }

      const response = await this.favoritoService.listar(usuarioId, {
          headers
        });

      if (
        response.ok &&
        this.authService.getUser()?.id === usuarioId
      ) {
        const favoritos = await response.json();

        this.favoritosCount = favoritos.length;
        this.authService.atualizarFavoritosCount(
          favoritos.length
        );

        this.cdr.detectChanges();
      }
    } catch (error) {
      console.error('Erro ao carregar contador de favoritos:', error);
    }
  }

  abrirLogin(): void {
    this.displayLogin = true;
  }

  abrirCadastro(): void {
    this.displayCadastro = true;
  }

  abrirFavoritos(): void {
    this.displayFavoritos = true;

    setTimeout(() => {
      if (this.favoritosModal) {
        this.favoritosModal.usuario = this.usuario;
        this.favoritosModal.carregarFavoritos();
      }
    }, 300);
  }

  abrirPerfil(): void {
    this.displayPerfil = true;

    setTimeout(() => {
      const perfilModal = document.querySelector(
        'app-perfil-modal'
      ) as any;

      if (
        perfilModal &&
        perfilModal.carregarDadosPerfil
      ) {
        perfilModal.carregarDadosPerfil();
      }
    }, 200);
  }

  abrirNotificacoes(): void {
    if (
      !this.usuario ||
      !this.authService.isAuthenticated()
    ) {
      return;
    }

    this.displayNotificacoes = true;
    this.carregarNotificacoes(this.usuario.id);
  }

  abrirLogout(): void {
    this.displayLogout = true;
  }

  fazerLogout(): void {
    this.appComponent.loading = true;

    this.authService.logout();

    this.messageService.add({
      severity: 'info',
      summary: 'Logout',
      detail: 'Você saiu da sua conta!'
    });

    this.atualizarUI(null);

    setTimeout(() => {
      this.appComponent.loading = false;
      this.router.navigate(['/principal']);
    }, 1000);
  }

  marcarNotificacaoLida(id: number): void {
    if (
      !this.usuario ||
      !this.authService.isAuthenticated()
    ) {
      return;
    }

    this.authService.marcarNotificacaoComoLida(id).subscribe({
      error: error => {
        console.error(
          'Erro ao marcar notificação como lida:',
          error
        );
      }
    });
  }

  limparNotificacoes(): void {
    if (
      !this.usuario ||
      !this.authService.isAuthenticated()
    ) {
      return;
    }

    this.authService.excluirTodasNotificacoes().subscribe({
      next: () => {
        this.messageService.add({
          severity: 'success',
          summary: 'Notificações',
          detail: 'Todas as notificações foram removidas!'
        });
      },
      error: error => {
        console.error(
          'Erro ao limpar notificações:',
          error
        );

        this.messageService.add({
          severity: 'error',
          summary: 'Erro',
          detail: 'Não foi possível remover as notificações.'
        });
      }
    });
  }

  async abrirCarrinho(): Promise<void> {
    if (this.abrindoCarrinho) return;

    const usuario = this.authService.getUser();
    const token = this.authService.getToken();

    if (!usuario || !this.authService.isAuthenticated()) {
      this.messageService.add({
        severity: 'error',
        summary: 'Erro',
        detail: 'Faça login para acessar o carrinho.'
      });
      return;
    }

    this.abrindoCarrinho = true;

    try {
      const resultado = await this.authService.verificarAcessoCarrinho();

      if (this.authService.getUser()?.id !== usuario.id ||
          this.authService.getToken() !== token ||
          !this.authService.isAuthenticated()) return;

      if (!resultado.permitido) {
        this.messageService.add({
          severity: 'warn',
          summary: 'Dados incompletos',
          detail: resultado.mensagem,
          life: 2000
        });
        this.abrirPerfil();
        return;
      }

      await this.carrinhoService.carregarCarrinho();

      if (this.authService.getUser()?.id !== usuario.id ||
          this.authService.getToken() !== token ||
          !this.authService.isAuthenticated()) return;

      await this.router.navigate(['/carrinho']);
    } catch (erro) {
      if (this.authService.getUser()?.id !== usuario.id ||
          this.authService.getToken() !== token) return;

      this.messageService.add({
        severity: 'error',
        summary: 'Erro ao acessar o carrinho',
        detail: this.carrinhoService.obterMensagemErro(erro),
        life: 2000
      });
    } finally {
      this.abrindoCarrinho = false;
      this.cdr.markForCheck();
    }
  }
}
