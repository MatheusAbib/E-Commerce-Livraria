import {
  Component,
  Input,
  Output,
  EventEmitter,
  ElementRef,
  ViewChild,
  AfterViewInit,
  OnDestroy,
  OnChanges,
  SimpleChanges,
  ChangeDetectorRef,
  inject
} from '@angular/core';
import { CommonModule } from '@angular/common';
import {
  GoogleIdentityService,
  GoogleButtonMode
} from '../../../../services/google-identity.service';

@Component({
  selector: 'app-botao-google',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './botao-google.html',
  styleUrls: ['./botao-google.css']
})
export class BotaoGoogleComponent
  implements AfterViewInit, OnChanges, OnDestroy {

  private readonly googleService = inject(GoogleIdentityService);
  private readonly cdr = inject(ChangeDetectorRef);

  @Input() modo: GoogleButtonMode = 'continue_with';
  @Input() desabilitado = false;
  @Input() ativo = true;

  @Output() credencial = new EventEmitter<string>();
  @Output() erro = new EventEmitter<string>();

  @ViewChild('googleContainer', { static: true })
  googleContainer!: ElementRef<HTMLDivElement>;

  carregando = true;
  falhou = false;

  private inicializado = false;
  private destruido = false;
  private geracao = 0;
  recebeuCredencial = false;
  private temporizador: ReturnType<typeof setTimeout> | null = null;
  private renovacao: ReturnType<typeof setTimeout> | null = null;
  private observador: ResizeObserver | null = null;

  ngAfterViewInit(): void {
    this.inicializado = true;

    this.observador = new ResizeObserver(() => {
      if (
        this.ativo &&
        this.carregando &&
        !this.falhou &&
        !this.recebeuCredencial &&
        this.googleContainer.nativeElement.clientWidth >= 120 &&
        this.geracao === 0
      ) {
        this.agendarRenderizacao();
      }
    });

    this.observador.observe(
      this.googleContainer.nativeElement
    );

    if (this.ativo) {
      this.agendarRenderizacao();
    }
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (!this.inicializado || this.destruido) {
      return;
    }

    if (changes['ativo'] && !this.ativo) {
      this.cancelar();
      return;
    }

    if (
      this.ativo &&
      (
        changes['ativo'] ||
        changes['modo'] ||
        (
          changes['desabilitado'] &&
          !this.desabilitado &&
          this.recebeuCredencial
        )
      )
    ) {
      this.recebeuCredencial = false;
      this.agendarRenderizacao();
    }
  }

  private agendarRenderizacao(): void {
    if (this.temporizador !== null) {
      clearTimeout(this.temporizador);
    }

    this.temporizador = setTimeout(() => {
      this.temporizador = null;

      if (
        this.ativo &&
        !this.destruido &&
        this.googleContainer.nativeElement.clientWidth >= 120
      ) {
        void this.renderizar();
      }
    }, 100);
  }

  private async renderizar(): Promise<void> {
    if (!this.ativo || this.destruido) {
      return;
    }

    const geracaoAtual = ++this.geracao;

    this.limparRenovacao();
    this.carregando = true;
    this.falhou = false;
    this.recebeuCredencial = false;

    const elemento = this.googleContainer.nativeElement;

    elemento.replaceChildren();

    this.cdr.markForCheck();

    try {
      await this.googleService.renderizarBotao(
        elemento,
        this.modo,
        credential => {
          if (
            this.destruido ||
            !this.ativo ||
            this.desabilitado ||
            this.recebeuCredencial ||
            geracaoAtual !== this.geracao
          ) {
            return;
          }

          this.recebeuCredencial = true;
          this.limparRenovacao();
          this.credencial.emit(credential);
          this.cdr.markForCheck();
        }
      );

      if (
        this.destruido ||
        !this.ativo ||
        geracaoAtual !== this.geracao
      ) {
        return;
      }

      if (!elemento.hasChildNodes()) {
        throw new Error(
          'Não foi possível disponibilizar o botão Google.'
        );
      }

      this.carregando = false;

      this.renovacao = setTimeout(() => {
        if (
          this.ativo &&
          !this.destruido &&
          !this.recebeuCredencial
        ) {
          void this.renderizar();
        }
      }, 240000);

      this.cdr.markForCheck();

    } catch (error) {
      if (
        this.destruido ||
        !this.ativo ||
        geracaoAtual !== this.geracao
      ) {
        return;
      }

      this.carregando = false;
      this.falhou = true;

      this.erro.emit(
        error instanceof Error
          ? error.message
          : 'Não foi possível iniciar a autenticação Google.'
      );

      this.cdr.markForCheck();
    }
  }

  tentarNovamente(): void {
    if (
      !this.ativo ||
      this.desabilitado ||
      this.carregando
    ) {
      return;
    }

    void this.renderizar();
  }

  private limparRenovacao(): void {
    if (this.renovacao !== null) {
      clearTimeout(this.renovacao);
      this.renovacao = null;
    }
  }

  private cancelar(): void {
    const estavaAtivo = this.geracao > 0;

    this.geracao = 0;
    this.recebeuCredencial = false;

    this.limparRenovacao();

    if (this.temporizador !== null) {
      clearTimeout(this.temporizador);
      this.temporizador = null;
    }

    if (estavaAtivo) {
      this.googleService.cancelar();
    }

    this.googleContainer?.nativeElement.replaceChildren();

    this.carregando = true;
    this.falhou = false;
  }

  ngOnDestroy(): void {
    this.destruido = true;
    this.observador?.disconnect();
    this.cancelar();
  }
}