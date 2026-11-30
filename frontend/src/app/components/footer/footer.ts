import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterModule } from '@angular/router';
import { BotaoComponent } from '../shared/buttons';

@Component({
  selector: 'app-footer',
  standalone: true,
  imports: [CommonModule, RouterModule, BotaoComponent],
  templateUrl: './footer.html',
  styleUrls: ['./footer.css']
})
export class FooterComponent implements OnInit {

  readonly estrelas: { x: number; y: number; escala: number }[] = [
    { x: 110, y: 85, escala: .75 },
    { x: 245, y: 145, escala: .45 },
    { x: 390, y: 65, escala: .8 },
    { x: 535, y: 160, escala: .45 },
    { x: 680, y: 85, escala: .65 },
    { x: 820, y: 175, escala: .45 },
    { x: 970, y: 60, escala: .85 },
    { x: 1130, y: 135, escala: .45 },
    { x: 1300, y: 55, escala: .7 },
    { x: 125, y: 370, escala: .6 },
    { x: 280, y: 460, escala: .45 },
    { x: 435, y: 320, escala: .8 },
    { x: 590, y: 435, escala: .5 },
    { x: 745, y: 300, escala: .7 },
    { x: 920, y: 410, escala: .5 },
    { x: 1080, y: 270, escala: .65 },
    { x: 1240, y: 390, escala: .85 },
    { x: 160, y: 570, escala: .65 },
    { x: 320, y: 690, escala: .4 },
    { x: 490, y: 555, escala: .7 },
    { x: 660, y: 675, escala: .5 },
    { x: 830, y: 545, escala: .7 },
    { x: 1010, y: 650, escala: .45 },
    { x: 1190, y: 525, escala: .75 }
  ];

  readonly pontos: { x: number; y: number; r: number }[] = Array.from(
    { length: 76 },
    (_, i) => ({
      x: (i * 173 + 41) % 1440,
      y: (i * 127 + 29) % 760,
      r: i % 7 === 0 ? 1.8 : i % 3 === 0 ? 1.2 : .65
    })
  );

  constructor(private router: Router) {}

  get paginaInicial(): boolean {
    const rota = this.router.url.split(/[?#]/)[0];
    return rota === '/' || rota === '/principal';
  }
  anoAtual: number = new Date().getFullYear();
  isLoggedIn: boolean = false;

  voltarAoTopo(): void {
    window.scrollTo({
      top: 0,
      behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth'
    });
  }

  ngOnInit(): void {
    const user = JSON.parse(localStorage.getItem('clienteLogado') || 'null');
    this.isLoggedIn = !!user;
  }
}
