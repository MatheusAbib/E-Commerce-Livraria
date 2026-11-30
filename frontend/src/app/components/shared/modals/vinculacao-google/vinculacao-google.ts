import {
  Component,
  EventEmitter,
  Input,
  Output,
  OnDestroy,
  inject
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CampoSenhaComponent, GrupoCampoComponent } from '../../forms';
import { BotaoComponent } from '../../buttons/botao/botao';
import { BotaoGoogleComponent } from '../../buttons/botao-google/botao-google';
import { ModalBaseComponent } from '../modal-base/modal-base';
import { ModalCabecalhoComponent } from '../modal-cabecalho/modal-cabecalho';
import { ModalCorpoComponent } from '../modal-corpo/modal-corpo';
import { ModalRodapeComponent } from '../modal-rodape/modal-rodape';

@Component({
  selector: 'app-vinculacao-google',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    CampoSenhaComponent,
    GrupoCampoComponent,
    BotaoComponent,
    BotaoGoogleComponent,
    ModalBaseComponent,
    ModalCabecalhoComponent,
    ModalCorpoComponent,
    ModalRodapeComponent
  ],
  templateUrl: './vinculacao-google.html',
  styleUrls: ['./vinculacao-google.css']
})
export class VinculacaoGoogleComponent implements OnDestroy {
  @Input() processando = false;
  @Input() origem: 'autenticacao' | 'perfil' = 'autenticacao';
  @Input() email = '';

  @Output() cancelar = new EventEmitter<void>();
  @Output() confirmar = new EventEmitter<{
    credential: string;
    senha: string;
  }>();
  @Output() erro = new EventEmitter<string>();

  senha = '';

  fechar(): void {
    if (this.processando) return;

    this.senha = '';
    this.cancelar.emit();
  }

  confirmarVinculacao(credential: string): void {
    if (this.processando || !this.senha || !credential) {
      return;
    }

    const senha = this.senha;
    this.senha = '';

    this.confirmar.emit({ credential, senha });
  }

  ngOnDestroy(): void {
    this.senha = '';
  }
}