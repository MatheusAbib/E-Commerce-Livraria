import {
  AfterViewInit,
  Directive,
  ElementRef,
  HostListener,
  Input,
  OnChanges,
  Renderer2,
  SimpleChanges
} from '@angular/core';
import { environment } from '../../../../environments/environment';

@Directive({
  selector: 'img[appImagem]',
  standalone: true
})
export class ImagemDirective implements AfterViewInit, OnChanges {
  @Input() imagemAlternativa = '/images/livro.png';
  @Input() capaOriginal = '';
  @Input() larguraCapa = '400';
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
  }

  private definirCapa(): void {
    const original = this.capaOriginal || this.imagemAlternativa;
    const correspondencia = original.match(/^\/uploads\/([^/?#]+)$/);
    const baseUrl = environment.apiUrl.replace(/\/api$/, '');

    this.usandoAlternativa = false;
    this.versaoOtimizada = '';

    if (correspondencia) {
      const largura = ['160', '400', '800'].includes(this.larguraCapa)
        ? this.larguraCapa
        : '400';

      const semExtensao = correspondencia[1].replace(/\.(webp|jpg|jpeg|png)$/i, '');
      this.versaoOtimizada = `${baseUrl}/uploads/capas-otimizadas/${largura}/${semExtensao}.webp`;
    }

    const destinoOriginal = correspondencia ? `${baseUrl}${original}` : original;
    const destino = this.versaoOtimizada || destinoOriginal;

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
      const baseUrl = environment.apiUrl.replace(/\/api$/, '');
      const originalAbs = this.capaOriginal.startsWith('/uploads/')
        ? `${baseUrl}${this.capaOriginal}`
        : this.capaOriginal;
      this.origem = originalAbs;
      this.renderer.setAttribute(this.imagem, 'src', originalAbs);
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
}