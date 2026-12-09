import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { CompraService, MaterialService, NotificationService } from '../../../core/services';
import {
  Compra, CompraFiltro, ComprasPendentes, FORMAS_PAGAMENTO, FormaPagamento, Material, nomeFormaPagamento,
  PendenciaVendedor
} from '../../../core/models';
import { centavos, copiarTexto, dataCompraTexto, dataHoraBr, isoDia, moedaBr, qtdBr, unidade } from '../compras-util';

type Periodo = 'TUDO' | 'HOJE' | '7D' | '30D' | 'PERSONALIZADO';
type Situacao = '' | 'PENDENTE' | 'PAGO' | 'CANCELADAS';

@Component({
  selector: 'app-purchase-list',
  templateUrl: './purchase-list.component.html',
  styleUrls: ['./purchase-list.component.css']
})
export class PurchaseListComponent implements OnInit, OnDestroy {
  readonly formas = FORMAS_PAGAMENTO;
  readonly nomeFormaPagamento = nomeFormaPagamento;
  readonly dataHoraBr = dataHoraBr;
  readonly dataCompraTexto = dataCompraTexto;
  readonly qtdBr = qtdBr;
  readonly unidade = unidade;
  readonly limite = 500;
  readonly periodos: { valor: Periodo; rotulo: string }[] = [
    { valor: 'TUDO', rotulo: 'Tudo' },
    { valor: 'HOJE', rotulo: 'Hoje' },
    { valor: '7D', rotulo: '7 dias' },
    { valor: '30D', rotulo: '30 dias' },
    { valor: 'PERSONALIZADO', rotulo: 'Escolher datas' }
  ];

  busca = '';
  periodo: Periodo = 'TUDO';
  inicio = '';
  fim = '';
  materialId: number | null = null;
  forma: FormaPagamento | null = null;
  situacao: Situacao = '';

  compras: Compra[] = [];
  materiais: Material[] = [];
  pendentes: ComprasPendentes | null = null;
  carregando = true;
  erro = false;
  pagandoId: number | null = null;
  /** Compras não pagas agrupadas por vendedor (mostrado no filtro "Não pagas"). */
  porVendedor: PendenciaVendedor[] = [];
  pagandoGrupo: PendenciaVendedor | null = null;

  private temporizador?: ReturnType<typeof setTimeout>;

  constructor(
    private compraService: CompraService,
    private materialService: MaterialService,
    private notify: NotificationService,
    private route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    const status = this.route.snapshot.queryParamMap.get('situacao');
    if (status === 'PENDENTE' || status === 'PAGO') this.situacao = status;
    this.materialService.listar().subscribe({ next: m => this.materiais = m, error: () => {} });
    if (this.route.snapshot.queryParamMap.get('periodo') === 'HOJE') this.escolherPeriodo('HOJE');
    else this.carregar();
  }

  ngOnDestroy(): void {
    clearTimeout(this.temporizador);
  }

  get filtrosAtivos(): boolean {
    return !!(this.busca.trim() || this.periodo !== 'TUDO' || this.materialId || this.forma || this.situacao);
  }

  get totalValor(): number {
    return centavos(this.compras.reduce((s, c) => s + c.valorTotal, 0));
  }

  get totalPeso(): string {
    const kg = this.compras.reduce((s, c) => s + c.totalKg, 0);
    const un = this.compras.reduce((s, c) => s + c.totalUn, 0);
    return [kg > 0 ? `${qtdBr(kg)} kg` : '', un > 0 ? `${qtdBr(un)} un` : ''].filter(Boolean).join(' + ') || '0 kg';
  }

  aoDigitar(): void {
    clearTimeout(this.temporizador);
    this.temporizador = setTimeout(() => this.carregar(), 350);
  }

  escolherPeriodo(p: Periodo): void {
    this.periodo = p;
    const hoje = new Date();
    const menos = (n: number) => { const d = new Date(hoje); d.setDate(d.getDate() - n); return isoDia(d); };
    switch (p) {
      case 'TUDO': this.inicio = this.fim = ''; break;
      case 'HOJE': this.inicio = this.fim = isoDia(hoje); break;
      case '7D': this.inicio = menos(6); this.fim = isoDia(hoje); break;
      case '30D': this.inicio = menos(29); this.fim = isoDia(hoje); break;
      case 'PERSONALIZADO':
        if (!this.inicio) this.inicio = this.fim = isoDia(hoje);
        break;
    }
    this.carregar();
  }

  verAPagar(): void {
    this.limpar(false);
    this.situacao = 'PENDENTE';
    this.carregar();
  }

  limpar(recarregar = true): void {
    this.busca = '';
    this.periodo = 'TUDO';
    this.inicio = this.fim = '';
    this.materialId = null;
    this.forma = null;
    this.situacao = '';
    if (recarregar) this.carregar();
  }

  carregar(): void {
    if (this.inicio && this.fim && this.fim < this.inicio) {
      this.notify.error('A data final não pode ser anterior à inicial.');
      return;
    }
    const filtro: CompraFiltro = {
      busca: this.busca,
      inicio: this.inicio || undefined,
      fim: this.fim || undefined,
      materialId: this.materialId,
      formaPagamento: this.forma,
      statusPagamento: this.situacao === 'PENDENTE' || this.situacao === 'PAGO' ? this.situacao : null,
      canceladas: this.situacao === 'CANCELADAS'
    };
    this.carregando = true;
    this.erro = false;
    this.compraService.listar(filtro).subscribe({
      next: c => { this.compras = c; this.carregando = false; },
      error: err => {
        this.carregando = false;
        this.erro = true;
        this.notify.error(err?.error?.mensagem || 'Erro ao carregar as compras.');
      }
    });
    this.compraService.pendentes().subscribe({ next: p => this.pendentes = p, error: () => {} });
    if (this.situacao === 'PENDENTE') {
      this.compraService.pendentesPorVendedor().subscribe({ next: g => this.porVendedor = g, error: () => {} });
    } else {
      this.porVendedor = [];
    }
  }

  /** Mostra o agrupamento por vendedor só quando há mais de um grupo ou algum vendedor com várias compras. */
  get mostrarPorVendedor(): boolean {
    return this.situacao === 'PENDENTE' && !this.carregando && !this.erro
      && this.porVendedor.some(g => g.quantidade > 1);
  }

  pagarTodas(g: PendenciaVendedor): void {
    if (this.pagandoGrupo) return;
    const quem = g.vendedorNome || 'sem vendedor informado';
    if (!confirm(`Confirmar que as ${g.quantidade} compras de ${quem} (${moedaBr(g.valor)}) foram pagas?`)) return;
    this.pagandoGrupo = g;
    this.compraService.pagarVarias(g.compraIds).subscribe({
      next: () => {
        this.pagandoGrupo = null;
        this.notify.success(`✓ ${g.quantidade} compras de ${quem} pagas`);
        this.carregar();
      },
      error: err => {
        this.pagandoGrupo = null;
        this.notify.error(err?.error?.mensagem || 'Não foi possível marcar as compras como pagas.');
        this.carregar();
      }
    });
  }

  async copiarPix(chave: string | null, ev?: Event): Promise<void> {
    ev?.stopPropagation();
    ev?.preventDefault();
    if (!chave) return;
    if (await copiarTexto(chave)) this.notify.success('✓ Chave Pix copiada');
    else this.notify.error('Não foi possível copiar a chave Pix.');
  }

  marcarComoPaga(c: Compra, ev: Event): void {
    ev.stopPropagation();
    ev.preventDefault();
    if (this.pagandoId || !confirm(`Confirmar que a compra nº ${c.id} (${c.valorTotal.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' })}) foi paga?`)) return;
    this.pagandoId = c.id;
    this.compraService.alterarPagamento(c.id, 'PAGO').subscribe({
      next: () => {
        this.pagandoId = null;
        this.notify.success(`✓ Compra nº ${c.id} paga`);
        this.carregar();
      },
      error: err => {
        this.pagandoId = null;
        this.notify.error(err?.error?.mensagem || 'Não foi possível marcar como paga.');
      }
    });
  }

  materiaisDe(c: Compra): string {
    return c.itens.map(i => `${i.materialNome} ${qtdBr(i.quantidade)} ${unidade(i.unidadeMedida)}`).join(' · ');
  }
}
