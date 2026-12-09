import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { CompraService, NotificationService } from '../../../core/services';
import { Compra, CompraItem, nomeFormaPagamento } from '../../../core/models';
import {
  centavos, copiarTexto, dataCompraTexto, lerNumero, paraCampo, dataHoraBr, lancadaDepois, pesoTotal, qtdBr, textoComprovante, unidade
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

  /** Item sendo corrigido */
  corrigindo: CompraItem | null = null;
  novaQtd = '';
  novoPreco = '';
  motivoCorrecao = '';
  erroCorrecao = '';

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

  abrirCorrecao(item: CompraItem): void {
    this.corrigindo = item;
    this.novaQtd = paraCampo(item.quantidade);
    this.novoPreco = paraCampo(item.precoUnitario);
    this.motivoCorrecao = '';
    this.erroCorrecao = '';
    this.mostrarCancelar = false;
    setTimeout(() => document.getElementById('caixa-corrigir')?.scrollIntoView({ behavior: 'smooth', block: 'center' }));
  }

  fecharCorrecao(): void {
    this.corrigindo = null;
  }

  /** Valor do item com os números digitados (NaN se inválidos). */
  get novoValorItem(): number {
    const q = lerNumero(this.novaQtd), p = lerNumero(this.novoPreco);
    return q > 0 && p >= 0 ? centavos(q * p) : NaN;
  }

  get novoTotal(): number {
    if (!this.compra || !this.corrigindo || isNaN(this.novoValorItem)) return NaN;
    return centavos(this.compra.valorTotal - this.corrigindo.valorTotal + this.novoValorItem);
  }

  get temPrevia(): boolean {
    return !isNaN(this.novoTotal);
  }

  /** Diferença de peso em relação ao que foi lançado (para mostrar o efeito no estoque). */
  get diferencaPeso(): number {
    const q = lerNumero(this.novaQtd);
    return this.corrigindo && q > 0 ? centavos(q - this.corrigindo.quantidade) : 0;
  }

  confirmarCorrecao(): void {
    const c = this.compra, item = this.corrigindo;
    if (!c || !item || this.salvando) return;
    const q = lerNumero(this.novaQtd), p = lerNumero(this.novoPreco);
    if (!(q > 0)) { this.erroCorrecao = 'Informe o peso (maior que zero).'; return; }
    if (Math.abs(q * 100 - Math.round(q * 100)) > 1e-6) { this.erroCorrecao = 'Use no máximo 2 casas decimais no peso.'; return; }
    if (!(p >= 0) || !this.novoPreco.trim()) { this.erroCorrecao = 'Informe o preço.'; return; }
    if (centavos(q) === item.quantidade && centavos(p) === item.precoUnitario) {
      this.erroCorrecao = 'Nada mudou: o peso e o preço são os mesmos.'; return;
    }
    if (c.statusPagamento === 'PAGO' && this.novoTotal !== c.valorTotal) {
      const moeda = (v: number) => v.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
      if (!confirm(`Esta compra já está paga. O total vai mudar de ${moeda(c.valorTotal)} para ${moeda(this.novoTotal)}: acerte a diferença com o vendedor. Continuar?`)) return;
    }
    this.salvando = true;
    this.erroCorrecao = '';
    this.compraService.corrigirItem(c.id, item.movimentacaoId, {
      quantidade: centavos(q), precoUnitario: centavos(p), motivo: this.motivoCorrecao.trim() || undefined
    }).subscribe({
      next: nova => {
        this.compra = nova;
        this.salvando = false;
        this.corrigindo = null;
        this.acabouDeRegistrar = false;
        this.notify.success('✓ Item corrigido. Estoque e custo médio atualizados.');
      },
      error: err => {
        this.salvando = false;
        this.erroCorrecao = err?.error?.mensagem || 'Não foi possível corrigir. Tente de novo.';
      }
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
