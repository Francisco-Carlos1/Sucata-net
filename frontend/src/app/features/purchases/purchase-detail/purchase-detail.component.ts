import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { CompraService, NotificationService } from '../../../core/services';
import { Compra, nomeFormaPagamento } from '../../../core/models';
import {
  copiarTexto, dataCompraTexto, dataHoraBr, lancadaDepois, pesoTotal, qtdBr, textoComprovante, unidade
} from '../compras-util';

@Component({
  selector: 'app-purchase-detail',
  templateUrl: './purchase-detail.component.html',
  styleUrls: ['./purchase-detail.component.css']
})
export class PurchaseDetailComponent implements OnInit {
  readonly unidade = unidade;
  readonly qtdBr = qtdBr;
  readonly dataHoraBr = dataHoraBr;
  readonly nomeFormaPagamento = nomeFormaPagamento;
  readonly pesoTotal = pesoTotal;
  readonly dataCompraTexto = dataCompraTexto;
  readonly lancadaDepois = lancadaDepois;

  compra: Compra | null = null;
  carregando = true;
  erro = false;
  acabouDeRegistrar = false;
  salvando = false;

  mostrarCancelar = false;
  motivo = '';

  readonly podeCompartilhar = typeof navigator !== 'undefined' && typeof navigator.share === 'function';

  constructor(
    private route: ActivatedRoute,
    private compraService: CompraService,
    private notify: NotificationService
  ) {}

  ngOnInit(): void {
    this.acabouDeRegistrar = this.route.snapshot.queryParamMap.has('nova');
    this.carregar();
  }

  carregar(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.carregando = true;
    this.compraService.buscar(id).subscribe({
      next: c => { this.compra = c; this.carregando = false; },
      error: () => { this.erro = true; this.carregando = false; }
    });
  }

  alternarPagamento(): void {
    if (!this.compra || this.salvando) return;
    const novo = this.compra.statusPagamento === 'PAGO' ? 'PENDENTE' : 'PAGO';
    const pergunta = novo === 'PAGO'
      ? `Confirmar que a compra nº ${this.compra.id} foi paga?`
      : `Marcar a compra nº ${this.compra.id} como não paga?`;
    if (!confirm(pergunta)) return;
    this.salvando = true;
    this.compraService.alterarPagamento(this.compra.id, novo).subscribe({
      next: c => {
        this.compra = c;
        this.salvando = false;
        this.notify.success(novo === 'PAGO' ? '✓ Marcada como paga' : 'Marcada como não paga');
      },
      error: err => this.falhou(err)
    });
  }

  confirmarCancelamento(): void {
    if (!this.compra || this.salvando) return;
    this.salvando = true;
    this.compraService.cancelar(this.compra.id, this.motivo.trim()).subscribe({
      next: c => {
        this.compra = c;
        this.salvando = false;
        this.mostrarCancelar = false;
        this.acabouDeRegistrar = false;
        this.notify.success(`Compra nº ${c.id} cancelada. O estoque foi devolvido.`);
      },
      error: err => this.falhou(err)
    });
  }

  async compartilhar(): Promise<void> {
    if (!this.compra) return;
    try {
      await navigator.share({ title: `Comprovante da compra nº ${this.compra.id}`, text: textoComprovante(this.compra) });
    } catch { /* o usuário fechou o compartilhamento */ }
  }

  whatsapp(): void {
    if (!this.compra) return;
    window.open('https://wa.me/?text=' + encodeURIComponent(textoComprovante(this.compra)), '_blank', 'noopener');
  }

  async copiar(): Promise<void> {
    if (!this.compra) return;
    if (await copiarTexto(textoComprovante(this.compra))) this.notify.success('✓ Comprovante copiado');
    else this.notify.error('Não foi possível copiar. Use Imprimir / PDF.');
  }

  async copiarPix(): Promise<void> {
    if (!this.compra?.chavePix) return;
    if (await copiarTexto(this.compra.chavePix)) this.notify.success('✓ Chave Pix copiada');
    else this.notify.error('Não foi possível copiar. Selecione a chave e copie.');
  }

  imprimir(): void {
    window.print();
  }

  private falhou(err: any): void {
    this.salvando = false;
    this.notify.error(err?.error?.mensagem || 'Não foi possível concluir. Tente de novo.');
  }
}
