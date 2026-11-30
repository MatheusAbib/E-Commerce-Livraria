import {
  AfterViewInit,
  Directive,
  ElementRef,
  HostListener,
  Input,
  OnChanges,
  OnDestroy,
  Renderer2,
  SimpleChanges
} from '@angular/core';

@Directive({
  selector: 'img[appImagem]',
  standalone: true
})
export class ImagemDirective implements AfterViewInit, OnChanges, OnDestroy {
  @Input() imagemAlternativa = '/images/livro.png';
  @Input() capaOriginal = '';
  @Input() larguraCapa = '400';

  private observador?: MutationObserver;
  private origem = '';
  private usandoAlternativa = false;
  private versaoOtimizada = '';

  constructor(
    private elemento: ElementRef<HTMLImageElement>,
    private renderer: Renderer2
  ) {}

  private get imagem(): HTMLImageElement {
    return this.elemento.nativeElement;
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['capaOriginal'] || changes['larguraCapa']) {
      this.definirCapa();
    }
  }

  ngAfterViewInit(): void {
    this.renderer.addClass(this.imagem, 'imagem-compartilhada');

    if (!this.imagem.hasAttribute('decoding')) {
      this.renderer.setAttribute(this.imagem, 'decoding', 'async');
    }

    this.atualizarEstado();

    this.observador = new MutationObserver(() => {
      this.atualizarEstado();
    });

    this.observador.observe(this.imagem, {
      attributes: true,
      attributeFilter: ['src', 'srcset']
    });
  }

  private definirCapa(): void {
    const original = this.capaOriginal || this.imagemAlternativa;
    const correspondencia = original.match(/^\/uploads\/([^/?#]+)$/);

    this.usandoAlternativa = false;
    this.versaoOtimizada = '';

    if (correspondencia) {
      const largura = ['160', '400', '800'].includes(this.larguraCapa)
        ? this.larguraCapa
        : '400';

      this.versaoOtimizada =
        `/uploads/capas-otimizadas/${largura}/${correspondencia[1]}.webp`;
    }

    const destino = this.versaoOtimizada || original;

    this.origem = destino;

    if (this.imagem.getAttribute('src') !== destino) {
      this.renderer.setAttribute(this.imagem, 'src', destino);
    }

    this.atualizarEstado();
  }

  private atualizarEstado(): void {
    const origem = this.imagem.getAttribute('src') ?? '';

    if (origem !== this.origem) {
      this.origem = origem;
      this.usandoAlternativa = false;
    }

    if (this.imagem.complete && this.imagem.naturalWidth > 0) {
      this.carregada();
      return;
    }

    this.renderer.removeClass(this.imagem, 'imagem-carregada');
    this.renderer.removeClass(this.imagem, 'imagem-indisponivel');
    this.renderer.addClass(this.imagem, 'imagem-carregando');

    if (origem && this.imagem.complete && !this.imagem.naturalWidth) {
      this.falhou();
    }
  }

  @HostListener('load')
  carregada(): void {
    this.renderer.removeClass(this.imagem, 'imagem-carregando');
    this.renderer.removeClass(this.imagem, 'imagem-indisponivel');
    this.renderer.addClass(this.imagem, 'imagem-carregada');
  }

  @HostListener('error')
  falhou(): void {
    const origem = this.imagem.getAttribute('src') ?? '';

    if (
      this.versaoOtimizada &&
      origem === this.versaoOtimizada &&
      this.capaOriginal
    ) {
      this.origem = this.capaOriginal;
      this.renderer.setAttribute(this.imagem, 'src', this.capaOriginal);
      return;
    }

    if (
      this.imagemAlternativa &&
      !this.usandoAlternativa &&
      origem !== this.imagemAlternativa
    ) {
      this.usandoAlternativa = true;
      this.origem = this.imagemAlternativa;

      this.renderer.setAttribute(
        this.imagem,
        'src',
        this.imagemAlternativa
      );

      return;
    }

    this.renderer.removeClass(this.imagem, 'imagem-carregando');
    this.renderer.removeClass(this.imagem, 'imagem-carregada');
    this.renderer.addClass(this.imagem, 'imagem-indisponivel');
  }

  ngOnDestroy(): void {
    this.observador?.disconnect();
  }
}