import { Component, OnDestroy, OnInit } from '@angular/core';
import { ColetaService, NotificationService } from '../../../core/services';
import { Coleta, StatusColeta } from '../../../core/models';
import { dataHoraBr } from '../../purchases/compras-util';
import { digitos, enderecoDe, linkMapa, linkWhatsApp } from '../coletas-util';

@Component({
  selector: 'app-collection-list',
  templateUrl: './collection-list.component.html',
  styleUrls: ['./collection-list.component.css']
})
export class CollectionListComponent implements OnInit, OnDestroy {
  readonly dataHoraBr = dataHoraBr;
  readonly enderecoDe = enderecoDe;
  readonly digitos = digitos;
  readonly linkWhatsApp = linkWhatsApp;
  readonly linkMapa = linkMapa;
  readonly limite = 500;
  readonly filtrosStatus: { valor: StatusColeta | null; rotulo: string }[] = [
    { valor: 'PENDENTE', rotulo: 'A fazer' },
    { valor: 'REALIZADA', rotulo: 'Feitas' },
    { valor: null, rotulo: 'Todas' }
  ];

  busca = '';
  status: StatusColeta | null = 'PENDENTE';

  coletas: Coleta[] = [];
  carregando = true;
  erro = false;
  alterandoId: number | null = null;

  private temporizador?: ReturnType<typeof setTimeout>;

  constructor(private coletaService: ColetaService, private notify: NotificationService) {}

  ngOnInit(): void {
    this.carregar();
  }

  ngOnDestroy(): void {
    clearTimeout(this.temporizador);
  }

  carregar(): void {
    this.carregando = true;
    this.erro = false;
    this.coletaService.listar(this.busca, this.status).subscribe({
      next: c => { this.coletas = c; this.carregando = false; },
      error: () => { this.erro = true; this.carregando = false; }
    });
  }

  aoDigitar(): void {
    clearTimeout(this.temporizador);
    this.temporizador = setTimeout(() => this.carregar(), 300);
  }

  escolherStatus(s: StatusColeta | null): void {
    this.status = s;
    this.carregar();
  }

  alternar(c: Coleta): void {
    if (this.alterandoId) return;
    const novo: StatusColeta = c.status === 'PENDENTE' ? 'REALIZADA' : 'PENDENTE';
    if (novo === 'PENDENTE' && !confirm(`Voltar a coleta de ${c.nome} para "a fazer"?`)) return;
    this.alterandoId = c.id;
    this.coletaService.alterarStatus(c.id, novo).subscribe({
      next: atualizada => {
        this.alterandoId = null;
        this.notify.success(novo === 'REALIZADA' ? `✓ Coleta de ${c.nome} feita` : 'Coleta voltou para "a fazer"');
        // Some da lista se não combina mais com o filtro
        if (this.status && atualizada.status !== this.status) {
          this.coletas = this.coletas.filter(x => x.id !== c.id);
        } else {
          Object.assign(c, atualizada);
        }
      },
      error: err => {
        this.alterandoId = null;
        this.notify.error(err.error?.mensagem || 'Não foi possível alterar a coleta.');
      }
    });
  }
}
